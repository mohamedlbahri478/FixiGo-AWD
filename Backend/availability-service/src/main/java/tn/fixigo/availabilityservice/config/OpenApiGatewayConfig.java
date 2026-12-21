package tn.fixigo.availabilityservice.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Swagger : les requetes "Try it out" passent par l'API Gateway (http://localhost:9090)
 * au lieu de l'adresse interne Docker du conteneur.
 */
@Configuration
public class OpenApiGatewayConfig {

    @Bean
    public OpenAPI fixigoGatewayOpenApi(@Value("${fixigo.openapi.server-url:http://localhost:9090}") String gatewayUrl) {
        return new OpenAPI()
                .servers(List.of(new Server().url(gatewayUrl).description("API Gateway FixiGo")))
                .components(new Components().addSecuritySchemes("bearer-jwt",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")
                                .description("Access token Keycloak (realm FixiGo)")))
                .addSecurityItem(new SecurityRequirement().addList("bearer-jwt"));
    }
}
