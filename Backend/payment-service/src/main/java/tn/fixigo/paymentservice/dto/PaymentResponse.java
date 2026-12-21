package tn.fixigo.paymentservice.dto;

import tn.fixigo.paymentservice.entities.Payment;
import tn.fixigo.paymentservice.enums.PaymentMethod;
import tn.fixigo.paymentservice.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID bookingId,
        String clientId,
        BigDecimal amount,
        PaymentStatus status,
        PaymentMethod paymentMethod,
        LocalDateTime createdAt,
        UUID invoiceId,
        String invoiceNumber,
        List<RefundResponse> refunds
) {
    public static PaymentResponse from(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getBookingId(),
                p.getClientId(),
                p.getAmount(),
                p.getStatus(),
                p.getPaymentMethod(),
                p.getCreatedAt(),
                p.getInvoice() != null ? p.getInvoice().getId() : null,
                p.getInvoice() != null ? p.getInvoice().getNumber() : null,
                p.getRefunds() == null ? List.of() : p.getRefunds().stream().map(RefundResponse::from).toList()
        );
    }
}
