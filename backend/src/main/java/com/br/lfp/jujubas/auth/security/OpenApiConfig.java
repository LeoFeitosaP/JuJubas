package com.br.lfp.jujubas.auth.security;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuração central do OpenAPI 3 / Swagger UI com suporte a autenticação Bearer JWT.
 */
@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI jujubasOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Software da Juju API — Semana 2")
                        .version("1.0.0")
                        .description("Documentação interativa dos módulos Auth, Clientes e Catálogo de Serviços "
                                + "com autenticação stateless Bearer JWT e isolamento estrito por cabeleireira."))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_AUTH_SCHEME,
                                new SecurityScheme()
                                        .name(BEARER_AUTH_SCHEME)
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }
}
