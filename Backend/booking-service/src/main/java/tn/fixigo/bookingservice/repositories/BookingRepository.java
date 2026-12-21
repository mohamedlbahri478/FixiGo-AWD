package tn.fixigo.bookingservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.bookingservice.entities.Booking;
import tn.fixigo.bookingservice.enums.BookingStatus;

import java.util.List;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {
    List<Booking> findByClientIdOrderByCreatedAtDesc(String clientId);
    List<Booking> findByProfessionalIdOrderByCreatedAtDesc(UUID professionalId);
    List<Booking> findByStatusOrderByCreatedAtDesc(BookingStatus status);
}
