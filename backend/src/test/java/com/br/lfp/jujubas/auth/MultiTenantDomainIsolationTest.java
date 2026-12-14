package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.repository.ItemAtendimentoRepository;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.catalogo.entity.Servico;
import com.br.lfp.jujubas.catalogo.repository.ServicoRepository;
import com.br.lfp.jujubas.cliente.entity.Cliente;
import com.br.lfp.jujubas.cliente.repository.ClienteRepository;
import com.br.lfp.jujubas.financeiro.entity.Despesa;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MultiTenantDomainIsolationTest.TestDomainController.class)
@Import({
        MultiTenantDomainIsolationTest.TestDomainController.class,
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class
})
class MultiTenantDomainIsolationTest {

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
    @MockitoBean
    private ClienteRepository clienteRepository;
    @MockitoBean
    private ServicoRepository servicoRepository;
    @MockitoBean
    private AtendimentoRepository atendimentoRepository;
    @MockitoBean
    private ItemAtendimentoRepository itemAtendimentoRepository;
    @MockitoBean
    private DespesaRepository despesaRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

    private final Map<Long, Cliente> clientes = new ConcurrentHashMap<>();
    private final Map<Long, Servico> servicos = new ConcurrentHashMap<>();
    private final Map<Long, Atendimento> atendimentos = new ConcurrentHashMap<>();
    private final Map<Long, ItemAtendimento> itens = new ConcurrentHashMap<>();
    private final Map<Long, Despesa> despesas = new ConcurrentHashMap<>();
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
        servicos.clear();
        atendimentos.clear();
        itens.clear();
        despesas.clear();

        Cliente clienteA = Cliente.builder().id(10L).usuario(cabeleireiraA).nome("Ana A").telefone("11911111111").build();
        Cliente clienteB = Cliente.builder().id(20L).usuario(cabeleireiraB).nome("Bia B").telefone("11922222222").build();
        clientes.put(10L, clienteA);
        clientes.put(20L, clienteB);

        Servico servicoA = Servico.builder().id(11L).usuario(cabeleireiraA).categoria("Corte").nomeVariacao("Longo").precoPadrao(new BigDecimal("120.00")).build();
        Servico servicoB = Servico.builder().id(21L).usuario(cabeleireiraB).categoria("Cor").nomeVariacao("Luzes").precoPadrao(new BigDecimal("350.00")).build();
        servicos.put(11L, servicoA);
        servicos.put(21L, servicoB);

        Atendimento atendimentoA = Atendimento.builder().id(12L).usuario(cabeleireiraA).cliente(clienteA).dataHora(LocalDateTime.now()).status(StatusAtendimento.AGENDADO).valorTotal(new BigDecimal("120.00")).build();
        Atendimento atendimentoB = Atendimento.builder().id(22L).usuario(cabeleireiraB).cliente(clienteB).dataHora(LocalDateTime.now()).status(StatusAtendimento.AGENDADO).valorTotal(new BigDecimal("350.00")).build();
        ItemAtendimento itemA = ItemAtendimento.builder().id(13L).atendimento(atendimentoA).servico(servicoA).precoPraticado(new BigDecimal("120.00")).build();
        ItemAtendimento itemB = ItemAtendimento.builder().id(23L).atendimento(atendimentoB).servico(servicoB).precoPraticado(new BigDecimal("350.00")).build();
        atendimentoA.adicionarItem(itemA);
        atendimentoB.adicionarItem(itemB);
        atendimentos.put(12L, atendimentoA);
        atendimentos.put(22L, atendimentoB);
        itens.put(13L, itemA);
        itens.put(23L, itemB);

        despesas.put(14L, Despesa.builder().id(14L).usuario(cabeleireiraA).descricao("Shampoo A").valor(new BigDecimal("50.00")).data(LocalDate.now()).build());
        despesas.put(24L, Despesa.builder().id(24L).usuario(cabeleireiraB).descricao("Secador B").valor(new BigDecimal("400.00")).data(LocalDate.now()).build());

