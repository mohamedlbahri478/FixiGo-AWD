package tn.fixigo.availabilityservice.config;

import org.springframework.amqp.core.*;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {
    public static final String EXCHANGE = "fixigo.events";
    public static final String NOTIF_QUEUE = "fixigo.notifications.queue";
    /** File dediee a la liberation des creneaux lors d'une annulation (booking.cancelled). */
    public static final String SLOTS_QUEUE = "fixigo.slots.queue";

    @Bean
    public TopicExchange fixigoExchange() { return new TopicExchange(EXCHANGE, true, false); }

    @Bean
    public Queue notifQueue() { return new Queue(NOTIF_QUEUE, true); }

    @Bean
    public Binding b1(Queue notifQueue, TopicExchange fixigoExchange) { return BindingBuilder.bind(notifQueue).to(fixigoExchange).with("booking.*"); }

    @Bean

    public Queue slotsQueue() { return new Queue(SLOTS_QUEUE, true); }

    @Bean
    public Binding b3(Queue slotsQueue, TopicExchange fixigoExchange) { return BindingBuilder.bind(slotsQueue).to(fixigoExchange).with("booking.cancelled"); }

    @Bean
    public Binding b2(Queue notifQueue, TopicExchange fixigoExchange) { return BindingBuilder.bind(notifQueue).to(fixigoExchange).with("payment.*"); }
}
