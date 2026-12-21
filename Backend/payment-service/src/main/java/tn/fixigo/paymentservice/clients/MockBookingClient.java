package tn.fixigo.paymentservice.clients;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Réservation fictive utilisée tant que booking-service n'existe pas (profil mock, actif par défaut).
 * Toute réservation demandée est considérée comme terminée (COMPLETED) avec un montant de 100 DT.
 */
@Profile("mock")
@Component
public class MockBookingClient implements BookingLookup {

    private final BigDecimal amount;

    public MockBookingClient(@Value("${fixigo.booking.mock.amount:100.00}") BigDecimal amount) {
        this.amount = amount;
    }

    @Override
    public BookingResponse getBookingById(UUID id) {
        return new BookingResponse(id, "client-demo", null, "COMPLETED", amount, null);
    }
}
