package tn.fixigo.paymentservice.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Vue minimale d'une réservation renvoyée par booking-service.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BookingResponse(
        UUID id,
        String clientId,
        UUID offerId,
        String status,
        BigDecimal amount,
        UUID professionalId
) {
}
