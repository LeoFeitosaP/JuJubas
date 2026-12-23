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
class ServicoControllerSecurityAndIsolationTest {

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
    private Usuario cabeleireiraB;
    private String tokenA;
    private String tokenB;

    private final Map<Long, Servico> servicos = new ConcurrentHashMap<>();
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

        servicos.clear();
        servicos.put(10L, Servico.builder()
                .id(10L)
                .usuario(cabeleireiraA)
                .categoria("Mechas")
                .nomeVariacao("Loiro Iluminado com descolorante")
                .precoPadrao(new BigDecimal("450.00"))
                .diasRecorrencia(180)
                .ativo(Boolean.TRUE)
                .build());
        servicos.put(11L, Servico.builder()
                .id(11L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Simples")
                .precoPadrao(new BigDecimal("80.00"))
                .diasRecorrencia(120)
                .ativo(Boolean.TRUE)
                .build());
        servicos.put(12L, Servico.builder()
                .id(12L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Com Tratamento")
                .precoPadrao(new BigDecimal("130.00"))
                .diasRecorrencia(90)
                .ativo(Boolean.TRUE)
                .build());
        servicos.put(13L, Servico.builder()
                .id(13L)
                .usuario(cabeleireiraA)
                .categoria("Corte")
                .nomeVariacao("Inativo Antigo")
                .precoPadrao(new BigDecimal("50.00"))
                .ativo(Boolean.FALSE)
                .build());
        servicos.put(20L, Servico.builder()
                .id(20L)
                .usuario(cabeleireiraB)
                .categoria("Corte")
                .nomeVariacao("Simples Exclusivo da B")
                .precoPadrao(new BigDecimal("95.00"))
                .diasRecorrencia(120)
                .ativo(Boolean.TRUE)
                .build());

        wireServicoRepository();
    }

    private void wireServicoRepository() {
        Comparator<Servico> ordenacaoPadrao = Comparator
                .comparing((Servico s) -> s.getCategoria().toLowerCase())
                .thenComparing(s -> s.getNomeVariacao().toLowerCase())
                .thenComparing(Servico::getId);

        when(servicoRepository.save(any(Servico.class))).thenAnswer(inv -> {
            Servico s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(seq.incrementAndGet());
            }
            servicos.put(s.getId(), s);
            return s;
        });

        when(servicoRepository.findAllAtivosByUsuarioIdOrderByCategoriaAndNomeIgnoreCase(anyLong())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            return servicos.values().stream()
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                    .sorted(ordenacaoPadrao)
                    .toList();
        });

        when(servicoRepository.findAllAtivosByUsuarioIdAndCategoriaIgnoreCase(anyLong(), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    String cat = inv.<String>getArgument(1).toLowerCase();
                    return servicos.values().stream()
                            .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                            .filter(s -> s.getCategoria().toLowerCase().equals(cat))
                            .sorted(ordenacaoPadrao)
                            .toList();
                });

        when(servicoRepository.buscarAtivosPorUsuarioENomeVariacao(anyLong(), anyString())).thenAnswer(inv -> {
            Long uid = inv.getArgument(0);
            String termo = inv.<String>getArgument(1).toLowerCase();
            return servicos.values().stream()
                    .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                    .filter(s -> s.getNomeVariacao().toLowerCase().contains(termo))
                    .sorted(ordenacaoPadrao)
                    .toList();
        });

