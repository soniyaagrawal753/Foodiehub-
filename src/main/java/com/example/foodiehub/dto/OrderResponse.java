package com.example.foodiehub.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.example.foodiehub.enums.OrderStatus;
import com.example.foodiehub.enums.PaymentMethod;
import com.example.foodiehub.enums.PaymentStatus;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class OrderResponse {

    private Long id;
    private Long userId;
    private String customerName;
    private Long restaurantId;
    private String restaurantName;
    private double totalAmount;
    private LocalDateTime orderDate;
    private OrderStatus status;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    private String paymentId;
    private List<OrderItemResponse> items;
}


