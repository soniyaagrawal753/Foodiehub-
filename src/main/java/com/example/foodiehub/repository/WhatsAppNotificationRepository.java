package com.example.foodiehub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.foodiehub.entity.WhatsAppNotification;
import com.example.foodiehub.enums.WhatsAppNotificationType;

public interface WhatsAppNotificationRepository
        extends JpaRepository<WhatsAppNotification, Long> {

    Optional<WhatsAppNotification> findByOrderIdAndNotificationType(
            Long orderId,
            WhatsAppNotificationType notificationType);

    Optional<WhatsAppNotification> findByMetaMessageId(String metaMessageId);

    List<WhatsAppNotification> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<WhatsAppNotification> findByOrderIdOrderByCreatedAtDesc(Long orderId);
}
