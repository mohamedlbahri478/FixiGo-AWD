package tn.fixigo.paymentservice.dto;

import tn.fixigo.paymentservice.entities.Invoice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record InvoiceResponse(
        UUID id,
        String number,
        BigDecimal total,
        LocalDateTime issuedAt,
        UUID paymentId,
        UUID bookingId,
        String clientId
) {
    public static InvoiceResponse from(Invoice i) {
        return new InvoiceResponse(i.getId(), i.getNumber(), i.getTotal(), i.getIssuedAt(),
                i.getPayment().getId(), i.getPayment().getBookingId(), i.getPayment().getClientId());
    }
}
