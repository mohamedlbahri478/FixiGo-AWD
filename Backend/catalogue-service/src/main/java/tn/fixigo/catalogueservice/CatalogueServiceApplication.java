package tn.fixigo.catalogueservice;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "FixiGo - Catalogue Service API", version = "1.0",
        description = "Microservice Catalogue (MS1) : professionnels, categories, offres de service. Auteur : Bahri Mohamed"))
public class CatalogueServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CatalogueServiceApplication.class, args);
    }
}
