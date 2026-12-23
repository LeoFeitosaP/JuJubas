package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.controller.AuthController;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = { AuthController.class, SecurityFilterChainAndCorsTest.HealthProbeController.class })
@Import({
        SecurityFilterChainAndCorsTest.HealthProbeController.class,
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthService.class,
        AuthenticatedUserProvider.class
})
class SecurityFilterChainAndCorsTest {

    @RestController
    static class HealthProbeController {

        @GetMapping("/actuator/health")
        String health() {
            return "{\"status\":\"UP\"}";
        }
    }

    private static final String RUNTIME_JWT_SECRET = TestJwtSupport.randomSecret();

    @DynamicPropertySource
    static void registerDynamicProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.secret", () -> RUNTIME_JWT_SECRET);
        registry.add("app.security.jwt.expiration-ms", () -> "3600000");
        registry.add("app.security.cors.allowed-origins",
                () -> "http://localhost:5173,https://jujubas.vercel.app");
        registry.add("app.security.auth.registration-enabled", () -> "true");
        registry.add("app.security.auth.openapi-public", () -> "false");
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @Test
    void deveAutenticarERetornarPerfilSemCriarSessao() throws Exception {
        Usuario juju = Usuario.builder()
                .id(1L)
                .nome("Juliana")
                .email("juju@salao.com")
                .senhaHash(passwordEncoder.encode("SenhaForte123"))
                .criadoEm(LocalDateTime.of(2026, 12, 11, 10, 0))
                .build();

        when(usuarioRepository.findByEmail("juju@salao.com")).thenReturn(Optional.of(juju));
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(juju));

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "juju@salao.com", "senha": "SenhaForte123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.usuario.email").value("juju@salao.com"))
                .andExpect(jsonPath("$.usuario.senhaHash").doesNotExist());

        String token = jwtService.generateToken(juju);

        MvcResult result = mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("juju@salao.com"))
                .andExpect(jsonPath("$.senhaHash").doesNotExist())
                .andReturn();

        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void deveRetornar401UniformeParaCredenciaisInvalidas() throws Exception {
        Usuario juju = Usuario.builder()
                .id(1L)
                .nome("Juliana")
                .email("juju@salao.com")
                .senhaHash(passwordEncoder.encode("SenhaCorreta123"))
                .build();

        when(usuarioRepository.findByEmail("naoexiste@salao.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("juju@salao.com")).thenReturn(Optional.of(juju));

        MvcResult unknownEmail = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "naoexiste@salao.com", "senha": "Qualquer123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andReturn();

        MvcResult wrongPassword = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "juju@salao.com", "senha": "Errada123"}
                                """))
                .andExpect(status().isUnauthorized())
                .andReturn();

        assertEquals(
                unknownEmail.getResponse().getContentAsString().replaceAll("\"timestamp\":\"[^\"]+\"", ""),
                wrongPassword.getResponse().getContentAsString().replaceAll("\"timestamp\":\"[^\"]+\"", ""));
    }

    @Test
    void deveBloquearRotasProtegidasSemTokenComTokenInvalidoExpiradoOuContaRemovida() throws Exception {
        Usuario juju = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
        String validToken = jwtService.generateToken(juju);
        String wrongKeyToken = TestJwtSupport.encodeToken(
                TestJwtSupport.randomSecret(),
                JwtService.ISSUER,
                java.time.Instant.now(),
                java.time.Instant.now().plusSeconds(600),
                1L,
                "juju@salao.com",
                "Juju");
        String expiredToken = TestJwtSupport.expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.com", "Juju");

        mockMvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clientes")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Basic abc123"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer token.malformado"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongKeyToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        when(usuarioRepository.findById(1L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveCadastrarNovaProfissionalViaEndpointPublico() throws Exception {
        when(usuarioRepository.existsByEmail("nova@salao.com")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(9L);
            u.setCriadoEm(LocalDateTime.now());
            return u;
        });

        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Nova Profissional", "email": "nova@salao.com", "senha": "SenhaForte123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.usuario.id").value(9))
                .andExpect(jsonPath("$.usuario.email").value("nova@salao.com"));
    }

    @Test
    void devePermitirCorsParaOrigensLocalEProducaoEBloquearDesconhecidas() throws Exception {
        mockMvc.perform(options("/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));

        mockMvc.perform(options("/auth/me")
                        .header(HttpHeaders.ORIGIN, "https://jujubas.vercel.app")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://jujubas.vercel.app"));

        mockMvc.perform(options("/auth/login")
                        .header(HttpHeaders.ORIGIN, "https://nao-autorizada.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void devePermitirHealthCheckPublicoMantendoOutrosEndpointsActuatorProtegidos() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(head("/actuator/health"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }
}
