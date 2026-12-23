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
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes espelhados de contrato HTTP, segurança JWT, anti-enumeração e máquina de estados
 * do módulo agenda/controller para o card [S3-03].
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
class AtendimentoStatusTransitionContractTest {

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

    private Atendimento novoAtendimento(Long id, StatusAtendimento status, String anotacoes) {
        Atendimento atendimento = Atendimento.builder()
                .id(id)
                .usuario(cabeleireiraA)
                .cliente(clienteA)
                .dataHora(LocalDateTime.of(2026, 12, 23, 14, 0))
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
    void deveConcluirSemCorpoComCorpoVazioEComAnotacoesPreservandoItensEValorTotal() throws Exception {
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        // Sem corpo
        Atendimento a1 = novoAtendimento(100L, StatusAtendimento.AGENDADO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(100L, 1L)).thenReturn(Optional.of(a1));
        mockMvc.perform(patch("/atendimentos/100/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100))
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value(nullValue()))
                .andExpect(jsonPath("$.valorTotal").value(245.50))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(80.00))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(165.50));

        // Corpo vazio {}
        Atendimento a2 = novoAtendimento(101L, StatusAtendimento.AGENDADO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(101L, 1L)).thenReturn(Optional.of(a2));
        mockMvc.perform(patch("/atendimentos/101/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value(nullValue()));

        // Com anotações técnicas (trim aplicado)
        Atendimento a3 = novoAtendimento(102L, StatusAtendimento.AGENDADO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(102L, 1L)).thenReturn(Optional.of(a3));
        mockMvc.perform(patch("/atendimentos/102/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"  Fórmula 7.1 + OX 20vol  \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value("Fórmula 7.1 + OX 20vol"))
                .andExpect(jsonPath("$.valorTotal").value(245.50))
                .andExpect(jsonPath("$.itens", hasSize(2)));

        // Com apenas espaços em branco
        Atendimento a4 = novoAtendimento(103L, StatusAtendimento.AGENDADO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(103L, 1L)).thenReturn(Optional.of(a4));
        mockMvc.perform(patch("/atendimentos/103/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"   \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value(nullValue()));
    }

    @Test
    void deveCancelarAtendimentoAgendadoPreservandoAnotacoesItensEValorTotal() throws Exception {
        Atendimento a = novoAtendimento(200L, StatusAtendimento.AGENDADO, "Obs prévia");
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(200L, 1L)).thenReturn(Optional.of(a));
        when(atendimentoRepository.save(any(Atendimento.class))).thenAnswer(inv -> inv.getArgument(0));

        mockMvc.perform(patch("/atendimentos/200/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(200))
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.anotacoesTecnicas").value("Obs prévia"))
                .andExpect(jsonPath("$.valorTotal").value(245.50))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].precoPraticado").value(80.00))
                .andExpect(jsonPath("$.itens[1].precoPraticado").value(165.50));
    }

    @Test
    void deveRetornar409ConflictEmTodasAsTransicoesInvalidasSemChamarSave() throws Exception {
        Atendimento concluido = novoAtendimento(300L, StatusAtendimento.CONCLUIDO, "Original");
        Atendimento cancelado = novoAtendimento(301L, StatusAtendimento.CANCELADO, null);
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(300L, 1L)).thenReturn(Optional.of(concluido));
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(301L, 1L)).thenReturn(Optional.of(cancelado));

        mockMvc.perform(patch("/atendimentos/300/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/atendimentos/300/cancelar"))
                .andExpect(jsonPath("$.message").value(
                        "Transição de status inválida: não é permitido alterar um atendimento de CONCLUIDO para CANCELADO."))
                .andExpect(jsonPath("$.fieldErrors", hasSize(0)));

        mockMvc.perform(patch("/atendimentos/300/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"anotacoesTecnicas\":\"Sobrescrever\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/atendimentos/300/concluir"))
                .andExpect(jsonPath("$.message").value(
                        "Transição de status inválida: não é permitido alterar um atendimento de CONCLUIDO para CONCLUIDO."));

        mockMvc.perform(patch("/atendimentos/301/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/atendimentos/301/concluir"))
                .andExpect(jsonPath("$.message").value(
                        "Transição de status inválida: não é permitido alterar um atendimento de CANCELADO para CONCLUIDO."));

        mockMvc.perform(patch("/atendimentos/301/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/atendimentos/301/cancelar"))
                .andExpect(jsonPath("$.message").value(
                        "Transição de status inválida: não é permitido alterar um atendimento de CANCELADO para CANCELADO."));

        assertEquals("Original", concluido.getAnotacoesTecnicas());
        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveRetornar404UniformeAntiEnumeracaoParaInexistenteEAcessoCruzado() throws Exception {
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(999L, 1L)).thenReturn(Optional.empty());
        when(atendimentoRepository.findWithDetalhesByIdAndUsuarioId(888L, 1L)).thenReturn(Optional.empty());

        MvcResult rInexistente = mockMvc.perform(patch("/atendimentos/999/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Atendimento não encontrado."))
                .andReturn();

        MvcResult rAlheioConcluir = mockMvc.perform(patch("/atendimentos/888/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Atendimento não encontrado."))
                .andReturn();

        mockMvc.perform(patch("/atendimentos/888/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Atendimento não encontrado."));

        assertEquals(rInexistente.getResponse().getStatus(), rAlheioConcluir.getResponse().getStatus());
        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveRetornar400ParaJsonMalformadoOuIdInvalido() throws Exception {
        mockMvc.perform(patch("/atendimentos/100/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{json-invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/atendimentos/abc/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(patch("/atendimentos/abc/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        verify(atendimentoRepository, never()).save(any());
    }

    @Test
    void deveBloquearCom401RotasDeTransicaoSemTokenComTokenInvalidoOuExpirado() throws Exception {
        String tokenExpirado = generateExpiredToken(cabeleireiraA);

        mockMvc.perform(patch("/atendimentos/100/concluir"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/atendimentos/100/cancelar"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/atendimentos/100/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/atendimentos/100/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token.invalido"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/atendimentos/100/concluir")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/atendimentos/100/cancelar")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenExpirado))
                .andExpect(status().isUnauthorized());

        verify(atendimentoRepository, never()).findWithDetalhesByIdAndUsuarioId(any(), any());
        verify(atendimentoRepository, never()).save(any());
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
