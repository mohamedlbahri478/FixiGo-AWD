package tn.fixigo.bookingservice.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.fixigo.bookingservice.entities.BookingStatusHistory;

import java.util.List;
import java.util.UUID;

public interface BookingStatusHistoryRepository extends JpaRepository<BookingStatusHistory, UUID> {
    List<BookingStatusHistory> findByBookingIdOrderByChangedAtAsc(UUID bookingId);
}
