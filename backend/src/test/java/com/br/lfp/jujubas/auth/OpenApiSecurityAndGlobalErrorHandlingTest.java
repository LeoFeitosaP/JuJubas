package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.controller.AuthController;
import com.br.lfp.jujubas.auth.dto.LoginRequest;
import com.br.lfp.jujubas.auth.dto.RegisterRequest;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.exception.DuplicateEmailException;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.exception.RegistrationDisabledException;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.OpenApiConfig;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.auth.service.AuthService;
import com.br.lfp.jujubas.catalogo.controller.ServicoController;
import com.br.lfp.jujubas.catalogo.exception.ServicoExceptionHandler;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.catalogo.service.ServicoService;
import com.br.lfp.jujubas.cliente.controller.ClienteController;
import com.br.lfp.jujubas.cliente.exception.ClienteExceptionHandler;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.cliente.service.ClienteService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Valida a matriz completa do GlobalSecurityExceptionHandler (400/401/403/404/405/409/415 sem 500),
 * a configuração OpenAPI 3 / Bearer JWT e a exposição condicionada a OPENAPI_PUBLIC.
 */
class OpenApiSecurityAndGlobalErrorHandlingTest {

    @RestController
    @RequestMapping("/test-errors")
    @Validated
    static class ErrorProbeController {

        @GetMapping("/item/{id}")
        String byId(@PathVariable Long id) {
            return "ok-" + id;
        }

        @GetMapping("/required-param")
        String requiredParam(@RequestParam String termo) {
            return termo;
        }

        @GetMapping("/constrained")
        String constrained(@RequestParam @Min(1) int page) {
            return "page-" + page;
        }

        @PostMapping("/validated-body")
        String validatedBody(@Valid @RequestBody ProbePayload payload) {
            return payload.nome();
        }

        @GetMapping("/access-denied")
        String accessDenied() {
            throw new AccessDeniedException("Negado");
        }

        @GetMapping("/registration-disabled")
        String registrationDisabled() {
            throw new RegistrationDisabledException("Cadastro desabilitado.");
        }

        @GetMapping("/not-found")
        String notFound() {
            throw new DomainResourceNotFoundException("Cliente não encontrado.");
        }

        @GetMapping("/duplicate-email")
        String duplicateEmail() {
            throw new DuplicateEmailException("E-mail já cadastrado.");
        }

        @GetMapping("/integrity-conflict")
        String integrityConflict() {
            throw new DataIntegrityViolationException("fk violation");
        }

        record ProbePayload(@NotBlank(message = "Nome obrigatório.") String nome) {
        }
    }

    @RestController
    static class OpenApiRouteProbeController {

        @GetMapping({ "/v3/api-docs", "/v3/api-docs/swagger-config", "/swagger-ui.html", "/swagger-ui/index.html" })
        String openApiProbe() {
            return "openapi-ok";
        }
    }

    @Test
    void deveConfigurarOpenApiComEsquemaBearerJwtEAnotacoesNosControllersDaSemana2() throws Exception {
        OpenApiConfig config = new OpenApiConfig();
        OpenAPI openAPI = config.jujubasOpenApi();

        assertNotNull(openAPI.getInfo());
        assertEquals("Software da Juju API — Semana 2", openAPI.getInfo().getTitle());
        assertEquals("1.0.0", openAPI.getInfo().getVersion());

        SecurityScheme scheme = openAPI.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_AUTH_SCHEME);
        assertNotNull(scheme);
        assertEquals(SecurityScheme.Type.HTTP, scheme.getType());
        assertEquals("bearer", scheme.getScheme());
        assertEquals("JWT", scheme.getBearerFormat());

        assertNotNull(ClienteController.class.getAnnotation(SecurityRequirement.class));
        assertEquals(OpenApiConfig.BEARER_AUTH_SCHEME,
                ClienteController.class.getAnnotation(SecurityRequirement.class).name());

        assertNotNull(ServicoController.class.getAnnotation(SecurityRequirement.class));
        assertEquals(OpenApiConfig.BEARER_AUTH_SCHEME,
                ServicoController.class.getAnnotation(SecurityRequirement.class).name());

        Method loginMethod = AuthController.class.getMethod("login", LoginRequest.class);
        Method registerMethod = AuthController.class.getMethod("register", RegisterRequest.class);
        Method meMethod = AuthController.class.getMethod("getCurrentProfile");

        assertNull(loginMethod.getAnnotation(SecurityRequirement.class));
        assertNull(registerMethod.getAnnotation(SecurityRequirement.class));
        assertNotNull(meMethod.getAnnotation(SecurityRequirement.class));
        assertEquals(OpenApiConfig.BEARER_AUTH_SCHEME, meMethod.getAnnotation(SecurityRequirement.class).name());

