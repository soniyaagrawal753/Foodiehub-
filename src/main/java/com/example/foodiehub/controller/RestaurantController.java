package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.dto.RestaurantResponse;
import com.example.foodiehub.service.RestaurantService;

@RestController
@RequestMapping("/api/restaurants")
public class RestaurantController {

    @Autowired
    private RestaurantService restaurantService;

    // Add restaurant
    @PostMapping
    public RestaurantResponse addRestaurant(
            @RequestBody Restaurant restaurant,
            Authentication authentication) {

        restaurant.setId(null);
        String email = authentication.getName();

        Restaurant savedRestaurant =
                restaurantService.addRestaurantForOwner(
                        restaurant, email);

        return convertToResponse(savedRestaurant);
    }

    // Get all restaurants
    @GetMapping
    public List<RestaurantResponse> getAllRestaurants() {

        return restaurantService.getAllRestaurants()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get restaurant by ID
    @GetMapping("/{id}")
    public RestaurantResponse getRestaurantById(
            @PathVariable Long id) {

        Restaurant restaurant =
                restaurantService.getRestaurantById(id);

        return convertToResponse(restaurant);
    }

    // Delete restaurant
    @DeleteMapping("/{id}")
    public String deleteRestaurant(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        restaurantService.deleteRestaurantForOwner(
                id, email, isAdmin);

        return "Restaurant deleted successfully!";
    }

    // Update restaurant with owner/Admin verification
    @PutMapping("/{id}")
    public RestaurantResponse updateRestaurant(
            @PathVariable Long id,
            @RequestBody Restaurant restaurant,
            Authentication authentication) {

        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        Restaurant updatedRestaurant =
                restaurantService.updateRestaurantForOwner(
                        id, restaurant, email, isAdmin);

        return convertToResponse(updatedRestaurant);
    }

    // Convert Restaurant entity into RestaurantResponse DTO
    private RestaurantResponse convertToResponse(
            Restaurant restaurant) {

        RestaurantResponse response = new RestaurantResponse();

        response.setId(restaurant.getId());
        response.setName(restaurant.getName());
        response.setDescription(restaurant.getDescription());
        response.setAddress(restaurant.getAddress());
        response.setPhone(restaurant.getPhone());
        response.setCuisineType(restaurant.getCuisineType());
        response.setOpen(restaurant.isOpen());
        response.setImageUrl(restaurant.getImageUrl());

        if (restaurant.getOwner() != null) {
            response.setOwnerId(restaurant.getOwner().getId());
            response.setOwnerName(restaurant.getOwner().getName());
        }

        return response;
    }
} 

