package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.CartItem;
import com.example.foodiehub.dto.CartResponse;
import com.example.foodiehub.dto.CartItemResponse;
import com.example.foodiehub.service.CartService;

@RestController
@RequestMapping("/api/cart")
public class CartController {

    @Autowired
    private CartService cartService;

    // Get logged-in customer's cart
    @GetMapping
    public CartResponse getCart(Authentication authentication) {

        String email = authentication.getName();

        return convertToResponse(
                cartService.getCartForUser(email));
    }

    // Add food to cart
    @PostMapping("/add/{foodId}")
    public CartResponse addToCart(
            @PathVariable Long foodId,
            @RequestParam int quantity,
            Authentication authentication) {

        String email = authentication.getName();

        Cart cart = cartService.addToCartForUser(
                email, foodId, quantity);

        return convertToResponse(cart);
    }

    // Remove food from cart
    @DeleteMapping("/remove/{foodId}")
    public CartResponse removeFromCart(
            @PathVariable Long foodId,
            Authentication authentication) {

        String email = authentication.getName();

        Cart cart = cartService.removeFromCartForUser(
                email, foodId);

        return convertToResponse(cart);
    }

    // Update food quantity
    @PutMapping("/update/{foodId}")
    public CartResponse updateQuantity(
            @PathVariable Long foodId,
            @RequestParam int quantity,
            Authentication authentication) {

        String email = authentication.getName();

        Cart cart = cartService.updateQuantityForUser(
                email, foodId, quantity);

        return convertToResponse(cart);
    }

    // Convert Cart entity into CartResponse
    private CartResponse convertToResponse(Cart cart) {

        CartResponse response = new CartResponse();

        response.setId(cart.getId());
        response.setUserId(cart.getUser().getId());

        List<CartItemResponse> itemResponses = cart.getItems()
                .stream()
                .map(this::convertItemToResponse)
                .toList();

        response.setItems(itemResponses);

        double totalAmount = itemResponses.stream()
                .mapToDouble(CartItemResponse::getSubtotal)
                .sum();

        response.setTotalAmount(totalAmount);

        return response;
    }

    // Convert CartItem into CartItemResponse
    private CartItemResponse convertItemToResponse(CartItem item) {

        CartItemResponse response = new CartItemResponse();

        response.setId(item.getId());
        response.setFoodId(item.getFood().getId());
        response.setFoodName(item.getFood().getName());
        response.setQuantity(item.getQuantity());
        response.setPrice(item.getPrice());

        response.setSubtotal(
                item.getPrice() * item.getQuantity());

        return response;
    }
}


