package com.example.foodiehub.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.entity.WhatsAppNotification;
import com.example.foodiehub.enums.OrderStatus;
import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.enums.WhatsAppNotificationType;
import com.example.foodiehub.repository.UserRepository;
import com.example.foodiehub.repository.WhatsAppNotificationRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

@Service
public class WhatsAppNotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(WhatsAppNotificationService.class);

    private static final HttpClient HTTP_CLIENT =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();

    @Autowired
    private WhatsAppNotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${whatsapp.access-token:}")
    private String accessToken;

    @Value("${whatsapp.phone-number-id:}")
    private String phoneNumberId;

    @Value("${whatsapp.business-account-id:}")
    private String businessAccountId;

    @Value("${whatsapp.api-version:v22.0}")
    private String apiVersion;

    @Value("${whatsapp.template-name:foodiehub_order_update}")
    private String templateName;

    @Value("${whatsapp.template-language:en_US}")
    private String templateLanguage;

    @Value("${whatsapp.verify-token:}")
    private String verifyToken;

    @Value("${whatsapp.app-secret:}")
    private String appSecret;

    @Value("${whatsapp.use-template:false}")
    private boolean useTemplate;

    @Value("${whatsapp.default-country-code:91}")
    private String defaultCountryCode;

    private volatile String cachedSenderDigits;
    private volatile String cachedSenderDisplay;


    // ==========================================
    // ORDER NOTIFICATION METHODS
    // ==========================================

    public void notifyOrderPlaced(Order order) {
        sendOrderNotification(
                order,
                WhatsAppNotificationType.ORDER_PLACED,
                null
        );
    }

    public void notifyPaymentSuccessful(Order order) {
        if (order == null || order.getId() == null) {
            return;
        }
        String ref = order.getPaymentId() != null ? order.getPaymentId() : "ONLINE";
        String customText = String.format(
                "FoodieHub Payment Confirmed: ₹%.2f received for Order #%d (Ref: %s).",
                order.getTotalAmount(),
                order.getId(),
                ref);
        sendOrderNotification(
                order,
                WhatsAppNotificationType.PAYMENT_SUCCESSFUL,
                customText
        );
    }

    public void notifyOrderStatusChanged(Order order) {

        if (order == null || order.getStatus() == null) {
            return;
        }

        WhatsAppNotificationType type =
                mapStatusToNotificationType(order.getStatus());

        if (type != null) {
            sendOrderNotification(order, type, null);
        }
    }


    // ==========================================
    // CONFIGURATION
    // ==========================================

    public boolean isConfigured() {

        return safeTrim(accessToken).length() > 0
                && safeTrim(phoneNumberId).length() > 0;
    }

    public String getSenderDisplayNumber() {
        refreshSenderMetadata();
        return cachedSenderDisplay;
    }

    public String getWhatsAppActivateUrl() {
        refreshSenderMetadata();
        if (cachedSenderDigits == null || cachedSenderDigits.isEmpty()) {
            return null;
        }
        return "https://wa.me/" + cachedSenderDigits + "?text=Hi";
    }

    private void refreshSenderMetadata() {
        if (cachedSenderDigits != null || !isConfigured()) {
            return;
        }
        try {
            String url = String.format(
                    "https://graph.facebook.com/%s/%s?fields=display_phone_number",
                    safeTrim(apiVersion),
                    safeTrim(phoneNumberId)
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + safeTrim(accessToken))
                    .GET()
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode node = objectMapper.readTree(response.body());
                String display = node.path("display_phone_number").asText("").trim();
                String digits = display.replaceAll("[^0-9]", "");
                if (!digits.isEmpty()) {
                    cachedSenderDisplay = display;
                    cachedSenderDigits = digits;
                }
            }
        } catch (Exception ignored) {
        }
    }

    private String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }


    // ==========================================
    // WEBHOOK VERIFICATION
    // ==========================================

    public boolean verifyWebhookToken(String mode, String token) {

        return "subscribe".equals(mode)
                && verifyToken != null
                && !verifyToken.isBlank()
                && verifyToken.equals(token);
    }

    public boolean verifySignature(
            String signatureHeader,
            String rawPayload) {

        if (appSecret == null || appSecret.isBlank()) {
            return false;
        }

        if (signatureHeader == null
                || !signatureHeader.startsWith("sha256=")) {
            return false;
        }

        try {

            Mac mac = Mac.getInstance("HmacSHA256");

            mac.init(
                    new SecretKeySpec(
                            appSecret.getBytes(StandardCharsets.UTF_8),
                            "HmacSHA256"
                    )
            );

            byte[] digest = mac.doFinal(
                    rawPayload.getBytes(StandardCharsets.UTF_8)
            );

            String expected =
                    "sha256=" + HexFormat.of().formatHex(digest);

            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.UTF_8),
                    signatureHeader.getBytes(StandardCharsets.UTF_8)
            );

        } catch (Exception ex) {

            return false;
        }
    }


    // ==========================================
    // PROCESS WHATSAPP WEBHOOK
    // ==========================================

    public void processWebhookPayload(String rawPayload) {

        try {

            JsonNode root = objectMapper.readTree(rawPayload);

            JsonNode entries = root.path("entry");

            if (!entries.isArray()) {
                return;
            }

            for (JsonNode entry : entries) {

                for (JsonNode change : entry.path("changes")) {

                    JsonNode statuses =
                            change.path("value").path("statuses");

                    if (!statuses.isArray()) {
                        continue;
                    }

                    for (JsonNode statusNode : statuses) {

                        String messageId =
                                statusNode.path("id").asText("");

                        String statusValue =
                                statusNode.path("status")
                                        .asText("")
                                        .toUpperCase();

                        if (messageId.isBlank()
                                || statusValue.isBlank()) {
                            continue;
                        }

                        notificationRepository
                                .findByMetaMessageId(messageId)
                                .ifPresent(notification -> {

                                    WhatsAppDeliveryStatus mapped =
                                            mapDeliveryStatus(statusValue);

                                    if (mapped != null) {

                                        notification.setDeliveryStatus(mapped);
                                        if (mapped == WhatsAppDeliveryStatus.FAILED) {
                                            JsonNode errors = statusNode.path("errors");
                                            if (errors.isArray() && errors.size() > 0) {
                                                JsonNode firstErr = errors.get(0);
                                                String code = firstErr.path("code").asText("");
                                                String title = firstErr.path("title").asText("");
                                                String details = firstErr.path("error_data").path("details").asText("");
                                                notification.setErrorMessage(truncateError(
                                                        ("Meta #" + code + " " + title + " " + details).trim()));
                                            }
                                        } else if (mapped == WhatsAppDeliveryStatus.DELIVERED
                                                || mapped == WhatsAppDeliveryStatus.READ) {
                                            notification.setErrorMessage(null);
                                        }

                                        notification.setUpdatedAt(
                                                LocalDateTime.now()
                                        );

                                        notificationRepository.save(notification);
                                    }
                                });
                    }
                }
            }

        } catch (Exception ex) {

            log.error("Error processing WhatsApp webhook", ex);
        }
    }


    // ==========================================
    // GET CUSTOMER NOTIFICATIONS
    // ==========================================

    public List<WhatsAppNotification> getNotificationsForUser(
            String email) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new NotFoundException("User not found");
        }

        return notificationRepository
                .findByCustomerIdOrderByCreatedAtDesc(user.getId());
    }


    // ==========================================
    // GET ORDER NOTIFICATIONS
    // ==========================================

    public List<WhatsAppNotification> getNotificationsForOrder(
            Long orderId) {

        return notificationRepository
                .findByOrderIdOrderByCreatedAtDesc(orderId);
    }


    // ==========================================
    // TEST WHATSAPP MESSAGE
    // ==========================================

    public WhatsAppDeliveryStatus sendTestMessage(
            String email,
            String customMessage) {

        return sendTestMessageDetailed(
                email,
                customMessage
        ).status();
    }

    public TestSendResult sendTestMessageDetailed(
            String email,
            String customMessage) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new NotFoundException("User not found");
        }

        String normalizedPhone = normalizePhone(user.getPhone());

        if (normalizedPhone.isEmpty()) {
            throw new RuntimeException("Valid phone number is required");
        }

        if (!isConfigured()) {

            return new TestSendResult(
                    WhatsAppDeliveryStatus.SKIPPED,
                    normalizedPhone,
                    "WHATSAPP_ACCESS_TOKEN or WHATSAPP_PHONE_NUMBER_ID is not configured"
            );
        }

        String text =
                (customMessage != null && !customMessage.isBlank())
                        ? customMessage.trim()
                        : "Hi " + user.getName()
                                + "! Your FoodieHub WhatsApp order updates are active.";

        try {

            SendAttempt attempt = sendWithTemplateFallback(
                    normalizedPhone,
                    text,
                    user.getName(),
                    "1001",
                    "CONFIRMED"
            );
            HttpResponse<String> response = attempt.response();

            if (response.statusCode() >= 200
                    && response.statusCode() < 300) {

                return new TestSendResult(
                        WhatsAppDeliveryStatus.SENT,
                        normalizedPhone,
                        attempt.warning()
                );
            }

            log.warn(
                    "WhatsApp test send failed ({}): {}",
                    response.statusCode(),
                    response.body()
            );

            return new TestSendResult(
                    WhatsAppDeliveryStatus.FAILED,
                    normalizedPhone,
                    formatMetaApiError(response.statusCode(), response.body())
            );

        } catch (Exception ex) {

            log.error("WhatsApp test send error", ex);

            return new TestSendResult(
                    WhatsAppDeliveryStatus.FAILED,
                    normalizedPhone,
                    ex.getMessage()
            );
        }
    }

    public record TestSendResult(
            WhatsAppDeliveryStatus status,
            String phone,
            String error) {
    }


    // ==========================================
    // NORMALIZE CUSTOMER PHONE NUMBER
    // ==========================================

    public String normalizePhone(String phone) {

        if (phone == null) {
            return "";
        }

        String digits = phone.replaceAll("[^0-9]", "");

        if (digits.length() == 10
                && defaultCountryCode != null
                && !defaultCountryCode.isBlank()) {

            return defaultCountryCode.replaceAll("[^0-9]", "")
                    + digits;
        }

        return digits;
    }


    // ==========================================
    // MAP ORDER STATUS
    // ==========================================

    private WhatsAppNotificationType mapStatusToNotificationType(
            OrderStatus status) {

        return switch (status) {

            case PLACED ->
                    WhatsAppNotificationType.ORDER_PLACED;

            case CONFIRMED ->
                    WhatsAppNotificationType.ORDER_CONFIRMED;

            case PREPARING ->
                    WhatsAppNotificationType.FOOD_PREPARING;

            case OUT_FOR_DELIVERY ->
                    WhatsAppNotificationType.OUT_FOR_DELIVERY;

            case DELIVERED ->
                    WhatsAppNotificationType.ORDER_DELIVERED;

            case CANCELLED ->
                    WhatsAppNotificationType.ORDER_CANCELLED;
        };
    }


    // ==========================================
    // MAP WHATSAPP DELIVERY STATUS
    // ==========================================

    private WhatsAppDeliveryStatus mapDeliveryStatus(
            String status) {

        return switch (status) {

            case "SENT" ->
                    WhatsAppDeliveryStatus.SENT;

            case "DELIVERED" ->
                    WhatsAppDeliveryStatus.DELIVERED;

            case "READ" ->
                    WhatsAppDeliveryStatus.READ;

            case "FAILED" ->
                    WhatsAppDeliveryStatus.FAILED;

            default -> null;
        };
    }


    // ==========================================
    // SEND ORDER NOTIFICATION
    // ==========================================

    private void sendOrderNotification(
            Order order,
            WhatsAppNotificationType type,
            String customMessage) {

        if (order == null
                || order.getId() == null
                || order.getUser() == null
                || order.getStatus() == null) {

            return;
        }

        if (notificationRepository
                .findByOrderIdAndNotificationType(
                        order.getId(),
                        type
                ).isPresent()) {

            return;
        }

        User customer = order.getUser();

        String normalizedPhone =
                normalizePhone(customer.getPhone());

        String restaurantName =
                order.getRestaurant() != null
                        ? order.getRestaurant().getName()
                        : "FoodieHub Restaurant";

        String messageContent =
                (customMessage != null && !customMessage.isBlank())
                        ? customMessage
                        : buildOrderMessage(order, restaurantName);

        WhatsAppNotification notification =
                new WhatsAppNotification();

        notification.setCustomer(customer);
        notification.setOrder(order);

        notification.setPhoneNumber(
                normalizedPhone.isEmpty()
                        ? "N/A"
                        : normalizedPhone
        );

        notification.setMessageContent(messageContent);
        notification.setNotificationType(type);
        notification.setCreatedAt(LocalDateTime.now());

        if (!customer.isWhatsappOptIn()
                || normalizedPhone.isEmpty()
                || !isConfigured()) {

            notification.setDeliveryStatus(
                    WhatsAppDeliveryStatus.SKIPPED
            );
            notification.setErrorMessage(
                    !customer.isWhatsappOptIn()
                            ? "Customer has not opted in to WhatsApp updates"
                            : (normalizedPhone.isEmpty()
                                    ? "Customer phone number is missing"
                                    : "WhatsApp API credentials are not configured")
            );

            notification.setUpdatedAt(LocalDateTime.now());

            notificationRepository.save(notification);

            return;
        }

        notification.setDeliveryStatus(
                WhatsAppDeliveryStatus.QUEUED
        );

        notification = notificationRepository.save(notification);

        try {

            String customerName =
                    (customer.getName() != null && !customer.getName().isBlank())
                            ? customer.getName()
                            : "Customer";
            String orderStatus =
                    order.getStatus().name().replace('_', ' ');

            SendAttempt attempt = sendWithTemplateFallback(
                    normalizedPhone,
                    messageContent,
                    customerName,
                    String.valueOf(order.getId()),
                    orderStatus
            );
            HttpResponse<String> response = attempt.response();

            if (response.statusCode() >= 200
                    && response.statusCode() < 300) {

                JsonNode body =
                        objectMapper.readTree(response.body());

                if (body.has("messages")
                        && body.get("messages").size() > 0) {

                    JsonNode first =
                            body.get("messages").get(0);

                    if (first.has("id")) {

                        notification.setMetaMessageId(
                                first.get("id").asText()
                        );
                    }
                }

                notification.setDeliveryStatus(
                        WhatsAppDeliveryStatus.SENT
                );
                notification.setErrorMessage(truncateError(attempt.warning()));

            } else {

                log.warn(
                        "WhatsApp order #{} notification failed ({}): {}",
                        order.getId(),
                        response.statusCode(),
                        response.body()
                );

                notification.setDeliveryStatus(
                        WhatsAppDeliveryStatus.FAILED
                );
                notification.setErrorMessage(
                        truncateError(formatMetaApiError(response.statusCode(), response.body()))
                );
            }

        } catch (Exception ex) {

            log.error(
                    "WhatsApp order #{} notification error",
                    order.getId(),
                    ex
            );

            notification.setDeliveryStatus(
                    WhatsAppDeliveryStatus.FAILED
            );
            notification.setErrorMessage(truncateError(ex.getMessage()));
        }

        notification.setUpdatedAt(LocalDateTime.now());

        notificationRepository.save(notification);
    }


    // ==========================================
    // BUILD ORDER MESSAGE
    // ==========================================

    public String buildOrderMessage(
            Order order,
            String restaurantName) {

        String statusText =
                order.getStatus().name().replace('_', ' ');
        String safeRestaurant =
                (restaurantName != null && !restaurantName.isBlank())
                        ? restaurantName
                        : "FoodieHub Restaurant";

        StringBuilder msg = new StringBuilder();
        msg.append("🍽️ *FoodieHub*\n")
                .append(statusHeadline(order.getStatus())).append("\n\n")
                .append("🧾 Order: #").append(order.getId()).append("\n")
                .append("🏪 Restaurant: ").append(safeRestaurant).append("\n");

        if (order.getItems() != null && !order.getItems().isEmpty()) {
            msg.append("\n🍛 *Order Items:*\n");
            for (com.example.foodiehub.entity.OrderItem item : order.getItems()) {
                if (item == null) {
                    continue;
                }
                String dishName = (item.getFood() != null
                        && item.getFood().getName() != null
                        && !item.getFood().getName().isBlank())
                        ? item.getFood().getName()
                        : "Food item";
                double lineTotal = item.getPrice() * item.getQuantity();
                msg.append("• ")
                        .append(dishName)
                        .append(" × ")
                        .append(item.getQuantity())
                        .append(" – ₹")
                        .append(formatCompactAmount(lineTotal))
                        .append("\n");
            }
        }

        msg.append("\n📦 Status: *").append(statusText).append("*\n")
                .append("💰 Total: *₹").append(String.format("%.2f", order.getTotalAmount())).append("*\n\n")
                .append("Thank you for ordering with FoodieHub! ❤️");

        return msg.toString();
    }

    private String statusHeadline(OrderStatus status) {
        return switch (status) {
            case PLACED, CONFIRMED -> "Your order is confirmed! ✅";
            case PREPARING -> "Your order is being prepared! 🍳";
            case OUT_FOR_DELIVERY -> "Your order is out for delivery! 🛵";
            case DELIVERED -> "Your order has been delivered! 🎉";
            case CANCELLED -> "Your order has been cancelled.";
        };
    }

    private String formatCompactAmount(double amount) {
        if (Math.abs(amount - Math.rint(amount)) < 0.005) {
            return String.format("%.0f", amount);
        }
        return String.format("%.2f", amount);
    }


    // ==========================================
    // BUILD NORMAL TEXT PAYLOAD
    // ==========================================

    private ObjectNode buildTextPayload(
            String toPhone,
            String messageContent) {

        ObjectNode payload =
                objectMapper.createObjectNode();

        payload.put("messaging_product", "whatsapp");
        payload.put("recipient_type", "individual");
        payload.put("to", toPhone);
        payload.put("type", "text");

        ObjectNode text = payload.putObject("text");

        text.put("preview_url", false);
        text.put("body", messageContent);

        return payload;
    }


    // ==========================================
    // BUILD DYNAMIC WHATSAPP TEMPLATE PAYLOAD
    // ==========================================

    private record SendAttempt(HttpResponse<String> response, String warning) {
    }

    private SendAttempt sendWithTemplateFallback(
            String toPhone,
            String textFallback,
            String customerName,
            String orderId,
            String orderStatus) throws Exception {

        if (!useTemplate) {
            HttpResponse<String> textResp = postToWhatsApp(buildTextPayload(toPhone, textFallback));
            return new SendAttempt(textResp, null);
        }

        String cleanTemplate = safeTrim(templateName);
        String cleanLang = safeTrim(templateLanguage);
        if (cleanLang.isEmpty()) {
            cleanLang = "en_US";
        }

        HttpResponse<String> response = postToWhatsApp(
                buildTemplatePayload(toPhone, cleanTemplate, cleanLang, customerName, orderId, orderStatus, true));

        if (response.statusCode() >= 200 && response.statusCode() < 300) {
            return new SendAttempt(response, null);
        }

        // Handle template parameter count mismatch (#132000) by retrying without body params
        if (response.body() != null && response.body().contains("132000")) {
            HttpResponse<String> noParamResp = postToWhatsApp(
                    buildTemplatePayload(toPhone, cleanTemplate, cleanLang, customerName, orderId, orderStatus, false));
            if (noParamResp.statusCode() >= 200 && noParamResp.statusCode() < 300) {
                return new SendAttempt(noParamResp, null);
            }
        }

        // Handle missing translation (#132001) by trying "en"
        if (response.statusCode() == 404
                && response.body() != null
                && response.body().contains("132001")
                && !"en".equalsIgnoreCase(cleanLang)) {
            HttpResponse<String> enResponse = postToWhatsApp(
                    buildTemplatePayload(toPhone, cleanTemplate, "en", customerName, orderId, orderStatus, true));
            if (enResponse.statusCode() >= 200 && enResponse.statusCode() < 300) {
                return new SendAttempt(enResponse, null);
            }
            if (enResponse.body() != null && enResponse.body().contains("132000")) {
                HttpResponse<String> enNoParam = postToWhatsApp(
                        buildTemplatePayload(toPhone, cleanTemplate, "en", customerName, orderId, orderStatus, false));
                if (enNoParam.statusCode() >= 200 && enNoParam.statusCode() < 300) {
                    return new SendAttempt(enNoParam, null);
                }
            }
        }

        // Fall back to direct text message (delivers only if user messaged business number within 24h)
        HttpResponse<String> textResponse = postToWhatsApp(buildTextPayload(toPhone, textFallback));
        if (textResponse.statusCode() >= 200 && textResponse.statusCode() < 300) {
            String sender = getSenderDisplayNumber();
            String senderText = (sender != null && !sender.isBlank()) ? sender : "the Meta WhatsApp test number";
            String note = "Sent via text fallback because template '" + cleanTemplate
                    + "' does not exist in Meta (" + response.statusCode()
                    + "). Free-form text only delivers if you sent 'Hi' on WhatsApp to "
                    + senderText + " in the last 24h.";
            log.warn("WhatsApp template fallback used for {}: {}", toPhone, response.body());
            return new SendAttempt(textResponse, note);
        }

        return new SendAttempt(response, null);
    }

    private ObjectNode buildTemplatePayload(
            String toPhone,
            String name,
            String languageCode,
            String customerName,
            String orderId,
            String orderStatus,
            boolean includeParams) {

        ObjectNode payload =
                objectMapper.createObjectNode();

        payload.put("messaging_product", "whatsapp");
        payload.put("to", toPhone);
        payload.put("type", "template");

        ObjectNode template =
                payload.putObject("template");

        template.put("name", name);

        ObjectNode language =
                template.putObject("language");

        language.put("code", languageCode);

        if (includeParams && !"hello_world".equalsIgnoreCase(name)) {

            ArrayNode components =
                    template.putArray("components");

            ObjectNode bodyComponent =
                    components.addObject();

            bodyComponent.put("type", "body");

            ArrayNode params =
                    bodyComponent.putArray("parameters");

            params.addObject()
                    .put("type", "text")
                    .put("text", customerName);

            params.addObject()
                    .put("type", "text")
                    .put("text", orderId);

            params.addObject()
                    .put("type", "text")
                    .put("text", orderStatus);
        }

        return payload;
    }

    public String formatMetaApiError(int statusCode, String responseBody) {
        String body = responseBody == null ? "" : responseBody;
        if (statusCode == 401 || body.contains("\"code\":190") || body.contains("\"code\": 190")) {
            return "WhatsApp access token expired or invalid (Meta API 401). "
                    + "Generate a new WHATSAPP_ACCESS_TOKEN in Meta Business/Developer Portal, "
                    + "update .env, and restart the server.";
        }
        return "Meta API " + statusCode + ": " + body;
    }

    private String truncateError(String message) {
        if (message == null) {
            return null;
        }
        return message.length() > 950 ? message.substring(0, 950) : message;
    }


    // ==========================================
    // SEND REQUEST TO META WHATSAPP CLOUD API
    // ==========================================

    private HttpResponse<String> postToWhatsApp(
            ObjectNode payload) throws Exception {

        String url = String.format(
                "https://graph.facebook.com/%s/%s/messages",
                safeTrim(apiVersion),
                safeTrim(phoneNumberId)
        );

        HttpRequest request =
                HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header(
                                "Authorization",
                                "Bearer " + safeTrim(accessToken)
                        )
                        .header(
                                "Content-Type",
                                "application/json"
                        )
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        objectMapper.writeValueAsString(payload)
                                )
                        )
                        .build();

        return HTTP_CLIENT.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }
}