package com.example.foodiehub.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.example.foodiehub.controller.PaymentController;
import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.service.CartService;
import com.example.foodiehub.service.OrderService;
import com.example.foodiehub.service.PaymentService;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.service.WhatsAppNotificationService;

@Controller
public class OrderPageController {

    @Autowired
    private CartService cartService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private UserService userService;

    @Autowired
    private WhatsAppNotificationService whatsAppNotificationService;

    @Autowired
    private PaymentService paymentService;

    @GetMapping("/checkout")
    public String checkoutPage(Authentication authentication, Model model) {
        String email = authentication.getName();
        Cart cart = cartService.getCartForUser(email);

        if (cart == null || cart.getItems().isEmpty()) {
            return "redirect:/cart";
        }

        double total = cart.getItems().stream()
                .mapToDouble(item -> item.getPrice() * item.getQuantity())
                .sum();

        User user = userService.getProfileForUser(email);

        model.addAttribute("cart", cart);
        model.addAttribute("total", total);
        model.addAttribute("profilePhone", user.getPhone());
        model.addAttribute("whatsappOptIn", user.isWhatsappOptIn());
        model.addAttribute("waActivateUrl", whatsAppNotificationService.getWhatsAppActivateUrl());
        model.addAttribute("waSenderDisplay", whatsAppNotificationService.getSenderDisplayNumber());
        model.addAttribute("razorpayConfigured", paymentService.isRazorpayConfigured());

        return "checkout";
    }

    @PostMapping("/checkout/payment/create-order")
    @ResponseBody
    public ResponseEntity<?> createCheckoutPaymentOrder(
            @RequestBody(required = false) PaymentController.CreatePaymentRequest request,
            Authentication authentication) {
        try {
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
            return ResponseEntity.ok(paymentService.createPaymentOrder(email));
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/checkout/payment/verify")
    @ResponseBody
    public ResponseEntity<?> verifyCheckoutPayment(
            @RequestBody PaymentController.VerifyPaymentRequest request,
            Authentication authentication) {
        try {
            Order order = paymentService.verifyAndPlaceOrder(
                    authentication.getName(),
                    request.razorpayOrderId(),
                    request.razorpayPaymentId(),
                    request.razorpaySignature());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("orderId", order.getId());
            body.put("paymentMethod", order.getPaymentMethod().name());
            body.put("paymentStatus", order.getPaymentStatus().name());
            return ResponseEntity.ok(body);
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", ex.getMessage()));
        }
    }

    @PostMapping("/checkout/place-order")
    public String placeOrder(
            @RequestParam String phone,
            @RequestParam(defaultValue = "false") boolean whatsappOptIn,
            Authentication authentication) {
        String email = authentication.getName();

        try {
            User current = userService.getProfileForUser(email);
            com.example.foodiehub.dto.UpdateProfileRequest update =
                    new com.example.foodiehub.dto.UpdateProfileRequest();
            update.setName(current.getName());
            update.setPhone(phone);
            update.setWhatsappOptIn(whatsappOptIn);
            userService.updateProfileForUser(email, update);

            Order order = orderService.placeOrderForUser(email);
            return "redirect:/orders/" + order.getId() + "?placed=true";
        } catch (RuntimeException ex) {
            return "redirect:/checkout?error=true";
        }
    }

    @GetMapping("/my-orders")
    public String myOrders(Authentication authentication, Model model) {
        List<Order> orders = orderService.getOrdersForUser(authentication.getName());
        model.addAttribute("orders", orders);
        return "my-orders";
    }

    @GetMapping("/orders/{id}")
    public String orderDetails(
            @PathVariable Long id,
            Authentication authentication,
            Model model) {
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));

        try {
            Order order = orderService.getOrderForUser(id, authentication.getName(), isAdmin);
            model.addAttribute("order", order);
            model.addAttribute(
                    "whatsappNotifications",
                    whatsAppNotificationService.getNotificationsForOrder(order.getId()));
            return "order-details";
        } catch (RuntimeException ex) {
            return "redirect:/my-orders?error=not-found";
        }
    }
}
