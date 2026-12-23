package com.br.lfp.jujubas.agenda;

import com.br.lfp.jujubas.agenda.controller.AtendimentoController;
import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
import com.br.lfp.jujubas.agenda.entity.StatusAtendimento;
import com.br.lfp.jujubas.agenda.exception.AtendimentoExceptionHandler;
import com.br.lfp.jujubas.agenda.repository.AtendimentoRepository;
import com.br.lfp.jujubas.agenda.service.AtendimentoService;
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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AtendimentoController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class,
        AtendimentoService.class,
        AtendimentoExceptionHandler.class
})
class AtendimentoControllerSecurityAndIsolationTest {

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

    @MockitoBean
    private ServicoRepository servicoRepository;

    @MockitoBean
    private AtendimentoRepository atendimentoRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

    private Cliente clienteA;
    private Cliente clienteB;
    private Servico servicoA1;
    private Servico servicoA2;
    private Servico servicoB1;

    private final Map<Long, Cliente> clientes = new ConcurrentHashMap<>();
    private final Map<Long, Servico> servicos = new ConcurrentHashMap<>();
    private final Map<Long, Atendimento> atendimentos = new ConcurrentHashMap<>();
    private final AtomicLong atendimentoSeq = new AtomicLong(100);
    private final AtomicLong itemSeq = new AtomicLong(1000);

    @BeforeEach
    void setUp() {
        clientes.clear();
        servicos.clear();
        atendimentos.clear();
        atendimentoSeq.set(100);
        itemSeq.set(1000);

        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.com").build();
        cabeleireiraB = Usuario.builder().id(2L).nome("Bia").email("bia@salao.com").build();
        tokenA = jwtService.generateToken(cabeleireiraA);
        tokenB = jwtService.generateToken(cabeleireiraB);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(cabeleireiraB));
        when(usuarioRepository.getReferenceById(2L)).thenReturn(cabeleireiraB);
        when(usuarioRepository.findById(999L)).thenReturn(Optional.empty());

        clienteA = Cliente.builder().id(10L).usuario(cabeleireiraA).nome("Ana").telefone("11999990001").ativo(true).build();
        clienteB = Cliente.builder().id(20L).usuario(cabeleireiraB).nome("Bruna").telefone("11999990002").ativo(true).build();
        clientes.put(clienteA.getId(), clienteA);
        clientes.put(clienteB.getId(), clienteB);

