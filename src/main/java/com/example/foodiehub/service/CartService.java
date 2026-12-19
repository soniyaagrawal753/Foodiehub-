package com.example.foodiehub.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.foodiehub.entity.*;
import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.repository.*;

@Service
@Transactional
public class CartService {

    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FoodRepository foodRepository;

    // Get cart by user ID
    public Cart getCart(Long userId) {

        Cart cart = cartRepository.findByUserId(userId);

        if (cart == null) {

            User user = userRepository.findById(userId).orElse(null);

            if (user == null) {
                return null;
            }

            cart = new Cart();
            cart.setUser(user);

            cart = cartRepository.save(cart);
        }

        return cart;
    }

    // Add food to cart
    public Cart addToCart(Long userId, Long foodId, int quantity) {

        Cart cart = getCart(userId);

        if (cart == null) {
            throw new NotFoundException("User not found");
        }

        Food food = foodRepository.findById(foodId)
                .orElseThrow(() -> new NotFoundException("Food not found"));

        if (!food.isAvailable()) {
            throw new RuntimeException("Food is not available");
        }

        if (quantity <= 0) {
            throw new RuntimeException("Quantity must be greater than zero");
        }

        List<CartItem> items = cart.getItems();

        if (food.getRestaurant() == null) {
            throw new RuntimeException("Food item has no associated restaurant");
        }

        // Check whether cart already contains food from another restaurant
        if (!items.isEmpty()) {

            Long existingRestaurantId = items.get(0)
                    .getFood().getRestaurant().getId();

            Long newRestaurantId = food.getRestaurant().getId();

            if (!existingRestaurantId.equals(newRestaurantId)) {
                throw new RuntimeException(
                        "You can order food from only one restaurant at a time!"
                );
            }
        }

        // Check whether food already exists in cart
        for (CartItem item : items) {

            if (item.getFood().getId().equals(foodId)) {

                item.setQuantity(item.getQuantity() + quantity);

                return cartRepository.save(cart);
            }
        }

        // Create new cart item
        CartItem cartItem = new CartItem();

        cartItem.setFood(food);
        cartItem.setQuantity(quantity);
        cartItem.setPrice(food.getPrice());

        items.add(cartItem);

        return cartRepository.save(cart);
    }

    // Remove food from cart
    public Cart removeFromCart(Long userId, Long foodId) {

        Cart cart = getCart(userId);

        if (cart == null) {
            throw new NotFoundException("User not found");
        }

        cart.getItems().removeIf(
                item -> item.getFood().getId().equals(foodId)
        );

        return cartRepository.save(cart);
    }

    // Update food quantity
    public Cart updateQuantity(Long userId, Long foodId, int quantity) {

        Cart cart = getCart(userId);

        if (cart == null) {
            throw new NotFoundException("User not found");
        }

        if (quantity <= 0) {

            cart.getItems().removeIf(
                    item -> item.getFood().getId().equals(foodId)
            );

        } else {

            boolean itemFound = false;

            for (CartItem item : cart.getItems()) {

                if (item.getFood().getId().equals(foodId)) {

                    item.setQuantity(quantity);
                    itemFound = true;
                    break;
                }
            }

            if (!itemFound) {
                throw new NotFoundException("Food item not found in cart");
            }
        }

        return cartRepository.save(cart);
    }
    // Get cart of logged-in customer
    public Cart getCartForUser(String email) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }
        return getCart(user.getId());
    }

// Add food to logged-in customer's cart
    public Cart addToCartForUser(String email, Long foodId, int quantity) {
         User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }
        return addToCart(user.getId(), foodId, quantity);
    }

// Remove food from logged-in customer's cart
    public Cart removeFromCartForUser(String email, Long foodId) {
        User user = userRepository.findByEmail(email);
        if (user == null) {
            throw new NotFoundException("User not found");
        }
        return removeFromCart(user.getId(), foodId);
    }

// Update quantity in logged-in customer's cart
    public Cart updateQuantityForUser(
        String email, Long foodId, int quantity) {

            User user = userRepository.findByEmail(email);
            if (user == null) {
            throw new NotFoundException("User not found");
            }

        return updateQuantity(user.getId(), foodId, quantity);
    }
}
