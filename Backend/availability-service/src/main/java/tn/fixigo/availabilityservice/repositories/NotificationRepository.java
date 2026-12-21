package tn.fixigo.availabilityservice.repositories;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.fixigo.availabilityservice.entities.Notification;

import java.util.List;

public interface NotificationRepository extends MongoRepository<Notification, String> {
    List<Notification> findByRecipientIdOrderByCreatedAtDesc(String recipientId);
    List<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDesc(String recipientId);
}
