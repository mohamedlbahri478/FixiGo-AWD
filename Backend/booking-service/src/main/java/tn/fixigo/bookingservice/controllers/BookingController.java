package tn.fixigo.bookingservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.bookingservice.dto.BookingDtos.*;
import tn.fixigo.bookingservice.enums.BookingStatus;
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

    @PostMapping
    @Operation(summary = "Creer une reservation (verifie l'offre via catalogue-service et bloque le creneau si fourni)")
    public ResponseEntity<BookingResponse> create(@Valid @RequestBody CreateBookingRequest req) {
        BookingResponse created = service.create(req);
        return ResponseEntity.created(URI.create("/api/bookings/" + created.id())).body(created);
    }

    @GetMapping
    @Operation(summary = "Lister les reservations (filtres: clientId, professionalId, status)")
    public List<BookingResponse> list(@RequestParam(required = false) String clientId,
                                      @RequestParam(required = false) UUID professionalId,
                                      @RequestParam(required = false) BookingStatus status) {
        return service.list(clientId, professionalId, status);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une reservation par ID (utilise par payment-service et review-service)")
    public BookingResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @GetMapping("/{id}/history")
    @Operation(summary = "Historique des changements de statut d'une reservation")
    public List<StatusHistoryResponse> history(@PathVariable UUID id) {
        return service.history(id);
    }

    @PatchMapping("/{id}/accept")
    @Operation(summary = "Accepter une reservation (PENDING -> ACCEPTED)")
    public BookingResponse accept(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req) {
        return service.accept(id, req);
    }

    @PatchMapping("/{id}/complete")
    @Operation(summary = "Terminer une intervention (ACCEPTED -> COMPLETED)")
    public BookingResponse complete(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req) {
        return service.complete(id, req);
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Annuler une reservation (PENDING/ACCEPTED -> CANCELLED)")
    public BookingResponse cancel(@PathVariable UUID id, @RequestBody(required = false) StatusChangeRequest req) {
        return service.cancel(id, req);
    }

    @PatchMapping("/{id}/mark-paid")
    @Operation(summary = "Marquer la reservation comme payee")
    public BookingResponse markPaid(@PathVariable UUID id) {
        return service.markPaid(id);
    }
}
