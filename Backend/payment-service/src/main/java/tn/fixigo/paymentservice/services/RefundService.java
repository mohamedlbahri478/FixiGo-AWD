package tn.fixigo.paymentservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.fixigo.paymentservice.config.RabbitMQConfig;
import tn.fixigo.paymentservice.dto.RefundRequest;
import tn.fixigo.paymentservice.dto.RefundResponse;
import tn.fixigo.paymentservice.entities.Payment;
import tn.fixigo.paymentservice.entities.Refund;
import tn.fixigo.paymentservice.enums.PaymentStatus;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.BusinessRuleException;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.ConflictException;
import tn.fixigo.paymentservice.repositories.PaymentRepository;
import tn.fixigo.paymentservice.repositories.RefundRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class RefundService {

    private final PaymentService paymentService;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final RabbitTemplate rabbitTemplate;

    @Transactional
    public RefundResponse refund(UUID paymentId, RefundRequest req) {
        Payment payment = paymentService.find(paymentId);
        if (payment.getStatus() == PaymentStatus.REFUNDED) {
            throw new ConflictException("Ce paiement est deja entierement rembourse");
        }
        if (payment.getStatus() != PaymentStatus.COMPLETED && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new BusinessRuleException("Seul un paiement COMPLETED peut etre rembourse");
        }
        BigDecimal already = refundRepository.findByPaymentId(paymentId).stream()
                .map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remaining = payment.getAmount().subtract(already);
        BigDecimal amount = (req == null || req.amount() == null) ? remaining : req.amount();
        if (amount.signum() <= 0) {
            throw new BusinessRuleException("Le montant du remboursement doit etre positif");
        }
        if (amount.compareTo(remaining) > 0) {
            throw new BusinessRuleException("Remboursement refuse : " + amount + " DT depasse le montant remboursable restant " + remaining + " DT");
        }
        Refund refund = refundRepository.save(Refund.builder()
                .payment(payment)
                .amount(amount)
                .reason(req == null ? null : req.reason())
                .build());
        payment.getRefunds().add(refund);
        payment.setStatus(amount.compareTo(remaining) == 0 ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
        paymentRepository.save(payment);

        try {
            String payload = String.format("{\"event\":\"payment.refunded\",\"paymentId\":\"%s\",\"bookingId\":\"%s\",\"clientId\":\"%s\",\"amount\":%s}",
                    payment.getId(), payment.getBookingId(), payment.getClientId(), amount);
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_PAYMENT_REFUNDED, payload);
        } catch (Exception ex) {
            log.warn("RabbitMQ payment.refunded publish skipped: {}", ex.getMessage());
        }
        return RefundResponse.from(refund);
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> listByPayment(UUID paymentId) {
        paymentService.find(paymentId);
        return refundRepository.findByPaymentId(paymentId).stream().map(RefundResponse::from).toList();
    }
}