        wireRepositories();
    }

    private void wireRepositories() {
        when(clienteRepository.findAllByUsuarioId(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return clientes.values().stream().filter(c -> c.getUsuario().getId().equals(uid)).toList();
        });
        when(clienteRepository.findByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(clientes.get(id)).filter(c -> c.getUsuario().getId().equals(uid));
        });
        when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> {
            Cliente c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(seq.incrementAndGet());
            }
            clientes.put(c.getId(), c);
            return c;
        });
        doAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            Cliente existing = clientes.get(id);
            if (existing != null && existing.getUsuario().getId().equals(uid)) {
                clientes.remove(id);
            }
            return null;
        }).when(clienteRepository).deleteByIdAndUsuarioId(anyLong(), anyLong());

        when(servicoRepository.findAllByUsuarioId(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return servicos.values().stream().filter(s -> s.getUsuario().getId().equals(uid)).toList();
        });
        when(servicoRepository.findByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(servicos.get(id)).filter(s -> s.getUsuario().getId().equals(uid));
        });

        when(atendimentoRepository.findAllByUsuarioId(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return atendimentos.values().stream().filter(a -> a.getUsuario().getId().equals(uid)).toList();
        });
        when(atendimentoRepository.findByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(atendimentos.get(id)).filter(a -> a.getUsuario().getId().equals(uid));
        });
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            atendimentos.put(a.getId(), a);
            return a;
        });

        when(itemAtendimentoRepository.findByIdAndAtendimentoUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(itens.get(id))
                    .filter(i -> i.getAtendimento().getUsuario().getId().equals(uid));
        });

        when(despesaRepository.findAllByUsuarioId(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return despesas.values().stream().filter(d -> d.getUsuario().getId().equals(uid)).toList();
        });
        when(despesaRepository.findByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(despesas.get(id)).filter(d -> d.getUsuario().getId().equals(uid));
        });
    }

    @Test
    void deveIsolarListagensEAssociarCriacaoSempreACabeleireiraDoJwt() throws Exception {
        mockMvc.perform(get("/test-domain/clientes").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10))
                .andExpect(jsonPath("$[0].usuarioId").value(1));

        mockMvc.perform(get("/test-domain/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(21));

        mockMvc.perform(get("/test-domain/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(12));

        mockMvc.perform(get("/test-domain/despesas").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(14));

        // Tentativa de forjar usuarioId=2 (Cabeleireira B) no body e na query usando token da Cabeleireira A
        mockMvc.perform(post("/test-domain/clientes?usuarioId=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nome": "Nova Cliente", "telefone": "11933334444", "usuarioId": 2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuarioId").value(1));
    }

    @Test
    void deveBloquearAcessoCruzadoPorIdCom404SemAlterarDadosDaOutraProfissional() throws Exception {
        // Cabeleireira A tenta ler Cliente, Servico, Atendimento, ItemAtendimento e Despesa de B
        mockMvc.perform(get("/test-domain/clientes/20").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/test-domain/servicos/21").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/test-domain/atendimentos/22").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/test-domain/itens/23").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/test-domain/despesas/24").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // Cabeleireira A tenta concluir/cancelar atendimento de B e excluir cliente de B
        mockMvc.perform(patch("/test-domain/atendimentos/22/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/test-domain/clientes/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        assertEquals(StatusAtendimento.AGENDADO, atendimentos.get(22L).getStatus());
        assertTrue(clientes.containsKey(20L));

        // Cabeleireira B consegue acessar normalmente seus próprios recursos
        mockMvc.perform(get("/test-domain/itens/23").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(23));
    }

    @RestController
    @RequestMapping("/test-domain")
    static class TestDomainController {

        private final AuthenticatedUserProvider userProvider;
        private final DomainOwnershipGuard ownershipGuard;
        private final ClienteRepository clienteRepository;
        private final ServicoRepository servicoRepository;
        private final AtendimentoRepository atendimentoRepository;
        private final ItemAtendimentoRepository itemAtendimentoRepository;
        private final DespesaRepository despesaRepository;

        TestDomainController(
                AuthenticatedUserProvider userProvider,
                DomainOwnershipGuard ownershipGuard,
                ClienteRepository clienteRepository,
                ServicoRepository servicoRepository,
                AtendimentoRepository atendimentoRepository,
                ItemAtendimentoRepository itemAtendimentoRepository,
                DespesaRepository despesaRepository) {
            this.userProvider = userProvider;
            this.ownershipGuard = ownershipGuard;
            this.clienteRepository = clienteRepository;
            this.servicoRepository = servicoRepository;
            this.atendimentoRepository = atendimentoRepository;
            this.itemAtendimentoRepository = itemAtendimentoRepository;
            this.despesaRepository = despesaRepository;
        }

        @GetMapping("/clientes")
        List<DomainResourceView> listClientes() {
            return clienteRepository.findAllByUsuarioId(userProvider.getCurrentUserId()).stream()
                    .map(c -> new DomainResourceView(c.getId(), c.getUsuario().getId(), c.getNome()))
                    .toList();
        }

        @PostMapping("/clientes")
        @ResponseStatus(HttpStatus.CREATED)
        DomainResourceView createCliente(
                @RequestBody CreateClientePayload payload,
                @RequestParam(required = false) Long usuarioId) {
            Cliente novo = Cliente.builder()
                    .usuario(userProvider.getCurrentUserReference())
                    .nome(payload.nome())
                    .telefone(payload.telefone())
                    .build();
            Cliente salvo = clienteRepository.save(novo);
            return new DomainResourceView(salvo.getId(), salvo.getUsuario().getId(), salvo.getNome());
        }

        @GetMapping("/clientes/{id}")
        DomainResourceView getCliente(@PathVariable Long id) {
            Cliente c = ownershipGuard.requireOwned(
                    clienteRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Cliente");
            return new DomainResourceView(c.getId(), c.getUsuario().getId(), c.getNome());
        }

        @DeleteMapping("/clientes/{id}")
        @ResponseStatus(HttpStatus.NO_CONTENT)
        void deleteCliente(@PathVariable Long id) {
            Cliente c = ownershipGuard.requireOwned(
                    clienteRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Cliente");
            clienteRepository.deleteByIdAndUsuarioId(c.getId(), userProvider.getCurrentUserId());
        }

        @GetMapping("/servicos")
        List<DomainResourceView> listServicos() {
            return servicoRepository.findAllByUsuarioId(userProvider.getCurrentUserId()).stream()
                    .map(s -> new DomainResourceView(s.getId(), s.getUsuario().getId(), s.getNomeVariacao()))
                    .toList();
        }

        @GetMapping("/servicos/{id}")
        DomainResourceView getServico(@PathVariable Long id) {
            Servico s = ownershipGuard.requireOwned(
                    servicoRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Servico");
            return new DomainResourceView(s.getId(), s.getUsuario().getId(), s.getNomeVariacao());
        }

        @GetMapping("/atendimentos")
        List<DomainResourceView> listAtendimentos() {
            return atendimentoRepository.findAllByUsuarioId(userProvider.getCurrentUserId()).stream()
                    .map(a -> new DomainResourceView(a.getId(), a.getUsuario().getId(), a.getStatus().name()))
                    .toList();
        }

        @GetMapping("/atendimentos/{id}")
        DomainResourceView getAtendimento(@PathVariable Long id) {
            Atendimento a = ownershipGuard.requireOwned(
                    atendimentoRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Atendimento");
            return new DomainResourceView(a.getId(), a.getUsuario().getId(), a.getStatus().name());
        }

        @PatchMapping("/atendimentos/{id}/concluir")
        DomainResourceView concluirAtendimento(@PathVariable Long id) {
            Atendimento a = ownershipGuard.requireOwned(
                    atendimentoRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Atendimento");
            a.setStatus(StatusAtendimento.CONCLUIDO);
            atendimentoRepository.save(a);
            return new DomainResourceView(a.getId(), a.getUsuario().getId(), a.getStatus().name());
        }

        @GetMapping("/itens/{id}")
        DomainResourceView getItem(@PathVariable Long id) {
            ItemAtendimento item = ownershipGuard.requireOwned(
                    itemAtendimentoRepository.findByIdAndAtendimentoUsuarioId(id, userProvider.getCurrentUserId()),
                    "ItemAtendimento");
            return new DomainResourceView(
                    item.getId(), item.getAtendimento().getUsuario().getId(), item.getPrecoPraticado().toPlainString());
        }

        @GetMapping("/despesas")
        List<DomainResourceView> listDespesas() {
            return despesaRepository.findAllByUsuarioId(userProvider.getCurrentUserId()).stream()
                    .map(d -> new DomainResourceView(d.getId(), d.getUsuario().getId(), d.getDescricao()))
                    .toList();
        }

        @GetMapping("/despesas/{id}")
        DomainResourceView getDespesa(@PathVariable Long id) {
            Despesa d = ownershipGuard.requireOwned(
                    despesaRepository.findByIdAndUsuarioId(id, userProvider.getCurrentUserId()), "Despesa");
            return new DomainResourceView(d.getId(), d.getUsuario().getId(), d.getDescricao());
        }

        record CreateClientePayload(String nome, String telefone, Long usuarioId) {
        }

        record DomainResourceView(Long id, Long usuarioId, String label) {
        }
    }
}
