package com.br.lfp.jujubas.financeiro.controller;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.GlobalSecurityExceptionHandler;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.security.RestAccessDeniedHandler;
import com.br.lfp.jujubas.auth.security.RestAuthenticationEntryPoint;
import com.br.lfp.jujubas.auth.security.SecurityConfig;
import com.br.lfp.jujubas.financeiro.entity.Despesa;
import com.br.lfp.jujubas.financeiro.exception.DespesaExceptionHandler;
import com.br.lfp.jujubas.financeiro.repository.DespesaRepository;
import com.br.lfp.jujubas.financeiro.service.DespesaService;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = DespesaController.class)
@Import({
        SecurityConfig.class,
        JwtService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalSecurityExceptionHandler.class,
        AuthenticatedUserProvider.class,
        DomainOwnershipGuard.class,
        DespesaService.class,
        DespesaExceptionHandler.class
})
class DespesaControllerSecurityAndIsolationTest {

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
    private DespesaRepository despesaRepository;

    private Usuario cabeleireiraA;
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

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

        despesas.clear();
        despesas.put(10L, Despesa.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .descricao("Aluguel do salão")
                .valor(new BigDecimal("1800.00"))
                .data(LocalDate.of(2026, 12, 5))
                .categoria("Aluguel")
                .build());
        despesas.put(11L, Despesa.builder()
                .id(11L)
                .usuario(cabeleireiraA)
                .descricao("Oxidante e descolorante")
                .valor(new BigDecimal("245.90"))
                .data(LocalDate.of(2026, 12, 20))
                .categoria("Produtos")
                .build());
        despesas.put(12L, Despesa.builder()
                .id(12L)
                .usuario(cabeleireiraA)
                .descricao("Shampoo profissional")
                .valor(new BigDecimal("120.00"))
                .data(LocalDate.of(2026, 12, 20))
                .categoria("Produtos")
                .build());
        despesas.put(20L, Despesa.builder()
                .id(20L)
                .usuario(cabeleireiraB)
                .descricao("Secador exclusivo da B")
                .valor(new BigDecimal("650.00"))
                .data(LocalDate.of(2026, 12, 20))
                .categoria("Produtos")
                .build());

