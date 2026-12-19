package com.example.foodiehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.CartItem;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.OrderItem;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.entity.WhatsAppNotification;
import com.example.foodiehub.enums.OrderStatus;
import com.example.foodiehub.enums.PaymentMethod;
import com.example.foodiehub.enums.PaymentStatus;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.enums.WhatsAppNotificationType;
import com.example.foodiehub.repository.CartItemRepository;
import com.example.foodiehub.repository.CartRepository;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.OrderRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.repository.UserRepository;
import com.example.foodiehub.repository.WhatsAppNotificationRepository;
import com.example.foodiehub.service.AuthenticationService;
import com.example.foodiehub.service.CartService;
import com.example.foodiehub.service.ChatbotService;
import com.example.foodiehub.service.CustomerUserDetailsService;
import com.example.foodiehub.service.JwtService;
import com.example.foodiehub.service.OrderService;
import com.example.foodiehub.service.PaymentService;
import com.example.foodiehub.service.RestaurantService;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.service.WhatsAppNotificationService;
import com.example.foodiehub.config.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;

class FoodiehubServiceTests {

    @Test
    void orderServicePlacesOrderAndClearsCart() {
        OrderRepository orderRepository = Mockito.mock(OrderRepository.class);
        CartRepository cartRepository = Mockito.mock(CartRepository.class);
        UserRepository userRepository = Mockito.mock(UserRepository.class);

        User customer = new User();
        customer.setId(1L);
        customer.setEmail("cust@example.com");
        customer.setRole(Role.CUSTOMER);

        Restaurant restaurant = new Restaurant();
        restaurant.setId(10L);
        restaurant.setName("Spice Symphony");
        restaurant.setOpen(true);

        Food food = new Food();
        food.setId(100L);
        food.setName("Paneer Tikka");
        food.setPrice(260.0);
        food.setAvailable(true);
        food.setRestaurant(restaurant);

        CartItem cartItem = new CartItem();
        cartItem.setFood(food);
        cartItem.setQuantity(2);
        cartItem.setPrice(260.0);

        Cart cart = new Cart();
        cart.setId(5L);
        cart.setUser(customer);
        cart.setItems(new ArrayList<>(List.of(cartItem)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(cartRepository.findByUserId(1L)).thenReturn(cart);
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            o.setId(50L);
            return o;
        });

        OrderService orderService = new OrderService();
        ReflectionTestUtils.setField(orderService, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(orderService, "cartRepository", cartRepository);
        ReflectionTestUtils.setField(orderService, "userRepository", userRepository);

        Order placed = orderService.placeOrder(1L);
        assertEquals(OrderStatus.PLACED, placed.getStatus());
        assertEquals(520.0, placed.getTotalAmount());
        assertTrue(cart.getItems().isEmpty());
        verify(cartRepository).save(cart);
    }

    @Test
    void orderServiceRejectsOrderForClosedRestaurant() {
        OrderRepository orderRepository = Mockito.mock(OrderRepository.class);
        CartRepository cartRepository = Mockito.mock(CartRepository.class);
        UserRepository userRepository = Mockito.mock(UserRepository.class);

        User customer = new User();
        customer.setId(1L);

        Restaurant closed = new Restaurant();
        closed.setId(10L);
        closed.setName("Closed Cafe");
        closed.setOpen(false);

        Food food = new Food();
        food.setId(100L);
        food.setAvailable(true);
        food.setRestaurant(closed);

        CartItem item = new CartItem();
        item.setFood(food);
        item.setQuantity(1);
        item.setPrice(100.0);

        Cart cart = new Cart();
        cart.setUser(customer);
        cart.setItems(new ArrayList<>(List.of(item)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(cartRepository.findByUserId(1L)).thenReturn(cart);

        OrderService orderService = new OrderService();
        ReflectionTestUtils.setField(orderService, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(orderService, "cartRepository", cartRepository);
        ReflectionTestUtils.setField(orderService, "userRepository", userRepository);

        assertThrows(RuntimeException.class, () -> orderService.placeOrder(1L));
    }

    @Test
    void orderServiceUsesOrderedQueryForUserOrders() {
        OrderRepository orderRepository = Mockito.mock(OrderRepository.class);
        Order order = new Order();
        order.setId(7L);
        when(orderRepository.findByUserIdOrderByOrderDateDesc(1L)).thenReturn(List.of(order));

        OrderService orderService = new OrderService();
        ReflectionTestUtils.setField(orderService, "orderRepository", orderRepository);

        List<Order> result = orderService.getUserOrders(1L);
        assertEquals(1, result.size());
        verify(orderRepository).findByUserIdOrderByOrderDateDesc(1L);
    }

    @Test
    void restaurantServiceCleansUpFoodsAndCartItemsOnDelete() {
        RestaurantRepository restaurantRepository = Mockito.mock(RestaurantRepository.class);
        UserRepository userRepository = Mockito.mock(UserRepository.class);
        FoodRepository foodRepository = Mockito.mock(FoodRepository.class);
        OrderRepository orderRepository = Mockito.mock(OrderRepository.class);
        CartItemRepository cartItemRepository = Mockito.mock(CartItemRepository.class);

        Restaurant restaurant = new Restaurant();
        restaurant.setId(10L);

        Food food = new Food();
        food.setId(22L);
        food.setRestaurant(restaurant);

        when(restaurantRepository.findById(10L)).thenReturn(Optional.of(restaurant));
        when(orderRepository.existsByRestaurantId(10L)).thenReturn(false);
        when(foodRepository.findByRestaurantId(10L)).thenReturn(List.of(food));

        RestaurantService service = new RestaurantService();
        ReflectionTestUtils.setField(service, "restaurantRepository", restaurantRepository);
        ReflectionTestUtils.setField(service, "userRepository", userRepository);
        ReflectionTestUtils.setField(service, "foodRepository", foodRepository);
        ReflectionTestUtils.setField(service, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(service, "cartItemRepository", cartItemRepository);

        service.deleteRestaurantForOwner(10L, "admin@foodiehub.com", true);

        verify(cartItemRepository).deleteByFood_Id(22L);
        verify(foodRepository).deleteAll(List.of(food));
        verify(restaurantRepository).delete(restaurant);
    }

    @Test
    void cartServiceRejectsMixingRestaurants() {
        CartRepository cartRepository = Mockito.mock(CartRepository.class);
        UserRepository userRepository = Mockito.mock(UserRepository.class);
        FoodRepository foodRepository = Mockito.mock(FoodRepository.class);

        Restaurant r1 = new Restaurant();
        r1.setId(1L);
        Restaurant r2 = new Restaurant();
        r2.setId(2L);

        Food f1 = new Food();
        f1.setId(10L);
        f1.setAvailable(true);
        f1.setRestaurant(r1);

        Food f2 = new Food();
        f2.setId(20L);
        f2.setAvailable(true);
        f2.setRestaurant(r2);

        CartItem existing = new CartItem();
        existing.setFood(f1);
        existing.setQuantity(1);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>(List.of(existing)));

        when(cartRepository.findByUserId(1L)).thenReturn(cart);
        when(foodRepository.findById(20L)).thenReturn(Optional.of(f2));

        CartService cartService = new CartService();
        ReflectionTestUtils.setField(cartService, "cartRepository", cartRepository);
        ReflectionTestUtils.setField(cartService, "userRepository", userRepository);
        ReflectionTestUtils.setField(cartService, "foodRepository", foodRepository);

        assertThrows(RuntimeException.class, () -> cartService.addToCart(1L, 20L, 1));
    }

    @Test
    void userServiceNormalizesEmailAndHashesPassword() {
        UserRepository userRepository = Mockito.mock(UserRepository.class);
        when(userRepository.findByEmail("test@example.com")).thenReturn(null);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        UserService userService = new UserService();
        ReflectionTestUtils.setField(userService, "userRepository", userRepository);
        ReflectionTestUtils.setField(userService, "passwordEncoder", new BCryptPasswordEncoder());

        User user = new User();
        user.setName("  Test User  ");
        user.setEmail("  Test@Example.com ");
        user.setPassword("password123");
        user.setPhone("9876543210");
        user.setRole(Role.CUSTOMER);

        User saved = userService.saveUser(user);
        assertEquals("test@example.com", saved.getEmail());
        assertEquals("Test User", saved.getName());
    }

    @Test
    void whatsAppServiceNormalizesPhoneAndProcessesWebhookStatus() {
        WhatsAppNotificationRepository repo = Mockito.mock(WhatsAppNotificationRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        WhatsAppNotificationService service = new WhatsAppNotificationService();
        ReflectionTestUtils.setField(service, "notificationRepository", repo);
        ReflectionTestUtils.setField(service, "userRepository", userRepo);
        ReflectionTestUtils.setField(service, "objectMapper", new ObjectMapper());
        ReflectionTestUtils.setField(service, "defaultCountryCode", "91");
        ReflectionTestUtils.setField(service, "verifyToken", "my-token");

        assertEquals("919876543210", service.normalizePhone("9876543210"));
        assertEquals("919876543210", service.normalizePhone("+91 98765-43210"));
        assertTrue(service.verifyWebhookToken("subscribe", "my-token"));
        assertFalse(service.verifySignature(null, "{}"));

        WhatsAppNotification existing = new WhatsAppNotification();
        existing.setMetaMessageId("wamid.123");
        existing.setNotificationType(WhatsAppNotificationType.ORDER_PLACED);
        existing.setDeliveryStatus(WhatsAppDeliveryStatus.SENT);

        when(repo.findByMetaMessageId("wamid.123")).thenReturn(Optional.of(existing));

        String webhookJson = """
                {"entry":[{"changes":[{"value":{"statuses":[{"id":"wamid.123","status":"delivered"}]}}]}]}
                """;
        service.processWebhookPayload(webhookJson);

        assertEquals(WhatsAppDeliveryStatus.DELIVERED, existing.getDeliveryStatus());
        verify(repo).save(existing);

        String authErr = service.formatMetaApiError(401,
                "{\"error\":{\"message\":\"Authentication Error\",\"code\":190,\"type\":\"OAuthException\"}}");
        assertTrue(authErr.contains("WHATSAPP_ACCESS_TOKEN"));
        assertTrue(authErr.contains("expired or invalid"));

        Restaurant restaurant = new Restaurant();
        restaurant.setName("Spice Symphony");

        Food paneer = new Food();
        paneer.setName("Paneer Butter Masala");
        OrderItem item1 = new OrderItem();
        item1.setFood(paneer);
        item1.setQuantity(1);
        item1.setPrice(230.0);

        Food naan = new Food();
        naan.setName("Butter Naan");
        OrderItem item2 = new OrderItem();
        item2.setFood(naan);
        item2.setQuantity(2);
        item2.setPrice(45.5);

        Order order = new Order();
        order.setId(22L);
        order.setRestaurant(restaurant);
        order.setStatus(OrderStatus.PLACED);
        order.setTotalAmount(321.0);
        order.setItems(List.of(item1, item2));

        String formatted = service.buildOrderMessage(order, "Spice Symphony");
        assertTrue(formatted.contains("🍽️ *FoodieHub*"));
        assertTrue(formatted.contains("Your order is confirmed! ✅"));
        assertTrue(formatted.contains("🧾 Order: #22"));
        assertTrue(formatted.contains("🏪 Restaurant: Spice Symphony"));
        assertTrue(formatted.contains("🍛 *Order Items:*"));
        assertTrue(formatted.contains("• Paneer Butter Masala × 1 – ₹230"));
        assertTrue(formatted.contains("• Butter Naan × 2 – ₹91"));
        assertTrue(formatted.contains("📦 Status: *PLACED*"));
        assertTrue(formatted.contains("💰 Total: *₹321.00*"));
        assertTrue(formatted.contains("Thank you for ordering with FoodieHub! ❤️"));
    }

    @Test
    void userServiceResolvesBoyAndGirlAvatars() {
        UserService userService = new UserService();

        User explicitGirl = new User();
        explicitGirl.setName("Alex");
        explicitGirl.setGender("FEMALE");
        assertEquals("FEMALE", userService.resolveAvatarGender(explicitGirl));

        User explicitBoy = new User();
        explicitBoy.setName("Soniya");
        explicitBoy.setGender("MALE");
        assertEquals("MALE", userService.resolveAvatarGender(explicitBoy));

        User inferredGirl = new User();
        inferredGirl.setName("Soniya Agrawal");
        assertEquals("FEMALE", userService.resolveAvatarGender(inferredGirl));

        User shraddha = new User();
        shraddha.setName("Shraddha Sharma");
        assertEquals("FEMALE", userService.resolveAvatarGender(shraddha));

        User inferredBoy = new User();
        inferredBoy.setName("Rahul Sharma");
        assertEquals("MALE", userService.resolveAvatarGender(inferredBoy));

        User aditya = new User();
        aditya.setName("Aditya Verma");
        assertEquals("MALE", userService.resolveAvatarGender(aditya));
    }

    @Test
    void chatbotResolvesPagesCuisinesRestaurantsAndBudgetReplies() {
        RestaurantRepository restaurantRepository = Mockito.mock(RestaurantRepository.class);
        FoodRepository foodRepository = Mockito.mock(FoodRepository.class);

        Restaurant southIndian = new Restaurant();
        southIndian.setId(6L);
        southIndian.setName("South Spice");
        southIndian.setCuisineType("South Indian");

        Food idli = new Food();
        idli.setName("Idli Sambar");
        idli.setCategory("Main Course");
        idli.setPrice(140);
        idli.setAvailable(true);
        idli.setRestaurant(southIndian);

        Food dosa = new Food();
        dosa.setName("Masala Dosa");
        dosa.setCategory("Main Course");
        dosa.setPrice(280);
        dosa.setAvailable(true);
        dosa.setRestaurant(southIndian);

        when(restaurantRepository.findAll()).thenReturn(List.of(southIndian));
        when(foodRepository.findAll()).thenReturn(List.of(idli, dosa));

        ChatbotService chatbot = new ChatbotService();
        ReflectionTestUtils.setField(chatbot, "restaurantRepository", restaurantRepository);
        ReflectionTestUtils.setField(chatbot, "foodRepository", foodRepository);
        ReflectionTestUtils.setField(chatbot, "apiKey", "");

        assertEquals("/profile", chatbot.resolveNavigation("take me to the profile page"));
        assertEquals("/cart", chatbot.resolveNavigation("open my cart"));
        assertEquals("/my-orders", chatbot.resolveNavigation("show my orders"));
        assertEquals("/restaurants?cuisine=South%20Indian",
                chatbot.resolveNavigation("Take me to the South Indian food section"));
        assertEquals("/restaurants/6", chatbot.resolveNavigation("open South Spice"));
        assertEquals("/restaurants?city=Indore", chatbot.resolveNavigation("show food in Indore"));

        assertEquals("Taking you there now.", chatbot.reply("take me to the profile page", List.of()));

        String budgetReply = chatbot.reply("suggest food under ₹200", List.of());
        assertTrue(budgetReply.contains("Idli Sambar"));
        assertTrue(!budgetReply.contains("Masala Dosa"));
    }

    @Test
    void paymentServiceCreatesDemoOrderAndVerifiesRazorpaySignature() {
        CartRepository cartRepository = Mockito.mock(CartRepository.class);
        UserRepository userRepository = Mockito.mock(UserRepository.class);
        OrderRepository orderRepository = Mockito.mock(OrderRepository.class);
        OrderService orderService = Mockito.mock(OrderService.class);

        User customer = new User();
        customer.setId(2L);
        customer.setName("Shraddha");
        customer.setEmail("shraddha@gmail.com");
        customer.setPhone("9876543210");

        Restaurant restaurant = new Restaurant();
        restaurant.setId(10L);
        restaurant.setName("Pasta & Co.");
        restaurant.setOpen(true);

        Food food = new Food();
        food.setId(20L);
        food.setName("Margherita Pizza");
        food.setPrice(350.0);
        food.setAvailable(true);
        food.setRestaurant(restaurant);

        CartItem item = new CartItem();
        item.setFood(food);
        item.setQuantity(2);
        item.setPrice(350.0);

        Cart cart = new Cart();
        cart.setUser(customer);
        cart.setItems(new ArrayList<>(List.of(item)));

        when(userRepository.findByEmail("shraddha@gmail.com")).thenReturn(customer);
        when(cartRepository.findByUserId(2L)).thenReturn(cart);

        PaymentService paymentService = new PaymentService();
        ReflectionTestUtils.setField(paymentService, "cartRepository", cartRepository);
        ReflectionTestUtils.setField(paymentService, "userRepository", userRepository);
        ReflectionTestUtils.setField(paymentService, "orderRepository", orderRepository);
        ReflectionTestUtils.setField(paymentService, "orderService", orderService);
        ReflectionTestUtils.setField(paymentService, "objectMapper", new ObjectMapper());
        ReflectionTestUtils.setField(paymentService, "keyId", "");
        ReflectionTestUtils.setField(paymentService, "keySecret", "");

        PaymentService.CreatePaymentResponse demo =
                paymentService.createPaymentOrder("shraddha@gmail.com");
        assertEquals("DEMO", demo.mode());
        assertEquals(70000L, demo.amount());
        assertTrue(demo.orderId().startsWith("demo_order_"));

        Order paidOrder = new Order();
        paidOrder.setId(99L);
        paidOrder.setPaymentMethod(PaymentMethod.ONLINE);
        paidOrder.setPaymentStatus(PaymentStatus.PAID);
        when(orderService.placePaidOrderForUser("shraddha@gmail.com", demo.orderId(), "demo_pay_1"))
                .thenReturn(paidOrder);

        Order verifiedDemo = paymentService.verifyAndPlaceOrder(
                "shraddha@gmail.com", demo.orderId(), "demo_pay_1", "demo_sig");
        assertEquals(PaymentStatus.PAID, verifiedDemo.getPaymentStatus());

        // Test live Razorpay HMAC-SHA256 verification
        ReflectionTestUtils.setField(paymentService, "keyId", "rzp_test_key");
        ReflectionTestUtils.setField(paymentService, "keySecret", "secret123");

        String validSig = paymentService.hmacSha256Hex("order_abc|pay_xyz", "secret123");
        when(orderService.placePaidOrderForUser("shraddha@gmail.com", "order_abc", "pay_xyz"))
                .thenReturn(paidOrder);

        Order verifiedLive = paymentService.verifyAndPlaceOrder(
                "shraddha@gmail.com", "order_abc", "pay_xyz", validSig);
        assertEquals(99L, verifiedLive.getId());

        assertThrows(RuntimeException.class, () ->
                paymentService.verifyAndPlaceOrder(
                        "shraddha@gmail.com", "order_abc", "pay_xyz", "bad_signature"));

        assertFalse(paymentService.verifyWebhookSignature("sig", "{}"));
        ReflectionTestUtils.setField(paymentService, "webhookSecret", "whsec");
        assertFalse(paymentService.verifyWebhookSignature("bad", "{\"event\":\"payment.captured\"}"));
        String webhookBody = "{\"event\":\"payment.captured\"}";
        String webhookSig = paymentService.hmacSha256Hex(webhookBody, "whsec");
        assertTrue(paymentService.verifyWebhookSignature(webhookSig, webhookBody));
    }

    @Test
    void jwtFilterReplacesPreviousAuthenticationWhenNewUserCookieArrives() throws Exception {
        JwtService jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "4/8RLtnyDu68B6rT4e5Fdj5XckHvIrZ7lC/FiE6qerI=");

        CustomerUserDetailsService uds = Mockito.mock(CustomerUserDetailsService.class);
        UserDetails userB = org.springframework.security.core.userdetails.User
                .withUsername("userb@gmail.com")
                .password("encoded")
                .roles("CUSTOMER")
                .build();
        when(uds.loadUserByUsername("userb@gmail.com")).thenReturn(userB);

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "jwtService", jwtService);
        ReflectionTestUtils.setField(filter, "userDetailsService", uds);

        // Simulate stale previous user authentication in SecurityContextHolder
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        "usera@gmail.com", null, List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER"))));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/profile");
        request.setCookies(new Cookie("FOODIEHUB_TOKEN", jwtService.generateToken("userb@gmail.com")));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals("userb@gmail.com", SecurityContextHolder.getContext().getAuthentication().getName());
        SecurityContextHolder.clearContext();
    }

    @Test
    void jwtFilterRejectsAndClearsTokenFromPreviousServerInstance() throws Exception {
        JwtService previousBootJwt = new JwtService();
        ReflectionTestUtils.setField(previousBootJwt, "secretKey", "4/8RLtnyDu68B6rT4e5Fdj5XckHvIrZ7lC/FiE6qerI=");

        JwtService currentBootJwt = new JwtService();
        ReflectionTestUtils.setField(currentBootJwt, "secretKey", "4/8RLtnyDu68B6rT4e5Fdj5XckHvIrZ7lC/FiE6qerI=");

        String staleToken = previousBootJwt.generateToken("userb@gmail.com");

        CustomerUserDetailsService uds = Mockito.mock(CustomerUserDetailsService.class);
        UserDetails userB = org.springframework.security.core.userdetails.User
                .withUsername("userb@gmail.com")
                .password("encoded")
                .roles("CUSTOMER")
                .build();
        when(uds.loadUserByUsername("userb@gmail.com")).thenReturn(userB);

        JwtAuthenticationFilter filter = new JwtAuthenticationFilter();
        ReflectionTestUtils.setField(filter, "jwtService", currentBootJwt);
        ReflectionTestUtils.setField(filter, "userDetailsService", uds);

        SecurityContextHolder.clearContext();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
        request.setCookies(new Cookie("FOODIEHUB_TOKEN", staleToken));
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertEquals(null, SecurityContextHolder.getContext().getAuthentication());
        Cookie cleared = response.getCookie("FOODIEHUB_TOKEN");
        assertTrue(cleared != null && cleared.getMaxAge() == 0);
    }
}
