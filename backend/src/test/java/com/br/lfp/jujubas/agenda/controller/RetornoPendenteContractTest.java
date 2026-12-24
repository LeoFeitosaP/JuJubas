package com.br.lfp.jujubas.agenda.controller;

import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.exception.AtendimentoExceptionHandler;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.RetornoPendenteCandidato;
import com.br.lfp.jujubas.agenda.service.RetornoPendenteService;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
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
import java.time.LocalDateTime;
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
 * Testes espelhados de contrato HTTP, segurança JWT e isolamento multi-tenant
 * para o endpoint GET /retornos-pendentes (card [S4-01]).
 */
@WebMvcTest(controllers = RetornoPendenteController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        RetornoPendenteService.class,
        AtendimentoExceptionHandler.class
})
class RetornoPendenteContractTest {

    private static final String RUNTIME_JWT_SECRET = randomSecret();
    private static final String OTHER_JWT_SECRET = randomSecret();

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
    void deveRetornarListaOrdenadaComContratoCompletoSemVazarEntidades() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDateTime inicioDeHoje = hoje.atStartOfDay();
        LocalDate ultimoAtrasada = hoje.minusDays(44);
        LocalDate ultimoHoje = hoje.minusDays(30);

        RetornoPendenteCandidato atrasada = new RetornoPendenteCandidato(
                12L, "Mariana Oliveira", "(11) 99999-1234",
                4L, "Coloração", "Retoque de Raiz", 30,
                100L, ultimoAtrasada.atTime(10, 0));
        RetornoPendenteCandidato vencendoHoje = new RetornoPendenteCandidato(
                19L, "Ana Beatriz Souza", "11988887777",
                7L, "Corte", "Corte Feminino", 30,
                101L, ultimoHoje.atTime(14, 0));

        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje))
                .thenReturn(List.of(vencendoHoje, atrasada));

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].clienteId").value(12))
                .andExpect(jsonPath("$[0].nome").value("Mariana Oliveira"))
                .andExpect(jsonPath("$[0].telefone").value("(11) 99999-1234"))
                .andExpect(jsonPath("$[0].servicoId").value(4))
                .andExpect(jsonPath("$[0].categoria").value("Coloração"))
                .andExpect(jsonPath("$[0].nomeVariacao").value("Retoque de Raiz"))
                .andExpect(jsonPath("$[0].diasRecorrencia").value(30))
                .andExpect(jsonPath("$[0].dataUltimoAtendimento").value(ultimoAtrasada.toString()))
                .andExpect(jsonPath("$[0].dataPrevistaRetorno").value(hoje.minusDays(14).toString()))
                .andExpect(jsonPath("$[0].diasEmAtraso").value(14))
                .andExpect(jsonPath("$[0].usuario").doesNotExist())
                .andExpect(jsonPath("$[0].usuarioId").doesNotExist())
                .andExpect(jsonPath("$[0].ativo").doesNotExist())
                .andExpect(jsonPath("$[0].anotacoesTecnicas").doesNotExist())
                .andExpect(jsonPath("$[0].precoPraticado").doesNotExist())
                .andExpect(jsonPath("$[1].clienteId").value(19))
                .andExpect(jsonPath("$[1].diasEmAtraso").value(0));
    }

    @Test
    void deveRetornarListaVaziaCom200QuandoNaoHouverPendencias() throws Exception {
        LocalDateTime inicioDeHoje = LocalDate.now().atStartOfDay();
        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje))
                .thenReturn(List.of());

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void deveIsolarRetornosPendentesEntreCabeleireiraAECabeleireiraB() throws Exception {
        LocalDate hoje = LocalDate.now();
        LocalDateTime inicioDeHoje = hoje.atStartOfDay();

        RetornoPendenteCandidato clienteA = new RetornoPendenteCandidato(
                12L, "Cliente de A", "11999990001",
                4L, "Coloração", "Retoque", 30,
                200L, hoje.minusDays(40).atTime(10, 0));

        when(atendimentoRepository.findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje))
                .thenReturn(List.of(clienteA));
        when(atendimentoRepository.findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje))
                .thenReturn(List.of());

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].clienteId").value(12));

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        verify(atendimentoRepository).findCandidatosRetornoPendente(
                1L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje);
        verify(atendimentoRepository).findCandidatosRetornoPendente(
                2L, StatusAtendimento.CONCLUIDO, StatusAtendimento.AGENDADO, inicioDeHoje);
    }

    @Test
    void deveRetornar401ParaTokenAusenteMalformadoAdulteradoOuExpiradoSemConsultarRepositorio()
            throws Exception {
        String tokenAdulterado = generateTokenWithSecret(
                OTHER_JWT_SECRET, cabeleireiraA, Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
        String tokenExpirado = generateTokenWithSecret(
                RUNTIME_JWT_SECRET, cabeleireiraA, Instant.now().minusSeconds(600), Instant.now().minusSeconds(300));

        mockMvc.perform(get("/retornos-pendentes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/retornos-pendentes"));

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAdulterado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/retornos-pendentes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(atendimentoRepository);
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
