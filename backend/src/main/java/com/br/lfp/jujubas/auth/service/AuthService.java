package com.br.lfp.jujubas.auth.service;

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
import com.br.lfp.jujubas.auth.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Serviços de autenticação stateless, cadastro controlado e consulta do perfil da cabeleireira logada.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final AuthProperties authProperties;

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        Usuario usuario = usuarioRepository.findByEmail(normalizedEmail)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(request.senha(), usuario.getSenhaHash())) {
            throw new InvalidCredentialsException();
        }

        String token = jwtService.generateToken(usuario);
        return AuthResponse.bearer(token, jwtService.getExpirationSeconds(), usuario);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!authProperties.registrationEnabled()) {
            throw new RegistrationDisabledException("Cadastro de novas contas está desabilitado neste ambiente.");
        }

        String normalizedEmail = normalizeEmail(request.email());
        if (usuarioRepository.existsByEmail(normalizedEmail)) {
            throw new DuplicateEmailException("Já existe uma conta cadastrada com este e-mail.");
        }

        Usuario novoUsuario = Usuario.builder()
                .nome(request.nome().trim())
                .email(normalizedEmail)
                .senhaHash(passwordEncoder.encode(request.senha()))
                .build();

        Usuario salvo = usuarioRepository.save(novoUsuario);
        String token = jwtService.generateToken(salvo);
        return AuthResponse.bearer(token, jwtService.getExpirationSeconds(), salvo);
    }

    @Transactional(readOnly = true)
    public UsuarioProfileResponse getCurrentProfile() {
        Long userId = authenticatedUserProvider.getCurrentUserId();
        Usuario usuario = usuarioRepository.findById(userId)
                .orElseThrow(() -> new AuthenticationCredentialsNotFoundException("Conta não encontrada."));
        return UsuarioProfileResponse.from(usuario);
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
