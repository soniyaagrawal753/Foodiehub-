package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.dto.OrderItemResponse;
import com.example.foodiehub.dto.OrderResponse;
import com.example.foodiehub.dto.UpdateOrderStatusRequest;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.OrderItem;
import com.example.foodiehub.service.OrderService;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    @Autowired
    private OrderService orderService;

    // Place order from current user's cart
    @PostMapping({"", "/place"})
    public OrderResponse placeOrder(Authentication authentication) {
        Order order = orderService.placeOrderForUser(authentication.getName());
        return convertToResponse(order);
    }

    // Get logged-in customer's orders
    @GetMapping
    public List<OrderResponse> getMyOrders(Authentication authentication) {
        return orderService.getOrdersForUser(authentication.getName())
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get orders for owner's restaurants (or all for admin)
    @GetMapping("/owner")
    public List<OrderResponse> getOwnerOrders(Authentication authentication) {
        boolean isAdmin = isAdmin(authentication);
        return orderService.getOrdersForOwner(authentication.getName(), isAdmin)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get single order by ID with ownership check
    @GetMapping("/{id}")
    public OrderResponse getOrderById(
            @PathVariable Long id,
            Authentication authentication) {
        boolean isAdmin = isAdmin(authentication);
        Order order = orderService.getOrderForUser(id, authentication.getName(), isAdmin);
        return convertToResponse(order);
    }

    // Update order status (RESTAURANT_OWNER or ADMIN)
    @PutMapping("/{id}/status")
    public OrderResponse updateOrderStatus(
            @PathVariable Long id,
            @RequestBody UpdateOrderStatusRequest request,
            Authentication authentication) {
        boolean isAdmin = isAdmin(authentication);
        Order updatedOrder = orderService.updateOrderStatusForOwner(
                id,
                request.getStatus(),
                authentication.getName(),
                isAdmin);
        return convertToResponse(updatedOrder);
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private OrderResponse convertToResponse(Order order) {
        OrderResponse response = new OrderResponse();
        response.setId(order.getId());
        if (order.getUser() != null) {
            response.setUserId(order.getUser().getId());
            response.setCustomerName(order.getUser().getName());
        }
        if (order.getRestaurant() != null) {
            response.setRestaurantId(order.getRestaurant().getId());
            response.setRestaurantName(order.getRestaurant().getName());
        }
        response.setTotalAmount(order.getTotalAmount());
        response.setOrderDate(order.getOrderDate());
        response.setStatus(order.getStatus());
        response.setPaymentMethod(order.getPaymentMethod());
        response.setPaymentStatus(order.getPaymentStatus());
        response.setPaymentId(order.getPaymentId());

        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(this::convertItemToResponse)
                .toList();
        response.setItems(itemResponses);

        return response;
    }

    private OrderItemResponse convertItemToResponse(OrderItem item) {
        OrderItemResponse response = new OrderItemResponse();
        response.setId(item.getId());
        if (item.getFood() != null) {
            response.setFoodId(item.getFood().getId());
            response.setFoodName(item.getFood().getName());
        }
        response.setQuantity(item.getQuantity());
        response.setPrice(item.getPrice());
        response.setSubtotal(item.getPrice() * item.getQuantity());
        return response;
    }
}
