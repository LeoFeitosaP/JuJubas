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
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class ClienteControllerSecurityAndIsolationTest {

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
    private String tokenB;

    private final Map<Long, Cliente> clientes = new ConcurrentHashMap<>();
    private final AtomicLong seq = new AtomicLong(100);

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
        cabeleireiraB = Usuario.builder().id(2L).nome("Carla").email("carla@salao.com").build();

        tokenA = jwtService.generateToken(cabeleireiraA);
        tokenB = jwtService.generateToken(cabeleireiraB);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cabeleireiraB));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
        when(usuarioRepository.getReferenceById(2L)).thenReturn(cabeleireiraB);

        clientes.clear();
        clientes.put(10L, Cliente.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .nome("Zuleika Mendes")
                .telefone("(11) 91111-1111")
                .dataNascimento(LocalDate.of(1988, 7, 21))
                .observacoesGerais("Corte mensal")
                .ativo(Boolean.TRUE)
                .build());
        clientes.put(11L, Cliente.builder()
                .id(11L)
                .usuario(cabeleireiraA)
                .nome("ana Clara")
                .telefone("11922223333")
                .ativo(Boolean.TRUE)
                .build());
        clientes.put(12L, Cliente.builder()
                .id(12L)
                .usuario(cabeleireiraA)
                .nome("Inativa Antiga")
                .telefone("11933334444")
                .ativo(Boolean.FALSE)
                .build());
        clientes.put(20L, Cliente.builder()
                .id(20L)
                .usuario(cabeleireiraB)
                .nome("Ana Paula da B")
                .telefone("11922229999")
                .observacoesGerais("Cliente exclusiva da B")
                .ativo(Boolean.TRUE)
                .build());

        wireClienteRepository();
    }

    private void wireClienteRepository() {
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(seq.incrementAndGet());
            }
            clientes.put(c.getId(), c);
            return c;
        });

        when(clienteRepository.findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return clientes.values().stream()
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()))
                    .sorted(Comparator.comparing((Cliente c) -> c.getNome().toLowerCase()).thenComparing(Cliente::getId))
                    .toList();
        });

        when(clienteRepository.buscarAtivasPorUsuarioETermo(anyLong(), anyString())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            String termo = inv.<String>getArgument(1).toLowerCase();
            return clientes.values().stream()
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()))
                    .filter(c -> c.getNome().toLowerCase().contains(termo)
                            || c.getTelefone().toLowerCase().contains(termo))
                    .sorted(Comparator.comparing((Cliente c) -> c.getNome().toLowerCase()).thenComparing(Cliente::getId))
                    .toList();
        });

        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(clientes.get(id))
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()));
        });
    }

    @Test
    void deveCriarClienteVinculadaACabeleireiraAutenticadaIgnorandoUsuarioIdExterno() throws Exception {
        String payload = """
                {
                  "usuarioId": 2,
                  "nome": "  Beatriz Silva  ",
                  "telefone": " (11) 98888-7777 ",
                  "dataNascimento": "1994-09-12",
                  "observacoesGerais": "  Prefere escova lisa  "
                }
                """;

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/clientes/101"))
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.nome").value("Beatriz Silva"))
                .andExpect(jsonPath("$.telefone").value("(11) 98888-7777"))
                .andExpect(jsonPath("$.dataNascimento").value("1994-09-12"))
                .andExpect(jsonPath("$.observacoesGerais").value("Prefere escova lisa"))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist());

        assertEquals(1L, clientes.get(101L).getUsuario().getId());
    }

    @Test
    void deveCriarClienteApenasComCamposObrigatorios() throws Exception {
        String payload = """
                {
                  "nome": "Camila Costa",
                  "telefone": "11977776666"
                }
                """;

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Camila Costa"))
                .andExpect(jsonPath("$.telefone").value("11977776666"))
                .andExpect(jsonPath("$.dataNascimento").doesNotExist())
                .andExpect(jsonPath("$.observacoesGerais").doesNotExist());
    }

    @Test
    void deveRetornar400PadronizadoParaPayloadInvalidoOuJsonMalformado() throws Exception {
        String payloadInvalido = """
                {
                  "nome": "   ",
                  "telefone": "",
                  "dataNascimento": "2999-01-01"
                }
                """;

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/clientes"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        containsInAnyOrder("nome", "telefone", "dataNascimento")));

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{json-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/clientes"));
    }

    @Test
    void deveListarEBuscarApenasClientesAtivasDaPropriaCabeleireiraOrdenadas() throws Exception {
        mockMvc.perform(get("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(11))
                .andExpect(jsonPath("$[0].nome").value("ana Clara"))
                .andExpect(jsonPath("$[1].id").value(10))
                .andExpect(jsonPath("$[1].nome").value("Zuleika Mendes"));

        mockMvc.perform(get("/clientes").param("busca", "ANA")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(11));

        mockMvc.perform(get("/clientes").param("busca", "92222")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(11));

        mockMvc.perform(get("/clientes").param("busca", "   ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/clientes").param("busca", "naoexiste")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void deveDetalharAtualizarERejeitarIdInvalidoOuDadosInvalidos() throws Exception {
        mockMvc.perform(get("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.nome").value("Zuleika Mendes"));

        String updatePayload = """
                {
                  "nome": "  Zuleika Atualizada  ",
                  "telefone": " 11955556666 ",
                  "dataNascimento": null,
                  "observacoesGerais": "   "
                }
                """;

        mockMvc.perform(put("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Zuleika Atualizada"))
                .andExpect(jsonPath("$.telefone").value("11955556666"))
                .andExpect(jsonPath("$.dataNascimento").doesNotExist())
                .andExpect(jsonPath("$.observacoesGerais").doesNotExist());

        mockMvc.perform(put("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\",\"telefone\":\"11955556666\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        assertEquals("Zuleika Atualizada", clientes.get(10L).getNome());

        mockMvc.perform(get("/clientes/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/clientes/abc"));
    }

    @Test
    void deveExigirJwtValidoStatelessEBloquearAcessoCruzadoCom404() throws Exception {
        String tokenInvalido = encodeTokenWithSecret("segredo-diferente-com-mais-de-32-bytes-12345",
                1L, "juju@salao.com", "Juju");
        String tokenExpirado = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.com", "Juju");

        mockMvc.perform(get("/clientes"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        MvcResult resultMalformado = mockMvc.perform(get("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertNull(resultMalformado.getRequest().getSession(false));

        mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenInvalido)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Teste\",\"telefone\":\"11900000000\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        // Cabeleireira A não pode detalhar ou editar cliente 20 da Cabeleireira B (404 anti-enumeração)
        mockMvc.perform(get("/clientes/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/clientes/20"));

        mockMvc.perform(put("/clientes/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Hack\",\"telefone\":\"11900000000\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        assertEquals("Ana Paula da B", clientes.get(20L).getNome());
    }

    @Test
    void deveInativarLogicamentePreservandoRegistroEOcultandoDeOperacoesAtivas() throws Exception {
        // Cabeleireira B não pode inativar cliente 10 da Cabeleireira A
        mockMvc.perform(delete("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        assertEquals(Boolean.TRUE, clientes.get(10L).getAtivo());

        // Cabeleireira A inativa sua própria cliente 10
        mockMvc.perform(delete("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        // Registro permanece preservado fisicamente (para histórico de atendimentos) com ativo = false
        assertFalse(clientes.get(10L).getAtivo());

        // Oculta na listagem e busca
        mockMvc.perform(get("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(11));

        mockMvc.perform(get("/clientes").param("busca", "Zuleika")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Operações por ID subsequentes retornam 404
        mockMvc.perform(get("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Zuleika\",\"telefone\":\"11911111111\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/clientes/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String expiredToken(String secret, Long userId, String email, String nome) {
        return encodeToken(secret, Instant.now().minusSeconds(120), Instant.now().minusSeconds(5),
                userId, email, nome);
    }

    private static String encodeTokenWithSecret(String secret, Long userId, String email, String nome) {
        return encodeToken(secret, Instant.now(), Instant.now().plusSeconds(3600), userId, email, nome);
    }

    private static String encodeToken(
            String secret, Instant issuedAt, Instant expiresAt, Long userId, String email, String nome) {
        SecretKey secretKey = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtService.ISSUER)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("nome", nome)
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
