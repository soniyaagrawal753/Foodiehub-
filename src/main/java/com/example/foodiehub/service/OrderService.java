package com.example.foodiehub.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.foodiehub.entity.*;
import com.example.foodiehub.exception.ForbiddenException;
import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.enums.OrderStatus;
import com.example.foodiehub.enums.PaymentMethod;
import com.example.foodiehub.enums.PaymentStatus;
import com.example.foodiehub.repository.*;

@Service
@Transactional
public class OrderService {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private WhatsAppNotificationService whatsAppNotificationService;

    @Autowired
    @Lazy
    private PaymentService paymentService;

    // Place order (default Cash on Delivery)
    @Transactional
    public Order placeOrder(Long userId) {
        return placeOrder(userId, PaymentMethod.COD, PaymentStatus.PENDING, null, null);
    }

    @Transactional
    public Order placeOrder(
            Long userId,
            PaymentMethod paymentMethod,
            PaymentStatus paymentStatus,
            String gatewayOrderId,
            String paymentId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new NotFoundException("User not found"));

        Cart cart = cartRepository.findByUserId(userId);

        if (cart == null || cart.getItems().isEmpty()) {
            throw new RuntimeException("Cart is empty");
        }

        Order order = new Order();

        order.setUser(user);
        order.setOrderDate(LocalDateTime.now());
        order.setStatus(OrderStatus.PLACED);
        order.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.COD);
        order.setPaymentStatus(paymentStatus != null ? paymentStatus : PaymentStatus.PENDING);
        order.setGatewayOrderId(gatewayOrderId);
        order.setPaymentId(paymentId);
        if (order.getPaymentStatus() == PaymentStatus.PAID) {
            order.setPaidAt(LocalDateTime.now());
        }

        List<OrderItem> orderItems = new ArrayList<>();

        double totalAmount = 0;

        Restaurant restaurant = cart.getItems().get(0)
                .getFood().getRestaurant();

        if (restaurant == null) {
            throw new NotFoundException("Restaurant not found for cart item");
        }

        if (!restaurant.isOpen()) {
            throw new RuntimeException(
                    restaurant.getName() + " is currently closed and not accepting orders");
        }

        for (CartItem cartItem : cart.getItems()) {

            Food food = cartItem.getFood();

            // Check restaurant
            if (!food.getRestaurant().getId()
                    .equals(restaurant.getId())) {

                throw new RuntimeException(
                        "All items must belong to the same restaurant");
            }

            // Check food availability
            if (!food.isAvailable()) {
                throw new RuntimeException(
                        food.getName() + " is currently unavailable");
            }

            OrderItem orderItem = new OrderItem();

            orderItem.setFood(food);
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setPrice(food.getPrice());

            orderItems.add(orderItem);

            totalAmount += food.getPrice() * cartItem.getQuantity();
        }

        order.setRestaurant(restaurant);
        order.setItems(orderItems);
        order.setTotalAmount(totalAmount);

        Order savedOrder = orderRepository.save(order);

        // Clear cart after successful order placement
        cart.getItems().clear();
        cartRepository.save(cart);

        if (whatsAppNotificationService != null) {
            if (savedOrder.getPaymentStatus() == PaymentStatus.PAID) {
                whatsAppNotificationService.notifyPaymentSuccessful(savedOrder);
            }
            whatsAppNotificationService.notifyOrderPlaced(savedOrder);
        }

        return savedOrder;
    }

    @Transactional
    public Order placePaidOrderForUser(
            String email,
            String gatewayOrderId,
            String paymentId) {

        if (gatewayOrderId != null && !gatewayOrderId.isBlank()) {
            Order existing = orderRepository.findByGatewayOrderId(gatewayOrderId).orElse(null);
            if (existing != null) {
                return existing;
            }
        }

        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }

        return placeOrder(
                user.getId(),
                PaymentMethod.ONLINE,
                PaymentStatus.PAID,
                gatewayOrderId,
                paymentId
        );
    }

    // Get all orders of a user
    public List<Order> getUserOrders(Long userId) {

        return orderRepository.findByUserIdOrderByOrderDateDesc(userId);
    }

    // Get order by ID
    public Order getOrderById(Long orderId) {

        return orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new NotFoundException("Order not found"));
    }

    // Get order with ownership verification for customer/admin
    public Order getOrderForUser(Long orderId, String email, boolean isAdmin) {
        if (isAdmin) {
            return getOrderById(orderId);
        }

        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }

        return orderRepository.findByIdAndUserId(orderId, user.getId())
                .orElseThrow(() ->
                        new NotFoundException("Order not found"));
    }

    // Get all orders for owner's restaurants (or all orders for admin)
    public List<Order> getOrdersForOwner(String email, boolean isAdmin) {
        if (isAdmin) {
            return orderRepository.findAllByOrderByOrderDateDesc();
        }

        User owner = userRepository.findByEmail(email);
        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        return orderRepository.findByRestaurant_Owner_IdOrderByOrderDateDesc(owner.getId());
    }

    // Common order status update logic
    public Order updateOrderStatus(
            Long orderId,
            OrderStatus status) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new NotFoundException("Order not found"));

        if (status == null) {
            throw new RuntimeException(
                    "Order status cannot be empty");
        }

        OrderStatus currentStatus = order.getStatus();

        boolean validTransition = false;

        switch (currentStatus) {

            case PLACED:
                validTransition = status == OrderStatus.CONFIRMED
                        || status == OrderStatus.CANCELLED;
                break;

            case CONFIRMED:
                validTransition = status == OrderStatus.PREPARING
                        || status == OrderStatus.CANCELLED;
                break;

            case PREPARING:
                validTransition = status == OrderStatus.OUT_FOR_DELIVERY;
                break;

            case OUT_FOR_DELIVERY:
                validTransition = status == OrderStatus.DELIVERED;
                break;

            default:
                validTransition = false;
        }

        if (!validTransition) {
            throw new RuntimeException(
                    "Invalid order status transition: "
                    + currentStatus + " to " + status);
        }

        order.setStatus(status);

        if (status == OrderStatus.DELIVERED
                && order.getPaymentStatus() != PaymentStatus.PAID) {
            order.setPaymentStatus(PaymentStatus.PAID);
            order.setPaidAt(LocalDateTime.now());
        } else if (status == OrderStatus.CANCELLED
                && order.getPaymentMethod() == PaymentMethod.ONLINE
                && order.getPaymentStatus() == PaymentStatus.PAID) {
            if (paymentService == null) {
                throw new RuntimeException("Payment service is not available");
            }
            paymentService.refundCapturedPayment(order.getPaymentId(), order.getGatewayOrderId());
            order.setPaymentStatus(PaymentStatus.REFUNDED);
        }

        Order savedOrder = orderRepository.save(order);

        if (whatsAppNotificationService != null) {
            whatsAppNotificationService.notifyOrderStatusChanged(savedOrder);
        }

        return savedOrder;
    }

    // Update order status with owner verification
    public Order updateOrderStatusForOwner(
            Long orderId,
            OrderStatus status,
            String email,
            boolean isAdmin) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new NotFoundException("Order not found"));

        // Admin can update any order
        if (!isAdmin) {

            User owner = userRepository.findByEmail(email);

            if (owner == null) {
                throw new NotFoundException("Owner not found");
            }

            Restaurant restaurant = order.getRestaurant();

            if (restaurant == null ||
                    restaurant.getOwner() == null ||
                    !restaurant.getOwner().getId()
                            .equals(owner.getId())) {

                throw new ForbiddenException(
                        "You are not authorized to update this order");
            }
        }

        // Apply existing status transition rules
        return updateOrderStatus(orderId, status);
    }

    // Place order for logged-in customer
    public Order placeOrderForUser(String email) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new NotFoundException("User not found");
        }

        return placeOrder(user.getId());
    }

    // Get orders of logged-in customer
    public List<Order> getOrdersForUser(String email) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new NotFoundException("User not found");
        }

        return getUserOrders(user.getId());
    }
}
