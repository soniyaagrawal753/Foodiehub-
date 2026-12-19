package com.example.foodiehub.web;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import com.example.foodiehub.enums.Role;
import com.example.foodiehub.service.AdminService;
import com.example.foodiehub.service.UserService;

@Controller
@RequestMapping("/admin")
public class AdminPageController {

    @Autowired
    private AdminService adminService;

    @Autowired
    private UserService userService;

    private boolean isAdmin(Authentication authentication) {

        return authentication != null &&
                authentication.getAuthorities().stream()
                .anyMatch(authority ->
                    authority.getAuthority().equals("ROLE_ADMIN") ||
                    authority.getAuthority().equals("ADMIN")
                );
    }

    @GetMapping("/dashboard")
    public String dashboard(
            Authentication authentication,
            Model model) {

        if (!isAdmin(authentication)) {
            return "redirect:/restaurants";
        }

        model.addAttribute(
            "dashboard",
            adminService.getDashboard()
        );

        return "admin/dashboard";
    }

    @GetMapping("/users")
    public String users(
            Authentication authentication,
            Model model) {

        if (!isAdmin(authentication)) {
            return "redirect:/restaurants";
        }

        model.addAttribute(
            "users",
            userService.getAllUsers()
        );

        model.addAttribute(
            "roles",
            Role.values()
        );

        return "admin/users";
    }

    @PostMapping("/users/{id}/role")
    public String updateRole(
            @PathVariable Long id,
            @RequestParam String role,
            Authentication authentication) {

        if (!isAdmin(authentication)) {
            return "redirect:/restaurants";
        }

        try {
            userService.updateUserRole(
                id,
                Role.valueOf(role)
            );
            return "redirect:/admin/users?updated=true";
        } catch (RuntimeException ex) {
            return "redirect:/admin/users?error=role";
        }
    }

    @PostMapping("/users/{id}/delete")
    public String deleteUser(
            @PathVariable Long id,
            Authentication authentication) {

        if (!isAdmin(authentication)) {
            return "redirect:/restaurants";
        }

        try {
            userService.deleteUser(id);
            return "redirect:/admin/users?deleted=true";
        } catch (RuntimeException ex) {
            return "redirect:/admin/users?error=delete";
        }
    }
}