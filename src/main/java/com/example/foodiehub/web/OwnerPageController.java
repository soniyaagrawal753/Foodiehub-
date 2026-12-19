package com.example.foodiehub.web;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.foodiehub.config.DataSeeder;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.enums.OrderStatus;
import com.example.foodiehub.service.FoodService;
import com.example.foodiehub.service.OrderService;
import com.example.foodiehub.service.RestaurantService;

@Controller
@RequestMapping("/owner")
public class OwnerPageController {

    @Autowired
    private RestaurantService restaurantService;

    @Autowired
    private FoodService foodService;

    @Autowired
    private OrderService orderService;

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    @GetMapping("/dashboard")
    public String dashboard(Authentication authentication, Model model) {
        String email = authentication.getName();
        boolean admin = isAdmin(authentication);

        List<Restaurant> restaurants = restaurantService.getRestaurantsForUser(email, admin);
        List<Order> orders = orderService.getOrdersForOwner(email, admin);
        long totalFoods = foodService.countFoodsForUser(email, admin);

        long activeOrders = orders.stream()
                .filter(order -> order.getStatus() == OrderStatus.PLACED
                        || order.getStatus() == OrderStatus.CONFIRMED
                        || order.getStatus() == OrderStatus.PREPARING
                        || order.getStatus() == OrderStatus.OUT_FOR_DELIVERY)
                .count();

        double revenue = orders.stream()
                .filter(order -> order.getStatus() == OrderStatus.DELIVERED)
                .mapToDouble(Order::getTotalAmount)
                .sum();

        List<Order> recentOrders = orders.stream().limit(5).toList();

        model.addAttribute("totalRestaurants", restaurants.size());
        model.addAttribute("totalFoods", totalFoods);
        model.addAttribute("activeOrders", activeOrders);
        model.addAttribute("revenue", revenue);
        model.addAttribute("totalOrders", orders.size());
        model.addAttribute("restaurants", restaurants);
        model.addAttribute("recentOrders", recentOrders);

        return "owner/dashboard";
    }

    @GetMapping("/restaurant/new")
    public String newRestaurantForm(Model model) {
        Restaurant restaurant = new Restaurant();
        restaurant.setOpen(true);
        model.addAttribute("restaurant", restaurant);
        return "owner/restaurant-form";
    }

    @GetMapping("/restaurant/edit/{id}")
    public String editRestaurantForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model) {
        try {
            Restaurant restaurant = restaurantService.getRestaurantForOwner(
                    id, authentication.getName(), isAdmin(authentication));
            model.addAttribute("restaurant", restaurant);
            return "owner/restaurant-form";
        } catch (RuntimeException ex) {
            return "redirect:/owner/dashboard?error=true";
        }
    }

    @PostMapping("/restaurant/save")
    public String saveRestaurant(
            @RequestParam(required = false) Long id,
            @RequestParam String name,
            @RequestParam String description,
            @RequestParam String cuisineType,
            @RequestParam String phone,
            @RequestParam String address,
            @RequestParam(defaultValue = "false") boolean open,
            Authentication authentication) {
        String email = authentication.getName();
        boolean admin = isAdmin(authentication);

        Restaurant restaurant = new Restaurant();
        restaurant.setName(name.trim());
        restaurant.setDescription(description.trim());
        restaurant.setCuisineType(cuisineType.trim());
        restaurant.setPhone(phone.trim());
        restaurant.setAddress(address.trim());
        restaurant.setOpen(open);

        try {
            if (id == null) {
                restaurant.setImageUrl(DataSeeder.restaurantImage(cuisineType.trim()));
                restaurantService.addRestaurantForOwner(restaurant, email);
            } else {
                restaurantService.updateRestaurantForOwner(id, restaurant, email, admin);
            }
            return "redirect:/owner/dashboard?saved=true";
        } catch (RuntimeException ex) {
            return "redirect:/owner/dashboard?error=true";
        }
    }

    @GetMapping("/food/new")
    public String newFoodForm(
            @RequestParam(required = false) Long restaurantId,
            Authentication authentication,
            Model model) {
        Food food = new Food();
        food.setAvailable(true);

        List<Restaurant> restaurants = restaurantService.getRestaurantsForUser(
                authentication.getName(), isAdmin(authentication));

        model.addAttribute("food", food);
        model.addAttribute("restaurants", restaurants);
        model.addAttribute("selectedRestaurantId", restaurantId);
        return "owner/food-form";
    }

    @GetMapping("/food/edit/{id}")
    public String editFoodForm(
            @PathVariable Long id,
            Authentication authentication,
            Model model) {
        String email = authentication.getName();
        boolean admin = isAdmin(authentication);

        try {
            Food food = foodService.getFoodForOwner(id, email, admin);
            List<Restaurant> restaurants = restaurantService.getRestaurantsForUser(email, admin);
            model.addAttribute("food", food);
            model.addAttribute("restaurants", restaurants);
            model.addAttribute("selectedRestaurantId",
                    food.getRestaurant() != null ? food.getRestaurant().getId() : null);
            return "owner/food-form";
        } catch (RuntimeException ex) {
            return "redirect:/owner/dashboard?error=true";
        }
    }

    @PostMapping("/food/save")
    public String saveFood(
            @RequestParam(required = false) Long id,
            @RequestParam Long restaurantId,
            @RequestParam String name,
            @RequestParam String description,
            @RequestParam double price,
            @RequestParam String category,
            @RequestParam(defaultValue = "false") boolean available,
            Authentication authentication) {
        String email = authentication.getName();
        boolean admin = isAdmin(authentication);

        Food food = new Food();
        food.setName(name.trim());
        food.setDescription(description.trim());
        food.setPrice(price);
        food.setCategory(category.trim());
        food.setAvailable(available);

        Restaurant restaurant = new Restaurant();
        restaurant.setId(restaurantId);
        food.setRestaurant(restaurant);

        try {
            if (id == null) {
                food.setImageUrl(DataSeeder.foodImage(name.trim(), category.trim()));
                foodService.addFoodForOwner(food, email, admin);
            } else {
                foodService.updateFoodForOwner(id, food, email, admin);
            }
            return "redirect:/owner/dashboard?foodSaved=true";
        } catch (RuntimeException ex) {
            return "redirect:/owner/dashboard?error=true";
        }
    }

    @GetMapping("/orders")
    public String manageOrders(Authentication authentication, Model model) {
        List<Order> orders = orderService.getOrdersForOwner(
                authentication.getName(), isAdmin(authentication));
        model.addAttribute("orders", orders);
        return "owner/orders";
    }

    @PostMapping("/orders/{id}/status")
    public String updateOrderStatus(
            @PathVariable Long id,
            @RequestParam String status,
            Authentication authentication) {
        try {
            OrderStatus nextStatus = OrderStatus.valueOf(status);
            orderService.updateOrderStatusForOwner(
                    id, nextStatus, authentication.getName(), isAdmin(authentication));
            return "redirect:/owner/orders?updated=true";
        } catch (IllegalArgumentException | NullPointerException ex) {
            return "redirect:/owner/orders?error=true";
        } catch (RuntimeException ex) {
            return "redirect:/owner/orders?error=true";
        }
    }
}
