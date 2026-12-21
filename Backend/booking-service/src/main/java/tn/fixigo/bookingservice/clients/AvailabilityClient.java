package tn.fixigo.bookingservice.clients;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;
import java.util.UUID;

@FeignClient(name = "availability-service")
public interface AvailabilityClient {

    @PatchMapping("/api/slots/{id}/block")
    Map<String, Object> blockSlot(@PathVariable("id") String id, @RequestParam("bookingId") UUID bookingId);

    @PatchMapping("/api/slots/{id}/release")
    Map<String, Object> releaseSlot(@PathVariable("id") String id);
}
