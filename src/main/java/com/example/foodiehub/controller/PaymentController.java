package com.example.foodiehub.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.service.PaymentService;
import com.example.foodiehub.service.UserService;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private UserService userService;

    @PostMapping("/create-order")
    public PaymentService.CreatePaymentResponse createOrder(
            @RequestBody(required = false) CreatePaymentRequest request,
            Authentication authentication) {

        String email = authentication.getName();
        if (request != null && request.phone() != null && !request.phone().isBlank()) {
            User current = userService.getProfileForUser(email);
            UpdateProfileRequest update = new UpdateProfileRequest();
            update.setName(current.getName());
            update.setPhone(request.phone());
            if (request.whatsappOptIn() != null) {
                update.setWhatsappOptIn(request.whatsappOptIn());
            }
            userService.updateProfileForUser(email, update);
        }

        return paymentService.createPaymentOrder(email);
    }

    @PostMapping("/verify")
    public Map<String, Object> verifyPayment(
            @RequestBody VerifyPaymentRequest request,
            Authentication authentication) {

        Order order = paymentService.verifyAndPlaceOrder(
                authentication.getName(),
                request.razorpayOrderId(),
                request.razorpayPaymentId(),
                request.razorpaySignature());

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("orderId", order.getId());
        response.put("status", order.getStatus().name());
        response.put("paymentMethod", order.getPaymentMethod().name());
        response.put("paymentStatus", order.getPaymentStatus().name());
        response.put("paymentId", order.getPaymentId());
        return response;
    }

    @PostMapping("/webhook")
    public ResponseEntity<String> webhook(
            @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature,
            @RequestBody String payload) {
        if (!paymentService.verifyWebhookSignature(signature, payload)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid signature");
        }
        paymentService.processWebhook(payload);
        return ResponseEntity.ok("OK");
    }

    public record CreatePaymentRequest(String phone, Boolean whatsappOptIn) {
    }

    public record VerifyPaymentRequest(
            String razorpayOrderId,
            String razorpayPaymentId,
            String razorpaySignature) {
    }
}
