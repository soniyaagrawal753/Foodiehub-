package com.example.foodiehub.service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

@Service
public class ChatbotService {

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${openai.api-url:https://api.openai.com/v1/chat/completions}")
    private String apiUrl;

    @Value("${openai.api-key:}")
    private String apiKey;

    @Value("${openai.model:gpt-4o-mini}")
    private String model;

    public String reply(String message, List<?> history) {
        if (message == null || message.isBlank()) {
            return "Tell me a craving, mood, cuisine, budget, or page (like profile, cart, or orders).";
        }

        String navigationTarget = resolveNavigation(message);
        if (navigationTarget != null) {
            return "Taking you there now.";
        }

        String catalog = buildCatalog();
        if (apiKey.isBlank()) {
            return localConcierge(message);
        }

        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("model", model);
            body.put("temperature", 0.8);

            ArrayNode messages = body.putArray("messages");
            ObjectNode system = messages.addObject();
            system.put("role", "system");
            system.put("content",
                    "You are FoodieHub's flavor concierge. You are warm, concise, and unique. "
                    + "Build recommendations from this live catalog only. Ask one useful follow-up "
                    + "when needed. Catalog: " + catalog);

            if (history != null) {
                int start = Math.max(0, history.size() - 10);
                for (int i = start; i < history.size(); i++) {
                    Object item = history.get(i);
                    if (item == null) continue;
                    try {
                        JsonNode node = objectMapper.valueToTree(item);
                        if (node.has("role") && node.has("content")) {
                            String role = node.get("role").asText();
                            if ("user".equals(role) || "assistant".equals(role)) {
                                ObjectNode historyMessage = messages.addObject();
                                historyMessage.put("role", role);
                                historyMessage.put("content", node.get("content").asText());
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            ObjectNode user = messages.addObject();
            user.put("role", "user");
            user.put("content", message);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            objectMapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(
                    request,
                    HttpResponse.BodyHandlers.ofString());

            JsonNode result = objectMapper.readTree(response.body());
            if (result.has("choices") && result.get("choices").size() > 0) {
                return result.get("choices").get(0)
                        .get("message").get("content").asText();
            }
        } catch (Exception ignored) {
        }

        return localConcierge(message);
    }

    public String resolveNavigation(String message) {
        if (message == null) {
            return null;
        }

        String lower = message.toLowerCase().replaceAll("[^a-z0-9]+", " ").trim();
        boolean hasNavIntent = lower.contains("take")
                || lower.contains("open")
                || lower.contains("show")
                || lower.contains("go to")
                || lower.contains("goto")
                || lower.contains("navigate")
                || lower.contains("visit")
                || lower.contains("bring me")
                || lower.contains("redirect");

        if (!hasNavIntent) {
            return null;
        }

        // 1. Direct app pages
        if (containsWord(lower, "profile") || containsWord(lower, "account")) {
            return "/profile";
        }
        if (containsWord(lower, "checkout")) {
            return "/checkout";
        }
        if (containsWord(lower, "cart") || containsWord(lower, "bag")) {
            return "/cart";
        }
        if (containsWord(lower, "orders") || containsWord(lower, "my order")
                || containsWord(lower, "track")) {
            return "/my-orders";
        }
        if (lower.contains("owner dashboard") || lower.contains("owner page")) {
            return "/owner/dashboard";
        }
        if (lower.contains("admin dashboard") || lower.contains("admin page")) {
            return "/admin/dashboard";
        }
        if (containsWord(lower, "login") || lower.contains("sign in")) {
            return "/login";
        }
        if (containsWord(lower, "register") || lower.contains("sign up")) {
            return "/register";
        }
        if (containsWord(lower, "home") || lower.contains("main page")) {
            return "/";
        }

        // 2. Cuisines
        String[] cuisines = {
                "South Indian", "Italian", "Chinese",
                "American", "Healthy", "Biryani", "Indian"
        };

        List<Restaurant> restaurants = restaurantRepository.findAll();

        for (String cuisine : cuisines) {
            String normalized = cuisine.toLowerCase();
            boolean matched = lower.contains(normalized);
            if (cuisine.equals("South Indian")) {
                matched = lower.contains("south indian")
                        || lower.contains("south indian food")
                        || lower.contains("suth indian")
                        || lower.contains("suthindian");
            }

            if (matched) {
                boolean hasCuisine = restaurants.stream()
                        .anyMatch(item ->
                                item.getCuisineType() != null
                                && item.getCuisineType().equalsIgnoreCase(cuisine));

                if (hasCuisine) {
                    return "/restaurants?cuisine=" + cuisine.replace(" ", "%20");
                }
            }
        }

        // 3. Specific restaurant name
        for (Restaurant restaurant : restaurants) {
            if (restaurant.getId() != null && restaurant.getName() != null) {
                String cleanName = restaurant.getName().toLowerCase()
                        .replaceAll("[^a-z0-9]+", " ").trim();
                if (!cleanName.isEmpty() && lower.contains(cleanName)) {
                    return "/restaurants/" + restaurant.getId();
                }
            }
        }

        // 4. Cities
        String[] cities = {"Bengaluru", "Mumbai", "Pune", "Chennai", "Hyderabad", "Indore"};
        for (String city : cities) {
            if (containsWord(lower, city.toLowerCase())) {
                return "/restaurants?city=" + URLEncoder.encode(city, StandardCharsets.UTF_8);
            }
        }

        // 5. General restaurants/menu page
        if (containsWord(lower, "restaurant") || containsWord(lower, "restaurants")
                || containsWord(lower, "menu") || containsWord(lower, "food")) {
            return "/restaurants";
        }

        return null;
    }

    private boolean containsWord(String text, String phrase) {
        return (" " + text + " ").contains(" " + phrase + " ");
    }

    private String buildCatalog() {
        List<Restaurant> restaurants = restaurantRepository.findAll();
        List<Food> foods = foodRepository.findAll();
        StringBuilder catalog = new StringBuilder();

        for (Restaurant restaurant : restaurants) {
            catalog.append(restaurant.getName())
                    .append(" (").append(restaurant.getCuisineType()).append("), ");
        }

        catalog.append(" Foods: ");
        for (Food food : foods) {
            if (food.isAvailable()) {
                catalog.append(food.getName())
                        .append(" ₹").append((int) food.getPrice())
                        .append(", ");
            }
        }
        return catalog.toString();
    }

    private String localConcierge(String message) {
        String lower = message.toLowerCase().trim();
        String clean = lower.replaceAll("[^a-z0-9]+", " ").trim();

        if (clean.matches("(hi|hello|hey|hii|hola|namaste)(\\s+there)?")) {
            return "Hi! Tell me a craving (e.g. spicy, sweet, pizza, dosa), a budget (e.g. under ₹250), "
                    + "or ask me to open a page like restaurants, cart, orders, or profile.";
        }

        List<Food> availableFoods = foodRepository.findAll().stream()
                .filter(Food::isAvailable)
                .toList();

        // Check budget limit (e.g. "under 250", "below ₹300", "cheap", "budget")
        Double maxPrice = extractBudgetLimit(lower);
        if (maxPrice != null) {
            List<Food> matches = availableFoods.stream()
                    .filter(food -> food.getPrice() <= maxPrice)
                    .sorted((a, b) -> Double.compare(a.getPrice(), b.getPrice()))
                    .limit(5)
                    .toList();
            if (matches.isEmpty()) {
                return "I couldn't find available dishes under ₹" + maxPrice.intValue()
                        + ". Try a slightly higher budget or ask to open restaurants.";
            }
            return "Top picks under ₹" + maxPrice.intValue() + ": " + formatFoodSuggestions(matches);
        }

        // Match food names, categories, descriptions, or restaurant cuisines
        String[] tokens = clean.split("\\s+");
        List<Food> matchedFoods = availableFoods.stream()
                .filter(food -> matchesQuery(food, lower, tokens))
                .limit(5)
                .toList();

        if (!matchedFoods.isEmpty()) {
            return "Here are fresh options for you: " + formatFoodSuggestions(matchedFoods);
        }

        if (lower.contains("spicy") || lower.contains("hot")) {
            List<Food> spicy = availableFoods.stream()
                    .filter(f -> containsAny(f, "schezwan", "chilli", "peri", "tikka", "masala", "kachori", "biryani"))
                    .limit(5)
                    .toList();
            if (!spicy.isEmpty()) {
                return "For something bold and spicy, try: " + formatFoodSuggestions(spicy);
            }
        }

        if (lower.contains("sweet") || lower.contains("dessert")) {
            List<Food> sweets = availableFoods.stream()
                    .filter(f -> "Desserts".equalsIgnoreCase(f.getCategory())
                            || containsAny(f, "sweet", "gulab", "tiramisu", "jalebi", "meetha", "shake"))
                    .limit(5)
                    .toList();
            if (!sweets.isEmpty()) {
                return "Sweet treats you can order right now: " + formatFoodSuggestions(sweets);
            }
        }

        List<Food> sample = availableFoods.stream().limit(4).toList();
        if (sample.isEmpty()) {
            return "No dishes are available right now—check back soon or open Restaurants to browse.";
        }
        return "Try asking for a mood, budget (like 'under ₹250'), cuisine, or page ('open my profile'). "
                + "Popular right now: " + formatFoodSuggestions(sample);
    }

    private Double extractBudgetLimit(String lower) {
        Matcher matcher = Pattern.compile("(?:under|below|less than|within|max|budget)\\s*(?:rs\\.?|inr|₹)?\\s*(\\d{2,5})")
                .matcher(lower);
        if (matcher.find()) {
            return Double.parseDouble(matcher.group(1));
        }
        if (lower.contains("cheap") || lower.contains("budget")) {
            return 220.0;
        }
        return null;
    }

    private boolean matchesQuery(Food food, String lower, String[] tokens) {
        String combined = (
                (food.getName() != null ? food.getName() : "") + " "
                + (food.getCategory() != null ? food.getCategory() : "") + " "
                + (food.getDescription() != null ? food.getDescription() : "") + " "
                + (food.getRestaurant() != null ? food.getRestaurant().getName() + " " + food.getRestaurant().getCuisineType() : "")
        ).toLowerCase();

        if (combined.contains(lower)) {
            return true;
        }
        for (String token : tokens) {
            if (token.length() >= 3 && !STOP_WORDS.contains(token) && combined.contains(token)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAny(Food food, String... keywords) {
        String text = ((food.getName() != null ? food.getName() : "") + " "
                + (food.getDescription() != null ? food.getDescription() : "")).toLowerCase();
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private String formatFoodSuggestions(List<Food> foods) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < foods.size(); i++) {
            Food food = foods.get(i);
            if (i > 0) {
                sb.append(" • ");
            }
            sb.append(food.getName())
                    .append(" (₹").append((int) food.getPrice());
            if (food.getRestaurant() != null && food.getRestaurant().getName() != null) {
                sb.append(" at ").append(food.getRestaurant().getName());
            }
            sb.append(")");
        }
        return sb.toString();
    }

    private static final java.util.Set<String> STOP_WORDS = java.util.Set.of(
            "the", "for", "and", "with", "want", "some", "food", "dish", "meal",
            "please", "suggest", "recommend", "give", "show", "find", "need", "craving"
    );
}

