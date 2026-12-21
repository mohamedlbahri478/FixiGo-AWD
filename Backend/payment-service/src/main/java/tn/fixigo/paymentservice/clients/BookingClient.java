package tn.fixigo.paymentservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

/**
 * Appel synchrone vers booking-service (OpenFeign, résolu via Eureka).
 * Actif uniquement hors profil "mock" : lancer avec --spring.profiles.active=real
 * quand booking-service est disponible.
 */
@Profile("!mock")
@FeignClient(name = "booking-service")
public interface BookingClient extends BookingLookup {

    @Override
    @GetMapping("/api/bookings/{id}")
    BookingResponse getBookingById(@PathVariable("id") UUID id);
}
