package tn.fixigo.paymentservice.dto;

import tn.fixigo.paymentservice.entities.Refund;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record RefundResponse(UUID id, UUID paymentId, BigDecimal amount, String reason, LocalDateTime createdAt) {
    public static RefundResponse from(Refund r) {
        return new RefundResponse(r.getId(), r.getPayment().getId(), r.getAmount(), r.getReason(), r.getCreatedAt());
    }
}
