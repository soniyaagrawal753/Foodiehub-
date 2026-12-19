package com.example.foodiehub.dto;

import com.example.foodiehub.enums.OrderStatus;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateOrderStatusRequest {

    private OrderStatus status;
}
