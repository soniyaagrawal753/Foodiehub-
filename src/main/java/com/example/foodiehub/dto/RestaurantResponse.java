package com.example.foodiehub.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class RestaurantResponse {

    private Long id;
    private String name;
    private String description;
    private String address;
    private String phone;
    private String cuisineType;
    private boolean open;
    private String imageUrl;
    private Long ownerId;
    private String ownerName;
}