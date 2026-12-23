package com.br.lfp.jujubas.auth.dto;

import com.br.lfp.jujubas.auth.entity.Usuario;

import java.time.LocalDateTime;

/**
 * Representação pública segura do perfil da cabeleireira autenticada (sem hash de senha).
 */
public record UsuarioProfileResponse(
        Long id,
        String nome,
        String email,
        LocalDateTime criadoEm) {

    public static UsuarioProfileResponse from(Usuario usuario) {
        return new UsuarioProfileResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getCriadoEm());
    }
}
