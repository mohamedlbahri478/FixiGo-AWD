package tn.fixigo.paymentservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.paymentservice.entities.Payment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByBookingId(UUID bookingId);
    boolean existsByBookingId(UUID bookingId);
    List<Payment> findByClientIdOrderByCreatedAtDesc(String clientId);
    List<Payment> findAllByOrderByCreatedAtDesc();
}
