package tn.fixigo.reviewservice.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "fixigo.events";
    public static final String REVIEW_BOOKING_QUEUE = "fixigo.review.booking.queue";

    @Bean
    public TopicExchange fixigoExchange() { return new TopicExchange(EXCHANGE, true, false); }

    @Bean
    public Queue reviewBookingQueue() { return new Queue(REVIEW_BOOKING_QUEUE, true); }

    @Bean
    public Binding completedBinding(Queue reviewBookingQueue, TopicExchange fixigoExchange) {
        return BindingBuilder.bind(reviewBookingQueue).to(fixigoExchange).with("booking.completed");
    }
}
