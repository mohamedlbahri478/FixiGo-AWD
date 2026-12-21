package tn.fixigo.bookingservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tn.fixigo.bookingservice.entities.Booking;
import tn.fixigo.bookingservice.entities.BookingStatusHistory;
import tn.fixigo.bookingservice.enums.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

public final class BookingDtos {
    private BookingDtos() {}

    public record CreateBookingRequest(
            @NotBlank String clientId,
            @NotNull UUID offerId,
            String slotId,
            LocalDateTime scheduledAt,
            @NotBlank String address,
            String notes
    ) {}

    public record StatusChangeRequest(String changedBy, String reason) {}

    public record BookingResponse(
            UUID id,
            String clientId,
            UUID offerId,
            UUID professionalId,
            String offerTitle,
            String slotId,
            LocalDateTime scheduledAt,
            String address,
            String notes,
            BookingStatus status,
            BigDecimal amount,
            boolean paid,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static BookingResponse from(Booking b) {
            return new BookingResponse(
                    b.getId(), b.getClientId(), b.getOfferId(), b.getProfessionalId(), b.getOfferTitle(),
                    b.getSlotId(), b.getScheduledAt(), b.getAddress(), b.getNotes(), b.getStatus(),
                    b.getAmount(), b.isPaid(), b.getCreatedAt(), b.getUpdatedAt()
            );
        }
    }

    public record StatusHistoryResponse(
            UUID id,
            BookingStatus oldStatus,
            BookingStatus newStatus,
            String changedBy,
            String reason,
            Instant changedAt
    ) {
        public static StatusHistoryResponse from(BookingStatusHistory h) {
            return new StatusHistoryResponse(h.getId(), h.getOldStatus(), h.getNewStatus(), h.getChangedBy(), h.getReason(), h.getChangedAt());
        }
    }
}
