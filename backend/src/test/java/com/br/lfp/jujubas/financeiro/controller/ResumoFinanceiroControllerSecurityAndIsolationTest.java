package com.br.lfp.jujubas.financeiro.controller;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.FaturamentoConcluidoResumo;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.financeiro.exception.ResumoFinanceiroExceptionHandler;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import com.br.lfp.jujubas.financeiro.service.ResumoFinanceiroService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ResumoFinanceiroController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        ResumoFinanceiroService.class,
        ResumoFinanceiroExceptionHandler.class
})
class ResumoFinanceiroControllerSecurityAndIsolationTest {

    private static final String RUNTIME_JWT_SECRET = randomSecret();

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.secret", () -> RUNTIME_JWT_SECRET);
        registry.add("app.security.jwt.expiration-ms", () -> "3600000");
        registry.add("app.security.cors.allowed-origins", () -> "http://localhost:5173");
        registry.add("app.security.auth.registration-enabled", () -> "true");
        registry.add("app.security.auth.openapi-public", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private AtendimentoRepository atendimentoRepository;

    @MockitoBean
    private DespesaRepository despesaRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
        cabeleireiraB = Usuario.builder().id(2L).nome("Carla").email("carla@salao.com").build();

        tokenA = jwtService.generateToken(cabeleireiraA);
        tokenB = jwtService.generateToken(cabeleireiraB);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cabeleireiraB));
    }

    @Test
    void deveRetornarResumoFinanceiroValidoComContratoJsonCompletoESemDadosInternos() throws Exception {
        LocalDate inicio = LocalDate.of(2026, 12, 1);
        LocalDate fim = LocalDate.of(2026, 12, 31);

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                1L, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(4L, new BigDecimal("1000.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(1L, inicio, fim))
                .thenReturn(new BigDecimal("180.50"));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataInicio").value("2026-12-01"))
                .andExpect(jsonPath("$.dataFim").value("2026-12-31"))
                .andExpect(jsonPath("$.quantidadeAtendimentosConcluidos").value(4))
                .andExpect(jsonPath("$.faturamentoBruto").value(1000.00))
                .andExpect(jsonPath("$.valorSalao").value(600.00))
                .andExpect(jsonPath("$.valorProfissional").value(400.00))
                .andExpect(jsonPath("$.totalDespesas").value(180.50))
                .andExpect(jsonPath("$.saldoLiquido").value(419.50))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist());
    }

    @Test
    void deveUsarMesCivilCorrenteComoPadraoQuandoParametrosSaoOmitidos() throws Exception {
        YearMonth mesAtual = YearMonth.now();
        LocalDate inicioEsperado = mesAtual.atDay(1);
        LocalDate fimEsperado = mesAtual.atEndOfMonth();

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                1L, StatusAtendimento.CONCLUIDO, inicioEsperado.atStartOfDay(), fimEsperado.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(1L, new BigDecimal("100.01")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(1L, inicioEsperado, fimEsperado))
                .thenReturn(new BigDecimal("10.01"));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataInicio").value(inicioEsperado.toString()))
                .andExpect(jsonPath("$.dataFim").value(fimEsperado.toString()))
                .andExpect(jsonPath("$.quantidadeAtendimentosConcluidos").value(1))
                .andExpect(jsonPath("$.faturamentoBruto").value(100.01))
                .andExpect(jsonPath("$.valorSalao").value(60.01))
                .andExpect(jsonPath("$.valorProfissional").value(40.00))
                .andExpect(jsonPath("$.totalDespesas").value(10.01))
                .andExpect(jsonPath("$.saldoLiquido").value(50.00));
    }

    @Test
    void deveRetornarZerosEmPeriodoSemMovimentacaoESaldoNegativoQuandoDespesasSuperaremSalao() throws Exception {
        LocalDate inicioVazio = LocalDate.of(2020, 1, 1);
        LocalDate fimVazio = LocalDate.of(2020, 1, 31);

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                1L, StatusAtendimento.CONCLUIDO, inicioVazio.atStartOfDay(), fimVazio.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(0L, null));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(1L, inicioVazio, fimVazio))
                .thenReturn(null);

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2020-01-01")
                        .param("dataFim", "2020-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtendimentosConcluidos").value(0))
                .andExpect(jsonPath("$.faturamentoBruto").value(0.00))
                .andExpect(jsonPath("$.valorSalao").value(0.00))
                .andExpect(jsonPath("$.valorProfissional").value(0.00))
                .andExpect(jsonPath("$.totalDespesas").value(0.00))
                .andExpect(jsonPath("$.saldoLiquido").value(0.00));

        LocalDate inicioDeficit = LocalDate.of(2026, 11, 1);
        LocalDate fimDeficit = LocalDate.of(2026, 11, 30);

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                1L, StatusAtendimento.CONCLUIDO, inicioDeficit.atStartOfDay(), fimDeficit.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(2L, new BigDecimal("500.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(1L, inicioDeficit, fimDeficit))
                .thenReturn(new BigDecimal("420.00"));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-11-01")
                        .param("dataFim", "2026-11-30"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorSalao").value(300.00))
                .andExpect(jsonPath("$.valorProfissional").value(200.00))
                .andExpect(jsonPath("$.totalDespesas").value(420.00))
                .andExpect(jsonPath("$.saldoLiquido").value(-120.00));
    }

    @Test
    void deveRetornar400ParaIntervaloInvertidoIncompletoOuDatasMalformadas() throws Exception {
        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-12-31")
                        .param("dataFim", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Data inicial não pode ser posterior à data final."));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-12-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-99-99")
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: dataInicio."));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: dataFim."));

        verifyNoInteractions(atendimentoRepository, despesaRepository);
    }

    @Test
    void deveRetornar401StatelessSemTocarRepositoriosParaJwtAusenteMalformadoAssinaturaInvalidaOuExpirado() throws Exception {
        MvcResult semToken = mockMvc.perform(get("/financeiro/resumo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andReturn();
        assertNull(semToken.getRequest().getSession(false));

        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-malformado"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String assinaturaInvalida = signCustomToken(randomSecret(), cabeleireiraA, Instant.now().plusSeconds(3600));
        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + assinaturaInvalida))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String expirado = signCustomToken(RUNTIME_JWT_SECRET, cabeleireiraA, Instant.now().minusSeconds(60));
        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expirado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(atendimentoRepository, despesaRepository);
    }

    @Test
    void deveRetornar405ParaMetodoHttpNaoSuportado() throws Exception {
        mockMvc.perform(post("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405));
    }

    @Test
    void deveGarantirIsolamentoEntreCabeleireiraAEBIgnorandoUsuarioIdForjado() throws Exception {
        LocalDate inicio = LocalDate.of(2026, 12, 1);
        LocalDate fim = LocalDate.of(2026, 12, 31);

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                1L, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(2L, new BigDecimal("500.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(1L, inicio, fim))
                .thenReturn(new BigDecimal("50.00"));

        when(atendimentoRepository.summarizeConcluidosByUsuarioIdAndPeriodo(
                2L, StatusAtendimento.CONCLUIDO, inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay()))
                .thenReturn(new FaturamentoConcluidoResumo(5L, new BigDecimal("2000.00")));
        when(despesaRepository.sumValorByUsuarioIdAndPeriodo(2L, inicio, fim))
                .thenReturn(new BigDecimal("300.00"));

        // Cabeleireira A tentando forjar usuarioId=2 deve receber apenas os próprios números
        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "2026-12-31")
                        .param("usuarioId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtendimentosConcluidos").value(2))
                .andExpect(jsonPath("$.faturamentoBruto").value(500.00))
                .andExpect(jsonPath("$.valorSalao").value(300.00))
                .andExpect(jsonPath("$.valorProfissional").value(200.00))
                .andExpect(jsonPath("$.totalDespesas").value(50.00))
                .andExpect(jsonPath("$.saldoLiquido").value(250.00));

        // Cabeleireira B recebe exclusivamente os próprios números
        mockMvc.perform(get("/financeiro/resumo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .param("dataInicio", "2026-12-01")
                        .param("dataFim", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantidadeAtendimentosConcluidos").value(5))
                .andExpect(jsonPath("$.faturamentoBruto").value(2000.00))
                .andExpect(jsonPath("$.valorSalao").value(1200.00))
                .andExpect(jsonPath("$.valorProfissional").value(800.00))
                .andExpect(jsonPath("$.totalDespesas").value(300.00))
                .andExpect(jsonPath("$.saldoLiquido").value(900.00));

        verify(atendimentoRepository).summarizeConcluidosByUsuarioIdAndPeriodo(
                eq(1L), eq(StatusAtendimento.CONCLUIDO), eq(inicio.atStartOfDay()), eq(fim.plusDays(1).atStartOfDay()));
        verify(atendimentoRepository).summarizeConcluidosByUsuarioIdAndPeriodo(
                eq(2L), eq(StatusAtendimento.CONCLUIDO), eq(inicio.atStartOfDay()), eq(fim.plusDays(1).atStartOfDay()));
    }

    private static String signCustomToken(String secret, Usuario usuario, Instant expiresAt) {
        SecretKey key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(String.valueOf(usuario.getId()))
                .claim("email", usuario.getEmail())
                .claim("nome", usuario.getNome())
                .issuedAt(expiresAt.minusSeconds(3600))
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
