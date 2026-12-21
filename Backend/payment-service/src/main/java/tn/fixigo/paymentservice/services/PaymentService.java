package tn.fixigo.paymentservice.services;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.fixigo.paymentservice.clients.BookingLookup;
import tn.fixigo.paymentservice.clients.BookingResponse;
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
public class PaymentService {

    /** Statuts de réservation pour lesquels l'intervention est considérée terminée. */
    private static final Set<String> PAYABLE_STATUSES = Set.of("COMPLETED", "DONE", "FINISHED", "TERMINEE");

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final InvoiceService invoiceService;
    private final BookingLookup bookingLookup;

    @Transactional
    public PaymentResponse create(PaymentRequest req) {
        // 1. La réservation existe (404 si booking-service répond 404)
        BookingResponse booking = bookingLookup.getBookingById(req.bookingId());
        if (booking == null) {
            throw new ResourceNotFoundException("Reservation introuvable : " + req.bookingId());
        }
        // 2. L'intervention est terminée
        String status = booking.status() == null ? "" : booking.status().toUpperCase();
        if (!PAYABLE_STATUSES.contains(status)) {
            throw new BusinessRuleException("La reservation n'est pas payable : intervention non terminee (statut " + booking.status() + ")");
        }
        // 3. Pas de paiement en double
        if (paymentRepository.existsByBookingId(req.bookingId())) {
            throw new ConflictException("Cette reservation est deja payee : " + req.bookingId());
        }
        // 4. Montant cohérent avec la réservation
        BigDecimal amount = booking.amount();
        if (req.amount() != null) {
            if (amount != null && req.amount().compareTo(amount) != 0) {
                throw new BusinessRuleException("Montant incorrect : attendu " + amount + " DT, recu " + req.amount() + " DT");
            }
            amount = req.amount();
        }
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessRuleException("Montant de la reservation inconnu ou invalide");
        }

        // Paiement simulé : toujours accepté
        Payment payment = Payment.builder()
                .bookingId(booking.id() != null ? booking.id() : req.bookingId())
                .clientId(booking.clientId())
                .amount(amount)
                .status(PaymentStatus.COMPLETED)
                .paymentMethod(req.paymentMethod())
                .build();
        payment = paymentRepository.save(payment);
        invoiceService.generateFor(payment);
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
    public PaymentResponse getById(UUID id) {
        return PaymentResponse.from(find(id));
    }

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
