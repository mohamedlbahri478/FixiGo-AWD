package tn.fixigo.availabilityservice.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import java.util.UUID;

@FeignClient(name = "catalogue-service")
public interface CatalogueClient {

    @GetMapping("/api/professionals")
    List<ProfessionalDto> listProfessionals();

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProfessionalDto(UUID id, String name, String username, String email) {}
}
