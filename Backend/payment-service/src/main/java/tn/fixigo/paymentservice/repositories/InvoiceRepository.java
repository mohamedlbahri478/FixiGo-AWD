package tn.fixigo.paymentservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.fixigo.paymentservice.entities.Invoice;

import java.util.Optional;
import java.util.UUID;

public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {
    Optional<Invoice> findByPaymentId(UUID paymentId);
    Optional<Invoice> findByNumber(String number);

    @Query("select i from Invoice i join fetch i.payment where i.id = :id")
    Optional<Invoice> findByIdWithPayment(@Param("id") UUID id);
}
