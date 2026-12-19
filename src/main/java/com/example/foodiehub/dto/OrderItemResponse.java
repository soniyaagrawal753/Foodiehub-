package com.example.foodiehub.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class OrderItemResponse {

    private Long id;
    private Long foodId;
    private String foodName;
    private int quantity;
    private double price;
    private double subtotal;
}