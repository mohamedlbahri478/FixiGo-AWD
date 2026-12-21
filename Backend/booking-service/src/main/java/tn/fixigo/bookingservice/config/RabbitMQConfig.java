package tn.fixigo.bookingservice.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "fixigo.events";
    public static final String BOOKING_PAYMENT_QUEUE = "fixigo.booking.payment.queue";

    @Bean
    public TopicExchange fixigoExchange() { return new TopicExchange(EXCHANGE, true, false); }

    @Bean
    public Queue bookingPaymentQueue() { return new Queue(BOOKING_PAYMENT_QUEUE, true); }

    @Bean
    public Binding paymentCompletedBinding(Queue bookingPaymentQueue, TopicExchange fixigoExchange) {
        return BindingBuilder.bind(bookingPaymentQueue).to(fixigoExchange).with("payment.completed");
    }
}
