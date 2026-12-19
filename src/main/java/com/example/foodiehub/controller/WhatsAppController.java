package com.example.foodiehub.controller;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.dto.WhatsAppNotificationResponse;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.entity.WhatsAppNotification;
import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.service.OrderService;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.service.WhatsAppNotificationService;

@RestController
@RequestMapping("/api/whatsapp")
public class WhatsAppController {

    @Autowired
    private WhatsAppNotificationService whatsAppNotificationService;

    @Autowired
    private UserService userService;

    @Autowired
    private OrderService orderService;

    // Meta WhatsApp Webhook verification
    @GetMapping("/webhook")
    public ResponseEntity<String> verifyWebhook(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String verifyToken,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        if (whatsAppNotificationService.verifyWebhookToken(mode, verifyToken)
                && challenge != null) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Verification failed");
    }

    // Meta WhatsApp Webhook delivery status updates
    @PostMapping("/webhook")
    public ResponseEntity<String> receiveWebhook(
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature,
            @RequestBody String payload) {
        if (!whatsAppNotificationService.verifySignature(signature, payload)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid signature");
        }
        whatsAppNotificationService.processWebhookPayload(payload);
        return ResponseEntity.ok("EVENT_RECEIVED");
    }

    // Easy one-call opt-in / opt-out and phone setup for logged-in user
    @PutMapping("/opt-in")
    public Map<String, Object> updateOptIn(
            @RequestBody OptInRequest request,
            Authentication authentication) {
        User current = userService.getProfileForUser(authentication.getName());

        UpdateProfileRequest update = new UpdateProfileRequest();
        update.setName(current.getName());
        update.setPhone(
                (request.phone() != null && !request.phone().isBlank())
                        ? request.phone()
                        : current.getPhone());
        update.setWhatsappOptIn(request.optIn());

        User saved = userService.updateProfileForUser(authentication.getName(), update);
        return Map.of(
                "whatsappOptIn", saved.isWhatsappOptIn(),
                "phone", saved.getPhone(),
                "apiConfigured", whatsAppNotificationService.isConfigured());
    }

    // Send a test WhatsApp message to the logged-in user's phone
    @PostMapping("/test")
    public Map<String, Object> sendTestNotification(
            @RequestBody(required = false) TestMessageRequest request,
            Authentication authentication) {
        String customMessage = request != null ? request.message() : null;
        WhatsAppNotificationService.TestSendResult result =
                whatsAppNotificationService.sendTestMessageDetailed(
                        authentication.getName(),
                        customMessage);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", result.status().name());
        body.put("phone", result.phone());
        body.put("apiConfigured", whatsAppNotificationService.isConfigured());
        if (result.error() != null) {
            body.put("error", result.error());
        }
        return body;
    }

    // List logged-in user's WhatsApp notifications
    @GetMapping("/notifications")
    public List<WhatsAppNotificationResponse> getMyNotifications(Authentication authentication) {
        return whatsAppNotificationService.getNotificationsForUser(authentication.getName())
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // List WhatsApp notifications for a specific order (owner check applied)
    @GetMapping("/notifications/order/{orderId}")
    public List<WhatsAppNotificationResponse> getOrderNotifications(
            @PathVariable Long orderId,
            Authentication authentication) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        orderService.getOrderForUser(orderId, authentication.getName(), isAdmin);
        return whatsAppNotificationService.getNotificationsForOrder(orderId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    private WhatsAppNotificationResponse convertToResponse(WhatsAppNotification notification) {
        WhatsAppNotificationResponse response = new WhatsAppNotificationResponse();
        response.setId(notification.getId());
        response.setOrderId(notification.getOrder() != null ? notification.getOrder().getId() : null);
        response.setPhoneNumber(notification.getPhoneNumber());
        response.setMessageContent(notification.getMessageContent());
        response.setNotificationType(notification.getNotificationType());
        response.setDeliveryStatus(notification.getDeliveryStatus());
        response.setMetaMessageId(notification.getMetaMessageId());
        response.setErrorMessage(notification.getErrorMessage());
        response.setCreatedAt(notification.getCreatedAt());
        response.setUpdatedAt(notification.getUpdatedAt());
        return response;
    }

    public record OptInRequest(boolean optIn, String phone) {
    }

    public record TestMessageRequest(String message) {
    }
}
