package com.example.foodiehub.web;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.foodiehub.service.RestaurantService;
import com.example.foodiehub.service.FoodService;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Restaurant;

@Controller
public class RestaurantPageController {

    @Autowired
    private RestaurantService restaurantService;

    @Autowired
    private FoodService foodService;

    // Display all restaurants
    @GetMapping("/restaurants")
    public String restaurants(
            @RequestParam(required = false) String cuisine,
            @RequestParam(required = false) String city,
            Model model) {

        java.util.List<Restaurant> restaurants =
                restaurantService.getAllRestaurants();

        if (cuisine != null && !cuisine.isBlank()) {
            restaurants = restaurants.stream()
                    .filter(restaurant ->
                            restaurant.getCuisineType() != null
                            && restaurant.getCuisineType()
                                    .equalsIgnoreCase(cuisine))
                    .toList();
        }

        if (city != null && !city.isBlank()) {
            String cityKey = city.toLowerCase();
            restaurants = restaurants.stream()
                    .filter(restaurant ->
                            restaurant.getAddress() != null
                            && (restaurant.getAddress().toLowerCase().contains(cityKey)
                                || ("bengaluru".equals(cityKey)
                                    && (restaurant.getAddress().toLowerCase().contains("koramangala")
                                        || restaurant.getAddress().toLowerCase().contains("indiranagar")))
                                || ("hyderabad".equals(cityKey)
                                    && restaurant.getAddress().toLowerCase().contains("charminar"))
                                || ("mumbai".equals(cityKey)
                                    && (restaurant.getAddress().toLowerCase().contains("andheri")
                                        || restaurant.getAddress().toLowerCase().contains("bandra")))
                                || ("pune".equals(cityKey)
                                    && restaurant.getAddress().toLowerCase().contains("baner"))
                                || ("chennai".equals(cityKey)
                                    && restaurant.getAddress().toLowerCase().contains("mylapore"))
                                || ("indore".equals(cityKey)
                                    && restaurant.getAddress().toLowerCase().contains("indore"))))
                    .toList();
            model.addAttribute("selectedCity", city);
        }

        model.addAttribute(
                "restaurants",
                restaurants
        );

        return "restaurants";
    }

    // Display restaurant details and its food menu
    @GetMapping("/restaurants/{id}")
    public String restaurantDetails(
            @PathVariable Long id,
            Model model) {

        try {
            Restaurant restaurant =
                    restaurantService.getRestaurantById(id);

            java.util.List<Food> foods =
                    foodService.getFoodByRestaurantId(id);

            model.addAttribute(
                    "restaurant",
                    restaurant
            );

            model.addAttribute(
                    "foods",
                    foods
            );
            model.addAttribute(
                    "menuItems",
                    foods
            );

            return "restaurant-details";
        } catch (RuntimeException ex) {
            return "redirect:/restaurants?error=restaurant-not-found";
        }
    }
}
