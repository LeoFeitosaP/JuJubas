package com.br.lfp.jujubas.agenda.controller;

import com.br.lfp.jujubas.agenda.entity.Atendimento;
import com.br.lfp.jujubas.agenda.entity.ItemAtendimento;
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
import org.mockito.ArgumentCaptor;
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
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes espelhados de contrato HTTP, validações e isolamento do módulo agenda/controller para o card [S3-02].
 */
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
class AtendimentoItensPrecoPraticadoContractTest {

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
    private Cliente clienteA;
    private Servico corteA;
    private Servico coloracaoA;
    private Servico hidratacaoA;
    private String tokenA;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        clienteA = Cliente.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .nome("Maria Silva")
                .telefone("(11) 99999-8888")
                .ativo(Boolean.TRUE)
                .build();
        corteA = Servico.builder()
                .id(20L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Feminino")
                .precoPadrao(new BigDecimal("80.00"))
                .ativo(Boolean.TRUE)
                .build();
        coloracaoA = Servico.builder()
                .id(21L)
                .usuario(cabeleireiraA)
                .categoria("Coloração")
                .nomeVariacao("Global")
                .precoPadrao(new BigDecimal("120.00"))
                .ativo(Boolean.TRUE)
                .build();
        hidratacaoA = Servico.builder()
                .id(22L)
                .usuario(cabeleireiraA)
                .categoria("Tratamento")
                .nomeVariacao("Hidratação")
                .precoPadrao(new BigDecimal("45.50"))
                .ativo(Boolean.TRUE)
                .build();

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
        tokenA = jwtService.generateToken(cabeleireiraA);
    }

