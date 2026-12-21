package tn.fixigo.availabilityservice.repositories;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.fixigo.availabilityservice.entities.AvailabilitySlot;

import java.time.LocalDate;
import java.util.List;

public interface AvailabilitySlotRepository extends MongoRepository<AvailabilitySlot, String> {
    List<AvailabilitySlot> findByProfessionalId(String professionalId);
    List<AvailabilitySlot> findByProfessionalIdAndDate(String professionalId, LocalDate date);
    List<AvailabilitySlot> findByAvailableTrue();
    List<AvailabilitySlot> findByBookingId(String bookingId);
}
