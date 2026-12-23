package com.br.lfp.jujubas.cliente;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.cliente.controller.ClienteController;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.exception.ClienteExceptionHandler;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.cliente.service.ClienteService;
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
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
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
 * Valida contratos DTO, isolamento cruzado, tratamento de erros HTTP (400/401/404/405/409/415) e ausência de 500 no módulo cliente.
 */
@WebMvcTest(controllers = ClienteController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class,
        ClienteService.class,
        ClienteExceptionHandler.class
})
class ClienteContractAndErrorHandlingTest {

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
    private ClienteRepository clienteRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        cabeleireiraB = Usuario.builder().id(2L).nome("Carla").email("carla@salao.local").build();
        tokenA = jwtService.generateToken(cabeleireiraA);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cabeleireiraB));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
    }

    @Test
    void deveRetornarContratoDtoLimpoSemCamposInternos() throws Exception {
        Cliente salva = Cliente.builder()
                .id(15L)
                .usuario(cabeleireiraA)
                .nome("Mariana Lima")
                .telefone("11999998888")
                .dataNascimento(LocalDate.of(1992, 4, 10))
                .observacoesGerais("Coloração sem amônia")
                .ativo(Boolean.TRUE)
                .build();
        when(clienteRepository.save(any(Cliente.class))).thenReturn(salva);

        MvcResult result = mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Mariana Lima",
                                  "telefone": "11999998888",
                                  "dataNascimento": "1992-04-10",
                                  "observacoesGerais": "Coloração sem amônia"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(15))
                .andExpect(jsonPath("$.nome").value("Mariana Lima"))
                .andExpect(jsonPath("$.telefone").value("11999998888"))
                .andExpect(jsonPath("$.dataNascimento").value("1992-04-10"))
                .andExpect(jsonPath("$.observacoesGerais").value("Coloração sem amônia"))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist())
                .andReturn();
        assertTrue(result.getResponse().getStatus() < 500);
    }

    @Test
    void deveTratarErrosDeValidacaoJsonMalformadoETipoDeParametroCom400Sem500() throws Exception {
        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "", "telefone": "  ", "dataNascimento": "2999-12-31"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("nome")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("telefone")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("dataNascimento")))
                .andExpect(jsonPath("$.trace").doesNotExist());

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Maria\","))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(get("/clientes/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/clientes/abc"));
    }

    @Test
    void deveTratar401_404_405_409E415SemNenhum500() throws Exception {
        String expired = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.local", "Juju");
        String tampered = encodeToken(randomSecret(), JwtService.ISSUER, Instant.now(),
                Instant.now().plusSeconds(300), 1L, "juju@salao.local", "Juju");

        // 401
        mockMvc.perform(get("/clientes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        // 404 (inexistente, inativo ou de outra cabeleireira)
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(55L, 1L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/clientes/55").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        mockMvc.perform(put("/clientes/55")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Teste", "telefone": "11999990000"}
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/clientes/55").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // 405 Method Not Allowed
        mockMvc.perform(patch("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 415 Unsupported Media Type
        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto puro"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 409 Conflict
        when(clienteRepository.save(any(Cliente.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation"));
        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Mariana", "telefone": "11999998888"}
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
