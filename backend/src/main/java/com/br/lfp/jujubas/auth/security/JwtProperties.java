package com.br.lfp.jujubas.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;

/**
 * Propriedades de assinatura e expiração JWT carregadas exclusivamente do ambiente.
 */
@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(String secret, Long expirationMs) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("Variável JWT_SECRET obrigatória não configurada.");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "Variável JWT_SECRET deve possuir pelo menos 32 bytes (256 bits) para HS256.");
        }
        if (expirationMs == null || expirationMs <= 0) {
            throw new IllegalStateException("Variável JWT_EXPIRATION_MS deve ser maior que zero.");
        }
    }
}
