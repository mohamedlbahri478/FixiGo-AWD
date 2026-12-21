package tn.fixigo.availabilityservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.fixigo.availabilityservice.config.RabbitMQConfig;
import tn.fixigo.availabilityservice.entities.Notification;
import tn.fixigo.availabilityservice.repositories.NotificationRepository;

import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class NotificationEventListener {

    private static final Pattern EVENT = Pattern.compile("\"event\"\s*:\s*\"([^\"]+)\"");
    private static final Pattern CLIENT = Pattern.compile("\"clientId\"\s*:\s*\"([^\"]+)\"");
    private final NotificationRepository repo;

    @RabbitListener(queues = RabbitMQConfig.NOTIF_QUEUE)
    public void onEvent(String payload) {
        log.info("RabbitMQ notification event: {}", payload);
        String ev = extract(EVENT, payload, "fixigo.event");
        String client = extract(CLIENT, payload, "client-demo");
        repo.save(Notification.builder()
                .recipientId(client)
                .type(ev.toUpperCase().replace(".", "_"))
                .title("Evenement FixiGo : " + ev)
                .message(payload)
                .read(false)
                .createdAt(Instant.now())
                .build());
    }

    private String extract(Pattern p, String s, String def) {
        Matcher m = p.matcher(s);
        return m.find() ? m.group(1) : def;
    }
}
