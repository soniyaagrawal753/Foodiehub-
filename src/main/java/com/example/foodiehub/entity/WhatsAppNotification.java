package com.example.foodiehub.entity;

import java.time.LocalDateTime;

import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.enums.WhatsAppNotificationType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
        name = "whatsapp_notifications",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_whatsapp_order_notification",
                columnNames = {"order_id", "notification_type"}))
@Getter
@Setter
@NoArgsConstructor
public class WhatsAppNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "customer_id")
    private User customer;

    @ManyToOne
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false)
    private String phoneNumber;

    @Column(length = 2000)
    private String messageContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false)
    private WhatsAppNotificationType notificationType;

    private String metaMessageId;

    @Column(length = 1000)
    private String errorMessage;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WhatsAppDeliveryStatus deliveryStatus;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
