package com.example.foodiehub;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.foodiehub.config.DataSeeder;
import com.example.foodiehub.config.JwtAuthenticationFilter;
import com.example.foodiehub.config.SecurityConfig;
import com.example.foodiehub.dto.LoginRequest;
import com.example.foodiehub.dto.LoginResponse;
import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.CartItem;
import com.example.foodiehub.entity.Food;
import com.example.foodiehub.entity.Order;
import com.example.foodiehub.entity.Restaurant;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.PaymentMethod;
import com.example.foodiehub.enums.PaymentStatus;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.service.AuthenticationService;
import com.example.foodiehub.service.CartService;
import com.example.foodiehub.service.CustomerUserDetailsService;
import com.example.foodiehub.service.FoodService;
import com.example.foodiehub.service.JwtService;
import com.example.foodiehub.service.OrderService;
import com.example.foodiehub.service.PaymentService;
import com.example.foodiehub.service.RestaurantService;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.service.WhatsAppNotificationService;
import com.example.foodiehub.web.AuthPageController;
import com.example.foodiehub.web.CartPageController;
import com.example.foodiehub.web.HomeController;
import com.example.foodiehub.web.OrderPageController;
import com.example.foodiehub.web.ProfilePageController;
import com.example.foodiehub.web.RestaurantPageController;

import jakarta.servlet.http.Cookie;

@WebMvcTest(
        controllers = {
                HomeController.class,
                ProfilePageController.class,
                RestaurantPageController.class,
                CartPageController.class,
                OrderPageController.class,
                AuthPageController.class
        },
        excludeFilters = @ComponentScan.Filter(
                type = FilterType.ASSIGNABLE_TYPE,
                classes = DataSeeder.class
        )
)
@Import({
        SecurityFlowTests.EnableSecurityTestConfig.class,
        SecurityConfig.class,
        JwtAuthenticationFilter.class
})
class SecurityFlowTests {

    @TestConfiguration
    @EnableWebSecurity
    static class EnableSecurityTestConfig {
    }

    private static final Pattern CSRF_INPUT_PATTERN = Pattern.compile(
            "name=\"_csrf\"\\s+value=\"([^\"]+)\""
    );

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtService jwtService;

    @MockitoBean
    private CustomerUserDetailsService customerUserDetailsService;

    @MockitoBean
    private RestaurantService restaurantService;

    @MockitoBean
    private FoodService foodService;

    @MockitoBean
    private CartService cartService;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private WhatsAppNotificationService whatsAppNotificationService;

    private Cookie stubCustomerAuth() {
        String email = "cust@foodiehub.com";
        String jwt = "valid-customer-jwt";
        UserDetails customer = org.springframework.security.core.userdetails.User.withUsername(email)
                .password("encoded")
                .roles("CUSTOMER")
                .build();
        when(jwtService.extractUsername(jwt)).thenReturn(email);
        when(customerUserDetailsService.loadUserByUsername(email)).thenReturn(customer);
        when(jwtService.isTokenValid(jwt, email)).thenReturn(true);
        return new Cookie("FOODIEHUB_TOKEN", jwt);
    }

    private String extractCsrfInput(String html) {
        Matcher matcher = CSRF_INPUT_PATTERN.matcher(html);
        assertTrue(matcher.find(), "Expected _csrf hidden input in rendered HTML");
        return matcher.group(1);
    }

    @Test
    void logoutWorksAfterRenderingLargeRestaurantsPage() throws Exception {
        Cookie authCookie = stubCustomerAuth();
        when(restaurantService.getAllRestaurants()).thenReturn(List.of());

        MvcResult restaurantsResult = mockMvc.perform(get("/restaurants").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();

        Cookie xsrfCookie = restaurantsResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);
        String csrfToken = extractCsrfInput(restaurantsResult.getResponse().getContentAsString());

        mockMvc.perform(post("/logout")
                        .cookie(authCookie, xsrfCookie)
                        .param("_csrf", csrfToken))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout=true"))
                .andExpect(cookie().maxAge("FOODIEHUB_TOKEN", 0));
    }

    @Test
    void addToCartWorksFromRestaurantDetailsPage() throws Exception {
        Cookie authCookie = stubCustomerAuth();

        Restaurant restaurant = new Restaurant();
        restaurant.setId(1L);
        restaurant.setName("Spice Symphony");
        restaurant.setCuisineType("Indian");
        restaurant.setAddress("Andheri West, Mumbai");
        restaurant.setPhone("+919812345601");
        restaurant.setOpen(true);

        Food food = new Food();
        food.setId(10L);
        food.setName("Paneer Tikka");
        food.setDescription("Charred paneer");
        food.setCategory("Starters");
        food.setPrice(260.0);
        food.setAvailable(true);
        food.setRestaurant(restaurant);

        when(restaurantService.getRestaurantById(1L)).thenReturn(restaurant);
        when(foodService.getFoodByRestaurantId(1L)).thenReturn(List.of(food));
        when(cartService.addToCartForUser("cust@foodiehub.com", 10L, 1)).thenReturn(new Cart());

        MvcResult detailsResult = mockMvc.perform(get("/restaurants/1").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();

        Cookie xsrfCookie = detailsResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);
        String csrfToken = extractCsrfInput(detailsResult.getResponse().getContentAsString());

        mockMvc.perform(post("/cart/add/10")
                        .cookie(authCookie, xsrfCookie)
                        .param("_csrf", csrfToken)
                        .param("quantity", "1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cart"));

        verify(cartService).addToCartForUser("cust@foodiehub.com", 10L, 1);
    }

