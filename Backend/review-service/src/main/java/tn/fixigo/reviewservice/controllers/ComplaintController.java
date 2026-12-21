package tn.fixigo.reviewservice.controllers;

import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.reviewservice.clients.BookingClient;
import tn.fixigo.reviewservice.dto.ReviewDtos.*;
import tn.fixigo.reviewservice.entities.Complaint;
import tn.fixigo.reviewservice.enums.ComplaintStatus;
import tn.fixigo.reviewservice.exceptions.GlobalExceptionHandler.*;
import tn.fixigo.reviewservice.repositories.ComplaintRepository;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/complaints")
@RequiredArgsConstructor
@Tag(name = "Complaints", description = "Reclamations clients et suivi administratif")
public class ComplaintController {

    private final ComplaintRepository repo;
    private final BookingClient bookingClient;

    @PostMapping
    @Operation(summary = "Creer une reclamation liee a une reservation existante")
    public ResponseEntity<ComplaintResponse> create(@Valid @RequestBody CreateComplaintRequest req) {
        BookingClient.BookingDto booking;
        try {
            booking = bookingClient.getBookingById(req.bookingId());
        } catch (FeignException.NotFound e) {
            throw new NotFoundException("Reservation introuvable : " + req.bookingId());
        } catch (FeignException e) {
            throw new BusinessRuleException("Erreur communication booking-service : " + e.status());
        }
        Complaint c = Complaint.builder()
                .bookingId(req.bookingId())
                .clientId(req.clientId() != null && !req.clientId().isBlank() ? req.clientId() : booking.clientId())
                .subject(req.subject())
                .description(req.description())
                .status(ComplaintStatus.OPEN)
                .build();
        c = repo.save(c);
        return ResponseEntity.created(URI.create("/api/complaints/" + c.getId())).body(ComplaintResponse.from(c));
    }

    @GetMapping
    public List<ComplaintResponse> list(@RequestParam(required = false) ComplaintStatus status,
                                        @RequestParam(required = false) String clientId) {
        List<Complaint> list;
        if (status != null) list = repo.findByStatusOrderByCreatedAtDesc(status);
        else if (clientId != null && !clientId.isBlank()) list = repo.findByClientIdOrderByCreatedAtDesc(clientId);
        else list = repo.findAll();
        return list.stream().map(ComplaintResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ComplaintResponse get(@PathVariable UUID id) {
        return ComplaintResponse.from(repo.findById(id).orElseThrow(() -> new NotFoundException("Reclamation introuvable : " + id)));
    }

    @PatchMapping("/{id}/status")
    public ComplaintResponse updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateComplaintStatusRequest req) {
        Complaint c = repo.findById(id).orElseThrow(() -> new NotFoundException("Reclamation introuvable : " + id));
        c.setStatus(req.status());
        if (req.resolutionNote() != null) c.setResolutionNote(req.resolutionNote());
        return ComplaintResponse.from(repo.save(c));
    }
}
