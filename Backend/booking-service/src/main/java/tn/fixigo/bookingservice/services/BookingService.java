package tn.fixigo.bookingservice.services;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.fixigo.bookingservice.clients.AvailabilityClient;
import tn.fixigo.bookingservice.clients.CatalogueClient;
import tn.fixigo.bookingservice.config.RabbitMQConfig;
import tn.fixigo.bookingservice.dto.BookingDtos.*;
import tn.fixigo.bookingservice.entities.Booking;
import tn.fixigo.bookingservice.entities.BookingStatusHistory;
import tn.fixigo.bookingservice.enums.BookingStatus;
import tn.fixigo.bookingservice.exceptions.GlobalExceptionHandler.*;
import tn.fixigo.bookingservice.repositories.BookingRepository;
import tn.fixigo.bookingservice.repositories.BookingStatusHistoryRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final BookingRepository bookingRepository;
    private final BookingStatusHistoryRepository historyRepository;
    private final CatalogueClient catalogueClient;
    private final AvailabilityClient availabilityClient;
    private final RabbitTemplate rabbitTemplate;

    @Transactional
    public BookingResponse create(CreateBookingRequest req) {
        CatalogueClient.OfferDto offer;
        try {
            offer = catalogueClient.getOfferById(req.offerId());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Offre introuvable dans catalogue-service : " + req.offerId());
        } catch (FeignException e) {
            throw new BusinessRuleException("Erreur communication catalogue-service : " + e.status());
        }
        if (!offer.active()) {
            throw new BusinessRuleException("L'offre selectionnee n'est pas active");
        }

        // professionalId toujours repris de l'offre (catalogue-service), jamais fourni par le client
        Booking booking = Booking.builder()
                .clientId(req.clientId())
                .offerId(offer.id())
                .professionalId(offer.professionalId())
                .offerTitle(offer.title())
                .slotId(req.slotId())
                .scheduledAt(req.scheduledAt() != null ? req.scheduledAt() : LocalDateTime.now().plusDays(1))
                .address(req.address())
                .notes(req.notes())
                .amount(offer.price())
                .status(BookingStatus.PENDING)
                .paid(false)
                .build();

        booking = bookingRepository.save(booking);

        if (req.slotId() != null && !req.slotId().isBlank()) {
            try {
                availabilityClient.blockSlot(req.slotId(), booking.getId());
            } catch (FeignException.NotFound e) {
                throw new NotFoundException("Creneau introuvable dans availability-service : " + req.slotId());
            } catch (FeignException.Conflict e) {
                throw new ConflictException("Creneau deja reserve : " + req.slotId());
            } catch (FeignException e) {
                throw new BusinessRuleException("Erreur blocage creneau availability-service : " + e.status());
            }
        }

        recordHistory(booking, null, BookingStatus.PENDING, req.clientId(), "Création de la réservation");
        publish("booking.created", booking);
        return BookingResponse.from(booking);
    }

    public List<BookingResponse> list(String clientId, UUID professionalId, BookingStatus status) {
        List<Booking> items;
        if (clientId != null && !clientId.isBlank()) items = bookingRepository.findByClientIdOrderByCreatedAtDesc(clientId);
        else if (professionalId != null) items = bookingRepository.findByProfessionalIdOrderByCreatedAtDesc(professionalId);
        else if (status != null) items = bookingRepository.findByStatusOrderByCreatedAtDesc(status);
        else items = bookingRepository.findAll();
        return items.stream().map(BookingResponse::from).toList();
    }

    public BookingResponse get(UUID id) { return BookingResponse.from(find(id)); }

    public Booking findEntity(UUID id) { return find(id); }

    public List<StatusHistoryResponse> history(UUID id) {
        find(id);
        return historyRepository.findByBookingIdOrderByChangedAtAsc(id).stream().map(StatusHistoryResponse::from).toList();
    }

    @Transactional
    public BookingResponse accept(UUID id, StatusChangeRequest req) {
        Booking b = find(id);
        if (b.getStatus() != BookingStatus.PENDING) {
            throw new BusinessRuleException("Seule une réservation PENDING peut être acceptée (état actuel: " + b.getStatus() + ")");
        }
        BookingStatus old = b.getStatus();
        b.setStatus(BookingStatus.ACCEPTED);
        b = bookingRepository.save(b);
        recordHistory(b, old, BookingStatus.ACCEPTED, actor(req, "artisan"), reason(req, "Réservation acceptée par l'artisan"));
        publish("booking.accepted", b);
        return BookingResponse.from(b);
    }

    @Transactional
    public BookingResponse complete(UUID id, StatusChangeRequest req) {
        Booking b = find(id);
        if (b.getStatus() != BookingStatus.ACCEPTED) {
            throw new BusinessRuleException("Seule une réservation ACCEPTED peut être terminée (état actuel: " + b.getStatus() + ")");
        }
        BookingStatus old = b.getStatus();
        b.setStatus(BookingStatus.COMPLETED);
        b = bookingRepository.save(b);
        recordHistory(b, old, BookingStatus.COMPLETED, actor(req, "artisan"), reason(req, "Intervention terminée"));
        publish("booking.completed", b);
        return BookingResponse.from(b);
    }

    @Transactional
    public BookingResponse cancel(UUID id, StatusChangeRequest req) {
        Booking b = find(id);
        if (b.getStatus() == BookingStatus.COMPLETED || b.getStatus() == BookingStatus.CANCELLED) {
            throw new BusinessRuleException("Impossible d'annuler une réservation en état " + b.getStatus());
        }
        BookingStatus old = b.getStatus();
        b.setStatus(BookingStatus.CANCELLED);
        b = bookingRepository.save(b);
        // Liberation du creneau : asynchrone via RabbitMQ. L'evenement booking.cancelled (avec slotId) est consomme
        // par availability-service (SlotReleaseEventListener, file fixigo.slots.queue) qui remet available=true et bookingId=null.
        recordHistory(b, old, BookingStatus.CANCELLED, actor(req, "client"), reason(req, "Réservation annulée"));
        publish("booking.cancelled", b);
        return BookingResponse.from(b);
    }

    @Transactional
    public BookingResponse markPaid(UUID id) {
        Booking b = find(id);
        b.setPaid(true);
        return BookingResponse.from(bookingRepository.save(b));
    }

    private void publish(String rk, Booking b) {
        try {
            // professionalId + offerTitle inclus pour que availability-service notifie aussi l'artisan concerne
            String payload = String.format("{\"event\":\"%s\",\"bookingId\":\"%s\",\"clientId\":\"%s\",\"professionalId\":\"%s\",\"offerTitle\":\"%s\",\"amount\":%s,\"slotId\":\"%s\"}",
                    rk, b.getId(), b.getClientId(), b.getProfessionalId(), esc(b.getOfferTitle()), b.getAmount(), b.getSlotId() == null ? "" : b.getSlotId());
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, rk, payload);
        } catch (Exception ex) {
            log.warn("RabbitMQ {} publish skipped: {}", rk, ex.getMessage());
        }
    }

    private String esc(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private Booking find(UUID id) {
        return bookingRepository.findById(id).orElseThrow(() -> new NotFoundException("Réservation introuvable : " + id));
    }

    private void recordHistory(Booking b, BookingStatus oldS, BookingStatus newS, String by, String reason) {
        historyRepository.save(BookingStatusHistory.builder().booking(b).oldStatus(oldS).newStatus(newS).changedBy(by).reason(reason).build());
    }

    private String actor(StatusChangeRequest req, String fallback) {
        return (req != null && req.changedBy() != null && !req.changedBy().isBlank()) ? req.changedBy() : fallback;
    }

    private String reason(StatusChangeRequest req, String fallback) {
        return (req != null && req.reason() != null && !req.reason().isBlank()) ? req.reason() : fallback;
    }
}
