package com.example.foodiehub.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.foodiehub.exception.ForbiddenException;
import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.entity.Restaurant;

import com.example.foodiehub.repository.CartItemRepository;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.OrderItemRepository;
import com.example.foodiehub.repository.UserRepository;
import com.example.foodiehub.repository.RestaurantRepository;

@Service
public class FoodService {

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    // Add food with owner/Admin verification
    public Food addFoodForOwner(
            Food food, String email, boolean isAdmin) {

        if (food.getRestaurant() == null ||
                food.getRestaurant().getId() == null) {

            throw new RuntimeException("Restaurant ID is required");
        }

        Restaurant restaurant = restaurantRepository
                .findById(food.getRestaurant().getId())
                .orElseThrow(() ->
                        new NotFoundException("Restaurant not found"));

        if (!isAdmin) {

            User owner = userRepository.findByEmail(email);

            if (owner == null) {
                throw new NotFoundException("Owner not found");
            }

            if (restaurant.getOwner() == null ||
                    !restaurant.getOwner().getId().equals(owner.getId())) {

                throw new ForbiddenException(
                        "You are not authorized to add food to this restaurant");
            }
        }

        food.setRestaurant(restaurant);

        return foodRepository.save(food);
    }

    // Get all food
    public List<Food> getAllFood() {

        return foodRepository.findAll();
    }

    // Get food by ID
    public Food getFoodById(Long id) {

        return foodRepository.findById(id)
                .orElseThrow(() ->
                        new NotFoundException("Food item not found"));
    }

    // Get food items by restaurant ID
    public List<Food> getFoodByRestaurantId(Long restaurantId) {

        return foodRepository.findByRestaurantId(restaurantId);
    }

    // Get food by ID with ownership check
    public Food getFoodForOwner(Long id, String email, boolean isAdmin) {
        Food food = getFoodById(id);
        verifyOwnership(food, email, isAdmin);
        return food;
    }

    // Count food items for an owner's restaurants (or all for admin)
    public long countFoodsForUser(String email, boolean isAdmin) {
        if (isAdmin) {
            return foodRepository.count();
        }

        User owner = userRepository.findByEmail(email);
        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        return restaurantRepository.findByOwnerId(owner.getId()).stream()
                .mapToLong(restaurant -> foodRepository.findByRestaurantId(restaurant.getId()).size())
                .sum();
    }

    // Verify ownership
    private void verifyOwnership(
            Food food, String email, boolean isAdmin) {

        if (isAdmin) {
            return;
        }

        User owner = userRepository.findByEmail(email);

        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        Restaurant restaurant = food.getRestaurant();

        if (restaurant == null ||
                restaurant.getOwner() == null ||
                !restaurant.getOwner().getId().equals(owner.getId())) {

            throw new ForbiddenException(
                    "You are not authorized to manage this food item");
        }
    }

    // Update food
    public Food updateFoodForOwner(
            Long id, Food updatedFood,
            String email, boolean isAdmin) {

        Food food = getFoodById(id);

        verifyOwnership(food, email, isAdmin);

        if (updatedFood.getRestaurant() != null && updatedFood.getRestaurant().getId() != null) {
            Restaurant targetRestaurant = restaurantRepository
                    .findById(updatedFood.getRestaurant().getId())
                    .orElseThrow(() -> new NotFoundException("Restaurant not found"));
            if (!isAdmin) {
                User owner = userRepository.findByEmail(email);
                if (owner == null || targetRestaurant.getOwner() == null
                        || !targetRestaurant.getOwner().getId().equals(owner.getId())) {
                    throw new ForbiddenException(
                            "You are not authorized to move food to this restaurant");
                }
            }
            food.setRestaurant(targetRestaurant);
        }

        food.setName(updatedFood.getName());
        food.setDescription(updatedFood.getDescription());
        food.setPrice(updatedFood.getPrice());
        food.setCategory(updatedFood.getCategory());
        food.setAvailable(updatedFood.isAvailable());
        if (updatedFood.getImageUrl() != null && !updatedFood.getImageUrl().isBlank()) {
            food.setImageUrl(updatedFood.getImageUrl());
        }

        return foodRepository.save(food);
    }

    // Delete food
    @Transactional
    public void deleteFoodForOwner(
            Long id, String email, boolean isAdmin) {

        Food food = getFoodById(id);

        verifyOwnership(food, email, isAdmin);

        if (orderItemRepository.existsByFood_Id(id)) {
            throw new RuntimeException(
                    "This food item is part of an existing order and cannot be deleted");
        }

        cartItemRepository.deleteByFood_Id(id);
        foodRepository.delete(food);
    }
}