    @Test
    void deveCriarAtendimentoComMultiplosServicosEServicoRepetidoRetornandoTodosOsItens() throws Exception {
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracaoA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacaoA));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento salvo = inv.getArgument(0);
            salvo.setId(301L);
            long itemId = 801L;
            for (ItemAtendimento item : salvo.getItens()) {
                item.setId(itemId++);
            }
            return salvo;
        });

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T09:30:00",
                                  "servicos": [
                                    {"servicoId": 20},
                                    {"servicoId": 21},
                                    {"servicoId": 22},
                                    {"servicoId": 20}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, "/atendimentos/301"))
                .andExpect(jsonPath("$.id").value(301))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.itens", hasSize(4)))
                .andExpect(jsonPath("$.itens[0].servicoId").value(20))
                .andExpect(jsonPath("$.itens[1].servicoId").value(21))
                .andExpect(jsonPath("$.itens[2].servicoId").value(22))
                .andExpect(jsonPath("$.itens[3].servicoId").value(20));

        verify(atendimentoRepository, times(1)).save(any(Atendimento.class));
    }

    @Test
    void deveRejeitarListaDeItensAusenteVaziaOuComElementoNuloCom400ERecusarItemInvalidoCom404SemGravar() throws Exception {
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-23T09:30:00", "servicos": []}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos")));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-23T09:30:00", "servicos": [{"servicoId": 20}, null]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-23T09:30:00", "servicos": [{"servicoId": 20}, {}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos[1].servicoId")));

        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(999L, 1L)).thenReturn(Optional.empty());

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T09:30:00",
                                  "servicos": [{"servicoId": 20}, {"servicoId": 999}]
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveAceitarPrecoPraticadoEspecificoECortesiaMistoSemAlterarCatalogo() throws Exception {
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracaoA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacaoA));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento salvo = inv.getArgument(0);
            salvo.setId(302L);
            long itemId = 810L;
            for (ItemAtendimento item : salvo.getItens()) {
                item.setId(itemId++);
            }
            return salvo;
        });

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T11:00:00",
                                  "servicos": [
                                    {"servicoId": 20, "precoPraticado": 70.00},
                                    {"servicoId": 21},
                                    {"servicoId": 22, "precoPraticado": 0.00}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(70.00))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(120.00))
                .andExpect(jsonPath("$.itens[2].precoPraticado").value(0.00));
    }

    @Test
    void deveRejeitarPrecoPraticadoNegativoMaisDeDuasCasasExcessoDeDigitosOuNaoNumericoCom400() throws Exception {
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T11:00:00",
                                  "servicos": [{"servicoId": 20}, {"servicoId": 21, "precoPraticado": -0.01}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos[1].precoPraticado")))
                .andExpect(jsonPath("$.fieldErrors[*].message", hasItem("Preço praticado não pode ser negativo.")));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T11:00:00",
                                  "servicos": [{"servicoId": 20, "precoPraticado": 10.555}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos[0].precoPraticado")));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T11:00:00",
                                  "servicos": [{"servicoId": 20, "precoPraticado": 100000000.00}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos[0].precoPraticado")));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T11:00:00",
                                  "servicos": [{"servicoId": 20, "precoPraticado": "invalido"}]
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveIgnorarValorTotalEnviadoNoPayloadEExporTotalCalculadoEItensDetalhadosEmPostEGet() throws Exception {
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(21L, 1L)).thenReturn(Optional.of(coloracaoA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(22L, 1L)).thenReturn(Optional.of(hidratacaoA));

        final Atendimento[] persistido = new Atendimento[1];
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento salvo = inv.getArgument(0);
            salvo.setId(303L);
            long itemId = 820L;
            for (ItemAtendimento item : salvo.getItens()) {
                item.setId(itemId++);
            }
            persistido[0] = salvo;
            return salvo;
        });

        // Envia valorTotal e precoPadrao arbitrários no JSON — servidor deve ignorar ambos
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T15:00:00",
                                  "valorTotal": 1.00,
                                  "servicos": [
                                    {"servicoId": 22},
                                    {"servicoId": 21},
                                    {"servicoId": 20, "precoPraticado": 60.25, "precoPadrao": 1.00}
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(303))
                .andExpect(jsonPath("$.valorTotal").value(225.75))
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.itens[0].id").value(820))
                .andExpect(jsonPath("$.itens[0].servicoId").value(22))
                .andExpect(jsonPath("$.itens[0].categoria").value("Tratamento"))
                .andExpect(jsonPath("$.itens[0].nomeVariacao").value("Hidratação"))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(45.50))
                .andExpect(jsonPath("$.itens[1].servicoId").value(21))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(120.00))
                .andExpect(jsonPath("$.itens[2].servicoId").value(20))
                .andExpect(jsonPath("$.itens[2].precoPraticado").value(60.25));

        // Reajuste posterior no catálogo não altera GET /atendimentos nem GET /atendimentos/{id}
        hidratacaoA.setPrecoPadrao(new BigDecimal("300.00"));
        coloracaoA.setPrecoPadrao(new BigDecimal("500.00"));
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(303L, 1L))
                .thenReturn(Optional.of(persistido[0]));
        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(1L))
                .thenReturn(List.of(persistido[0]));

        mockMvc.perform(get("/atendimentos/303")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valorTotal").value(225.75))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(45.50))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(120.00))
                .andExpect(jsonPath("$.itens[2].precoPraticado").value(60.25));

        mockMvc.perform(get("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].valorTotal").value(225.75))
                .andExpect(jsonPath("$[0].itens", hasSize(3)));
    }

    @Test
    void deveExigirJwtValido401EBloquearServicoDeOutraCabeleireiraCom404AntiEnumeracaoIgnorandoUsuarioIdEStatus()
            throws Exception {
        String payloadMultiItem = """
                {
                  "clienteId": 10,
                  "dataHora": "2026-12-23T16:00:00",
                  "servicos": [
                    {"servicoId": 20, "precoPraticado": 70.00},
                    {"servicoId": 90}
                  ]
                }
                """;

        // 1. Sem JWT, token malformado, assinatura inválida ou expirado -> 401 antes da regra de negócio
        mockMvc.perform(post("/atendimentos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadMultiItem))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.malformado.invalido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadMultiItem))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String tokenAssinaturaAdulterada = encodeToken(
                randomSecret(), JwtService.ISSUER, Instant.now(), Instant.now().plusSeconds(3600),
                1L, "juju@salao.local", "Juju");
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAssinaturaAdulterada)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadMultiItem))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String tokenExpirado = encodeToken(
                RUNTIME_JWT_SECRET, JwtService.ISSUER, Instant.now().minusSeconds(120), Instant.now().minusSeconds(5),
                1L, "juju@salao.local", "Juju");
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadMultiItem))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Cabeleireira A tentando vincular serviço 90L da Cabeleireira B (preço 555.90) -> 404 sem vazamento nem save
        Usuario cabeleireiraB = Usuario.builder().id(2L).nome("Bia").email("bia@salao.local").build();
        Servico servicoSecretoB = Servico.builder()
                .id(90L)
                .usuario(cabeleireiraB)
                .categoria("Química Exclusiva B")
                .nomeVariacao("Fórmula Secreta")
                .precoPadrao(new BigDecimal("555.90"))
                .ativo(Boolean.TRUE)
                .build();

        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(20L, 1L)).thenReturn(Optional.of(corteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(90L, 1L)).thenReturn(Optional.empty());
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(90L, 2L)).thenReturn(Optional.of(servicoSecretoB));

        MvcResult bloqueado = mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadMultiItem))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andReturn();

        String corpoErro = bloqueado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(corpoErro.contains("555.90"), "Não pode vazar o preço do serviço de outra profissional");
        assertFalse(corpoErro.contains("Fórmula Secreta"), "Não pode vazar o nome do serviço de outra profissional");
        verify(atendimentoRepository, never()).save(any());

        // 3. Injeção de usuarioId e status arbitrários no payload é ignorada
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> {
            Atendimento salvo = inv.getArgument(0);
            salvo.setId(304L);
            salvo.getItens().get(0).setId(830L);
            return salvo;
        });

        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "usuarioId": 2,
                                  "status": "CONCLUIDO",
                                  "valorTotal": 9999.99,
                                  "clienteId": 10,
                                  "dataHora": "2026-12-23T17:00:00",
                                  "servicos": [{"servicoId": 20, "precoPraticado": 75.00}]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.valorTotal").value(75.00));

        ArgumentCaptor<Atendimento> captor = ArgumentCaptor.forClass(Atendimento.class);
        verify(atendimentoRepository, times(1)).save(captor.capture());
        assertSame(cabeleireiraA, captor.getValue().getUsuario());
        assertEquals("AGENDADO", captor.getValue().getStatus().name());
    }

    private static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private static String encodeToken(
            String secret,
            String issuer,
            Instant issuedAt,
            Instant expiresAt,
            Long userId,
            String email,
            String nome) {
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
