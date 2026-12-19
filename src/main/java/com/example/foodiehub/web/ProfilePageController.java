package com.example.foodiehub.web;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.WhatsAppDeliveryStatus;
import com.example.foodiehub.service.UserService;
import com.example.foodiehub.service.WhatsAppNotificationService;

@Controller
public class ProfilePageController {

    @Autowired
    private UserService userService;

    @Autowired
    private WhatsAppNotificationService whatsAppNotificationService;

    @GetMapping("/profile")
    public String showProfile(Authentication authentication, Model model) {

        User user = userService.getProfileForUser(authentication.getName());
        model.addAttribute("user", user);
        model.addAttribute("avatarGender", userService.resolveAvatarGender(user));
        model.addAttribute("waActivateUrl", whatsAppNotificationService.getWhatsAppActivateUrl());
        model.addAttribute("waSenderDisplay", whatsAppNotificationService.getSenderDisplayNumber());

        return "profile";
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            @ModelAttribute UpdateProfileRequest request,
            Authentication authentication) {

        try {
            if (request.getWhatsappOptIn() == null) {
                request.setWhatsappOptIn(false);
            }
            userService.updateProfileForUser(
                authentication.getName(),
                request
            );

            return "redirect:/profile?success=true";

        } catch (RuntimeException e) {
            return "redirect:/profile?error=true";
        }
    }

    @PostMapping("/profile/whatsapp-test")
    public String testWhatsApp(
            Authentication authentication,
            RedirectAttributes redirectAttributes) {
        try {
            WhatsAppNotificationService.TestSendResult result =
                    whatsAppNotificationService.sendTestMessageDetailed(
                            authentication.getName(), null);
            if (result.status() == WhatsAppDeliveryStatus.SENT) {
                String msg = "Test WhatsApp request accepted for +" + result.phone() + ".";
                if (result.error() != null && !result.error().isBlank()) {
                    msg = msg + " Note: " + result.error();
                }
                redirectAttributes.addFlashAttribute("waSuccess", msg);
            } else {
                redirectAttributes.addFlashAttribute(
                        "waError",
                        "WhatsApp " + result.status() + " (+" + result.phone() + "): "
                                + (result.error() != null ? result.error() : "Delivery failed"));
            }
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute("waError", ex.getMessage());
        }
        return "redirect:/profile";
    }
}