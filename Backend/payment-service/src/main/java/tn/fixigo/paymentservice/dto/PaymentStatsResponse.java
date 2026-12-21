package tn.fixigo.paymentservice.dto;

import java.math.BigDecimal;

public record PaymentStatsResponse(
        long totalPayments,
        long completedPayments,
        long refundedPayments,
        BigDecimal grossRevenue,
        BigDecimal totalRefunded,
        BigDecimal netRevenue
) {
}
