package tn.fixigo.reviewservice.services;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.fixigo.reviewservice.config.RabbitMQConfig;

import java.util.concurrent.atomic.AtomicInteger;

@Component
@Slf4j
public class BookingCompletedListener {
    private final AtomicInteger completedEvents = new AtomicInteger(0);

    @RabbitListener(queues = RabbitMQConfig.REVIEW_BOOKING_QUEUE)
    public void onBookingCompleted(String payload) {
        int count = completedEvents.incrementAndGet();
        log.info("RabbitMQ review-service received booking.completed (#{}): {}", count, payload);
    }

    public int getCompletedCount() { return completedEvents.get(); }
}
