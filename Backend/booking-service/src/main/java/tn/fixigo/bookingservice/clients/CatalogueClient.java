package tn.fixigo.bookingservice.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.util.UUID;

@FeignClient(name = "catalogue-service")
public interface CatalogueClient {

    @GetMapping("/api/offers/{id}")
    OfferDto getOfferById(@PathVariable("id") UUID id);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record OfferDto(UUID id, String title, BigDecimal price, Integer durationMinutes, boolean active, UUID professionalId, String professionalName) {}
}
