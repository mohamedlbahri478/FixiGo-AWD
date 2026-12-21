package tn.fixigo.availabilityservice.controllers;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.availabilityservice.entities.Notification;
import tn.fixigo.availabilityservice.exceptions.GlobalExceptionHandler.ForbiddenException;
import tn.fixigo.availabilityservice.exceptions.GlobalExceptionHandler.NotFoundException;
import tn.fixigo.availabilityservice.repositories.NotificationRepository;
import tn.fixigo.availabilityservice.services.NotificationAccess;

import java.net.URI;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "Notifications clients et artisans (MongoDB)")
public class NotificationController {

    private final NotificationRepository repo;
    private final NotificationAccess access;

    public record CreateNotificationRequest(@NotBlank String recipientId, String type, @NotBlank String title, @NotBlank String message) {}

    @PostMapping
    public ResponseEntity<Notification> create(@Valid @RequestBody CreateNotificationRequest r, Authentication auth) {
        if (!access.hasRole(auth, "ADMIN")) {
            throw new ForbiddenException("Acces refuse : creation manuelle de notification reservee a l'administrateur");
        }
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

    /**
     * Notifications de l'utilisateur connecte uniquement (destinataire deduit du JWT).
     * ADMIN sans recipientId : toutes. Un recipientId demande qui n'est pas le sien -> 403 (sauf ADMIN).
     */
    @GetMapping
    public List<Notification> list(@RequestParam(required = false) String recipientId,
                                   @RequestParam(required = false, defaultValue = "false") boolean unreadOnly,
                                   Authentication auth) {
        boolean admin = access.hasRole(auth, "ADMIN");
        List<String> mine = access.recipients(auth);
        List<String> targets;
        if (recipientId != null && !recipientId.isBlank()) {
            if (!admin && !mine.contains(recipientId)) {
                throw new ForbiddenException("Acces refuse : vous ne pouvez consulter que vos propres notifications");
            }
            targets = List.of(recipientId);
        } else if (admin) {
            List<Notification> all = repo.findAll();
            return all.stream()
                    .filter(n -> !unreadOnly || !n.isRead())
                    .sorted(Comparator.comparing(Notification::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .toList();
        } else {
            targets = mine;
        }
        return targets.stream()
                .flatMap(t -> (unreadOnly ? repo.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(t)
                                          : repo.findByRecipientIdOrderByCreatedAtDesc(t)).stream())
                .sorted(Comparator.comparing(Notification::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    @PatchMapping("/{id}/read")
    public Notification markRead(@PathVariable String id, Authentication auth) {
        Notification n = repo.findById(id).orElseThrow(() -> new NotFoundException("Notification introuvable : " + id));
        if (!access.hasRole(auth, "ADMIN") && !access.recipients(auth).contains(n.getRecipientId())) {
            throw new ForbiddenException("Acces refuse : cette notification est destinee a un autre utilisateur");
        }
        n.setRead(true);
        return repo.save(n);
    }
}
