package com.example.foodiehub.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.dto.AdminDashboard;
import com.example.foodiehub.dto.UpdateRoleRequest;
import com.example.foodiehub.dto.UserResponse;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.service.AdminService;
import com.example.foodiehub.service.UserService;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private UserService userService;

    @GetMapping("/dashboard")
    public AdminDashboard getDashboard() {
        return adminService.getDashboard();
    }

    @PutMapping("/users/{userId}/role")
    public UserResponse updateUserRole(
            @PathVariable Long userId,
            @RequestBody UpdateRoleRequest request) {

        User user = userService.updateUserRole(
                userId,
                request.getRole()
        );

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
