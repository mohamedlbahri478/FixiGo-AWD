package tn.fixigo.availabilityservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.fixigo.availabilityservice.entities.AvailabilitySlot;
import tn.fixigo.availabilityservice.exceptions.GlobalExceptionHandler.*;
import tn.fixigo.availabilityservice.repositories.AvailabilitySlotRepository;

import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@RestController
@RequestMapping("/api/slots")
@RequiredArgsConstructor
@Tag(name = "Availability Slots", description = "Calendrier des creneaux artisans et blocage (MongoDB)")
public class SlotController {

    private final AvailabilitySlotRepository repo;

    public record CreateSlotRequest(@NotBlank String professionalId, @NotNull LocalDate date, @NotNull LocalTime startTime, @NotNull LocalTime endTime) {}

    @PostMapping
    public ResponseEntity<AvailabilitySlot> create(@Valid @RequestBody CreateSlotRequest r) {
        AvailabilitySlot s = AvailabilitySlot.builder()
                .professionalId(r.professionalId()).date(r.date()).startTime(r.startTime()).endTime(r.endTime())
                .available(true).createdAt(Instant.now()).build();
        s = repo.save(s);
        return ResponseEntity.created(URI.create("/api/slots/" + s.getId())).body(s);
    }

    @GetMapping
    public List<AvailabilitySlot> list(@RequestParam(required = false) String professionalId,
                                       @RequestParam(required = false) LocalDate date,
                                       @RequestParam(required = false, defaultValue = "false") boolean availableOnly) {
        List<AvailabilitySlot> items;
        if (professionalId != null && !professionalId.isBlank() && date != null) items = repo.findByProfessionalIdAndDate(professionalId, date);
        else if (professionalId != null && !professionalId.isBlank()) items = repo.findByProfessionalId(professionalId);
        else if (availableOnly) items = repo.findByAvailableTrue();
        else items = repo.findAll();
        if (availableOnly) items = items.stream().filter(AvailabilitySlot::isAvailable).toList();
        return items;
    }

    @GetMapping("/{id}")
    public AvailabilitySlot get(@PathVariable String id) {
        return repo.findById(id).orElseThrow(() -> new NotFoundException("Creneau introuvable : " + id));
    }

    @RequestMapping(value = "/{id}/block", method = {RequestMethod.PATCH, RequestMethod.POST})
    @Operation(summary = "Bloquer un creneau pour une reservation (appele par booking-service via Feign)")
    public AvailabilitySlot block(@PathVariable String id, @RequestParam String bookingId) {
        AvailabilitySlot s = repo.findById(id).orElseThrow(() -> new NotFoundException("Creneau introuvable : " + id));
        if (!s.isAvailable()) {
            throw new ConflictException("Creneau deja bloque par la reservation " + s.getBookingId());
        }
        s.setAvailable(false);
        s.setBookingId(bookingId);
        return repo.save(s);
    }

    @RequestMapping(value = "/{id}/release", method = {RequestMethod.PATCH, RequestMethod.POST})
    @Operation(summary = "Liberer un creneau annule")
    public AvailabilitySlot release(@PathVariable String id) {
        AvailabilitySlot s = repo.findById(id).orElseThrow(() -> new NotFoundException("Creneau introuvable : " + id));
        s.setAvailable(true);
        s.setBookingId(null);
        return repo.save(s);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        AvailabilitySlot s = repo.findById(id).orElseThrow(() -> new NotFoundException("Creneau introuvable : " + id));
        repo.delete(s);
    }
}
