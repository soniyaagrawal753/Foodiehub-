package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.entity.Food;
import com.example.foodiehub.dto.FoodResponse;
import com.example.foodiehub.service.FoodService;

@RestController
@RequestMapping("/api/foods")
public class FoodController {

    @Autowired
    private FoodService foodService;

    // Add food
    @PostMapping
    public FoodResponse addFood(
            @RequestBody Food food,
            Authentication authentication) {

        food.setId(null);
        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        Food savedFood = foodService.addFoodForOwner(
                food, email, isAdmin);

        return convertToResponse(savedFood);
    }

    // Get all food
    @GetMapping
    public List<FoodResponse> getAllFood() {

        return foodService.getAllFood()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get food by ID
    @GetMapping("/{id}")
    public FoodResponse getFoodById(@PathVariable Long id) {

        Food food = foodService.getFoodById(id);

        return convertToResponse(food);
    }

    // Update food
    @PutMapping("/{id}")
    public FoodResponse updateFood(
            @PathVariable Long id,
            @RequestBody Food food,
            Authentication authentication) {

        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        Food updatedFood = foodService.updateFoodForOwner(
                id, food, email, isAdmin);

        return convertToResponse(updatedFood);
    }

    // Delete food
    @DeleteMapping("/{id}")
    public String deleteFood(
            @PathVariable Long id,
            Authentication authentication) {

        String email = authentication.getName();

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        foodService.deleteFoodForOwner(id, email, isAdmin);

        return "Food item deleted successfully!";
    }

    // Convert Food entity into DTO
    private FoodResponse convertToResponse(Food food) {

        FoodResponse response = new FoodResponse();

        response.setId(food.getId());
        response.setName(food.getName());
        response.setDescription(food.getDescription());
        response.setPrice(food.getPrice());
        response.setCategory(food.getCategory());
        response.setAvailable(food.isAvailable());
        response.setImageUrl(food.getImageUrl());

        if (food.getRestaurant() != null) {
            response.setRestaurantId(food.getRestaurant().getId());
            response.setRestaurantName(food.getRestaurant().getName());
        }

        return response;
    }
}