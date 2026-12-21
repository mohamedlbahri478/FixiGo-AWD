package tn.fixigo.paymentservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.paymentservice.entities.Refund;

import java.util.List;
import java.util.UUID;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
    List<Refund> findByPaymentId(UUID paymentId);
}
