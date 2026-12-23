package com.br.lfp.jujubas.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credenciais opcionais lidas do ambiente para provisionamento inicial idempotente.
 */
@ConfigurationProperties(prefix = "app.security.seed")
public record SeedUserProperties(String nome, String email, String senha) {

    public boolean isConfigured() {
        return hasText(nome) && hasText(email) && hasText(senha);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
