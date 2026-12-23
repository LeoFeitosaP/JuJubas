package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.exception.DomainResourceNotFoundException;
import com.br.lfp.jujubas.auth.repository.UsuarioRepository;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserPrincipal;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserProvider;
import com.br.lfp.jujubas.auth.security.DomainOwnershipGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticatedUserProviderTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deveResolverIdentidadeEDependenciaDeReferenciaDoContextoAutenticado() {
        AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(15L, "juju@salao.com", "Juju");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));

        Usuario ref = Usuario.builder().id(15L).build();
        when(usuarioRepository.getReferenceById(15L)).thenReturn(ref);

        AuthenticatedUserProvider provider = new AuthenticatedUserProvider(usuarioRepository);

        assertEquals(15L, provider.getCurrentUserId());
        assertEquals("juju@salao.com", provider.getCurrentUser().getName());
        assertSame(ref, provider.getCurrentUserReference());
    }

    @Test
    void deveLancarErroQuandoNaoHouverUsuariaAutenticadaNoContexto() {
        AuthenticatedUserProvider provider = new AuthenticatedUserProvider(usuarioRepository);
        assertThrows(AuthenticationCredentialsNotFoundException.class, provider::getCurrentUserId);
    }

    @Test
    void devePermitirPropriaDonaEBloquearRecursoDeOutraCabeleireira() {
        AuthenticatedUserPrincipal principal = new AuthenticatedUserPrincipal(15L, "juju@salao.com", "Juju");
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));

        AuthenticatedUserProvider provider = new AuthenticatedUserProvider(usuarioRepository);
        DomainOwnershipGuard guard = new DomainOwnershipGuard(provider);

        guard.assertOwnedByCurrentUser(15L, "Cliente");
        assertEquals("ok", guard.requireOwned(Optional.of("ok"), "Cliente"));

        assertThrows(DomainResourceNotFoundException.class,
                () -> guard.assertOwnedByCurrentUser(99L, "Cliente"));
        assertThrows(DomainResourceNotFoundException.class,
                () -> guard.assertOwnedByCurrentUser(null, "Cliente"));
        assertThrows(DomainResourceNotFoundException.class,
                () -> guard.requireOwned(Optional.empty(), "Atendimento"));
    }
}
