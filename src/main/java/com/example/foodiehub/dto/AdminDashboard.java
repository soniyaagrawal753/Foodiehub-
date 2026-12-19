package com.example.foodiehub.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class AdminDashboard {

    private long totalUsers;
    private long totalRestaurants;
    private long totalFoodItems;
    private long totalOrders;
}