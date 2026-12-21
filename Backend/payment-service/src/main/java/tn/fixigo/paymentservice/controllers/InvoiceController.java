package tn.fixigo.paymentservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.paymentservice.dto.InvoiceResponse;
import tn.fixigo.paymentservice.entities.Invoice;
import tn.fixigo.paymentservice.services.InvoiceService;

import java.util.UUID;

@RestController
@RequestMapping("/api/invoices")
@RequiredArgsConstructor
@Tag(name = "Invoices", description = "Factures generees automatiquement apres paiement")
public class InvoiceController {

    private final InvoiceService invoiceService;

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une facture")
    public InvoiceResponse getById(@PathVariable UUID id) {
        return InvoiceResponse.from(invoiceService.getById(id));
    }

    @GetMapping(value = "/{id}/pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(summary = "Telecharger la facture en PDF")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        Invoice invoice = invoiceService.getById(id);
        byte[] pdf = invoiceService.generatePdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + invoice.getNumber() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
