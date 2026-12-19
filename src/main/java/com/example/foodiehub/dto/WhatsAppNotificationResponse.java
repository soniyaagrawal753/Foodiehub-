package com.example.foodiehub.dto;

import java.time.LocalDateTime;

import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.enums.WhatsAppNotificationType;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class WhatsAppNotificationResponse {

    private Long id;
    private Long orderId;
    private String phoneNumber;
    private String messageContent;
    private WhatsAppNotificationType notificationType;
    private WhatsAppDeliveryStatus deliveryStatus;
    private String metaMessageId;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