        when(servicoRepository.buscarAtivosPorUsuarioCategoriaENomeVariacao(anyLong(), anyString(), anyString()))
                .thenAnswer(inv -> {
                    Long uid = inv.getArgument(0);
                    String cat = inv.<String>getArgument(1).toLowerCase();
                    String termo = inv.<String>getArgument(2).toLowerCase();
                    return servicos.values().stream()
                            .filter(s -> s.getUsuario().getId().equals(uid) && Boolean.TRUE.equals(s.getAtivo()))
                            .filter(s -> s.getCategoria().toLowerCase().equals(cat))
                            .filter(s -> s.getNomeVariacao().toLowerCase().contains(termo))
                            .sorted(ordenacaoPadrao)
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
    void deveCriarServicoVinculadoACabeleireiraAutenticadaIgnorandoUsuarioIdExterno() throws Exception {
        String payload = """
                {
                  "usuarioId": 2,
                  "categoria": "  Coloração  ",
                  "nomeVariacao": "  Retoque de Raiz  ",
                  "precoPadrao": 180.00,
                  "diasRecorrencia": 45
                }
                """;

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/servicos/101"))
                .andExpect(jsonPath("$.id").value(101))
                .andExpect(jsonPath("$.categoria").value("Coloração"))
                .andExpect(jsonPath("$.nomeVariacao").value("Retoque de Raiz"))
                .andExpect(jsonPath("$.precoPadrao").value(180.00))
                .andExpect(jsonPath("$.diasRecorrencia").value(45))
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andExpect(jsonPath("$.ativo").doesNotExist());

        assertEquals(1L, servicos.get(101L).getUsuario().getId());
        assertEquals(new BigDecimal("180.00"), servicos.get(101L).getPrecoPadrao());
    }

    @Test
    void deveCriarServicoComPrecoZeroESemDiasDeRecorrencia() throws Exception {
        String payload = """
                {
                  "categoria": "Avaliação",
                  "nomeVariacao": "Teste de Mecha",
                  "precoPadrao": 0
                }
                """;

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoria").value("Avaliação"))
                .andExpect(jsonPath("$.nomeVariacao").value("Teste de Mecha"))
                .andExpect(jsonPath("$.precoPadrao").value(0.00))
                .andExpect(jsonPath("$.diasRecorrencia").doesNotExist());

        assertEquals(new BigDecimal("0.00"), servicos.get(101L).getPrecoPadrao());
    }

    @Test
    void deveRetornar400PadronizadoParaPayloadInvalidoOuJsonMalformado() throws Exception {
        String payloadInvalido = """
                {
                  "categoria": "   ",
                  "nomeVariacao": "",
                  "precoPadrao": -5.00,
                  "diasRecorrencia": 0
                }
                """;

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/servicos"))
                .andExpect(jsonPath("$.fieldErrors", hasSize(4)))
                .andExpect(jsonPath("$.fieldErrors[*].field",
                        containsInAnyOrder("categoria", "nomeVariacao", "precoPadrao", "diasRecorrencia")));

        String payloadPrecisaoInvalida = """
                {
                  "categoria": "Corte",
                  "nomeVariacao": "Simples",
                  "precoPadrao": 99.999
                }
                """;

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadPrecisaoInvalida))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("precoPadrao"));

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{json-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/servicos"));
    }

