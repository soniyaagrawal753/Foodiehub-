package com.example.foodiehub.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.repository.CartItemRepository;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.OrderItemRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.repository.UserRepository;

@Configuration
public class DataSeeder {

    @Bean
    ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean
    CommandLineRunner seedFoodieHub(
            RestaurantRepository restaurantRepository,
            FoodRepository foodRepository,
            UserRepository userRepository,
            OrderItemRepository orderItemRepository,
            CartItemRepository cartItemRepository,
            PasswordEncoder passwordEncoder) {
        return args -> {
            for (Food existingFood : foodRepository.findAll()) {
                String catalogText = (
                        existingFood.getName() + " "
                        + existingFood.getDescription()).toLowerCase();
                if ((catalogText.contains("chicken")
                        || catalogText.contains("mutton")
                        || catalogText.contains("fish")
                        || catalogText.contains("prawn")
                        || catalogText.contains("seafood")
                        || catalogText.contains("meat")
                        || catalogText.contains("beef")
                        || catalogText.contains("pork")
                        || catalogText.contains("bacon")
                        || catalogText.contains("egg")
                        || catalogText.contains("turkey"))
                        && !orderItemRepository.existsByFood_Id(existingFood.getId())) {
                    cartItemRepository.deleteByFood_Id(existingFood.getId());
                    foodRepository.delete(existingFood);
                }
            }

            User owner = userRepository.findByEmail("soniya@gmail.com");
            if (owner == null) {
                owner = userRepository.findByEmail("owner@foodiehub.com");
            }
            if (owner == null) {
                owner = new User();
                owner.setName("Soniya");
                owner.setEmail("soniya@gmail.com");
                owner.setPassword(passwordEncoder.encode("soniya123"));
                owner.setPhone("+919999999999");
                owner.setRole(Role.RESTAURANT_OWNER);
                owner = userRepository.save(owner);
            } else if (owner.getRole() != Role.RESTAURANT_OWNER
                    && owner.getRole() != Role.ADMIN) {
                return;
            }

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Spice Symphony",
                    "Modern Indian flavors with aromatic regional specialties.",
                    "Andheri West, Mumbai",
                    "Indian",
                    new String[][]{
                            {"Paneer Butter Masala", "Creamy tomato curry with tender paneer", "320", "Main Course"},
                            {"Paneer Tikka", "Charred paneer with peppers and house spices", "260", "Starters"},
                            {"Masala Dosa", "Crisp dosa with spiced potato and chutneys", "180", "Main Course"},
                            {"Dal Tadka", "Yellow lentils tempered with cumin and spices", "210", "Main Course"},
                            {"Veg Pulao", "Fragrant basmati rice with garden vegetables", "230", "Main Course"},
                            {"Gulab Jamun", "Soft milk dumplings in warm cardamom syrup", "140", "Desserts"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Dragon Flame",
                    "High-energy Chinese favorites, wok-fired and fresh.",
                    "Koramangala, Bengaluru",
                    "Chinese",
                    new String[][]{
                            {"Schezwan Noodles", "Wok noodles with vegetables and fiery sauce", "220", "Main Course"},
                            {"Chilli Paneer", "Crispy paneer tossed with peppers", "290", "Starters"},
                            {"Honey Chilli Potato", "Sweet, crunchy potato bites", "190", "Starters"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Pasta & Co.",
                    "Italian comfort food made with slow-simmered sauces.",
                    "Indiranagar, Bengaluru",
                    "Italian",
                    new String[][]{
                            {"Pesto Alfredo", "Creamy pasta with basil pesto and herbs", "310", "Main Course"},
                            {"Margherita Pizza", "Tomato, mozzarella and fresh basil", "350", "Pizza"},
                            {"Tiramisu", "Classic espresso and mascarpone dessert", "240", "Desserts"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Burger District",
                    "Big burgers, loaded fries and shakes for every craving.",
                    "Baner, Pune",
                    "American",
                    new String[][]{
                            {"Smoky BBQ Veg Burger", "Grilled vegetable patty, BBQ sauce and crispy onions", "280", "Burger"},
                            {"Peri Peri Fries", "Seasoned fries with spicy peri peri dust", "160", "Starters"},
                            {"Chocolate Shake", "Thick chocolate shake with cream", "190", "Beverages"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "The Green Bowl",
                    "Fresh, colorful bowls focused on wholesome ingredients.",
                    "Bandra West, Mumbai",
                    "Healthy",
                    new String[][]{
                            {"Mediterranean Bowl", "Falafel, hummus, vegetables and grains", "300", "Main Course"},
                            {"Avocado Toast", "Sourdough, avocado and lemon seasoning", "260", "Starters"},
                            {"Berry Smoothie", "Mixed berries, yogurt and honey", "210", "Beverages"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "South Spice",
                    "Authentic vegetarian South Indian breakfast and regional classics.",
                    "Mylapore, Chennai",
                    "South Indian",
                    new String[][]{
                            {"Idli Sambar", "Soft steamed idli with lentil sambar and chutney", "140", "Main Course"},
                            {"Medu Vada", "Crisp lentil doughnuts with coconut chutney", "150", "Starters"},
                            {"Vegetable Uttapam", "Savory rice pancake topped with vegetables", "180", "Main Course"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Royal Biryani House",
                    "Fragrant biryanis cooked in the traditional dum style.",
                    "Charminar, Hyderabad",
                    "Biryani",
                    new String[][]{
                            {"Hyderabadi Veg Dum Biryani", "Slow-cooked rice and vegetables with saffron", "340", "Main Course"},
                            {"Vegetable Biryani", "Basmati rice with garden vegetables", "240", "Main Course"},
                            {"Double Ka Meetha", "Traditional sweet bread pudding", "180", "Desserts"}
                    });

            seedRestaurant(restaurantRepository, foodRepository, owner,
                    "Indore Food Court",
                    "Popular vegetarian Indore street food and regional favourites.",
                    "Vijay Nagar, Indore",
                    "Indian",
                    new String[][]{
                            {"Poha Jalebi", "Classic Indore breakfast with crispy jalebi", "180", "Main Course"},
                            {"Indori Sev Kachori", "Spiced kachori topped with Indori sev", "220", "Starters"},
                            {"Dal Bafla", "Traditional wheat dumplings with dal", "260", "Main Course"}
                    });
        };
    }

    private void seedRestaurant(
            RestaurantRepository restaurantRepository,
            FoodRepository foodRepository,
            User owner,
            String name,
            String description,
            String address,
            String cuisine,
            String[][] foods) {
        Restaurant existingMatch = restaurantRepository.findAll().stream()
                .filter(existing -> existing.getName() != null
                        && existing.getName().equalsIgnoreCase(name))
                .findFirst()
                .orElse(null);

        if (existingMatch != null) {
            boolean updated = false;
            if (existingMatch.getOwner() == null) {
                existingMatch.setOwner(owner);
                updated = true;
            }
            if (existingMatch.getImageUrl() == null || existingMatch.getImageUrl().isBlank()) {
                existingMatch.setImageUrl(restaurantImage(cuisine));
                updated = true;
            }
            if (existingMatch.getPhone() == null || existingMatch.getPhone().isBlank()) {
                existingMatch.setPhone(restaurantPhone(name));
                updated = true;
            }
            if (updated) {
                restaurantRepository.save(existingMatch);
            }
            if (foodRepository.findByRestaurantId(existingMatch.getId()).isEmpty()) {
                syncFoods(foodRepository, existingMatch, foods);
            } else {
                refreshMismatchedSeededImages(foodRepository, existingMatch);
            }
            return;
        }

        Restaurant restaurant = new Restaurant();
        restaurant.setName(name);
        restaurant.setDescription(description);
        restaurant.setAddress(address);
        restaurant.setPhone(restaurantPhone(name));
        restaurant.setCuisineType(cuisine);
        restaurant.setOpen(true);
        restaurant.setOwner(owner);
        restaurant.setImageUrl(restaurantImage(cuisine));
        restaurant = restaurantRepository.save(restaurant);

        for (String[] foodData : foods) {
            Food food = new Food();
            food.setName(foodData[0]);
            food.setDescription(foodData[1]);
            food.setPrice(Double.parseDouble(foodData[2]));
            food.setCategory(foodData[3]);
            food.setAvailable(true);
            food.setRestaurant(restaurant);
            food.setImageUrl(foodImage(foodData[0], foodData[3]));
            foodRepository.save(food);
        }
    }

    private void syncFoods(
            FoodRepository foodRepository,
            Restaurant restaurant,
            String[][] foods) {
        for (String[] foodData : foods) {
            Food food = foodRepository.findByRestaurantId(restaurant.getId()).stream()
                    .filter(existing -> existing.getName().equalsIgnoreCase(foodData[0]))
                    .findFirst()
                    .orElse(new Food());

            food.setName(foodData[0]);
            food.setDescription(foodData[1]);
            food.setPrice(Double.parseDouble(foodData[2]));
            food.setCategory(foodData[3]);
            food.setAvailable(true);
            food.setRestaurant(restaurant);
            food.setImageUrl(foodImage(foodData[0], foodData[3]));
            foodRepository.save(food);
        }
    }

    private void refreshMismatchedSeededImages(
            FoodRepository foodRepository,
            Restaurant restaurant) {
        for (Food existing : foodRepository.findByRestaurantId(restaurant.getId())) {
            String lower = existing.getName() == null ? "" : existing.getName().toLowerCase();
            if (lower.contains("poha") || lower.contains("kachori")
                    || lower.contains("bafla") || lower.contains("avocado")) {
                String expected = foodImage(existing.getName(), existing.getCategory());
                if (!expected.equals(existing.getImageUrl())) {
                    existing.setImageUrl(expected);
                    foodRepository.save(existing);
                }
            }
        }
    }

    private String restaurantPhone(String restaurantName) {
        return switch (restaurantName) {
            case "Spice Symphony" -> "+919812345601";
            case "Dragon Flame" -> "+919812345602";
            case "Pasta & Co." -> "+919812345603";
            case "Burger District" -> "+919812345604";
            case "The Green Bowl" -> "+919812345605";
            case "South Spice" -> "+919812345606";
            case "Royal Biryani House" -> "+919812345607";
            case "Indore Food Court" -> "+919812345608";
            default -> "+919812345600";
        };
    }

    public static String restaurantImage(String cuisine) {
        if (cuisine == null) {
            return "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=1200&q=85";
        }
        return switch (cuisine) {
            case "Indian" -> "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=1200&q=85";
            case "Chinese" -> "https://images.unsplash.com/photo-1552566626-52f8b828add9?auto=format&fit=crop&w=1200&q=85";
            case "Italian" -> "https://images.unsplash.com/photo-1414235077428-338989a2e8c0?auto=format&fit=crop&w=1200&q=85";
            case "American" -> "https://images.unsplash.com/photo-1559339352-11d035aa65de?auto=format&fit=crop&w=1200&q=85";
            case "Healthy" -> "https://images.unsplash.com/photo-1498654896293-37aacf113fd9?auto=format&fit=crop&w=1200&q=85";
            case "South Indian" -> "https://images.unsplash.com/photo-1559329007-40df8a9345d8?auto=format&fit=crop&w=1200&q=85";
            default -> "https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=1200&q=85";
        };
    }

    public static String foodImage(String name, String category) {
        String lowerName = name == null ? "" : name.toLowerCase();
        String safeCategory = category == null ? "" : category;
        if (lowerName.contains("idli")) {
            return "https://images.unsplash.com/photo-1589301760014-d929f3979dbc?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("vada")) {
            return "https://upload.wikimedia.org/wikipedia/commons/c/c9/Aesthetic_Medu_Vadai.jpg";
        }
        if (lowerName.contains("uttapam")) {
            return "https://upload.wikimedia.org/wikipedia/commons/c/cd/Indian_Breakfast_Buffet_Platter.jpg";
        }
        if (lowerName.contains("pesto") || lowerName.contains("alfredo") || lowerName.contains("pasta")) {
            return "https://images.unsplash.com/photo-1551183053-bf91a1d81141?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("pizza")) {
            return "https://images.unsplash.com/photo-1579751626657-72bc17010498?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("tiramisu")) {
            return "https://images.unsplash.com/photo-1571115177098-24ec42ed204d?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("paneer")) {
            return lowerName.contains("tikka")
                    ? "https://images.unsplash.com/photo-1567188040759-fb8a883dc6d8?auto=format&fit=crop&w=700&q=85"
                    : "https://upload.wikimedia.org/wikipedia/commons/6/6f/Paneer_Butter_Masala_2.jpg";
        }
        if (lowerName.contains("dosa")) {
            return "https://images.unsplash.com/photo-1668236543090-82eba5ee5976?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("schezwan") || lowerName.contains("noodle")) {
            return "https://images.unsplash.com/photo-1612929633738-8fe44f7ec841?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("honey chilli potato") || lowerName.contains("potato")) {
            return "https://images.unsplash.com/photo-1639024471283-03518883512d?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("biryani")) {
            return "https://images.unsplash.com/photo-1599043513900-ed6fe01d3833?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("burger")) {
            return "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("fries")) {
            return "https://images.unsplash.com/photo-1573080496219-bb080dd4f877?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("shake") || lowerName.contains("smoothie")) {
            return lowerName.contains("berry")
                    ? "https://images.unsplash.com/photo-1553530666-ba11a7da3888?auto=format&fit=crop&w=700&q=85"
                    : "https://images.unsplash.com/photo-1577805947697-89e18249d767?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("bafla")) {
            return "https://commons.wikimedia.org/wiki/Special:FilePath/Daal_Bafla.jpg?width=700";
        }
        if (lowerName.contains("poha")) {
            return "https://commons.wikimedia.org/wiki/Special:FilePath/Poha_the_staple_breakfast_of_India,_with_Jalebi.jpg?width=700";
        }
        if (lowerName.contains("kachori")) {
            return "https://commons.wikimedia.org/wiki/Special:FilePath/Kachori_1121.jpg?width=700";
        }
        if (lowerName.contains("avocado")) {
            return "https://images.unsplash.com/photo-1541519227354-08fa5d50c44d?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("dal")) {
            return "https://images.unsplash.com/photo-1546833999-b9f581a1996d?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("pulao") || lowerName.contains("rice")) {
            return "https://images.unsplash.com/photo-1596797038530-2c107229654b?auto=format&fit=crop&w=700&q=85";
        }
        if (lowerName.contains("gulab")) {
            return "https://images.unsplash.com/photo-1666190092159-3171cf0fbb12?auto=format&fit=crop&w=700&q=85";
        }
        return switch (safeCategory) {
            case "Starters" -> "https://images.unsplash.com/photo-1601050690597-df0568f70950?auto=format&fit=crop&w=700&q=85";
            case "Pizza" -> "https://images.unsplash.com/photo-1574071319984-3bc21f1b7e54?auto=format&fit=crop&w=700&q=85";
            case "Burger" -> "https://images.unsplash.com/photo-1550547660-d9450f859349?auto=format&fit=crop&w=700&q=85";
            case "Desserts" -> "https://images.unsplash.com/photo-1551024506-0bccd828d307?auto=format&fit=crop&w=700&q=85";
            case "Beverages" -> "https://images.unsplash.com/photo-1577805947697-89e18249d767?auto=format&fit=crop&w=700&q=85";
            default -> "https://images.unsplash.com/photo-1547592180-85f173990554?auto=format&fit=crop&w=700&q=85";
        };
    }
}
