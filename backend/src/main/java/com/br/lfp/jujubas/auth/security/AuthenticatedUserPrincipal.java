package com.br.lfp.jujubas.auth.security;

import java.security.Principal;

/**
 * Representação imutável da cabeleireira autenticada mantida no contexto de segurança.
 */
public record AuthenticatedUserPrincipal(Long id, String email, String nome) implements Principal {

    @Override
    public String getName() {
        return email;
    }
}
