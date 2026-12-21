package tn.fixigo.reviewservice.clients;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "booking-service")
public interface BookingClient {

    @GetMapping("/api/bookings/{id}")
    BookingDto getBookingById(@PathVariable("id") UUID id);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record BookingDto(UUID id, String clientId, UUID professionalId, String status) {}
}
