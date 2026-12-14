package com.br.lfp.jujubas.auth.security;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolve a identidade da cabeleireira autenticada exclusivamente a partir do SecurityContextHolder.
 */
@Component
@RequiredArgsConstructor
public class AuthenticatedUserProvider {

    private final UsuarioRepository usuarioRepository;

    public AuthenticatedUserPrincipal getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof AuthenticatedUserPrincipal principal)) {
            throw new AuthenticationCredentialsNotFoundException("Usuária autenticada não encontrada no contexto.");
        }
        return principal;
    }

    public Long getCurrentUserId() {
        return getCurrentUser().id();
    }

    public Usuario getCurrentUserReference() {
        return usuarioRepository.getReferenceById(getCurrentUserId());
    }
}
