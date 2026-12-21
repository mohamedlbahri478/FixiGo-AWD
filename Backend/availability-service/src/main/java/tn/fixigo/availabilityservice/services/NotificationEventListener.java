package tn.fixigo.availabilityservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.fixigo.availabilityservice.clients.BookingClient;
import tn.fixigo.availabilityservice.config.RabbitMQConfig;
import tn.fixigo.availabilityservice.entities.Notification;
import tn.fixigo.availabilityservice.repositories.NotificationRepository;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Consomme les evenements RabbitMQ (booking.*, payment.*) et cree des notifications lisibles :
 * - pour le client (recipientId = clientId, ex. client1)
 * - pour l'artisan concerne (recipientId = professionalId de la reservation), pour les evenements booking.*
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private static final Pattern EVENT = Pattern.compile("\"event\"\s*:\s*\"([^\"]+)\"");
    private static final Pattern CLIENT = Pattern.compile("\"clientId\"\s*:\s*\"([^\"]+)\"");
    private static final Pattern BOOKING = Pattern.compile("\"bookingId\"\s*:\s*\"([^\"]+)\"");
    private static final Pattern PRO = Pattern.compile("\"professionalId\"\s*:\s*\"([^\"]+)\"");
    private static final Pattern TITLE = Pattern.compile("\"offerTitle\"\s*:\s*\"([^\"]*)\"");
    private static final Pattern AMOUNT = Pattern.compile("\"amount\"\s*:\s*([0-9.]+)");

    private final NotificationRepository repo;
    private final BookingClient bookingClient;

    @RabbitListener(queues = RabbitMQConfig.NOTIF_QUEUE)
    public void onEvent(String payload) {
        log.info("RabbitMQ notification event: {}", payload);
        String ev = extract(EVENT, payload, "fixigo.event");
        String client = extract(CLIENT, payload, "client-demo");
        String bookingId = extract(BOOKING, payload, null);
        String pro = extract(PRO, payload, null);
        String offer = extract(TITLE, payload, null);
        String amount = extract(AMOUNT, payload, null);

        if (bookingId != null && (pro == null || offer == null)) {
            try {
                BookingClient.BookingDto b = bookingClient.getBooking(UUID.fromString(bookingId));
                if (pro == null && b.professionalId() != null) pro = b.professionalId().toString();
                if (offer == null) offer = b.offerTitle();
            } catch (Exception ex) {
                log.warn("Booking lookup skipped for notification: {}", ex.getMessage());
            }
        }
        String ref = bookingId != null ? "#" + bookingId.substring(0, 8) : "";
        String svc = offer != null && !offer.isBlank() ? " \u00ab " + offer + " \u00bb" : "";
        String money = amount != null ? " (" + amount + " DT)" : "";
        String type = ev.toUpperCase().replace(".", "_");

        save(client, type, clientTitle(ev), clientMessage(ev, ref, svc, money));

        if (pro != null && ev.startsWith("booking.")) {
            save(pro, type, artisanTitle(ev), artisanMessage(ev, ref, svc, money, client));
        }
    }

    private void save(String recipient, String type, String title, String message) {
        repo.save(Notification.builder()
                .recipientId(recipient)
                .type(type)
                .title(title)
                .message(message)
                .read(false)
                .createdAt(Instant.now())
                .build());
    }

    static String clientTitle(String ev) {
        return switch (ev) {
            case "booking.created" -> "Reservation creee";
            case "booking.accepted" -> "Reservation acceptee";
            case "booking.completed" -> "Intervention terminee";
            case "booking.cancelled" -> "Reservation annulee";
            case "payment.completed" -> "Paiement confirme";
            case "payment.refunded" -> "Remboursement effectue";
            default -> "Evenement FixiGo : " + ev;
        };
    }

    static String clientMessage(String ev, String ref, String svc, String money) {
        return switch (ev) {
            case "booking.created" -> "Votre reservation " + ref + svc + " a ete enregistree" + money + ".";
            case "booking.accepted" -> "Votre reservation " + ref + svc + " a ete acceptee par l'artisan.";
            case "booking.completed" -> "L'intervention de votre reservation " + ref + svc + " est terminee. Vous pouvez la payer.";
            case "booking.cancelled" -> "Votre reservation " + ref + svc + " a ete annulee.";
            case "payment.completed" -> "Votre paiement pour la reservation " + ref + money + " a ete confirme. Votre facture PDF est disponible.";
            case "payment.refunded" -> "Un remboursement" + money + " a ete effectue pour la reservation " + ref + ".";
            default -> "Mise a jour de votre " + ref + ".";
        };
    }

    static String artisanTitle(String ev) {
        return switch (ev) {
            case "booking.created" -> "Nouvelle demande d'intervention";
            case "booking.accepted" -> "Intervention acceptee";
            case "booking.completed" -> "Intervention terminee";
            case "booking.cancelled" -> "Reservation annulee par le client";
            default -> "Evenement FixiGo : " + ev;
        };
    }

    static String artisanMessage(String ev, String ref, String svc, String money, String client) {
        return switch (ev) {
            case "booking.created" -> "Le client " + client + " a reserve votre service" + svc + " (" + ref + ")" + money + ".";
            case "booking.accepted" -> "Vous avez accepte l'intervention " + ref + svc + " du client " + client + ".";
            case "booking.completed" -> "L'intervention " + ref + svc + " du client " + client + " est terminee" + money + ".";
            case "booking.cancelled" -> "Le client " + client + " a annule la reservation " + ref + svc + ".";
            default -> "Mise a jour de l'intervention " + ref + ".";
        };
    }

    private String extract(Pattern p, String s, String def) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : def;
    }
}
