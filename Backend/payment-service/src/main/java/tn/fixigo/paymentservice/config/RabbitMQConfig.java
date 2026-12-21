package tn.fixigo.paymentservice.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "fixigo.events";
    public static final String RK_PAYMENT_COMPLETED = "payment.completed";
    public static final String RK_PAYMENT_REFUNDED = "payment.refunded";

    @Bean
    public TopicExchange fixigoExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }
}
