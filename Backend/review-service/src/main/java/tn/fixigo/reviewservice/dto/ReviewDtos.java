package tn.fixigo.reviewservice.dto;

import jakarta.validation.constraints.*;
import tn.fixigo.reviewservice.entities.Complaint;
import tn.fixigo.reviewservice.entities.Review;
import tn.fixigo.reviewservice.enums.ComplaintStatus;

import java.time.Instant;
import java.util.UUID;

public final class ReviewDtos {
    private ReviewDtos() {}

    public record CreateReviewRequest(
            @NotNull UUID bookingId,
            String clientId,
            @NotNull @Min(1) @Max(5) Integer rating,
            String comment
    ) {}

    public record ReviewResponse(UUID id, UUID bookingId, String clientId, UUID professionalId, Integer rating, String comment, Instant createdAt) {
        public static ReviewResponse from(Review r) {
            return new ReviewResponse(r.getId(), r.getBookingId(), r.getClientId(), r.getProfessionalId(), r.getRating(), r.getComment(), r.getCreatedAt());
        }
    }

    public record RatingSummary(UUID professionalId, long totalReviews, double averageRating) {}

    public record CreateComplaintRequest(
            @NotNull UUID bookingId,
            String clientId,
            @NotBlank String subject,
            @NotBlank String description
    ) {}

    public record UpdateComplaintStatusRequest(@NotNull ComplaintStatus status, String resolutionNote) {}

    public record ComplaintResponse(UUID id, UUID bookingId, String clientId, String subject, String description, ComplaintStatus status, String resolutionNote, Instant createdAt, Instant updatedAt) {
        public static ComplaintResponse from(Complaint c) {
            return new ComplaintResponse(c.getId(), c.getBookingId(), c.getClientId(), c.getSubject(), c.getDescription(), c.getStatus(), c.getResolutionNote(), c.getCreatedAt(), c.getUpdatedAt());
        }
    }
}
