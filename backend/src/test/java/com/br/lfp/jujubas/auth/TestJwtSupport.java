package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.security.JwtService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

/**
 * Utilitários de teste para segredos HMAC aleatórios e tokens JWT determinísticos.
 */
final class TestJwtSupport {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private TestJwtSupport() {
    }

    static String randomSecret() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    static String expiredToken(String secret, Long userId, String email, String nome) {
        Instant issuedAt = Instant.now().minusSeconds(120);
        Instant expiresAt = Instant.now().minusSeconds(5);
        return encodeToken(secret, JwtService.ISSUER, issuedAt, expiresAt, userId, email, nome);
    }

    static String encodeToken(
            String secret,
            String issuer,
            Instant issuedAt,
            Instant expiresAt,
            Long userId,
            String email,
            String nome) {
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