    @Test
    void deveListarEFiltrarApenasServicosAtivosDaPropriaCabeleireiraOrdenados() throws Exception {
        mockMvc.perform(get("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[0].categoria").value("Corte"))
                .andExpect(jsonPath("$[0].nomeVariacao").value("Com Tratamento"))
                .andExpect(jsonPath("$[1].id").value(11))
                .andExpect(jsonPath("$[1].nomeVariacao").value("Simples"))
                .andExpect(jsonPath("$[2].id").value(10))
                .andExpect(jsonPath("$[2].categoria").value("Mechas"));

        mockMvc.perform(get("/servicos").param("categoria", "  CORTE  ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(12))
                .andExpect(jsonPath("$[1].id").value(11));

        mockMvc.perform(get("/servicos").param("busca", "  ILUMINADO ")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(10));

        mockMvc.perform(get("/servicos")
                        .param("categoria", "corte")
                        .param("busca", "simples")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(11));

        mockMvc.perform(get("/servicos")
                        .param("categoria", "  ")
                        .param("busca", "")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mockMvc.perform(get("/servicos").param("categoria", "Inexistente")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void deveDetalharAtualizarERejeitarIdInvalidoOuDadosInvalidos() throws Exception {
        mockMvc.perform(get("/servicos/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.categoria").value("Mechas"))
                .andExpect(jsonPath("$.precoPadrao").value(450.00))
                .andExpect(jsonPath("$.diasRecorrencia").value(180));

        String updatePayload = """
                {
                  "categoria": "  Mechas Especiais  ",
                  "nomeVariacao": "  Moreno Iluminado com superclareadora  ",
                  "precoPadrao": 520.50,
                  "diasRecorrencia": null
                }
                """;

        mockMvc.perform(put("/servicos/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updatePayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoria").value("Mechas Especiais"))
                .andExpect(jsonPath("$.nomeVariacao").value("Moreno Iluminado com superclareadora"))
                .andExpect(jsonPath("$.precoPadrao").value(520.50))
                .andExpect(jsonPath("$.diasRecorrencia").doesNotExist());

        assertEquals(new BigDecimal("520.50"), servicos.get(10L).getPrecoPadrao());

        mockMvc.perform(put("/servicos/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"\",\"nomeVariacao\":\"Teste\",\"precoPadrao\":100.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        assertEquals("Mechas Especiais", servicos.get(10L).getCategoria());

        mockMvc.perform(get("/servicos/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/servicos/abc"));

        mockMvc.perform(get("/servicos/999")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void deveExigirJwtValidoStatelessEBloquearAcessoCruzadoCom404() throws Exception {
        String tokenInvalido = encodeTokenWithSecret("segredo-diferente-com-mais-de-32-bytes-12345",
                1L, "juju@salao.com", "Juju");
        String tokenExpirado = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.com", "Juju");

        mockMvc.perform(get("/servicos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        MvcResult resultMalformado = mockMvc.perform(get("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertNull(resultMalformado.getRequest().getSession(false));

        mockMvc.perform(post("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenInvalido)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"Corte\",\"nomeVariacao\":\"Simples\",\"precoPadrao\":80.00}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/servicos/10")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        // Cabeleireira A não pode visualizar serviços de B na listagem filtrada
        mockMvc.perform(get("/servicos")
                        .param("categoria", "Corte")
                        .param("busca", "Exclusivo")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Cabeleireira A não pode detalhar ou editar serviço 20 da Cabeleireira B (404 anti-enumeração)
        mockMvc.perform(get("/servicos/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/servicos/20"));

        mockMvc.perform(put("/servicos/20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"Hack\",\"nomeVariacao\":\"Hack\",\"precoPadrao\":1.00}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));

        assertEquals("Simples Exclusivo da B", servicos.get(20L).getNomeVariacao());
    }

    @Test
    void deveInativarLogicamentePreservandoRegistroEOcultandoDeOperacoesAtivas() throws Exception {
        // Cabeleireira B não pode inativar serviço 11 da Cabeleireira A
        mockMvc.perform(delete("/servicos/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
        assertEquals(Boolean.TRUE, servicos.get(11L).getAtivo());

        // Sem JWT deve retornar 401
        mockMvc.perform(delete("/servicos/11"))
                .andExpect(status().isUnauthorized());

        // Cabeleireira A inativa seu próprio serviço 11
        mockMvc.perform(delete("/servicos/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNoContent());

        // Registro permanece preservado fisicamente (para histórico de item_atendimento) com ativo = false
        assertFalse(servicos.get(11L).getAtivo());

        // Oculto na listagem e filtros
        mockMvc.perform(get("/servicos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/servicos")
                        .param("categoria", "Corte")
                        .param("busca", "Simples")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Operações por ID subsequentes retornam 404
        mockMvc.perform(get("/servicos/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/servicos/11")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"categoria\":\"Corte\",\"nomeVariacao\":\"Simples\",\"precoPadrao\":80.00}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/servicos/11")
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
