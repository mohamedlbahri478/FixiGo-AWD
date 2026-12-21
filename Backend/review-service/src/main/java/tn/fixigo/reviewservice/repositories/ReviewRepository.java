package tn.fixigo.reviewservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.reviewservice.entities.Review;

import java.util.List;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {
    boolean existsByBookingId(UUID bookingId);
    List<Review> findByProfessionalIdOrderByCreatedAtDesc(UUID professionalId);
    List<Review> findByClientIdOrderByCreatedAtDesc(String clientId);
    List<Review> findByBookingId(UUID bookingId);
}
