package tn.fixigo.availabilityservice.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.availabilityservice.entities.Notification;
import tn.fixigo.availabilityservice.exceptions.GlobalExceptionHandler.NotFoundException;
import tn.fixigo.availabilityservice.repositories.NotificationRepository;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Notifications clients et artisans (MongoDB)")
public class NotificationController {

    private final NotificationRepository repo;

    public record CreateNotificationRequest(@NotBlank String recipientId, String type, @NotBlank String title, @NotBlank String message) {}

    @PostMapping
    public ResponseEntity<Notification> create(@Valid @RequestBody CreateNotificationRequest r) {
        Notification n = Notification.builder()
                .recipientId(r.recipientId())
                .type(r.type() != null ? r.type() : "INFO")
                .title(r.title())
                .message(r.message())
                .read(false)
                .createdAt(Instant.now())
                .build();
        n = repo.save(n);
        return ResponseEntity.created(URI.create("/api/notifications/" + n.getId())).body(n);
    }

    @GetMapping
    public List<Notification> list(@RequestParam(required = false) String recipientId,
                                   @RequestParam(required = false, defaultValue = "false") boolean unreadOnly) {
        if (recipientId != null && !recipientId.isBlank()) {
            return unreadOnly
                    ? repo.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(recipientId)
                    : repo.findByRecipientIdOrderByCreatedAtDesc(recipientId);
        }
        return repo.findAll();
    }

    @PatchMapping("/{id}/read")
    public Notification markRead(@PathVariable String id) {
        Notification n = repo.findById(id).orElseThrow(() -> new NotFoundException("Notification introuvable : " + id));
        n.setRead(true);
        return repo.save(n);
    }
}
