package tn.fixigo.availabilityservice.entities;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

@Document(collection = "availability_slots")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class AvailabilitySlot {
    @Id
    private String id;
    private String professionalId;
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;
    @Builder.Default
    private boolean available = true;
    private String bookingId;
    @Builder.Default
    private Instant createdAt = Instant.now();
}
