package com.br.lfp.jujubas.cliente.controller;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.cliente.exception.ClienteExceptionHandler;
import com.br.lfp.jujubas.cliente.repository.AniversarianteCandidato;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.cliente.service.AniversarianteService;
import com.br.lfp.jujubas.cliente.service.ClienteService;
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

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes espelhados de contrato HTTP, precedência de rota sobre {@code /clientes/{id}},
 * validação 400, segurança JWT 401 e isolamento multi-tenant para GET /clientes/aniversariantes (card [S4-02]).
 */
@WebMvcTest(controllers = { AniversarianteController.class, ClienteController.class })
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class,
        AniversarianteService.class,
        ClienteService.class,
        ClienteExceptionHandler.class
})
class AniversarianteContractTest {

    private static final String RUNTIME_JWT_SECRET = randomSecret();
    private static final String OTHER_JWT_SECRET = randomSecret();
    private static final DateTimeFormatter DIA_MES_FORMATTER = DateTimeFormatter.ofPattern("dd/MM");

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
    private ClienteRepository clienteRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        cabeleireiraB = Usuario.builder().id(2L).nome("Carla").email("carla@salao.local").build();
        tokenA = jwtService.generateToken(cabeleireiraA);
        tokenB = jwtService.generateToken(cabeleireiraB);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cabeleireiraB));
    }

    @Test
    void deveTerPrecedenciaSobreClientesIdERetornarDtoLimpoParaDiaEOmitido() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDate nascimentoHoje = birthDateFor(1992, hoje);

        WindowParams w = windowFor(hoje, false);
        AniversarianteCandidato clienteHoje = new AniversarianteCandidato(
                12L, "Ana Beatriz Souza", "(11) 98888-7777", nascimentoHoje);

        when(clienteRepository.findCandidatosAniversariantes(
                1L, w.mesInicio(), w.diaInicio(), w.diaFimMesInicio(), w.cruzaMes(), w.mesFim(), w.diaFim()))
                .thenReturn(List.of(clienteHoje));

        // Sem parâmetro periodo (default DIA)
        mockMvc.perform(get("/clientes/aniversariantes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].nome").value("Ana Beatriz Souza"))
                .andExpect(jsonPath("$[0].telefone").value("(11) 98888-7777"))
                .andExpect(jsonPath("$[0].dataNascimento").value(nascimentoHoje.toString()))
                .andExpect(jsonPath("$[0].diaAniversario").value(DIA_MES_FORMATTER.format(nascimentoHoje)))
                .andExpect(jsonPath("$[0].aniversarioHoje").value(true))
                .andExpect(jsonPath("$[0].usuario").doesNotExist())
                .andExpect(jsonPath("$[0].usuarioId").doesNotExist())
                .andExpect(jsonPath("$[0].ativo").doesNotExist())
                .andExpect(jsonPath("$[0].observacoesGerais").doesNotExist());

        // Com periodo=DIA explícito
        mockMvc.perform(get("/clientes/aniversariantes")
                        .param("periodo", "DIA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(12));
    }

    @Test
    void deveListarSemanaCaseInsensitiveERetornarListaVaziaCom200() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDate daquiATresDias = hoje.plusDays(3);
        LocalDate nascimentoHoje = birthDateFor(1990, hoje);
        LocalDate nascimentoTresDias = birthDateFor(1998, daquiATresDias);

        WindowParams w = windowFor(hoje, true);
        when(clienteRepository.findCandidatosAniversariantes(
                1L, w.mesInicio(), w.diaInicio(), w.diaFimMesInicio(), w.cruzaMes(), w.mesFim(), w.diaFim()))
                .thenReturn(List.of(
                        new AniversarianteCandidato(22L, "Beatriz Lima", "(11) 95555-4444", nascimentoTresDias),
                        new AniversarianteCandidato(11L, "Camila Costa", "(11) 97777-6666", nascimentoHoje)));

        mockMvc.perform(get("/clientes/aniversariantes")
                        .param("periodo", "SEMANA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(11))
                .andExpect(jsonPath("$[0].aniversarioHoje").value(true))
                .andExpect(jsonPath("$[1].id").value(22))
                .andExpect(jsonPath("$[1].aniversarioHoje").value(false))
                .andExpect(jsonPath("$[1].diaAniversario").value(DIA_MES_FORMATTER.format(nascimentoTresDias)));

        // Case-insensitive "semana" e lista vazia
        when(clienteRepository.findCandidatosAniversariantes(
                1L, w.mesInicio(), w.diaInicio(), w.diaFimMesInicio(), w.cruzaMes(), w.mesFim(), w.diaFim()))
                .thenReturn(List.of());

        mockMvc.perform(get("/clientes/aniversariantes")
                        .param("periodo", "semana")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void deveRetornar400PadronizadoParaPeriodoInvalidoOuEmBrancoSemConsultarRepositorio() throws Exception {
        for (String periodoInvalido : List.of("MES", "INVALIDO", "", "   ")) {
            mockMvc.perform(get("/clientes/aniversariantes")
                            .param("periodo", periodoInvalido)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.path").value("/clientes/aniversariantes"))
                    .andExpect(jsonPath("$.message").isNotEmpty())
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }

        verifyNoInteractions(clienteRepository);
    }

    @Test
    void deveRetornar401ParaTokenAusenteMalformadoAdulteradoOuExpiradoSemConsultarRepositorio()
            throws Exception {
        String tokenAdulterado = generateTokenWithSecret(
                OTHER_JWT_SECRET, cabeleireiraA, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
        String tokenExpirado = generateTokenWithSecret(
                RUNTIME_JWT_SECRET, cabeleireiraA, Instant.now().minusSeconds(600), Instant.now().minusSeconds(300));

        mockMvc.perform(get("/clientes/aniversariantes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/clientes/aniversariantes"));

        mockMvc.perform(get("/clientes/aniversariantes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/clientes/aniversariantes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdulterado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/clientes/aniversariantes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(clienteRepository);
    }

    @Test
    void deveIsolarAniversariantesEntreCabeleireiraAECabeleireiraBEmDiaESemana() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDate nascimentoHoje = birthDateFor(1993, hoje);
        WindowParams dia = windowFor(hoje, false);
        WindowParams semana = windowFor(hoje, true);

        AniversarianteCandidato clienteA = new AniversarianteCandidato(
                10L, "Cliente de A", "11999990001", nascimentoHoje);

        when(clienteRepository.findCandidatosAniversariantes(
                1L, dia.mesInicio(), dia.diaInicio(), dia.diaFimMesInicio(), dia.cruzaMes(), dia.mesFim(), dia.diaFim()))
                .thenReturn(List.of(clienteA));
        when(clienteRepository.findCandidatosAniversariantes(
                2L, dia.mesInicio(), dia.diaInicio(), dia.diaFimMesInicio(), dia.cruzaMes(), dia.mesFim(), dia.diaFim()))
                .thenReturn(List.of());
        when(clienteRepository.findCandidatosAniversariantes(
                1L, semana.mesInicio(), semana.diaInicio(), semana.diaFimMesInicio(), semana.cruzaMes(), semana.mesFim(), semana.diaFim()))
                .thenReturn(List.of(clienteA));
        when(clienteRepository.findCandidatosAniversariantes(
                2L, semana.mesInicio(), semana.diaInicio(), semana.diaFimMesInicio(), semana.cruzaMes(), semana.mesFim(), semana.diaFim()))
                .thenReturn(List.of());

        mockMvc.perform(get("/clientes/aniversariantes").param("periodo", "DIA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10));

        mockMvc.perform(get("/clientes/aniversariantes").param("periodo", "DIA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/clientes/aniversariantes").param("periodo", "SEMANA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10));

        mockMvc.perform(get("/clientes/aniversariantes").param("periodo", "SEMANA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        verify(clienteRepository).findCandidatosAniversariantes(
                1L, dia.mesInicio(), dia.diaInicio(), dia.diaFimMesInicio(), dia.cruzaMes(), dia.mesFim(), dia.diaFim());
        verify(clienteRepository).findCandidatosAniversariantes(
                2L, dia.mesInicio(), dia.diaInicio(), dia.diaFimMesInicio(), dia.cruzaMes(), dia.mesFim(), dia.diaFim());
        verify(clienteRepository).findCandidatosAniversariantes(
                1L, semana.mesInicio(), semana.diaInicio(), semana.diaFimMesInicio(), semana.cruzaMes(), semana.mesFim(), semana.diaFim());
        verify(clienteRepository).findCandidatosAniversariantes(
                2L, semana.mesInicio(), semana.diaInicio(), semana.diaFimMesInicio(), semana.cruzaMes(), semana.mesFim(), semana.diaFim());
    }

    private static LocalDate birthDateFor(int preferredYear, LocalDate reference) {
        if (reference.getMonthValue() == 2 && reference.getDayOfMonth() == 29) {
            return LocalDate.of(1996, 2, 29);
        }
        return LocalDate.of(preferredYear, reference.getMonthValue(), reference.getDayOfMonth());
    }

    private static WindowParams windowFor(LocalDate hoje, boolean semana) {
        LocalDate fim = semana ? hoje.plusDays(6) : hoje;
        int mesInicio = hoje.getMonthValue();
        int diaInicio = hoje.getDayOfMonth();
        boolean cruzaMes = mesInicio != fim.getMonthValue();
        int diaFimMesInicio = cruzaMes ? hoje.lengthOfMonth() : fim.getDayOfMonth();
        int mesFim = fim.getMonthValue();
        int diaFim = fim.getDayOfMonth();
        return new WindowParams(mesInicio, diaInicio, diaFimMesInicio, cruzaMes, mesFim, diaFim);
    }

    private record WindowParams(
            int mesInicio, int diaInicio, int diaFimMesInicio, boolean cruzaMes, int mesFim, int diaFim) {
    }

    private static String generateTokenWithSecret(
            String secret, Usuario usuario, Instant issuedAt, Instant expiresAt) {
        SecretKey secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtService.ISSUER)
                .subject(String.valueOf(usuario.getId()))
                .claim("email", usuario.getEmail())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String randomSecret() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
