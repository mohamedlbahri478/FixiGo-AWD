package tn.fixigo.paymentservice.services;

import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.fixigo.paymentservice.entities.Invoice;
import tn.fixigo.paymentservice.entities.Payment;
import tn.fixigo.paymentservice.exceptions.ApiExceptions.ResourceNotFoundException;
import tn.fixigo.paymentservice.repositories.InvoiceRepository;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;

    @Transactional
    public Invoice generateFor(Payment payment) {
        String number = "INV-" + payment.getCreatedAt().getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Invoice invoice = Invoice.builder()
                .number(number)
                .total(payment.getAmount())
                .payment(payment)
                .build();
        invoice = invoiceRepository.save(invoice);
        payment.setInvoice(invoice);
        return invoice;
    }

    @Transactional(readOnly = true)
    public Invoice getById(UUID id) {
        return invoiceRepository.findByIdWithPayment(id)
                .orElseThrow(() -> new ResourceNotFoundException("Facture introuvable : " + id));
    }

    @Transactional(readOnly = true)
    public byte[] generatePdf(UUID id) {
        Invoice invoice = getById(id);
        Payment p = invoice.getPayment();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 50, 50, 50, 50);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, new Color(15, 32, 66));
        Font accent = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, new Color(0, 168, 168));
        Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);
        Font normal = FontFactory.getFont(FontFactory.HELVETICA, 11);

        doc.add(new Paragraph("FixiGo", title));
        doc.add(new Paragraph("Facture - Paiement simule", accent));
        doc.add(new Paragraph(" "));

        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        addRow(table, "Numero de facture", invoice.getNumber(), bold, normal);
        addRow(table, "Date d'emission", invoice.getIssuedAt().format(fmt), bold, normal);
        addRow(table, "Paiement", p.getId().toString(), bold, normal);
        addRow(table, "Reservation", p.getBookingId().toString(), bold, normal);
        addRow(table, "Client", p.getClientId() == null ? "-" : p.getClientId(), bold, normal);
        addRow(table, "Moyen de paiement", p.getPaymentMethod().name(), bold, normal);
        addRow(table, "Statut du paiement", p.getStatus().name(), bold, normal);
        addRow(table, "Total", invoice.getTotal().toPlainString() + " DT", bold, bold);
        doc.add(table);

        doc.add(new Paragraph(" "));
        doc.add(new Paragraph("Document genere automatiquement par payment-service - FixiGo (paiement simule, usage academique).", normal));
        doc.close();
        return out.toByteArray();
    }

    private void addRow(PdfPTable table, String label, String value, Font lf, Font vf) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, lf));
        PdfPCell c2 = new PdfPCell(new Phrase(value, vf));
        c1.setPadding(6);
        c2.setPadding(6);
        table.addCell(c1);
        table.addCell(c2);
    }
}
