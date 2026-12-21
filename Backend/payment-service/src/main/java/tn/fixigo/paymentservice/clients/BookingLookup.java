package tn.fixigo.paymentservice.clients;

import java.util.UUID;

public interface BookingLookup {
    BookingResponse getBookingById(UUID id);
}
