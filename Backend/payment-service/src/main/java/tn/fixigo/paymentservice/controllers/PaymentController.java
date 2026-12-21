package tn.fixigo.paymentservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.paymentservice.dto.*;
import tn.fixigo.paymentservice.services.PaymentService;
import tn.fixigo.paymentservice.services.RefundService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Paiements simules, historique, remboursements et statistiques")
public class PaymentController {

    private final PaymentService paymentService;
    private final RefundService refundService;

    @PostMapping
    @Operation(summary = "Creer un paiement simule pour une reservation terminee")
    public ResponseEntity<PaymentResponse> create(@Valid @RequestBody PaymentRequest request) {
        PaymentResponse created = paymentService.create(request);
        return ResponseEntity.created(URI.create("/api/payments/" + created.id())).body(created);
    }

    @GetMapping
    @Operation(summary = "Historique des transactions (filtre optionnel clientId)")
    public List<PaymentResponse> history(@RequestParam(required = false) String clientId) {
        return paymentService.history(clientId);
    }

    @GetMapping("/stats")
    @Operation(summary = "Statistiques des revenus")
    public PaymentStatsResponse stats() {
        return paymentService.stats();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter un paiement")
    public PaymentResponse getById(@PathVariable UUID id) {
        return paymentService.getById(id);
    }

    @PostMapping("/{id}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Rembourser un paiement (total si amount absent, partiel sinon)")
    public ResponseEntity<RefundResponse> refund(@PathVariable UUID id, @Valid @RequestBody(required = false) RefundRequest request) {
        RefundResponse r = refundService.refund(id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @GetMapping("/{id}/refunds")
    @Operation(summary = "Lister les remboursements d'un paiement")
    public List<RefundResponse> refunds(@PathVariable UUID id) {
        return refundService.listByPayment(id);
    }
}
