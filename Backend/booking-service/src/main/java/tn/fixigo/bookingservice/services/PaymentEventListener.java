package tn.fixigo.bookingservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.fixigo.bookingservice.config.RabbitMQConfig;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class PaymentEventListener {

    private static final Pattern BOOKING_ID = Pattern.compile("\"bookingId\"\s*:\s*\"([0-9a-fA-F-]{36})\"");
    private final BookingService bookingService;

    @RabbitListener(queues = RabbitMQConfig.BOOKING_PAYMENT_QUEUE)
    public void onPaymentCompleted(String payload) {
        log.info("RabbitMQ received payment.completed: {}", payload);
        Matcher m = BOOKING_ID.matcher(payload);
        if (m.find()) {
            UUID bookingId = UUID.fromString(m.group(1));
            try {
                bookingService.markPaid(bookingId);
                log.info("Booking {} marked as PAID via RabbitMQ event", bookingId);
            } catch (Exception ex) {
                log.warn("Could not mark booking {} paid: {}", bookingId, ex.getMessage());
            }
        }
    }
}
