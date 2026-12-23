package com.br.lfp.jujubas.auth.dto;

import com.br.lfp.jujubas.auth.entity.Usuario;

/**
 * Resposta de autenticação contendo o token JWT stateless e os dados básicos da profissional.
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UsuarioProfileResponse usuario) {

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, Usuario usuario) {
        return new AuthResponse(
                accessToken,
                "Bearer",
                expiresInSeconds,
                UsuarioProfileResponse.from(usuario));
    }
}
