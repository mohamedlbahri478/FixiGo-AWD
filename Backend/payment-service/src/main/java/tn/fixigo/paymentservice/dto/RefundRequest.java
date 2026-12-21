package tn.fixigo.paymentservice.dto;

import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record RefundRequest(
        @Positive(message = "amount doit être positif") BigDecimal amount,
        String reason
) {
}
