package tn.fixigo.bookingservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.bookingservice.dto.BookingDtos.*;
import tn.fixigo.bookingservice.entities.Booking;
import tn.fixigo.bookingservice.enums.BookingStatus;
import tn.fixigo.bookingservice.services.BookingAccess;
import tn.fixigo.bookingservice.services.BookingService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings", description = "Gestion des reservations et suivi de statut")
public class BookingController {

    private final BookingService service;
    private final BookingAccess access;

    @PostMapping
    @Operation(summary = "Creer une reservation (verifie l'offre via catalogue-service et bloque le creneau si fourni)")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest req, Authentication auth) {
        // Un client ne peut creer une reservation que pour lui-meme (clientId = preferred_username du JWT)
        if (!access.hasRole(auth, "ADMIN") && !access.hasRole(auth, "ARTISAN")) {
            String u = access.username(auth);
            if (u != null && !u.equals(req.clientId())) {
                req = new CreateBookingRequest(u, req.offerId(), req.slotId(), req.scheduledAt(), req.address(), req.notes());
            }
        }
        BookingResponse created = service.create(req);
        return ResponseEntity.created(URI.create("/api/bookings/" + created.id())).body(created);
    }

    @GetMapping
    @Operation(summary = "Lister les reservations visibles par l'utilisateur connecte (ADMIN : toutes, filtres clientId/professionalId/status ; ARTISAN : ses interventions uniquement ; CLIENT : ses reservations uniquement)")
    public List<BookingResponse> list(@RequestParam(required = false) String clientId,
                                      @RequestParam(required = false) UUID professionalId,
                                      @RequestParam(required = false) BookingStatus status,
                                      Authentication auth) {
        if (access.hasRole(auth, "ADMIN")) {
            return service.list(clientId, professionalId, status);
        }
        if (access.hasRole(auth, "ARTISAN")) {
            // professionalId fourni par le client HTTP ignore : on utilise celui du profil lie au JWT
            return service.list(null, access.requireProfessionalId(auth), null);
        }
        return service.list(access.username(auth), null, null);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une reservation par ID (utilise par payment-service et review-service)")
    public BookingResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Historique des changements de statut d'une reservation")
    public List<StatusHistoryResponse> history(@PathVariable UUID id, Authentication auth) {
        access.checkCanView(auth, service.findEntity(id));
        return service.history(id);
    }

    @PatchMapping("/{id}/accept")
    @Operation(summary = "Accepter une reservation (PENDING -> ACCEPTED) - artisan proprietaire ou admin")
    public BookingResponse accept(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req, Authentication auth) {
        access.checkArtisanOwner(auth, service.findEntity(id), "accepter");
        return service.accept(id, req);
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Terminer une intervention (ACCEPTED -> COMPLETED) - artisan proprietaire ou admin")
    public BookingResponse complete(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req, Authentication auth) {
        access.checkArtisanOwner(auth, service.findEntity(id), "terminer");
        return service.complete(id, req);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler une reservation (PENDING/ACCEPTED -> CANCELLED) - client proprietaire, artisan concerne ou admin")
    public BookingResponse cancel(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req, Authentication auth) {
        access.checkCanCancel(auth, service.findEntity(id));
        return service.cancel(id, req);
    }

    @PatchMapping("/{id}/mark-paid")
    @Operation(summary = "Marquer la reservation comme payee")
    public BookingResponse markPaid(@PathVariable UUID id) {
        return service.markPaid(id);
    }
}