    @Test
    void forbiddenErrorShowsPermissionMessageInsteadOfRestaurantUnavailable() throws Exception {
        Cookie authCookie = stubCustomerAuth();
        when(restaurantService.getAllRestaurants()).thenReturn(List.of());

        String forbiddenHtml = mockMvc.perform(get("/restaurants?error=forbidden").cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertFalse(forbiddenHtml.contains("That restaurant is no longer available"));
        assertTrue(forbiddenHtml.contains("session expired"));

        String notFoundHtml = mockMvc.perform(get("/restaurants?error=restaurant-not-found").cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertTrue(notFoundHtml.contains("That restaurant is no longer available. Please choose another restaurant."));
    }

    @Test
    void homeAndProfilePagesRenderCleanlyWithProfessionalAvatars() throws Exception {
        String homeHtml = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertTrue(homeHtml.contains("<nav class=\"navbar\">"));
        assertTrue(homeHtml.contains("<footer class=\"footer\""));

        Cookie authCookie = stubCustomerAuth();
        User customer = new User();
        customer.setId(1L);
        customer.setName("Soniya");
        customer.setEmail("cust@foodiehub.com");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);
        customer.setGender("FEMALE");

        when(userService.getProfileForUser("cust@foodiehub.com")).thenReturn(customer);
        when(userService.resolveAvatarGender(customer)).thenReturn("FEMALE");

        String profileHtml = mockMvc.perform(get("/profile").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertTrue(profileHtml.contains("/images/avatars/professional-female.jpg"));
        assertTrue(profileHtml.contains("/images/avatars/professional-male.jpg"));
        assertFalse(profileHtml.contains("girlAvatar"));
    }

    @Test
    void loginIssuesSessionCookieAndStaleCookieIsClearedOnHome() throws Exception {
        MvcResult loginPage = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();
        Cookie xsrfCookie = loginPage.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);
        String csrfToken = extractCsrfInput(loginPage.getResponse().getContentAsString());

        LoginResponse loginResponse = new LoginResponse();
        loginResponse.setToken("fresh-session-jwt");
        loginResponse.setEmail("cust@foodiehub.com");
        loginResponse.setName("Customer");
        loginResponse.setRole(Role.CUSTOMER);
        when(authenticationService.login(any(LoginRequest.class))).thenReturn(loginResponse);

        MvcResult loginResult = mockMvc.perform(post("/login")
                        .cookie(xsrfCookie)
                        .param("_csrf", csrfToken)
                        .param("email", "cust@foodiehub.com")
                        .param("password", "secret123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(cookie().value("FOODIEHUB_TOKEN", "fresh-session-jwt"))
                .andExpect(cookie().maxAge("FOODIEHUB_TOKEN", -1))
                .andReturn();
        assertNotNull(loginResult.getResponse().getCookie("FOODIEHUB_TOKEN"));

        // Stale cookie from an older server boot must be rejected & cleared on opening "/"
        when(jwtService.extractUsername("stale-jwt")).thenReturn("cust@foodiehub.com");
        UserDetails customer = org.springframework.security.core.userdetails.User.withUsername("cust@foodiehub.com")
                .password("encoded")
                .roles("CUSTOMER")
                .build();
        when(customerUserDetailsService.loadUserByUsername("cust@foodiehub.com")).thenReturn(customer);
        when(jwtService.isTokenValid("stale-jwt", "cust@foodiehub.com")).thenReturn(false);

        MvcResult homeWithStale = mockMvc.perform(get("/").cookie(new Cookie("FOODIEHUB_TOKEN", "stale-jwt")))
                .andExpect(status().isOk())
                .andExpect(cookie().maxAge("FOODIEHUB_TOKEN", 0))
                .andReturn();
        String homeHtml = homeWithStale.getResponse().getContentAsString();
        assertTrue(homeHtml.contains(">Login<"));
        assertFalse(homeHtml.contains(">Logout<"));
    }

    @Test
    void onlinePaymentCreateOrderAndVerifyWorkWithoutCsrfTokenRotation() throws Exception {
        Cookie authCookie = stubCustomerAuth();

        User customer = new User();
        customer.setId(1L);
        customer.setName("Soniya");
        customer.setEmail("cust@foodiehub.com");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);

        Restaurant restaurant = new Restaurant();
        restaurant.setId(1L);
        restaurant.setName("Spice Symphony");
        restaurant.setOpen(true);

        Food food = new Food();
        food.setId(10L);
        food.setName("Paneer Tikka");
        food.setPrice(260.0);
        food.setAvailable(true);
        food.setRestaurant(restaurant);

        CartItem item = new CartItem();
        item.setFood(food);
        item.setQuantity(1);
        item.setPrice(260.0);

        Cart cart = new Cart();
        cart.setUser(customer);
        cart.setItems(List.of(item));

        when(cartService.getCartForUser("cust@foodiehub.com")).thenReturn(cart);
        when(userService.getProfileForUser("cust@foodiehub.com")).thenReturn(customer);
        when(paymentService.isRazorpayConfigured()).thenReturn(false);
        when(paymentService.createPaymentOrder("cust@foodiehub.com")).thenReturn(
                new PaymentService.CreatePaymentResponse(
                        "DEMO", null, "demo_order_123", 26000L, 260.0, "INR",
                        "Spice Symphony", "Soniya", "cust@foodiehub.com", "9876543210"));

        Order paidOrder = new Order();
        paidOrder.setId(77L);
        paidOrder.setPaymentMethod(PaymentMethod.ONLINE);
        paidOrder.setPaymentStatus(PaymentStatus.PAID);
        when(paymentService.verifyAndPlaceOrder("cust@foodiehub.com", "demo_order_123", "demo_pay_1", "demo_sig"))
                .thenReturn(paidOrder);

        MvcResult checkoutResult = mockMvc.perform(get("/checkout").cookie(authCookie))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();

        Cookie xsrfCookie = checkoutResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);
        String csrfToken = extractCsrfInput(checkoutResult.getResponse().getContentAsString());

        // Step 1: create-order must succeed AND must NOT invalidate/clear XSRF-TOKEN cookie
        MvcResult createResult = mockMvc.perform(post("/checkout/payment/create-order")
                        .cookie(authCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"9876543210\",\"whatsappOptIn\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value("demo_order_123"))
                .andReturn();
        assertEquals(null, createResult.getResponse().getCookie("XSRF-TOKEN"));

        // Step 2: verify using the SAME xsrfCookie and csrfToken must succeed
        mockMvc.perform(post("/checkout/payment/verify")
                        .cookie(authCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpayOrderId\":\"demo_order_123\",\"razorpayPaymentId\":\"demo_pay_1\",\"razorpaySignature\":\"demo_sig\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderId").value(77))
                .andExpect(jsonPath("$.paymentMethod").value("ONLINE"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));
    }

    @Test
    void codPlaceOrderAndUnauthenticatedPaymentJsonWork() throws Exception {
        // Missing CSRF on payment call returns JSON 403 instead of HTML redirect
        mockMvc.perform(post("/checkout/payment/create-order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").exists());

        // Valid CSRF without authentication returns JSON 401 instead of HTML redirect
        MvcResult loginPageResult = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();
        Cookie anonXsrf = loginPageResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(anonXsrf);
        String anonCsrfToken = extractCsrfInput(loginPageResult.getResponse().getContentAsString());
        mockMvc.perform(post("/checkout/payment/create-order")
                        .cookie(anonXsrf)
                        .header("X-XSRF-TOKEN", anonCsrfToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.error").exists());

        // COD checkout works end-to-end
        Cookie authCookie = stubCustomerAuth();
        User customer = new User();
        customer.setId(1L);
        customer.setName("Soniya");
        customer.setEmail("cust@foodiehub.com");
        customer.setPhone("9876543210");
        customer.setRole(Role.CUSTOMER);

        CartItem item = new CartItem();
        Food food = new Food();
        food.setId(10L);
        food.setName("Dosa");
        food.setPrice(180.0);
        item.setFood(food);
        item.setQuantity(1);
        item.setPrice(180.0);
        Cart cart = new Cart();
        cart.setUser(customer);
        cart.setItems(List.of(item));

        Order codOrder = new Order();
        codOrder.setId(88L);
        codOrder.setPaymentMethod(PaymentMethod.COD);
        codOrder.setPaymentStatus(PaymentStatus.PENDING);

        when(cartService.getCartForUser("cust@foodiehub.com")).thenReturn(cart);
        when(userService.getProfileForUser("cust@foodiehub.com")).thenReturn(customer);
        when(orderService.placeOrderForUser("cust@foodiehub.com")).thenReturn(codOrder);

        MvcResult checkoutResult = mockMvc.perform(get("/checkout").cookie(authCookie))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = checkoutResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);
        String csrfToken = extractCsrfInput(checkoutResult.getResponse().getContentAsString());

        mockMvc.perform(post("/checkout/place-order")
                        .cookie(authCookie, xsrfCookie)
                        .param("_csrf", csrfToken)
                        .param("phone", "9876543210")
                        .param("whatsappOptIn", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/orders/88?placed=true"));
    }
}
