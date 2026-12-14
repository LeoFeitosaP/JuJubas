package com.br.lfp.jujubas.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades de controle de cadastro e exposição condicional da documentação OpenAPI.
 */
@ConfigurationProperties(prefix = "app.security.auth")
public record AuthProperties(boolean registrationEnabled, boolean openapiPublic) {
}
