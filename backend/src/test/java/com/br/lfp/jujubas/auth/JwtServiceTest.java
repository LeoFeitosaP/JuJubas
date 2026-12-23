package com.br.lfp.jujubas.auth;

import com.br.lfp.jujubas.auth.entity.Usuario;
import com.br.lfp.jujubas.auth.security.AuthenticatedUserPrincipal;
import com.br.lfp.jujubas.auth.security.JwtProperties;
import com.br.lfp.jujubas.auth.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    @Test
    void deveEmitirEValidarClaimsCorretasDoToken() {
        JwtProperties properties = new JwtProperties(TestJwtSupport.randomSecret(), 3_600_000L);
        JwtService jwtService = new JwtService(properties);

        Usuario usuario = Usuario.builder()
                .id(42L)
                .nome("Juju Cabeleireira")
                .email("juju@salao.com")
                .build();

        String token = jwtService.generateToken(usuario);
        AuthenticatedUserPrincipal principal = jwtService.parseAndValidate(token);

        assertEquals(42L, principal.id());
        assertEquals("juju@salao.com", principal.email());
        assertEquals("Juju Cabeleireira", principal.nome());
        assertEquals(3600L, jwtService.getExpirationSeconds());
    }

    @Test
    void deveRejeitarTokenExpiradoNoLimiteDeValidade() {
        String secret = TestJwtSupport.randomSecret();
        JwtService jwtService = new JwtService(new JwtProperties(secret, 60_000L));
        String expiredToken = TestJwtSupport.expiredToken(secret, 1L, "juju@salao.com", "Juju");

        assertThrows(JwtException.class, () -> jwtService.parseAndValidate(expiredToken));
    }

    @Test
    void deveRejeitarTokenComAssinaturaAdulteradaOuMalformado() {
        JwtService emitterService = new JwtService(new JwtProperties(TestJwtSupport.randomSecret(), 3_600_000L));
        JwtService otherKeyService = new JwtService(new JwtProperties(TestJwtSupport.randomSecret(), 3_600_000L));

        Usuario usuario = Usuario.builder().id(7L).nome("Ana").email("ana@salao.com").build();
        String token = emitterService.generateToken(usuario);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("ab") ? "cd" : "ab");

        assertThrows(JwtException.class, () -> otherKeyService.parseAndValidate(token));
        assertThrows(JwtException.class, () -> emitterService.parseAndValidate(tampered));
        assertThrows(JwtException.class, () -> emitterService.parseAndValidate("token.invalido"));
    }

    @Test
    void deveFalharNaInicializacaoQuandoSegredoAusenteOuCurto() {
        IllegalStateException missing = assertThrows(
                IllegalStateException.class, () -> new JwtProperties("   ", 3_600_000L));
        assertTrue(missing.getMessage().contains("JWT_SECRET"));

        IllegalStateException tooShort = assertThrows(
                IllegalStateException.class, () -> new JwtProperties("segredo-curto-demais", 3_600_000L));
        assertTrue(tooShort.getMessage().contains("32 bytes"));

        assertThrows(IllegalStateException.class,
                () -> new JwtProperties(TestJwtSupport.randomSecret(), 0L));
    }
}
