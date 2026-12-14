package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.dto.AuthResponse;
import com.br.lfp.jujubas.auth.dto.LoginRequest;
import com.br.lfp.jujubas.auth.dto.RegisterRequest;
import com.br.lfp.jujubas.auth.dto.UsuarioProfileResponse;
import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DuplicateEmailException;
import com.br.lfp.jujubas.auth.exception.InvalidCredentialsException;
import com.br.lfp.jujubas.auth.exception.RegistrationDisabledException;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthProperties;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.JwtProperties;
import com.br.lfp.jujubas.auth.security.JwtService;
import com.br.lfp.jujubas.auth.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private AuthenticatedUserProvider authenticatedUserProvider;

    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(new JwtProperties(TestJwtSupport.randomSecret(), 86_400_000L));
        authService = new AuthService(
                usuarioRepository,
                passwordEncoder,
                jwtService,
                authenticatedUserProvider,
                new AuthProperties(true, false));
    }

    @Test
    void deveAutenticarComEmailNormalizadoEEmitirJwt() {
        Usuario juju = Usuario.builder()
                .id(10L)
                .nome("Juliana Ferreira")
                .email("juju@salao.com")
                .senhaHash(passwordEncoder.encode("SenhaSegura123"))
                .criadoEm(LocalDateTime.now())
                .build();

        when(usuarioRepository.findByEmail("juju@salao.com")).thenReturn(Optional.of(juju));

        AuthResponse response = authService.login(new LoginRequest("  JUJU@Salao.COM ", "SenhaSegura123"));

        assertEquals("Bearer", response.tokenType());
        assertEquals(86_400L, response.expiresInSeconds());
        assertNotNull(response.accessToken());
        assertEquals(10L, response.usuario().id());
        assertEquals("juju@salao.com", response.usuario().email());
        assertEquals(10L, jwtService.parseAndValidate(response.accessToken()).id());
    }

    @Test
    void deveRejeitarLoginComMensagemUniformeSemVazarCausa() {
        Usuario juju = Usuario.builder()
                .id(10L)
                .nome("Juju")
                .email("juju@salao.com")
                .senhaHash(passwordEncoder.encode("SenhaCorreta123"))
                .build();

        when(usuarioRepository.findByEmail("desconhecida@salao.com")).thenReturn(Optional.empty());
        when(usuarioRepository.findByEmail("juju@salao.com")).thenReturn(Optional.of(juju));

        InvalidCredentialsException exEmailInexistente = assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("desconhecida@salao.com", "Qualquer123")));
        InvalidCredentialsException exSenhaIncorreta = assertThrows(
                InvalidCredentialsException.class,
                () -> authService.login(new LoginRequest("juju@salao.com", "SenhaErrada")));

        assertEquals(exEmailInexistente.getMessage(), exSenhaIncorreta.getMessage());
    }

    @Test
    void deveRetornarPerfilAutenticadoSemExporSenhaHash() {
        Usuario juju = Usuario.builder()
                .id(5L)
                .nome("Juju")
                .email("juju@salao.com")
                .senhaHash(passwordEncoder.encode("Segredo123"))
                .criadoEm(LocalDateTime.of(2026, 12, 11, 10, 0))
                .build();

        when(authenticatedUserProvider.getCurrentUserId()).thenReturn(5L);
        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(juju));

        UsuarioProfileResponse profile = authService.getCurrentProfile();

        assertEquals(5L, profile.id());
        assertEquals("Juju", profile.nome());
        assertEquals("juju@salao.com", profile.email());
    }

    @Test
    void deveCadastrarNovaCabeleireiraComHashBCryptEEmailNormalizado() {
        when(usuarioRepository.existsByEmail("maria@salao.com")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario salvo = invocation.getArgument(0);
            salvo.setId(22L);
            salvo.setCriadoEm(LocalDateTime.now());
            return salvo;
        });

        AuthResponse response = authService.register(
                new RegisterRequest("  Maria Silva  ", "  MARIA@Salao.COM ", "MinhaSenhaForte1"));

        ArgumentCaptor<Usuario> captor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(captor.capture());

        Usuario persistido = captor.getValue();
        assertEquals("Maria Silva", persistido.getNome());
        assertEquals("maria@salao.com", persistido.getEmail());
        assertNotEquals("MinhaSenhaForte1", persistido.getSenhaHash());
        assertTrue(passwordEncoder.matches("MinhaSenhaForte1", persistido.getSenhaHash()));
        assertEquals(22L, response.usuario().id());
    }

    @Test
    void deveRejeitarCadastroComEmailDuplicadoOuCadastroDesabilitado() {
        when(usuarioRepository.existsByEmail("juju@salao.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class,
                () -> authService.register(new RegisterRequest("Outra", " JUJU@salao.com ", "SenhaValida123")));

        AuthService disabledService = new AuthService(
                usuarioRepository,
                passwordEncoder,
                jwtService,
                authenticatedUserProvider,
                new AuthProperties(false, false));

        assertThrows(RegistrationDisabledException.class,
                () -> disabledService.register(new RegisterRequest("Nova", "nova@salao.com", "SenhaValida123")));
    }
}