        servicoA1 = Servico.builder().id(30L).usuario(cabeleireiraA).categoria("Corte").nomeVariacao("Simples")
                .precoPadrao(new BigDecimal("100.00")).ativo(true).build();
        servicoA2 = Servico.builder().id(31L).usuario(cabeleireiraA).categoria("Coloração").nomeVariacao("Raiz")
                .precoPadrao(new BigDecimal("180.00")).ativo(true).build();
        servicoB1 = Servico.builder().id(40L).usuario(cabeleireiraB).categoria("Mechas").nomeVariacao("Loiro")
                .precoPadrao(new BigDecimal("400.00")).ativo(true).build();
        servicos.put(servicoA1.getId(), servicoA1);
        servicos.put(servicoA2.getId(), servicoA2);
        servicos.put(servicoB1.getId(), servicoB1);

        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long usuarioId = inv.getArgument(1);
            Cliente c = clientes.get(id);
            if (c != null && Boolean.TRUE.equals(c.getAtivo()) && usuarioId.equals(c.getUsuario().getId())) {
                return Optional.of(c);
            }
            return Optional.empty();
        });

        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long usuarioId = inv.getArgument(1);
            Servico s = servicos.get(id);
            if (s != null && Boolean.TRUE.equals(s.getAtivo()) && usuarioId.equals(s.getUsuario().getId())) {
                return Optional.of(s);
            }
            return Optional.empty();
        });

        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento a = inv.getArgument(0);
            if (a.getId() == null) {
                a.setId(atendimentoSeq.incrementAndGet());
            }
            for (ItemAtendimento item : a.getItens()) {
                if (item.getId() == null) {
                    item.setId(itemSeq.incrementAndGet());
                }
            }
            atendimentos.put(a.getId(), a);
            return a;
        });

        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(anyLong())).thenAnswer(inv -> {
            Long usuarioId = inv.getArgument(0);
            return atendimentos.values().stream()
                    .filter(a -> usuarioId.equals(a.getUsuario().getId()))
                    .sorted(Comparator.comparing(Atendimento::getDataHora).thenComparing(Atendimento::getId))
                    .toList();
        });

        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdAndPeriodoOrderByDataHoraAsc(
                anyLong(), any(LocalDateTime.class), any(LocalDateTime.class))).thenAnswer(inv -> {
            Long usuarioId = inv.getArgument(0);
            LocalDateTime inicioInclusivo = inv.getArgument(1);
            LocalDateTime fimExclusivo = inv.getArgument(2);
            return atendimentos.values().stream()
                    .filter(a -> usuarioId.equals(a.getUsuario().getId()))
                    .filter(a -> !a.getDataHora().isBefore(inicioInclusivo) && a.getDataHora().isBefore(fimExclusivo))
                    .sorted(Comparator.comparing(Atendimento::getDataHora).thenComparing(Atendimento::getId))
                    .toList();
        });

        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long usuarioId = inv.getArgument(1);
            Atendimento a = atendimentos.get(id);
            if (a != null && usuarioId.equals(a.getUsuario().getId())) {
                return Optional.of(a);
            }
            return Optional.empty();
        });
    }

    @Test
    void deveBloquearTodasAsRotasSemJwtOuComTokenInvalidoSemCriarSessao() throws Exception {
        String expired = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.com", "Juju");
        String tampered = encodeToken(randomSecret(), JwtService.ISSUER, Instant.now(),
                Instant.now().plusSeconds(300), 1L, "juju@salao.com", "Juju");
        String ghostUser = encodeToken(RUNTIME_JWT_SECRET, JwtService.ISSUER, Instant.now(),
                Instant.now().plusSeconds(300), 999L, "ghost@salao.com", "Ghost");

        // Sem header
        MvcResult semHeader = mockMvc.perform(get("/atendimentos"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertNull(semHeader.getRequest().getSession(false));

        mockMvc.perform(post("/atendimentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T10:00:00", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/atendimentos/101"))
                .andExpect(status().isUnauthorized());

        // Malformado, assinatura inválida, expirado e usuária removida
        mockMvc.perform(get("/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer token-malformado"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + tampered))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + ghostUser))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deveCriarAtendimentoIgnorandoUsuarioIdEStatusExternosEValidarIsolamento() throws Exception {
        MvcResult criadoResult = mockMvc.perform(post("/atendimentos?usuarioId=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usuarioId": 2,
                                  "status": "CONCLUIDO",
                                  "clienteId": 10,
                                  "dataHora": "2026-12-22T14:00:00",
                                  "servicos": [
                                    {"servicoId": 30},
                                    {"servicoId": 31}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/atendimentos/101"))
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.valorTotal").value(280.00))
                .andExpect(jsonPath("$.cliente.id").value(10))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andReturn();

        assertNull(criadoResult.getRequest().getSession(false));
        assertEquals(1L, atendimentos.get(101L).getUsuario().getId());
        assertEquals(StatusAtendimento.AGENDADO, atendimentos.get(101L).getStatus());

        // Cabeleireira A não pode usar cliente de B
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 20, "dataHora": "2026-12-22T16:00:00", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Cabeleireira A não pode misturar serviço próprio com serviço de B (atomicidade total)
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T17:00:00", "servicos": [{"servicoId": 30}, {"servicoId": 40}]}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        assertEquals(1, atendimentos.size());

        // Cabeleireira B não consegue detalhar atendimento de A (404 anti-enumeração)
        mockMvc.perform(get("/atendimentos/101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deveIsolarListagensPorDataEPeriodoEPreservarLeituraHistorica() throws Exception {
        // Atendimentos de A nos extremos do dia 22/12, no dia 23/12 e mesmo horário (retroativo/encaixe)
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T23:59:59", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T00:00:00", "servicos": [{"servicoId": 31}]}
                                """))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-23T00:00:00", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isCreated());

        // Atendimento de B no mesmo dia e horário
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 20, "dataHora": "2026-12-22T00:00:00", "servicos": [{"servicoId": 40}]}
                                """))
                .andExpect(status().isCreated());

        // Listagem diária de A cobre 00:00:00 até 23:59:59 sem incluir 23/12 nem registro de B
        mockMvc.perform(get("/atendimentos").param("data", "2026-12-22")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(102))
                .andExpect(jsonPath("$[1].id").value(101));

        // Listagem por período semanal de A
        mockMvc.perform(get("/atendimentos").param("inicio", "2026-12-22").param("fim", "2026-12-23")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Listagem de B exibe apenas seu próprio atendimento
        mockMvc.perform(get("/atendimentos").param("data", "2026-12-22")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].cliente.nome").value("Bruna"));

        // Inativação lógica e reajuste posteriores não afetam leitura histórica, mas bloqueiam novo agendamento
        clienteA.inativar();
        servicoA1.setPrecoPadrao(new BigDecimal("999.00"));
        servicoA1.inativar();

        mockMvc.perform(get("/atendimentos/101")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cliente.nome").value("Ana"))
                .andExpect(jsonPath("$.valorTotal").value(100.00))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(100.00));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-24T10:00:00", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isNotFound());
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
