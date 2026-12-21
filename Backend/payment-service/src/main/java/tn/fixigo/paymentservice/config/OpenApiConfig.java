package tn.fixigo.paymentservice.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(info = @Info(
        title = "FixiGo - Payment Service API",
        version = "1.0",
        description = "Microservice Paiements (MS4) : paiements simulés, factures PDF, remboursements, statistiques. Auteur : Bahri Mohamed"))
public class OpenApiConfig {
}
