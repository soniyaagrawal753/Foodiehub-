package com.example.foodiehub.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.foodiehub.exception.ForbiddenException;
import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.repository.CartItemRepository;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.OrderRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.repository.UserRepository;

@Service
public class RestaurantService {

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private CartItemRepository cartItemRepository;

    // Add restaurant for logged-in owner
    public Restaurant addRestaurantForOwner(
            Restaurant restaurant, String email) {

        User owner = userRepository.findByEmail(email);

        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        restaurant.setOwner(owner);

        return restaurantRepository.save(restaurant);
    }

    // Get all restaurants
    public List<Restaurant> getAllRestaurants() {
        return restaurantRepository.findAll();
    }

    public List<Restaurant> getRestaurantsForUser(String email, boolean isAdmin) {
        if (isAdmin) {
            return restaurantRepository.findAll();
        }

        User owner = userRepository.findByEmail(email);
        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        return restaurantRepository.findByOwnerId(owner.getId());
    }

    // Get restaurant by ID
    public Restaurant getRestaurantById(Long id) {
        return restaurantRepository.findById(id)
                .orElseThrow(() ->
                        new NotFoundException("Restaurant not found"));
    }

    // Get restaurant by ID with ownership check
    public Restaurant getRestaurantForOwner(
            Long id, String email, boolean isAdmin) {
        Restaurant restaurant = getRestaurantById(id);
        verifyOwnership(restaurant, email, isAdmin, "manage");
        return restaurant;
    }

    private void verifyOwnership(
            Restaurant restaurant,
            String email,
            boolean isAdmin,
            String action) {
        if (isAdmin) {
            return;
        }

        User owner = userRepository.findByEmail(email);
        if (owner == null) {
            throw new NotFoundException("Owner not found");
        }

        if (restaurant.getOwner() == null ||
                !restaurant.getOwner().getId().equals(owner.getId())) {
            throw new ForbiddenException(
                    "You are not authorized to " + action + " this restaurant");
        }
    }

    // Delete restaurant with ownership verification
    @Transactional
    public void deleteRestaurantForOwner(
            Long id, String email, boolean isAdmin) {

        Restaurant restaurant = getRestaurantById(id);
        verifyOwnership(restaurant, email, isAdmin, "delete");

        if (orderRepository.existsByRestaurantId(id)) {
            throw new RuntimeException(
                    "This restaurant has existing orders and cannot be deleted");
        }

        List<Food> foods = foodRepository.findByRestaurantId(id);
        for (Food food : foods) {
            cartItemRepository.deleteByFood_Id(food.getId());
        }
        foodRepository.deleteAll(foods);

        restaurantRepository.delete(restaurant);
    }

    // Update restaurant with owner/Admin verification
    public Restaurant updateRestaurantForOwner(
            Long id,
            Restaurant updatedRestaurant,
            String email,
            boolean isAdmin) {

        Restaurant restaurant = getRestaurantById(id);
        verifyOwnership(restaurant, email, isAdmin, "update");

        restaurant.setName(updatedRestaurant.getName());
        restaurant.setDescription(updatedRestaurant.getDescription());
        restaurant.setAddress(updatedRestaurant.getAddress());
        restaurant.setPhone(updatedRestaurant.getPhone());
        restaurant.setCuisineType(updatedRestaurant.getCuisineType());
        restaurant.setOpen(updatedRestaurant.isOpen());
        if (updatedRestaurant.getImageUrl() != null && !updatedRestaurant.getImageUrl().isBlank()) {
            restaurant.setImageUrl(updatedRestaurant.getImageUrl());
        }

        return restaurantRepository.save(restaurant);
    }
}