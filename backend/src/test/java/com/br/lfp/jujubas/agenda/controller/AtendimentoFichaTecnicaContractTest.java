package com.br.lfp.jujubas.agenda.controller;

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
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes espelhados de contrato HTTP, segurança JWT, anti-enumeração e filtros
 * opcionais para ficha técnica e histórico por cliente (card [S3-04]).
 */
@WebMvcTest(controllers = { AtendimentoController.class, ClienteHistoricoController.class })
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
class AtendimentoFichaTecnicaContractTest {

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
                .nomeVariacao("Retoque de Raiz")
                .precoPadrao(new BigDecimal("180.00"))
                .ativo(Boolean.TRUE)
                .build();

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(cabeleireiraA));
        tokenA = jwtService.generateToken(cabeleireiraA);
    }

    private Atendimento novoAtendimento(Long id, LocalDateTime dataHora, StatusAtendimento status, String anotacoes) {
        Atendimento atendimento = Atendimento.builder()
                .id(id)
                .usuario(cabeleireiraA)
                .cliente(clienteA)
                .dataHora(dataHora)
                .status(status)
                .anotacoesTecnicas(anotacoes)
                .valorTotal(new BigDecimal("0.00"))
                .build();
        ItemAtendimento i1 = ItemAtendimento.registrar(corteA, new BigDecimal("80.00"));
        i1.setId(501L);
        ItemAtendimento i2 = ItemAtendimento.registrar(coloracaoA, new BigDecimal("165.50"));
        i2.setId(502L);
        atendimento.adicionarItem(i1);
        atendimento.adicionarItem(i2);
        atendimento.recalcularValorTotal();
        return atendimento;
    }

    @Test
    void deveSalvarEditarPosConclusaoELimparAnotacoesTecnicasPreservandoDados() throws Exception {
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));
        Atendimento a = novoAtendimento(
                102L, LocalDateTime.of(2026, 12, 23, 14, 30), StatusAtendimento.CONCLUIDO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(102L, 1L)).thenReturn(Optional.of(a));

        String textoLongo = "Raiz: 7.1 (30g) + OX 20vol (1:1.5)\\nPausa: 35 min.\\n" + "Obs.: brilho intenso. ".repeat(40);
        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"  " + textoLongo + "  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(102))
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.valorTotal").value(245.50))
                .andExpect(jsonPath("$.anotacoesTecnicas").value(textoLongo.replace("\\n", "\n").trim()))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(80.00))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(165.50));

        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anotacoesTecnicas").value(nullValue()))
                .andExpect(jsonPath("$.status").value("CONCLUIDO"));

        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anotacoesTecnicas").value(nullValue()));
    }

    @Test
    void devePreservarAnotacoesPreExistentesAoConcluirSemCorpoOuCorpoVazio() throws Exception {
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));
        Atendimento a1 = novoAtendimento(
                200L, LocalDateTime.of(2026, 12, 23, 14, 0), StatusAtendimento.AGENDADO, "Fórmula pré-salva");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(200L, 1L)).thenReturn(Optional.of(a1));

        mockMvc.perform(patch("/atendimentos/200/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value("Fórmula pré-salva"));

        Atendimento a2 = novoAtendimento(
                201L, LocalDateTime.of(2026, 12, 23, 15, 0), StatusAtendimento.AGENDADO, "Outra fórmula");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(201L, 1L)).thenReturn(Optional.of(a2));

        mockMvc.perform(patch("/atendimentos/201/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value("Outra fórmula"));
    }

    @Test
    void deveRetornarHistoricoOrdenadoListaVaziaEFiltrosOpcionaisSemVazarEntidadeUsuario() throws Exception {
        when(clienteRepository.findByIdAndUsuarioId(10L, 1L)).thenReturn(Optional.of(clienteA));

        Atendimento recente = novoAtendimento(
                105L, LocalDateTime.of(2026, 12, 23, 14, 30), StatusAtendimento.CONCLUIDO, "Retoque 7.1");
        Atendimento antigo = novoAtendimento(
                88L, LocalDateTime.of(2026, 10, 15, 10, 0), StatusAtendimento.CONCLUIDO, null);
        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of(recente, antigo));

        mockMvc.perform(get("/clientes/10/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(105))
                .andExpect(jsonPath("$[0].status").value("CONCLUIDO"))
                .andExpect(jsonPath("$[0].valorTotal").value(245.50))
                .andExpect(jsonPath("$[0].anotacoesTecnicas").value("Retoque 7.1"))
                .andExpect(jsonPath("$[0].usuario").doesNotExist())
                .andExpect(jsonPath("$[0].cliente").doesNotExist())
                .andExpect(jsonPath("$[0].itens", hasSize(2)))
                .andExpect(jsonPath("$[0].itens[0].categoria").value("Corte"))
                .andExpect(jsonPath("$[0].itens[0].nomeVariacao").value("Feminino"))
                .andExpect(jsonPath("$[0].itens[0].precoPraticado").value(80.00))
                .andExpect(jsonPath("$[1].id").value(88))
                .andExpect(jsonPath("$[1].anotacoesTecnicas").value(nullValue()));

        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of());
        mockMvc.perform(get("/clientes/10/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        when(atendimentoRepository.findHistoricoWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO)).thenReturn(List.of(recente));
        mockMvc.perform(get("/clientes/10/historico")
                        .param("status", "CONCLUIDO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(105));

        when(atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioId(10L, 1L))
                .thenReturn(List.of(recente));
        mockMvc.perform(get("/clientes/10/historico")
                        .param("apenasComAnotacoes", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        when(atendimentoRepository.findHistoricoComAnotacoesWithItensByClienteIdAndUsuarioIdAndStatus(
                10L, 1L, StatusAtendimento.CONCLUIDO)).thenReturn(List.of(recente));
        mockMvc.perform(get("/clientes/10/historico")
                        .param("status", "CONCLUIDO")
                        .param("apenasComAnotacoes", "true")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mockMvc.perform(get("/clientes/10/historico")
                        .param("apenasComAnotacoes", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void deveRetornar400E415ParaEntradasEFiltrosInvalidos() throws Exception {
        mockMvc.perform(patch("/atendimentos/abc/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{json-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("texto puro"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415));

        mockMvc.perform(get("/clientes/abc/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/clientes/10/historico")
                        .param("status", "INVALIDO")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(get("/clientes/10/historico")
                        .param("apenasComAnotacoes", "talvez")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveRetornar404UniformeAntiEnumeracaoE401SemJwtValido() throws Exception {
        String tokenExpirado = generateExpiredToken(cabeleireiraA);

        // 401 em ambas as rotas (ausente, inválido, expirado)
        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/atendimentos/102/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/clientes/10/historico")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clientes/10/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/clientes/10/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(atendimentoRepository);

        // 404 anti-enumeração em escrita
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(888L, 1L)).thenReturn(Optional.empty());

        MvcResult rAtendInexistente = mockMvc.perform(patch("/atendimentos/999/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Atendimento não encontrado."))
                .andReturn();

        MvcResult rAtendAlheio = mockMvc.perform(patch("/atendimentos/888/anotacoes-tecnicas")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"ok\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Atendimento não encontrado."))
                .andReturn();

        assertEquals(rAtendInexistente.getResponse().getStatus(), rAtendAlheio.getResponse().getStatus());

        // 404 anti-enumeração em leitura
        when(clienteRepository.findByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        when(clienteRepository.findByIdAndUsuarioId(888L, 1L)).thenReturn(Optional.empty());

        MvcResult rCliInexistente = mockMvc.perform(get("/clientes/999/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cliente não encontrado."))
                .andReturn();

        MvcResult rCliAlheia = mockMvc.perform(get("/clientes/888/historico")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Cliente não encontrado."))
                .andReturn();

        assertEquals(rCliInexistente.getResponse().getStatus(), rCliAlheia.getResponse().getStatus());
        verify(atendimentoRepository, never()).save(any());
        verify(atendimentoRepository, never()).findHistoricoWithItensByClienteIdAndUsuarioId(any(), any());
    }

    private static String generateExpiredToken(Usuario usuario) {
        SecretKey secretKey = new SecretKeySpec(RUNTIME_JWT_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(secretKey));
        Instant now = Instant.now();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("software-da-juju")
                .subject(String.valueOf(usuario.getId()))
                .claim("email", usuario.getEmail())
                .issuedAt(now.minusSeconds(600))
                .expiresAt(now.minusSeconds(300))
                .build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String randomSecret() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }
}
