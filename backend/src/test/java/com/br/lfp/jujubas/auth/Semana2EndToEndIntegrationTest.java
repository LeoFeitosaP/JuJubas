package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.controller.AuthController;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.auth.service.AuthService;
import com.br.lfp.jujubas.catalogo.controller.ServicoController;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.exception.ServicoExceptionHandler;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.catalogo.service.ServicoService;
import com.br.lfp.jujubas.cliente.controller.ClienteController;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.exception.ClienteExceptionHandler;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.cliente.service.ClienteService;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

/**
 * Bateria integrada ponta a ponta da Semana 2 (Auth, Clientes e Catálogo de Serviços),
 * validando fluxos felizes, contratos DTO, cenários obrigatórios de erro, isolamento A vs B e zero 500.
 */
@WebMvcTest(controllers = { AuthController.class, ClienteController.class, ServicoController.class })
@Import({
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
class Semana2EndToEndIntegrationTest {

    private static final String RUNTIME_JWT_SECRET = TestJwtSupport.randomSecret();
    private static final String SENHA_TESTE_A = "TesteSemana2!A";
    private static final String SENHA_TESTE_B = "TesteSemana2!B";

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
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private ClienteRepository clienteRepository;

    @MockitoBean
    private ServicoRepository servicoRepository;

    private final Map<Long, Usuario> usuarios = new ConcurrentHashMap<>();
    private final Map<Long, Cliente> clientes = new ConcurrentHashMap<>();
    private final Map<Long, Servico> servicos = new ConcurrentHashMap<>();
    private final AtomicLong usuarioSeq = new AtomicLong(10);
    private final AtomicLong clienteSeq = new AtomicLong(100);
    private final AtomicLong servicoSeq = new AtomicLong(200);

    @BeforeEach
    void setUp() {
        usuarios.clear();
        clientes.clear();
        servicos.clear();

        Usuario cabeleireiraA = Usuario.builder()
                .id(1L)
                .nome("Juliana Silva")
                .email("juju.teste@salao.local")
                .senhaHash(passwordEncoder.encode(SENHA_TESTE_A))
                .criadoEm(LocalDateTime.of(2026, 12, 11, 10, 0))
                .build();

        Usuario cabeleireiraB = Usuario.builder()
                .id(2L)
                .nome("Carla Souza")
                .email("carla.teste@salao.local")
                .senhaHash(passwordEncoder.encode(SENHA_TESTE_B))
                .criadoEm(LocalDateTime.of(2026, 12, 11, 11, 0))
                .build();

        usuarios.put(1L, cabeleireiraA);
        usuarios.put(2L, cabeleireiraB);

        wireRepositories();
    }

    private void wireRepositories() {
        when(usuarioRepository.findByEmail(anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            return usuarios.values().stream()
                    .filter(u -> u.getEmail().equals(email))
                    .findFirst();
        });
        when(usuarioRepository.existsByEmail(anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            return usuarios.values().stream().anyMatch(u -> u.getEmail().equals(email));
        });
        when(usuarioRepository.findById(anyLong())).thenAnswer(inv -> Optional.ofNullable(usuarios.get(inv.<Long>getArgument(0))));
        when(usuarioRepository.getReferenceById(anyLong())).thenAnswer(inv -> usuarios.get(inv.<Long>getArgument(0)));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
            Usuario u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(usuarioSeq.incrementAndGet());
            }
            if (u.getCriadoEm() == null) {
                u.setCriadoEm(LocalDateTime.now());
            }
            usuarios.put(u.getId(), u);
            return u;
        });

        Comparator<Cliente> clienteOrder = Comparator
                .comparing((Cliente c) -> c.getNome().toLowerCase())
                .thenComparing(Cliente::getId);

        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(clienteSeq.incrementAndGet());
            }
            if (c.getAtivo() == null) {
                c.setAtivo(Boolean.TRUE);
            }
            clientes.put(c.getId(), c);
            return c;
        });
        when(clienteRepository.findAllAtivasByUsuarioIdOrderByNomeIgnoreCase(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return clientes.values().stream()
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()))
                    .sorted(clienteOrder)
                    .toList();
        });
        when(clienteRepository.buscarAtivasPorUsuarioETermo(anyLong(), anyString())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            String termo = inv.<String>getArgument(1).toLowerCase();
            return clientes.values().stream()
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()))
                    .filter(c -> c.getNome().toLowerCase().contains(termo)
                            || c.getTelefone().toLowerCase().contains(termo))
                    .sorted(clienteOrder)
                    .toList();
        });
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(clientes.get(id))
                    .filter(c -> c.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(c.getAtivo()));
        });

        Comparator<Servico> servicoOrder = Comparator
                .comparing((Servico s) -> s.getCategoria().toLowerCase())
                .thenComparing(s -> s.getNomeVariacao().toLowerCase())
                .thenComparing(Servico::getId);

        when(servicoRepository.save(any(Servico.class))).thenAnswer(inv -> {
            Servico s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(servicoSeq.incrementAndGet());
            }
            if (s.getAtivo() == null) {
                s.setAtivo(Boolean.TRUE);
            }
            servicos.put(s.getId(), s);
            return s;
        });
        when(servicoRepository.findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return servicos.values().stream()
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                    .sorted(servicoOrder)
                    .toList();
        });
        when(servicoRepository.findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(anyLong(), anyString())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            String cat = inv.<String>getArgument(1).toLowerCase();
            return servicos.values().stream()
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                    .filter(s -> s.getCategoria().toLowerCase().equals(cat))
                    .sorted(servicoOrder)
                    .toList();
        });
        when(servicoRepository.buscarAtivosPorUsuarioENomeVariacao(anyLong(), anyString())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            String busca = inv.<String>getArgument(1).toLowerCase();
            return servicos.values().stream()
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                    .filter(s -> s.getNomeVariacao().toLowerCase().contains(busca))
                    .sorted(servicoOrder)
                    .toList();
        });
        when(servicoRepository.buscarAtivosPorUsuarioCategoriaENomeVariacao(anyLong(), anyString(), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    String cat = inv.<String>getArgument(1).toLowerCase();
                    String busca = inv.<String>getArgument(2).toLowerCase();
                    return servicos.values().stream()
                            .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                            .filter(s -> s.getCategoria().toLowerCase().equals(cat))
                            .filter(s -> s.getNomeVariacao().toLowerCase().contains(busca))
                            .sorted(servicoOrder)
                            .toList();
                });
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(servicos.get(id))
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()));
        });
    }

    @Test
    void deveExecutarFluxoFelizCompletoPontaAPontaComContratosDtoLimpos() throws Exception {
        String tokenA = autenticarEValidarAuthResponse("juju.teste@salao.local", SENHA_TESTE_A, 1L);

        // Perfil autenticado (/auth/me)
        MvcResult profileResult = mockMvc.perform(get("/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("Juliana Silva"))
                .andExpect(jsonPath("$.email").value("juju.teste@salao.local"))
                .andExpect(jsonPath("$.criadoEm").isNotEmpty())
                .andExpect(jsonPath("$.senhaHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn();
        assertStatusBelow500(profileResult);

        // Clientes: Criar (ignorando usuarioId externo)
        MvcResult clienteCreateResult = mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usuarioId": 2,
                                  "nome": "  Beatriz Costa  ",
                                  "telefone": " (11) 98888-1234 ",
                                  "dataNascimento": "1993-05-18",
                                  "observacoesGerais": "  Cabelo cacheado  "
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/clientes/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nome").value("Beatriz Costa"))
                .andExpect(jsonPath("$.telefone").value("(11) 98888-1234"))
                .andExpect(jsonPath("$.dataNascimento").value("1993-05-18"))
                .andExpect(jsonPath("$.observacoesGerais").value("Cabelo cacheado"))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist())
                .andReturn();
        assertStatusBelow500(clienteCreateResult);

        long clienteId = objectMapper.readTree(clienteCreateResult.getResponse().getContentAsString()).get("id").asLong();

        // Clientes: Listar, buscar por nome e telefone, detalhar, atualizar
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(clienteId));

        mockMvc.perform(get("/clientes").param("busca", "beatriz")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/clientes").param("busca", "98888")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/clientes/{id}", clienteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(clienteId))
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist());

        mockMvc.perform(put("/clientes/{id}", clienteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nome": "Beatriz Costa Atualizada",
                                  "telefone": "11977770000",
                                  "dataNascimento": "1993-05-18",
                                  "observacoesGerais": "Hidratação mensal"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Beatriz Costa Atualizada"))
                .andExpect(jsonPath("$.telefone").value("11977770000"));

        // Catálogo de Serviços: Criar 2 serviços (ignorando usuarioId externo)
        MvcResult servicoCreateResult = mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usuarioId": 2,
                                  "categoria": "  Mechas  ",
                                  "nomeVariacao": "  Cabelo Todo  ",
                                  "precoPadrao": 380.50,
                                  "diasRecorrencia": 180
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/servicos/")))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.categoria").value("Mechas"))
                .andExpect(jsonPath("$.nomeVariacao").value("Cabelo Todo"))
                .andExpect(jsonPath("$.precoPadrao").value(380.50))
                .andExpect(jsonPath("$.diasRecorrencia").value(180))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist())
                .andReturn();
        assertStatusBelow500(servicoCreateResult);

        long servicoId = objectMapper.readTree(servicoCreateResult.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoria": "Corte",
                                  "nomeVariacao": "Simples",
                                  "precoPadrao": 90.00
                                }
                                """))
                .andExpect(status().isCreated());

        // Serviços: Listar sem filtro, filtro por categoria, busca e ambos combinados
        mockMvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].categoria").value("Corte"))
                .andExpect(jsonPath("$[1].categoria").value("Mechas"));

        mockMvc.perform(get("/servicos").param("categoria", "mechas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(servicoId));

        mockMvc.perform(get("/servicos").param("busca", "todo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(servicoId));

        mockMvc.perform(get("/servicos").param("categoria", "Mechas").param("busca", "cabelo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(servicoId));

        mockMvc.perform(get("/servicos/{id}", servicoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(servicoId));

        mockMvc.perform(put("/servicos/{id}", servicoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "categoria": "Mechas",
                                  "nomeVariacao": "Cabelo Todo Premium",
                                  "precoPadrao": 420.00,
                                  "diasRecorrencia": null
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeVariacao").value("Cabelo Todo Premium"))
                .andExpect(jsonPath("$.precoPadrao").value(420.00))
                .andExpect(jsonPath("$.diasRecorrencia").doesNotExist());

        // Inativação lógica (Clientes e Serviços) e ocultação pós-inativação
        mockMvc.perform(delete("/clientes/{id}", clienteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/clientes/{id}", clienteId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/servicos/{id}", servicoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/servicos/{id}", servicoId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void deveValidarCenariosObrigatoriosDeErroSemNenhum500() throws Exception {
        String tokenA = autenticarEValidarAuthResponse("juju.teste@salao.local", SENHA_TESTE_A, 1L);
        String wrongSignatureToken = TestJwtSupport.encodeToken(
                TestJwtSupport.randomSecret(),
                JwtService.ISSUER,
                Instant.now(),
                Instant.now().plusSeconds(600),
                1L,
                "juju.teste@salao.local",
                "Juliana Silva");
        String expiredToken = TestJwtSupport.expiredToken(
                RUNTIME_JWT_SECRET, 1L, "juju.teste@salao.local", "Juliana Silva");
        String deletedUserToken = TestJwtSupport.encodeToken(
                RUNTIME_JWT_SECRET,
                JwtService.ISSUER,
                Instant.now(),
                Instant.now().plusSeconds(600),
                9999L,
                "removida@salao.local",
                "Removida");

        // 401: login inválido
        assertApiError(mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "juju.teste@salao.local", "senha": "SenhaInvalida!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andReturn(), 401);

        // 401: rotas protegidas sem token ou com token inválido/expirado/removido
        for (String path : new String[] { "/auth/me", "/clientes", "/servicos" }) {
            assertApiError(mockMvc.perform(get(path)).andExpect(status().isUnauthorized()).andReturn(), 401);
            assertApiError(mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Basic abc123"))
                    .andExpect(status().isUnauthorized()).andReturn(), 401);
            assertApiError(mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer token.malformado"))
                    .andExpect(status().isUnauthorized()).andReturn(), 401);
            assertApiError(mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongSignatureToken))
                    .andExpect(status().isUnauthorized()).andReturn(), 401);
            assertApiError(mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                    .andExpect(status().isUnauthorized()).andReturn(), 401);
            assertApiError(mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + deletedUserToken))
                    .andExpect(status().isUnauthorized()).andReturn(), 401);
        }

        // 400: payloads inválidos e JSON malformado em auth, cliente e catalogo
        assertValidationError(mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "invalido", "senha": ""}
                                """))
                .andExpect(status().isBadRequest())
                .andReturn());

        assertValidationError(mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "   ", "telefone": "", "dataNascimento": "2999-01-01"}
                                """))
                .andExpect(status().isBadRequest())
                .andReturn());

        assertValidationError(mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "", "nomeVariacao": "  ", "precoPadrao": -1.00, "diasRecorrencia": 0}
                                """))
                .andExpect(status().isBadRequest())
                .andReturn());

        assertApiError(mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json malformado"))
                .andExpect(status().isBadRequest())
                .andReturn(), 400);

        assertApiError(mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ json malformado"))
                .andExpect(status().isBadRequest())
                .andReturn(), 400);

        // 404: recursos inexistentes
        assertApiError(mockMvc.perform(get("/clientes/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
        assertApiError(mockMvc.perform(get("/servicos/999999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
    }

    @Test
    void deveGarantirIsolamentoEstritoDeDominioEntreCabeleireiraAECabeleireiraB() throws Exception {
        String tokenA = autenticarEValidarAuthResponse("juju.teste@salao.local", SENHA_TESTE_A, 1L);
        String tokenB = autenticarEValidarAuthResponse("carla.teste@salao.local", SENHA_TESTE_B, 2L);

        // A cria seus registros
        MvcResult clienteAResult = mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Cliente Exclusiva A", "telefone": "11911110000"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long clienteIdA = objectMapper.readTree(clienteAResult.getResponse().getContentAsString()).get("id").asLong();

        // B cria seus registros
        MvcResult clienteBResult = mockMvc.perform(post("/clientes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Cliente Exclusiva B", "telefone": "11922220000"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long clienteIdB = objectMapper.readTree(clienteBResult.getResponse().getContentAsString()).get("id").asLong();

        MvcResult servicoBResult = mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "Corte", "nomeVariacao": "Exclusivo B", "precoPadrao": 120.00, "diasRecorrencia": 60}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long servicoIdB = objectMapper.readTree(servicoBResult.getResponse().getContentAsString()).get("id").asLong();

        // A lista apenas os seus próprios registros
        mockMvc.perform(get("/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) clienteIdA)))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) clienteIdB))));

        mockMvc.perform(get("/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) servicoIdB))));

        mockMvc.perform(get("/servicos").param("categoria", "Corte").param("busca", "Exclusivo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // A tenta acessar, editar e inativar registros de B -> 404 anti-enumeração
        assertApiError(mockMvc.perform(get("/clientes/{id}", clienteIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
        assertApiError(mockMvc.perform(put("/clientes/{id}", clienteIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Tentativa Invasão", "telefone": "11900000000"}
                                """))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
        assertApiError(mockMvc.perform(delete("/clientes/{id}", clienteIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);

        assertApiError(mockMvc.perform(get("/servicos/{id}", servicoIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
        assertApiError(mockMvc.perform(put("/servicos/{id}", servicoIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoria": "Corte", "nomeVariacao": "Hack", "precoPadrao": 1.00}
                                """))
                .andExpect(status().isNotFound())
                .andReturn(), 404);
        assertApiError(mockMvc.perform(delete("/servicos/{id}", servicoIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andReturn(), 404);

        // B confirma que ambos os registros permaneceram intactos
        mockMvc.perform(get("/clientes/{id}", clienteIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Cliente Exclusiva B"));

        mockMvc.perform(get("/servicos/{id}", servicoIdB)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nomeVariacao").value("Exclusivo B"))
                .andExpect(jsonPath("$.precoPadrao").value(120.00));
    }

    private String autenticarEValidarAuthResponse(String email, String senha, Long expectedUserId) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "senha", senha));
        MvcResult result = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresInSeconds").isNumber())
                .andExpect(jsonPath("$.usuario.id").value(expectedUserId))
                .andExpect(jsonPath("$.usuario.email").value(email))
                .andExpect(jsonPath("$.usuario.senhaHash").doesNotExist())
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andReturn();
        assertStatusBelow500(result);

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private void assertValidationError(MvcResult result) throws Exception {
        JsonNode json = assertApiError(result, 400);
        assertTrue(json.get("fieldErrors").isArray());
        assertFalse(json.get("fieldErrors").isEmpty());
    }

    private JsonNode assertApiError(MvcResult result, int expectedStatus) throws Exception {
        assertStatusBelow500(result);
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        assertNotNull(json.get("timestamp"));
        assertEquals(expectedStatus, json.get("status").asInt());
        assertNotNull(json.get("error"));
        assertNotNull(json.get("message"));
        assertNotNull(json.get("path"));
        assertTrue(json.has("fieldErrors"));
        assertFalse(json.has("trace"));
        assertFalse(json.has("stackTrace"));
        return json;
    }

    private static void assertStatusBelow500(MvcResult result) {
        assertTrue(result.getResponse().getStatus() < 500,
                "Nenhum fluxo pode retornar erro 500 Internal Server Error");
    }
}