        wireDespesaRepository();
    }

    private void wireDespesaRepository() {
        Comparator<Despesa> ordenacaoPadrao = Comparator
                .comparing(Despesa::getData).reversed()
                .thenComparing(Comparator.comparing(Despesa::getId).reversed());

        when(despesaRepository.save(any(Despesa.class))).thenAnswer(inv -> {
            Despesa d = inv.getArgument(0);
            if (d.getId() == null) {
                d.setId(seq.incrementAndGet());
            }
            despesas.put(d.getId(), d);
            return d;
        });

        when(despesaRepository.findByIdAndUsuarioId(anyLong(), anyLong())).thenAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            return Optional.ofNullable(despesas.get(id))
                    .filter(d -> d.getUsuario().getId().equals(uid));
        });

        doAnswer(inv -> {
            Long id = inv.getArgument(0);
            Long uid = inv.getArgument(1);
            Despesa existente = despesas.get(id);
            if (existente != null && existente.getUsuario().getId().equals(uid)) {
                despesas.remove(id);
            }
            return null;
        }).when(despesaRepository).deleteByIdAndUsuarioId(anyLong(), anyLong());

        when(despesaRepository.findAllByUsuarioIdOrderByDataDesc(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return despesas.values().stream()
                    .filter(d -> d.getUsuario().getId().equals(uid))
                    .sorted(ordenacaoPadrao)
                    .toList();
        });

        when(despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualOrderByDataDesc(anyLong(), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate inicio = inv.getArgument(1);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid) && !d.getData().isBefore(inicio))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndDataLessThanEqualOrderByDataDesc(anyLong(), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate fim = inv.getArgument(1);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid) && !d.getData().isAfter(fim))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndPeriodoOrderByDataDesc(
                anyLong(), any(LocalDate.class), any(LocalDate.class)))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate inicio = inv.getArgument(1);
                    LocalDate fim = inv.getArgument(2);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid)
                                    && !d.getData().isBefore(inicio)
                                    && !d.getData().isAfter(fim))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndCategoriaIgnoreCaseOrderByDataDesc(anyLong(), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    String cat = inv.getArgument(1);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid)
                                    && d.getCategoria() != null
                                    && d.getCategoria().equalsIgnoreCase(cat))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndDataGreaterThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                anyLong(), any(LocalDate.class), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate inicio = inv.getArgument(1);
                    String cat = inv.getArgument(2);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid)
                                    && !d.getData().isBefore(inicio)
                                    && d.getCategoria() != null
                                    && d.getCategoria().equalsIgnoreCase(cat))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndDataLessThanEqualAndCategoriaIgnoreCaseOrderByDataDesc(
                anyLong(), any(LocalDate.class), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate fim = inv.getArgument(1);
                    String cat = inv.getArgument(2);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid)
                                    && !d.getData().isAfter(fim)
                                    && d.getCategoria() != null
                                    && d.getCategoria().equalsIgnoreCase(cat))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(despesaRepository.findAllByUsuarioIdAndPeriodoAndCategoriaIgnoreCaseOrderByDataDesc(
                anyLong(), any(LocalDate.class), any(LocalDate.class), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    LocalDate inicio = inv.getArgument(1);
                    LocalDate fim = inv.getArgument(2);
                    String cat = inv.getArgument(3);
                    return despesas.values().stream()
                            .filter(d -> d.getUsuario().getId().equals(uid)
                                    && !d.getData().isBefore(inicio)
                                    && !d.getData().isAfter(fim)
                                    && d.getCategoria() != null
                                    && d.getCategoria().equalsIgnoreCase(cat))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });
    }

    @Test
    void deveCriarDespesaVinculadaACabeleireiraAutenticadaIgnorandoUsuarioIdExterno() throws Exception {
        String payload = """
                {
                  "usuarioId": 2,
                  "descricao": "  Conta de energia  ",
                  "valor": 312.45,
                  "data": "2026-12-18",
                  "categoria": "  Energia  "
                }
                """;

        mockMvc.perform(post("/despesas?usuarioId=2")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/despesas/101"))
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.descricao").value("Conta de energia"))
                .andExpect(jsonPath("$.valor").value(312.45))
                .andExpect(jsonPath("$.data").value("2026-12-18"))
                .andExpect(jsonPath("$.categoria").value("Energia"))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist());

        assertEquals(1L, despesas.get(101L).getUsuario().getId());
        assertEquals(new BigDecimal("312.45"), despesas.get(101L).getValor());

        // Aceita limites monetários válidos (0.01 e valor inteiro normalizado para escala 2)
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Taxa mínima",
                                  "valor": 0.01,
                                  "data": "2026-12-22",
                                  "categoria": "Taxas"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.valor").value(0.01));

        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Reforma",
                                  "valor": 99999999.99,
                                  "data": "2026-12-23",
                                  "categoria": "Estrutura"
                                }
                                """))
                .andExpect(status().isCreated());
        assertEquals(new BigDecimal("99999999.99"), despesas.get(103L).getValor());
    }

    @Test
    void deveRetornar400PadronizadoParaPayloadInvalidoPrecisaoInvalidaEJsonMalformado() throws Exception {
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "   ",
                                  "valor": 0,
                                  "data": null,
                                  "categoria": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/despesas"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(4)))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        containsInAnyOrder("descricao", "valor", "data", "categoria")));

        // Valor negativo
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Teste",
                                  "valor": -10.00,
                                  "data": "2026-12-20",
                                  "categoria": "Produtos"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("valor"));

        // Mais de 2 casas decimais
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Teste",
                                  "valor": 99.999,
                                  "data": "2026-12-20",
                                  "categoria": "Produtos"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("valor"));

        // Mais de 8 dígitos inteiros
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Teste",
                                  "valor": 100000000.00,
                                  "data": "2026-12-20",
                                  "categoria": "Produtos"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("valor"));

        // Limite de tamanho excedido
        String descricaoLonga = "A".repeat(256);
        String categoriaLonga = "B".repeat(101);
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "%s",
                                  "valor": 10.00,
                                  "data": "2026-12-20",
                                  "categoria": "%s"
                                }
                                """.formatted(descricaoLonga, categoriaLonga)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder("descricao", "categoria")));

        // JSON malformado
        mockMvc.perform(post("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{json-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/despesas"));
    }

    @Test
    void deveListarEFiltrarDespesasDaPropriaCabeleireiraOrdenadasPorDataDesc() throws Exception {
        // Sem filtros: 12 (20/12), 11 (20/12), 10 (05/12); não retorna 20 (Cabeleireira B)
        mockMvc.perform(get("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11))
                .andExpect(jsonPath("$[2].id").value(10));

        // Apenas inicio
        mockMvc.perform(get("/despesas").param("inicio", "2026-12-10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11));

        // Apenas fim
        mockMvc.perform(get("/despesas").param("fim", "2026-12-10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10));

        // inicio == fim (inclusivo)
        mockMvc.perform(get("/despesas")
                        .param("inicio", "2026-12-05")
                        .param("fim", "2026-12-05")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10));

        // Apenas categoria (case-insensitive + trim)
        mockMvc.perform(get("/despesas").param("categoria", "  PRODUTOS  ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11));

        // Filtros combinados
        mockMvc.perform(get("/despesas")
                        .param("inicio", "2026-12-15")
                        .param("fim", "2026-12-25")
                        .param("categoria", "produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Categoria em branco ignorada
        mockMvc.perform(get("/despesas").param("categoria", "   ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        // Sem correspondência -> lista vazia 200
        mockMvc.perform(get("/despesas").param("categoria", "Marketing")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // inicio > fim -> 400
        mockMvc.perform(get("/despesas")
                        .param("inicio", "2026-12-31")
                        .param("fim", "2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Data inicial não pode ser posterior à data final."));

        // Data malformada -> 400
        mockMvc.perform(get("/despesas").param("inicio", "data-invalida")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: inicio."));

        mockMvc.perform(get("/despesas").param("fim", "2026-99-99")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parâmetro inválido: fim."));
    }

    @Test
    void deveDetalharAtualizarERejeitarIdOuDadosInvalidos() throws Exception {
        mockMvc.perform(get("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11))
                .andExpect(jsonPath("$.descricao").value("Oxidante e descolorante"))
                .andExpect(jsonPath("$.valor").value(245.9))
                .andExpect(jsonPath("$.data").value("2026-12-20"))
                .andExpect(jsonPath("$.categoria").value("Produtos"));

        mockMvc.perform(put("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "  Oxidante nota corrigida  ",
                                  "valor": 260,
                                  "data": "2026-12-21",
                                  "categoria": "  Insumos  "
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descricao").value("Oxidante nota corrigida"))
                .andExpect(jsonPath("$.valor").value(260.00))
                .andExpect(jsonPath("$.data").value("2026-12-21"))
                .andExpect(jsonPath("$.categoria").value("Insumos"));

        assertEquals(new BigDecimal("260.00"), despesas.get(11L).getValor());
        assertEquals(1L, despesas.get(11L).getUsuario().getId());

        // Atualização inválida preserva estado anterior
        mockMvc.perform(put("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "",
                                  "valor": -1,
                                  "data": "2026-12-21",
                                  "categoria": "Insumos"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        assertEquals("Oxidante nota corrigida", despesas.get(11L).getDescricao());

        mockMvc.perform(get("/despesas/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/despesas/abc"));

        mockMvc.perform(get("/despesas/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deveExcluirDefinitivamenteDespesaPropriaERetornar404EmOperacoesSubsequentes() throws Exception {
        mockMvc.perform(delete("/despesas/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(delete("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        assertFalse(despesas.containsKey(11L));

        mockMvc.perform(get("/despesas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Teste",
                                  "valor": 10.00,
                                  "data": "2026-12-20",
                                  "categoria": "Produtos"
                                }
                                """))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/despesas/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveExigirJwtValidoStatelessNosCincoEndpointsSemAcessarRepositorio() throws Exception {
        String tokenAssinaturaInvalida = encodeTokenWithSecret(
                "segredo-diferente-com-mais-de-32-bytes-12345", 1L, "juju@salao.com", "Juju");
        String tokenExpirado = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.com", "Juju");
        String body = """
                {
                  "descricao": "Teste",
                  "valor": 50.00,
                  "data": "2026-12-20",
                  "categoria": "Produtos"
                }
                """;

        // Sem token
        mockMvc.perform(post("/despesas").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        MvcResult semTokenGet = mockMvc.perform(get("/despesas"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertNull(semTokenGet.getRequest().getSession(false));
        mockMvc.perform(get("/despesas/10")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/despesas/10").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/despesas/10")).andExpect(status().isUnauthorized());

        // Token malformado
        mockMvc.perform(get("/despesas").header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/despesas").header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        // Token com assinatura inválida
        mockMvc.perform(get("/despesas/10").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAssinaturaInvalida))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put("/despesas/10").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenAssinaturaInvalida)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        // Token expirado
        mockMvc.perform(delete("/despesas/10").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(despesaRepository);
    }

    @Test
    void deveBloquearAcessoCruzadoEntreCabeleireirasCom404Uniforme() throws Exception {
        // Cabeleireira A não visualiza despesa 20 da Cabeleireira B mesmo com categoria coincidente
        mockMvc.perform(get("/despesas")
                        .param("categoria", "Produtos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11));

        // Cabeleireira A não detalha, atualiza ou exclui despesa 20 da B
        mockMvc.perform(get("/despesas/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/despesas/20"));

        mockMvc.perform(put("/despesas/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "descricao": "Tentativa cruzada",
                                  "valor": 1.00,
                                  "data": "2026-12-20",
                                  "categoria": "Hack"
                                }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        mockMvc.perform(delete("/despesas/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        // Dados da Cabeleireira B permanecem intactos
        assertTrue(despesas.containsKey(20L));
        assertEquals("Secador exclusivo da B", despesas.get(20L).getDescricao());
        assertEquals(new BigDecimal("650.00"), despesas.get(20L).getValor());

        // Cabeleireira B não exclui despesa 10 da A
        mockMvc.perform(delete("/despesas/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());
        assertTrue(despesas.containsKey(10L));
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