        String props = Files.readString(Path.of("src/main/resources/application.properties"));
        assertTrue(props.contains("springdoc.api-docs.enabled=${OPENAPI_PUBLIC:false}"));
        assertTrue(props.contains("springdoc.swagger-ui.enabled=${OPENAPI_PUBLIC:false}"));
        assertTrue(props.contains("springdoc.swagger-ui.persist-authorization=true"));
    }

    @Nested
    @WebMvcTest(controllers = { AuthController.class, ErrorProbeController.class })
    @Import({
            ErrorProbeController.class,
            SecurityConfig.class,
            JwtService.class,
            RestAuthenticationEntryPoint.class,
            RestAccessDeniedHandler.class,
            GlobalSecurityExceptionHandler.class,
            AuthService.class,
            AuthenticatedUserProvider.class
    })
    class GlobalExceptionMappingTests {

        private static final String RUNTIME_JWT_SECRET = TestJwtSupport.randomSecret();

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

        private String token;

        @BeforeEach
        void setUp() {
            Usuario user = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
            token = jwtService.generateToken(user);
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(user));
        }

        @Test
        void deveMapearTodasAsExcecoesDeEntradaEContratoComApiErrorResponseSem500() throws Exception {
            mockMvc.perform(get("/test-errors/item/abc")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message", containsString("id")))
                    .andExpect(jsonPath("$.trace").doesNotExist());

            mockMvc.perform(get("/test-errors/required-param")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message", containsString("termo")));

            mockMvc.perform(get("/test-errors/constrained").param("page", "0")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.fieldErrors", hasSize(1)));

            mockMvc.perform(post("/test-errors/validated-body")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\": \"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("nome"));

            mockMvc.perform(post("/test-errors/validated-body")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{malformado"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400));

            mockMvc.perform(get("/test-errors/access-denied")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403));

            mockMvc.perform(get("/test-errors/registration-disabled")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.message").value("Cadastro desabilitado."));

            mockMvc.perform(get("/test-errors/not-found")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));

            mockMvc.perform(get("/rota-totalmente-inexistente")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.trace").doesNotExist());

            mockMvc.perform(delete("/test-errors/validated-body")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.status").value(405));

            mockMvc.perform(get("/test-errors/duplicate-email")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").value("E-mail já cadastrado."));

            mockMvc.perform(get("/test-errors/integrity-conflict")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.message").value("Conflito de integridade ao persistir os dados."));

            mockMvc.perform(post("/test-errors/validated-body")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.TEXT_PLAIN)
                            .content("nome=juju"))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(jsonPath("$.status").value(415));
        }
    }

    @Nested
    @WebMvcTest(controllers = {
            AuthController.class, ClienteController.class, ServicoController.class, OpenApiRouteProbeController.class
    })
    @Import({
            OpenApiRouteProbeController.class,
            OpenApiConfig.class,
            SecurityConfig.class,
            JwtService.class,
            RestAuthenticationEntryPoint.class,
            RestAccessDeniedHandler.class,
            GlobalSecurityExceptionHandler.class,
            AuthenticatedUserProvider.class,
            DomainOwnershipGuard.class,
            AuthService.class,
            ClienteService.class,
            ServicoService.class,
            ClienteExceptionHandler.class,
            ServicoExceptionHandler.class
    })
    class OpenApiPrivateModeTests {

        private static final String RUNTIME_JWT_SECRET = TestJwtSupport.randomSecret();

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

        @MockitoBean
        private UsuarioRepository usuarioRepository;

        @MockitoBean
        private ClienteRepository clienteRepository;

        @MockitoBean
        private ServicoRepository servicoRepository;

        @Test
        void deveBloquearRotasSwaggerEBusinessSemTokenQuandoOpenApiPublicFalse() throws Exception {
            mockMvc.perform(get("/v3/api-docs")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isUnauthorized());

            mockMvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/clientes")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/servicos")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    @WebMvcTest(controllers = {
            AuthController.class, ClienteController.class, ServicoController.class, OpenApiRouteProbeController.class
    })
    @Import({
            OpenApiRouteProbeController.class,
            OpenApiConfig.class,
            SecurityConfig.class,
            JwtService.class,
            RestAuthenticationEntryPoint.class,
            RestAccessDeniedHandler.class,
            GlobalSecurityExceptionHandler.class,
            AuthenticatedUserProvider.class,
            DomainOwnershipGuard.class,
            AuthService.class,
            ClienteService.class,
            ServicoService.class,
            ClienteExceptionHandler.class,
            ServicoExceptionHandler.class
    })
    class OpenApiPublicModeTests {

        private static final String RUNTIME_JWT_SECRET = TestJwtSupport.randomSecret();

        @DynamicPropertySource
        static void registerDynamicProperties(DynamicPropertyRegistry registry) {
            registry.add("app.security.jwt.secret", () -> RUNTIME_JWT_SECRET);
            registry.add("app.security.jwt.expiration-ms", () -> "3600000");
            registry.add("app.security.cors.allowed-origins", () -> "http://localhost:5173");
            registry.add("app.security.auth.registration-enabled", () -> "true");
            registry.add("app.security.auth.openapi-public", () -> "true");
        }

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private JwtService jwtService;

        @MockitoBean
        private UsuarioRepository usuarioRepository;

        @MockitoBean
        private ClienteRepository clienteRepository;

        @MockitoBean
        private ServicoRepository servicoRepository;

        @Test
        void deveLiberarApenasSwaggerEOpenApiPreservandoProtecaoJwtNasRotasDeNegocio() throws Exception {
            mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
            mockMvc.perform(get("/v3/api-docs/swagger-config")).andExpect(status().isOk());
            mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isOk());
            mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());

            // Nenhuma rota de negócio pode ficar exposta sem JWT
            mockMvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/clientes")).andExpect(status().isUnauthorized());
            mockMvc.perform(get("/servicos")).andExpect(status().isUnauthorized());

            Usuario user = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
            when(usuarioRepository.findById(1L)).thenReturn(Optional.of(user));
            String token = jwtService.generateToken(user);

            mockMvc.perform(get("/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value("juju@salao.local"));
        }
    }
}
