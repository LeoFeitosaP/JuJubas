package com.br.lfp.jujubas.auth.service;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.SeedUserProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provisiona de forma idempotente uma conta inicial de cabeleireira quando configurada via variáveis de ambiente.
 */
@Component
@RequiredArgsConstructor
public class InitialUserProvisioner implements ApplicationRunner {

    private final SeedUserProperties seedUserProperties;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!seedUserProperties.isConfigured()) {
            return;
        }

        String normalizedEmail = AuthService.normalizeEmail(seedUserProperties.email());
        if (usuarioRepository.existsByEmail(normalizedEmail)) {
            return;
        }

        Usuario inicial = Usuario.builder()
                .nome(seedUserProperties.nome().trim())
                .email(normalizedEmail)
                .senhaHash(passwordEncoder.encode(seedUserProperties.senha()))
                .build();
        usuarioRepository.save(inicial);
    }
}
