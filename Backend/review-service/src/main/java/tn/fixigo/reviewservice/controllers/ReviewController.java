package tn.fixigo.reviewservice.controllers;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.reviewservice.clients.BookingClient;
import tn.fixigo.reviewservice.dto.ReviewDtos.*;
import tn.fixigo.reviewservice.entities.Review;
import tn.fixigo.reviewservice.exceptions.GlobalExceptionHandler.*;
import tn.fixigo.reviewservice.repositories.ReviewRepository;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Avis et notes clients apres intervention terminee")
public class ReviewController {

    private final ReviewRepository repo;
    private final BookingClient bookingClient;

    @PostMapping
    @Operation(summary = "Deposer un avis (verifie via booking-service que la reservation est COMPLETED)")
    public ResponseEntity<ReviewResponse> create(@Valid @RequestBody CreateReviewRequest req) {
        if (repo.existsByBookingId(req.bookingId())) {
            throw new ConflictException("Un avis existe deja pour cette reservation : " + req.bookingId());
        }
        BookingClient.BookingDto booking;
        try {
            booking = bookingClient.getBookingById(req.bookingId());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Reservation introuvable : " + req.bookingId());
        } catch (FeignException e) {
            throw new BusinessRuleException("Erreur communication booking-service : " + e.status());
        }
        if (!"COMPLETED".equalsIgnoreCase(booking.status())) {
            throw new BusinessRuleException("Impossible de noter une intervention non terminee (statut: " + booking.status() + ")");
        }
        Review r = Review.builder()
                .bookingId(req.bookingId())
                .clientId(req.clientId() != null && !req.clientId().isBlank() ? req.clientId() : booking.clientId())
                .professionalId(booking.professionalId())
                .rating(req.rating())
                .comment(req.comment())
                .build();
        r = repo.save(r);
        return ResponseEntity.created(URI.create("/api/reviews/" + r.getId())).body(ReviewResponse.from(r));
    }

    @GetMapping
    public List<ReviewResponse> list(@RequestParam(required = false) UUID professionalId,
                                     @RequestParam(required = false) String clientId,
                                     @RequestParam(required = false) UUID bookingId) {
        List<Review> list;
        if (bookingId != null) list = repo.findByBookingId(bookingId);
        else if (professionalId != null) list = repo.findByProfessionalIdOrderByCreatedAtDesc(professionalId);
        else if (clientId != null && !clientId.isBlank()) list = repo.findByClientIdOrderByCreatedAtDesc(clientId);
        else list = repo.findAll();
        return list.stream().map(ReviewResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ReviewResponse get(@PathVariable UUID id) {
        return ReviewResponse.from(repo.findById(id).orElseThrow(() -> new NotFoundException("Avis introuvable : " + id)));
    }

    @GetMapping("/professional/{professionalId}/summary")
    public RatingSummary summary(@PathVariable UUID professionalId) {
        List<Review> list = repo.findByProfessionalIdOrderByCreatedAtDesc(professionalId);
        double avg = list.stream().mapToInt(Review::getRating).average().orElse(0.0);
        return new RatingSummary(professionalId, list.size(), Math.round(avg * 100.0) / 100.0);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        Review r = repo.findById(id).orElseThrow(() -> new NotFoundException("Avis introuvable : " + id));
        repo.delete(r);
    }
}
