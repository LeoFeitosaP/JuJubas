package com.br.lfp.jujubas.auth.security;

import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Garante posse exclusiva do recurso pela cabeleireira autenticada, prevenindo enumeração de IDs.
 */
@Component
@RequiredArgsConstructor
public class DomainOwnershipGuard {

    private final AuthenticatedUserProvider authenticatedUserProvider;

    public void assertOwnedByCurrentUser(Long ownerUserId, String resourceName) {
        Long currentUserId = authenticatedUserProvider.getCurrentUserId();
        if (ownerUserId == null || !ownerUserId.equals(currentUserId)) {
            throw new DomainResourceNotFoundException(resourceName);
        }
    }

    public <T> T requireOwned(Optional<T> resource, String resourceName) {
        return resource.orElseThrow(() -> new DomainResourceNotFoundException(resourceName));
    }
}
