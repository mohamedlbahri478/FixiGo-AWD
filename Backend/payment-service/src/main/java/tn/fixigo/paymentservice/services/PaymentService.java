package tn.fixigo.paymentservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.fixigo.paymentservice.clients.BookingLookup;
import tn.fixigo.paymentservice.clients.BookingResponse;
import tn.fixigo.paymentservice.config.RabbitMQConfig;
import tn.fixigo.paymentservice.dto.PaymentRequest;
import tn.fixigo.paymentservice.dto.PaymentResponse;
import tn.fixigo.paymentservice.dto.PaymentStatsResponse;
import tn.fixigo.paymentservice.entities.Payment;
import tn.fixigo.paymentservice.entities.Refund;
import tn.fixigo.paymentservice.enums.PaymentStatus;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.BusinessRuleException;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.ConflictException;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.ResourceNotFoundException;
import tn.fixigo.paymentservice.repositories.PaymentRepository;
import tn.fixigo.paymentservice.repositories.RefundRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private static final Set<String> PAYABLE_STATUSES = Set.of("COMPLETED", "DONE", "FINISHED", "TERMINEE");

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final InvoiceService invoiceService;
    private final BookingLookup bookingLookup;
    private final RabbitTemplate rabbitTemplate;

    @Transactional
    public PaymentResponse create(PaymentRequest req) {
        BookingResponse booking = bookingLookup.getBookingById(req.bookingId());
        if (booking == null) {
            throw new ResourceNotFoundException("Réservation introuvable : " + req.bookingId());
        }
        String status = booking.status() == null ? "" : booking.status().toUpperCase();
        if (!PAYABLE_STATUSES.contains(status)) {
            throw new BusinessRuleException("La réservation n'est pas payable : intervention non terminée (statut " + booking.status() + ")");
        }
        if (paymentRepository.existsByBookingId(req.bookingId())) {
            throw new ConflictException("Cette réservation est déjà payée : " + req.bookingId());
        }
        BigDecimal amount = booking.amount();
        if (req.amount() != null) {
            if (amount != null && req.amount().compareTo(amount) != 0) {
                throw new BusinessRuleException("Montant incorrect : attendu " + amount + " DT, recu " + req.amount() + " DT");
            }
            amount = req.amount();
        }
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("Montant de la réservation inconnu ou invalide");
        }

        Payment payment = Payment.builder()
                .bookingId(booking.id() != null ? booking.id() : req.bookingId())
                .clientId(booking.clientId())
                .amount(amount)
                .status(PaymentStatus.COMPLETED)
                .paymentMethod(req.paymentMethod())
                .build();
        payment = paymentRepository.save(payment);
        invoiceService.generateFor(payment);

        try {
            String payload = String.format("{\"event\":\"payment.completed\",\"paymentId\":\"%s\",\"bookingId\":\"%s\",\"clientId\":\"%s\",\"amount\":%s,\"professionalId\":\"%s\"}",
                    payment.getId(), payment.getBookingId(), payment.getClientId(), payment.getAmount(), payment.getBookingId() != null && booking.professionalId() != null ? booking.professionalId().toString() : "");
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, RabbitMQConfig.RK_PAYMENT_COMPLETED, payload);
        } catch (Exception ex) {
            log.warn("RabbitMQ payment.completed publish skipped: {}", ex.getMessage());
        }
        return PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> history(String clientId) {
        List<Payment> list = (clientId == null || clientId.isBlank())
                ? paymentRepository.findAllByOrderByCreatedAtDesc()
                : paymentRepository.findByClientIdOrderByCreatedAtDesc(clientId);
        return list.stream().map(PaymentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PaymentResponse getById(UUID id) { return PaymentResponse.from(find(id)); }

    @Transactional(readOnly = true)
    public Payment find(UUID id) {
        return paymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Paiement introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public PaymentStatsResponse stats() {
        List<Payment> all = paymentRepository.findAll();
        BigDecimal gross = all.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal refunded = refundRepository.findAll().stream().map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        long completed = all.stream().filter(p -> p.getStatus() == PaymentStatus.COMPLETED).count();
        long refundedCount = all.stream().filter(p -> p.getStatus() == PaymentStatus.REFUNDED || p.getStatus() == PaymentStatus.PARTIALLY_REFUNDED).count();
        return new PaymentStatsResponse(all.size(), completed, refundedCount, gross, refunded, gross.subtract(refunded));
    }
}
