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
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Valida contratos DTO, filtros temporais, tratamento de erros HTTP (400/401/404/405/409/415) e ausência de 500 no módulo agenda.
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
class AtendimentoContractAndErrorHandlingTest {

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
    private Servico servicoA;
    private String tokenA;

    @BeforeEach
    void setUp() {
        cabeleireiraA = Usuario.builder().id(1L).nome("Juju").email("juju@salao.local").build();
        clienteA = Cliente.builder().id(10L).usuario(cabeleireiraA).nome("Maria").telefone("(11) 99999-8888").ativo(true).build();
        servicoA = Servico.builder().id(30L).usuario(cabeleireiraA).categoria("Coloração")
                .nomeVariacao("Retoque de Raiz").precoPadrao(new BigDecimal("180.00")).ativo(true).build();
        tokenA = jwtService.generateToken(cabeleireiraA);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        when(usuarioRepository.getReferenceById(1L)).thenReturn(cabeleireiraA);
        when(clienteRepository.findByIdAndUsuarioIdAndAtivoTrue(10L, 1L)).thenReturn(Optional.of(clienteA));
        when(servicoRepository.findByIdAndUsuarioIdAndAtivoTrue(30L, 1L)).thenReturn(Optional.of(servicoA));
    }

    @Test
    void deveRetornarContratoDtoLimpoSemEntidadesOuUsuarioId() throws Exception {
        Atendimento salvo = Atendimento.builder()
                .id(100L)
                .usuario(cabeleireiraA)
                .cliente(clienteA)
                .dataHora(LocalDateTime.of(2026, 12, 22, 14, 0))
                .status(StatusAtendimento.AGENDADO)
                .valorTotal(new BigDecimal("180.00"))
                .build();
        salvo.adicionarItem(ItemAtendimento.builder()
                .id(50L)
                .servico(servicoA)
                .precoPraticado(new BigDecimal("180.00"))
                .build());
        when(atendimentoRepository.save(any(Atendimento.class))).thenReturn(salvo);

        MvcResult result = mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "clienteId": 10,
                                  "dataHora": "2026-12-22T14:00:00",
                                  "servicos": [
                                    { "servicoId": 30 }
                                  ]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.dataHora").value("2026-12-22T14:00:00"))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.valorTotal").value(180.00))
                .andExpect(jsonPath("$.cliente.id").value(10))
                .andExpect(jsonPath("$.cliente.nome").value("Maria"))
                .andExpect(jsonPath("$.cliente.telefone").value("(11) 99999-8888"))
                .andExpect(jsonPath("$.cliente.ativo").doesNotExist())
                .andExpect(jsonPath("$.itens[0].id").value(50))
                .andExpect(jsonPath("$.itens[0].servicoId").value(30))
                .andExpect(jsonPath("$.itens[0].categoria").value("Coloração"))
                .andExpect(jsonPath("$.itens[0].nomeVariacao").value("Retoque de Raiz"))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(180.00))
                .andExpect(jsonPath("$.itens[0].servico").doesNotExist())
                .andExpect(jsonPath("$.usuario").doesNotExist())
                .andExpect(jsonPath("$.usuarioId").doesNotExist())
                .andReturn();
        assertTrue(result.getResponse().getStatus() < 500);

        when(atendimentoRepository.findAllWithDetalhesByUsuarioIdOrderByDataHoraAsc(1L))
                .thenReturn(List.of(salvo));
        mockMvc.perform(get("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].cliente.nome").value("Maria"))
                .andExpect(jsonPath("$[0].itens", hasSize(1)))
                .andExpect(jsonPath("$[0].usuarioId").doesNotExist());
    }

    @Test
    void deveValidarPayloadDeCriacaoEFiltrosCom400PadronizadoSem500() throws Exception {
        // Campos obrigatórios ausentes e lista vazia
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "servicos": [] }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(3)))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("clienteId")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("dataHora")))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("servicos")))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // Elemento nulo na lista de serviços
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T14:00:00", "servicos": [null]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)));

        // Item com servicoId nulo
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T14:00:00", "servicos": [{"servicoId": null}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors", hasSize(1)));

        // Data/hora malformada no corpo JSON
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "data-invalida", "servicos": [{"servicoId": 30}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // Datas malformadas nos query params e ID inválido no path
        mockMvc.perform(get("/atendimentos").param("data", "22-12-2026")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.trace").doesNotExist());
        mockMvc.perform(get("/atendimentos").param("inicio", "invalido").param("fim", "2026-12-22")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get("/atendimentos/abc")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/atendimentos/abc"));

        // Regras de consistência de intervalo
        mockMvc.perform(get("/atendimentos").param("inicio", "2026-12-25").param("fim", "2026-12-20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.trace").doesNotExist());
        mockMvc.perform(get("/atendimentos").param("inicio", "2026-12-20")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get("/atendimentos").param("data", "2026-12-20").param("inicio", "2026-12-20").param("fim", "2026-12-25")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void deveTratar401_404_405_409E415SemNenhum500() throws Exception {
        String expired = expiredToken(RUNTIME_JWT_SECRET, 1L, "juju@salao.local", "Juju");

        // 401
        mockMvc.perform(get("/atendimentos")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/atendimentos").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());

        // 404
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(77L, 1L)).thenReturn(Optional.empty());
        mockMvc.perform(get("/atendimentos/77").header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 405 Method Not Allowed
        mockMvc.perform(delete("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 415 Unsupported Media Type
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto puro"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.trace").doesNotExist());

        // 409 Conflict
        when(atendimentoRepository.save(any(Atendimento.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violation"));
        mockMvc.perform(post("/atendimentos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"clienteId": 10, "dataHora": "2026-12-22T14:00:00", "servicos": [{"servicoId": 30}]}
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
