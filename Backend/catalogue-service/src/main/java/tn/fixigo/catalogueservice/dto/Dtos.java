package tn.fixigo.catalogueservice.dto;

import jakarta.validation.constraints.*;
import tn.fixigo.catalogueservice.entities.Category;
import tn.fixigo.catalogueservice.entities.Professional;
import tn.fixigo.catalogueservice.entities.ServiceOffer;

import java.math.BigDecimal;
import java.util.UUID;

public final class Dtos {
    private Dtos() {}

    public record ProfessionalRequest(
            @NotBlank String name,
            String city,
            String status,
            String phone,
            @Email String email,
            String bio,
            String username) {}

    public record ProfessionalResponse(UUID id, String name, String city, String status, String phone, String email, String bio, String username) {
        public static ProfessionalResponse from(Professional p) {
            return new ProfessionalResponse(p.getId(), p.getName(), p.getCity(), p.getStatus(), p.getPhone(), p.getEmail(), p.getBio(), p.getUsername());
        }
    }

    public record CategoryRequest(@NotBlank String name, String description) {}

    public record CategoryResponse(UUID id, String name, String description) {
        public static CategoryResponse from(Category c) {
            return new CategoryResponse(c.getId(), c.getName(), c.getDescription());
        }
    }

    public record OfferRequest(
            @NotBlank String title,
            @NotNull @Positive BigDecimal price,
            @Positive Integer durationMinutes,
            String description,
            @NotNull UUID professionalId,
            @NotNull UUID categoryId,
            Boolean active) {}

    public record OfferResponse(
            UUID id, String title, BigDecimal price, Integer durationMinutes, String description, boolean active,
            UUID professionalId, String professionalName, String city,
            UUID categoryId, String categoryName) {
        public static OfferResponse from(ServiceOffer o) {
            return new OfferResponse(o.getId(), o.getTitle(), o.getPrice(), o.getDurationMinutes(), o.getDescription(), o.isActive(),
                    o.getProfessional().getId(), o.getProfessional().getName(), o.getProfessional().getCity(),
                    o.getCategory().getId(), o.getCategory().getName());
        }
    }
}
