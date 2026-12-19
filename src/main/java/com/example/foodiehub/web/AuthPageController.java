package com.example.foodiehub.web;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.foodiehub.dto.LoginRequest;
import com.example.foodiehub.dto.LoginResponse;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.service.AuthenticationService;
import com.example.foodiehub.service.UserService;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Controller
public class AuthPageController {

    @Autowired
    private AuthenticationService authenticationService;

    @Autowired
    private UserService userService;

    // Login page
    @GetMapping("/login")
    public String loginPage(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        return "login";
    }

    // Registration page
    @GetMapping("/register")
    public String registerPage(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        return "register";
    }

    // Process registration
    @PostMapping("/register")
    public String register(
            @RequestParam String name,
            @RequestParam String email,
            @RequestParam String phone,
            @RequestParam String password,
            @RequestParam(required = false) String gender,
            @RequestParam(defaultValue = "false") boolean whatsappOptIn) {

        try {

            User user = new User();

            user.setName(name);
            user.setEmail(email);
            user.setPhone(phone);
            user.setPassword(password);
            user.setRole(Role.CUSTOMER);
            user.setGender(gender);
            user.setWhatsappOptIn(whatsappOptIn);

            userService.saveUser(user);

            return "redirect:/login?registered=true";

        } catch (RuntimeException ex) {

            return "redirect:/register?error=true";
        }
    }

    // Process login
    @PostMapping("/login")
    public String login(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletRequest request,
            HttpServletResponse response) {

        try {

            HttpSession existingSession = request.getSession(false);
            if (existingSession != null) {
                existingSession.invalidate();
            }
            SecurityContextHolder.clearContext();

            LoginRequest loginRequest = new LoginRequest();
            loginRequest.setEmail(email != null ? email.trim().toLowerCase() : "");
            loginRequest.setPassword(password);

            LoginResponse loginResponse =
                    authenticationService.login(loginRequest);

            Cookie cookie = new Cookie(
                    "FOODIEHUB_TOKEN",
                    loginResponse.getToken());

            cookie.setHttpOnly(true);
            cookie.setSecure(request.isSecure());
            cookie.setPath("/");
            cookie.setMaxAge(-1);
            cookie.setAttribute("SameSite", "Lax");

            response.addCookie(cookie);
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");

            return switch (loginResponse.getRole()) {
                case ADMIN -> "redirect:/admin/dashboard";
                case RESTAURANT_OWNER -> "redirect:/owner/dashboard";
                case CUSTOMER -> "redirect:/";
            };

        } catch (AuthenticationException ex) {

            return "redirect:/login?error=true";

        } catch (RuntimeException ex) {

            return "redirect:/login?error=true";
        }
    }

    // Logout
    @PostMapping("/logout")
    public String logout(
            HttpServletRequest request,
            HttpServletResponse response) {

        Cookie cookie = new Cookie("FOODIEHUB_TOKEN", "");

        cookie.setHttpOnly(true);
        cookie.setSecure(request.isSecure());
        cookie.setPath("/");
        cookie.setMaxAge(0);
        cookie.setAttribute("SameSite", "Lax");

        response.addCookie(cookie);
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
        SecurityContextHolder.clearContext();

        return "redirect:/login?logout=true";
    }
}


