package tn.fixigo.availabilityservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.fixigo.availabilityservice.config.RabbitMQConfig;
import tn.fixigo.availabilityservice.entities.AvailabilitySlot;
import tn.fixigo.availabilityservice.repositories.AvailabilitySlotRepository;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Libération automatique du créneau lors d'une annulation, via RabbitMQ.
 * Consomme l'événement booking.cancelled (file fixigo.slots.queue) et remet le créneau
 * de la réservation à available=true avec bookingId=null.
 * Recherche par bookingId, puis par slotId si l'événement le contient.
 * Idempotent : si booking-service a déjà libéré le créneau par l'appel Feign synchrone, rien ne change.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SlotReleaseEventListener {

    private static final Pattern EVENT = Pattern.compile("\"event\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern BOOKING = Pattern.compile("\"bookingId\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern SLOT = Pattern.compile("\"slotId\"\\s*:\\s*\"([^\"]+)\"");

    private final AvailabilitySlotRepository repo;

    @RabbitListener(queues = RabbitMQConfig.SLOTS_QUEUE)
    public void onBookingCancelled(String payload) {
        String ev = extract(EVENT, payload);
        if (!"booking.cancelled".equals(ev)) return;
        String bookingId = extract(BOOKING, payload);
        String slotId = extract(SLOT, payload);

        Map<String, AvailabilitySlot> toRelease = new LinkedHashMap<>();
        if (bookingId != null) {
            for (AvailabilitySlot s : repo.findByBookingId(bookingId)) toRelease.put(s.getId(), s);
        }
        if (slotId != null) {
            repo.findById(slotId)
                    .filter(s -> s.getBookingId() == null || s.getBookingId().equals(bookingId))
                    .ifPresent(s -> toRelease.put(s.getId(), s));
        }
        int released = 0;
        for (AvailabilitySlot s : toRelease.values()) {
            if (s.isAvailable() && s.getBookingId() == null) continue;
            s.setAvailable(true);
            s.setBookingId(null);
            repo.save(s);
            released++;
        }
        log.info("RabbitMQ booking.cancelled : réservation {} -> {} créneau(x) libéré(s) (available=true, bookingId=null)", bookingId, released);
    }

    private String extract(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : null;
    }
}