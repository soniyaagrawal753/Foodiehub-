package com.example.foodiehub.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.entity.User;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.dto.RegisterRequest;
import com.example.foodiehub.dto.UserResponse;
import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.dto.UpdateRoleRequest;

@RestController
@RequestMapping("/api/users")
public class UserController {

    @Autowired
    private UserService userService;

    // Register user
    @PostMapping
    public UserResponse addUser(@RequestBody RegisterRequest request) {

        User user = new User();
        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        user.setPhone(request.getPhone());
        user.setRole(Role.CUSTOMER);
        user.setWhatsappOptIn(request.isWhatsappOptIn());
        user.setGender(request.getGender());

        return convertToResponse(userService.saveUser(user));
    }

    // Get all users (Admin only)
    @GetMapping
    public List<UserResponse> getAllUsers() {

        return userService.getAllUsers()
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Get user by ID (Admin only)
    @GetMapping("/{id}")
    public UserResponse getUserById(@PathVariable Long id) {

        return convertToResponse(userService.getUserById(id));
    }

    // Get logged-in user's profile
    @GetMapping("/profile")
    public UserResponse getProfile(Authentication authentication) {

        User user = userService.getProfileForUser(
                authentication.getName());

        return convertToResponse(user);
    }

    // Update logged-in user's profile
    @PutMapping("/profile")
    public UserResponse updateProfile(
            @RequestBody UpdateProfileRequest request,
            Authentication authentication) {

        User updatedUser = userService.updateProfileForUser(
                authentication.getName(), request);

        return convertToResponse(updatedUser);
    }

    // Update user role (Admin only)
    @PutMapping("/{id}/role")
    public UserResponse updateUserRole(
            @PathVariable Long id,
            @RequestBody UpdateRoleRequest request) {

        User updatedUser = userService.updateUserRole(
                id, request.getRole());

        return convertToResponse(updatedUser);
    }

    // Delete user (Admin only)
    @DeleteMapping("/{id}")
    public String deleteUser(@PathVariable Long id) {

        userService.deleteUser(id);

        return "User deleted successfully!";
    }

    // Convert User entity into DTO
    private UserResponse convertToResponse(User user) {

        UserResponse response = new UserResponse();

        response.setId(user.getId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setPhone(user.getPhone());
        response.setRole(user.getRole());
        response.setWhatsappOptIn(user.isWhatsappOptIn());
        response.setGender(user.getGender());

        return response;
    }
}