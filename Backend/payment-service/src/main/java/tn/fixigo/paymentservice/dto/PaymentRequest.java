package tn.fixigo.paymentservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.fixigo.paymentservice.enums.PaymentMethod;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentRequest(
        @NotNull(message = "bookingId est obligatoire") UUID bookingId,
        @NotNull(message = "paymentMethod est obligatoire") PaymentMethod paymentMethod,
        @Positive(message = "amount doit être positif") BigDecimal amount
) {
}
