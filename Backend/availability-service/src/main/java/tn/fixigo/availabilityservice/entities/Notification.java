package tn.fixigo.availabilityservice.entities;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "notifications")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Notification {
    @Id
    private String id;
    private String recipientId;
    private String type;
    private String title;
    private String message;
    @Builder.Default
    private boolean read = false;
    @Builder.Default
    private Instant createdAt = Instant.now();
}
