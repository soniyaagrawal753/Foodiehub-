package com.example.foodiehub.web;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.service.CartService;

@Controller
public class CartPageController {

    @Autowired
    private CartService cartService;

    // Display cart page
    @GetMapping("/cart")
    public String cartPage(Authentication authentication, Model model) {

        Cart cart = cartService.getCartForUser(authentication.getName());

        double total = cart.getItems().stream()
                .mapToDouble(item -> item.getPrice() * item.getQuantity())
                .sum();

        model.addAttribute("cart", cart);
        model.addAttribute("total", total);

        return "cart";
    }

    // Add food to cart
    @PostMapping("/cart/add/{foodId}")
    public String addToCart(
            @PathVariable Long foodId,
            @RequestParam(defaultValue = "1") int quantity,
            Authentication authentication) {

        try {
            cartService.addToCartForUser(
                    authentication.getName(),
                    foodId,
                    quantity
            );
            return "redirect:/cart";
        } catch (RuntimeException ex) {
            return "redirect:/cart?error=true";
        }
    }

    // Update cart item quantity
    @PostMapping("/cart/update/{foodId}")
    public String updateQuantity(
            @PathVariable Long foodId,
            @RequestParam int quantity,
            Authentication authentication) {

        try {
            cartService.updateQuantityForUser(
                    authentication.getName(),
                    foodId,
                    quantity
            );
            return "redirect:/cart";
        } catch (RuntimeException ex) {
            return "redirect:/cart?error=true";
        }
    }

    // Remove item from cart
    @PostMapping("/cart/remove/{foodId}")
    public String removeFromCart(
            @PathVariable Long foodId,
            Authentication authentication) {

        try {
            cartService.removeFromCartForUser(
                    authentication.getName(),
                    foodId
            );
            return "redirect:/cart";
        } catch (RuntimeException ex) {
            return "redirect:/cart?error=true";
        }
    }
}