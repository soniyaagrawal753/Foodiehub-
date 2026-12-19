package com.example.foodiehub.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.CartItem;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.PaymentStatus;
import com.example.foodiehub.repository.CartRepository;
import com.example.foodiehub.repository.OrderRepository;
import com.example.foodiehub.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

@Service
public class PaymentService {

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderService orderService;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${razorpay.key-id:}")
    private String keyId;

    @Value("${razorpay.key-secret:}")
    private String keySecret;

    @Value("${razorpay.webhook-secret:}")
    private String webhookSecret;

    public boolean isRazorpayConfigured() {
        return keyId != null && !keyId.isBlank()
                && keySecret != null && !keySecret.isBlank();
    }

    public CreatePaymentResponse createPaymentOrder(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }

        Cart cart = cartRepository.findByUserId(user.getId());
        if (cart == null || cart.getItems().isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }

        Restaurant restaurant = cart.getItems().get(0).getFood() != null
                ? cart.getItems().get(0).getFood().getRestaurant()
                : null;
        if (restaurant == null) {
            throw new NotFoundException("Restaurant not found for cart item");
        }
        if (!restaurant.isOpen()) {
            throw new RuntimeException(
                    restaurant.getName() + " is currently closed and not accepting orders");
        }

        double totalAmount = 0;
        for (CartItem item : cart.getItems()) {
            Food food = item.getFood();
            if (food == null || !food.isAvailable()) {
                throw new RuntimeException("One or more items in your cart are unavailable");
            }
            if (food.getRestaurant() == null
                    || !food.getRestaurant().getId().equals(restaurant.getId())) {
                throw new RuntimeException("All items must belong to the same restaurant");
            }
            totalAmount += food.getPrice() * item.getQuantity();
        }

        long amountInPaise = Math.round(totalAmount * 100);
        if (amountInPaise <= 0) {
            throw new RuntimeException("Order total must be greater than zero");
        }

        if (!isRazorpayConfigured()) {
            String demoOrderId = "demo_order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            return new CreatePaymentResponse(
                    "DEMO",
                    null,
                    demoOrderId,
                    amountInPaise,
                    totalAmount,
                    "INR",
                    restaurant.getName(),
                    user.getName(),
                    user.getEmail(),
                    user.getPhone());
        }

        try {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("amount", amountInPaise);
            payload.put("currency", "INR");
            payload.put("receipt", "fh_" + user.getId() + "_" + System.currentTimeMillis());

            String basicAuth = Base64.getEncoder().encodeToString(
                    (keyId.trim() + ":" + keySecret.trim()).getBytes(StandardCharsets.UTF_8));

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.razorpay.com/v1/orders"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Payment gateway error: " + response.body());
            }

            JsonNode body = objectMapper.readTree(response.body());
            String razorpayOrderId = body.path("id").asText("");
            if (razorpayOrderId.isBlank()) {
                throw new RuntimeException("Payment gateway did not return an order ID");
            }

            return new CreatePaymentResponse(
                    "RAZORPAY",
                    keyId.trim(),
                    razorpayOrderId,
                    amountInPaise,
                    totalAmount,
                    "INR",
                    restaurant.getName(),
                    user.getName(),
                    user.getEmail(),
                    user.getPhone());
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Unable to initialize payment: " + ex.getMessage());
        }
    }

    public Order verifyAndPlaceOrder(
            String email,
            String gatewayOrderId,
            String paymentId,
            String signature) {

        if (gatewayOrderId == null || gatewayOrderId.isBlank()
                || paymentId == null || paymentId.isBlank()) {
            throw new RuntimeException("Payment details are incomplete");
        }

        if (gatewayOrderId.startsWith("demo_order_")) {
            if (isRazorpayConfigured()) {
                throw new RuntimeException("Demo payment token rejected in live gateway mode");
            }
            if (!paymentId.startsWith("demo_pay_")) {
                throw new RuntimeException("Invalid demo payment reference");
            }
            return orderService.placePaidOrderForUser(email, gatewayOrderId, paymentId);
        }

        if (!isRazorpayConfigured()) {
            throw new RuntimeException("Razorpay is not configured");
        }
        if (signature == null || signature.isBlank()) {
            throw new RuntimeException("Payment signature is required");
        }

        String expected = hmacSha256Hex(gatewayOrderId + "|" + paymentId, keySecret.trim());
        boolean valid = MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().getBytes(StandardCharsets.UTF_8));
        if (!valid) {
            throw new RuntimeException("Payment verification failed");
        }

        return orderService.placePaidOrderForUser(email, gatewayOrderId, paymentId);
    }

    public void refundCapturedPayment(String paymentId, String gatewayOrderId) {
        boolean demoPayment = (paymentId != null && paymentId.startsWith("demo_pay_"))
                || (gatewayOrderId != null && gatewayOrderId.startsWith("demo_order_"));
        if (demoPayment) {
            if (isRazorpayConfigured()) {
                throw new RuntimeException("Demo payment cannot be refunded in live gateway mode");
            }
            return;
        }
        if (paymentId == null || paymentId.isBlank()) {
            throw new RuntimeException("Paid order has no payment reference to refund");
        }
        if (!isRazorpayConfigured()) {
            throw new RuntimeException("Razorpay is not configured, so this payment cannot be refunded");
        }

        try {
            String basicAuth = Base64.getEncoder().encodeToString(
                    (keyId.trim() + ":" + keySecret.trim()).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.razorpay.com/v1/payments/"
                            + paymentId.trim() + "/refund"))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Basic " + basicAuth)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{}"))
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Refund failed: " + response.body());
            }
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new RuntimeException("Unable to refund payment: " + ex.getMessage());
        }
    }

    public boolean verifyWebhookSignature(String signature, String rawPayload) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            return false;
        }
        if (signature == null || signature.isBlank()) {
            return false;
        }
        String expected = hmacSha256Hex(rawPayload, webhookSecret.trim());
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().getBytes(StandardCharsets.UTF_8));
    }

    public void processWebhook(String rawPayload) {
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            String event = root.path("event").asText("");
            JsonNode paymentEntity = root.path("payload").path("payment").path("entity");
            String gatewayOrderId = paymentEntity.path("order_id").asText("");
            String paymentId = paymentEntity.path("id").asText("");
            if (gatewayOrderId.isBlank()) {
                return;
            }
            orderRepository.findByGatewayOrderId(gatewayOrderId).ifPresent(order -> {
                if ("payment.captured".equals(event)) {
                    order.setPaymentStatus(PaymentStatus.PAID);
                    if (!paymentId.isBlank()) {
                        order.setPaymentId(paymentId);
                    }
                    orderRepository.save(order);
                } else if ("payment.failed".equals(event)
                        && order.getPaymentStatus() == PaymentStatus.PENDING) {
                    order.setPaymentStatus(PaymentStatus.FAILED);
                    orderRepository.save(order);
                }
            });
        } catch (Exception ignored) {
        }
    }

    public String hmacSha256Hex(String data, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new RuntimeException("Unable to compute payment signature");
        }
    }

    public record CreatePaymentResponse(
            String mode,
            String keyId,
            String orderId,
            long amount,
            double amountInRupees,
            String currency,
            String restaurantName,
            String customerName,
            String customerEmail,
            String customerPhone) {
    }
}

