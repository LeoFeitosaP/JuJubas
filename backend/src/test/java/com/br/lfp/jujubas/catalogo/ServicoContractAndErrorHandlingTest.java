package com.br.lfp.jujubas.catalogo;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.catalogo.controller.ServicoController;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.exception.ServicoExceptionHandler;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.catalogo.service.ServicoService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
import java.util.Base64;
import java.util.Optional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Valida contratos DTO, precisão monetária, isolamento cruzado, tratamento de erros HTTP (400/401/404/405/409/415) e ausência de 500 no módulo catalogo.
 */
@WebMvcTest(controllers = ServicoController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class,
        ServicoService.class,
        ServicoExceptionHandler.class
})
class ServicoContractAndErrorHandlingTest {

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
    private ServicoRepository servicoRepository;

    private Usuario cabeleireiraA;
    private String tokenA;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        tokenA = jwtService.generateToken(cabeleireiraA);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
    }

    @Test
    void deveRetornarContratoDtoLimpoSemCamposInternos() throws Exception {
        Servico salvo = Servico.builder()
                .id(25L)
                .usuario(cabeleireiraA)
                .categoria("Mechas")
                .nomeVariacao("Retoque de Raiz")
                .precoPadrao(new BigDecimal("290.00"))
                .diasRecorrencia(120)
                .ativo(Boolean.TRUE)
                .build();
        when(servicoRepository.save(any(Servico.class))).thenReturn(salvo);

        MvcResult result = mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoria": "Mechas",
                                  "nomeVariacao": "Retoque de Raiz",
                                  "precoPadrao": 290.00,
                                  "diasRecorrencia": 120
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(25))
                .andExpect(jsonPath("$.categoria").value("Mechas"))
                .andExpect(jsonPath("$.nomeVariacao").value("Retoque de Raiz"))
                .andExpect(jsonPath("$.precoPadrao").value(290.00))
                .andExpect(jsonPath("$.diasRecorrencia").value(120))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist())
                .andReturn();
        assertTrue(result.getResponse().getStatus() < 500);
    }

    @Test
    void deveTratarErrosDeValidacaoMonetariaJsonMalformadoETipoDeParametroCom400Sem500() throws Exception {
        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoria": "",
                                  "nomeVariacao": "   ",
                                  "precoPadrao": -10.555,
                                  "diasRecorrencia": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(5)))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("categoria")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("nomeVariacao")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("precoPadrao")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("diasRecorrencia")))
                .andExpect(jsonPath("$.trace").doesNotExist());

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "Corte", "nomeVariacao": "Simples", "precoPadrao": "abc"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(get("/servicos/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/servicos/abc"));
    }

    @Test
    void deveTratar401_404_405_409E415SemNenhum500() throws Exception {
        String expired = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.local", "Juju");
        String tampered = encodeToken(randomSecret(), JwtService.ISSUER, Instant.now(),
                Instant.now().plusSeconds(300), 1L, "juju@salao.local", "Juju");

        // 401
        mockMvc.perform(get("/servicos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        // 404 (inexistente, inativo ou de outra cabeleireira)
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(77L, 1L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/servicos/77").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(put("/servicos/77")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "Corte", "nomeVariacao": "Simples", "precoPadrao": 80.00}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/servicos/77").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 405 Method Not Allowed
        mockMvc.perform(patch("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 415 Unsupported Media Type
        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto puro"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 409 Conflict
        when(servicoRepository.save(any(Servico.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation"));
        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "Corte", "nomeVariacao": "Simples", "precoPadrao": 80.00}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String expiredToken(String secret, Long userId, String email, String nome) {
        return encodeToken(secret, JwtService.ISSUER, Instant.now().minusSeconds(120),
                Instant.now().minusSeconds(5), userId, email, nome);
    }

    private static String encodeToken(
            String secret, String issuer, Instant issuedAt, Instant expiresAt,
            Long userId, String email, String nome) {
        SecretKey secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("nome", nome)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
