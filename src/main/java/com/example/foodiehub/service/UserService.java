package com.example.foodiehub.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.foodiehub.exception.NotFoundException;
import com.example.foodiehub.entity.Cart;
import com.example.foodiehub.entity.User;
import com.example.foodiehub.enums.Role;
import com.example.foodiehub.dto.UpdateProfileRequest;
import com.example.foodiehub.repository.CartRepository;
import com.example.foodiehub.repository.OrderRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.repository.UserRepository;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private CartRepository cartRepository;

    // Register new user
    public User saveUser(User user) {

        if (user.getName() == null || user.getName().isBlank()) {
            throw new RuntimeException("Name is required");
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new RuntimeException("Email is required");
        }
        if (user.getPassword() == null || user.getPassword().length() < 8) {
            throw new RuntimeException("Password must be at least 8 characters");
        }
        if (user.getPhone() == null || user.getPhone().isBlank()) {
            throw new RuntimeException("Phone number is required");
        }

        String normalizedEmail = user.getEmail().trim().toLowerCase();
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw new RuntimeException("Email already registered!");
        }

        user.setName(user.getName().trim());
        user.setEmail(normalizedEmail);
        user.setPhone(user.getPhone().trim());
        user.setGender(normalizeGender(user.getGender()));
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // Get all users
    public List<User> getAllUsers() {

        return userRepository.findAll();
    }

    // Get user by ID
    public User getUserById(Long id) {

        return userRepository.findById(id)
                .orElseThrow(() ->
                    new NotFoundException("User not found!"));
    }

    // Get logged-in user's profile
    public User getProfileForUser(String email) {

        User user = userRepository.findByEmail(email);

        if (user == null) {
            throw new NotFoundException("User not found!");
        }

        return user;
    }

    // Update logged-in user's profile
    public User updateProfileForUser(
            String email,
            UpdateProfileRequest request) {

        if (request.getName() == null || request.getName().isBlank()) {
            throw new RuntimeException("Name is required");
        }
        if (request.getPhone() == null || request.getPhone().isBlank()) {
            throw new RuntimeException("Phone number is required");
        }

        User user = getProfileForUser(email);

        user.setName(request.getName().trim());
        user.setPhone(request.getPhone().trim());
        if (request.getWhatsappOptIn() != null) {
            user.setWhatsappOptIn(request.getWhatsappOptIn());
        }
        if (request.getGender() != null && !request.getGender().isBlank()) {
            user.setGender(normalizeGender(request.getGender()));
        }

        return userRepository.save(user);
    }

    public String resolveAvatarGender(User user) {
        if (user == null) {
            return "MALE";
        }
        String normalized = normalizeGender(user.getGender());
        if (normalized != null) {
            return normalized;
        }
        String name = user.getName() == null ? "" : user.getName().trim().toLowerCase();
        String firstName = name.split("\\s+")[0];
        if (FEMALE_NAMES.contains(firstName)
                || firstName.endsWith("ika") || firstName.endsWith("ita")
                || firstName.endsWith("isha") || firstName.endsWith("shi")
                || firstName.endsWith("dha") || firstName.endsWith("ni")
                || firstName.endsWith("vi") || firstName.endsWith("ti")
                || (firstName.endsWith("ya") && !MALE_YA_NAMES.contains(firstName))) {
            return "FEMALE";
        }
        return "MALE";
    }

    private static final java.util.Set<String> FEMALE_NAMES = java.util.Set.of(
            "soniya", "sonia", "shraddha", "shradha", "priya", "ananya", "neha",
            "pooja", "puja", "riya", "aarti", "arti", "kavita", "sneha", "anjali",
            "shreya", "divya", "meera", "nisha", "kiran", "aditi", "tanvi", "nikita",
            "swati", "shruti", "kriti", "sakshi", "khushi", "rashmi", "palak",
            "naina", "kavya", "sanjana", "simran", "muskan", "payal", "jyoti",
            "bhavna", "garima", "komal", "nidhi", "ritu", "seema", "sunita", "geeta",
            "reema", "archana", "vandana", "rekha", "kajal", "mahima", "mansi",
            "shweta", "prachi", "richa", "akanksha", "megha", "preeti", "sonal",
            "varsha", "radha", "tanya", "siya", "kiara", "diya", "myra", "girl", "female"
    );

    private static final java.util.Set<String> MALE_YA_NAMES = java.util.Set.of(
            "aditya", "surya", "arya", "satya", "bhavya", "dhairya", "lakshya", "shaurya"
    );

    private String normalizeGender(String gender) {
        if (gender == null || gender.isBlank()) {
            return null;
        }
        String upper = gender.trim().toUpperCase();
        if ("FEMALE".equals(upper) || "GIRL".equals(upper) || "F".equals(upper)) {
            return "FEMALE";
        }
        if ("MALE".equals(upper) || "BOY".equals(upper) || "M".equals(upper)) {
            return "MALE";
        }
        return null;
    }

    public User updatePhoneForUser(String email, String phone) {
        if (phone == null || phone.isBlank()) {
            throw new RuntimeException("Phone number is required");
        }

        User user = getProfileForUser(email);
        user.setPhone(phone.trim());
        return userRepository.save(user);
    }

    // Update user role
    public User updateUserRole(Long id, Role role) {

        if (role == null) {
            throw new RuntimeException("Role is required");
        }

        User user = getUserById(id);

        user.setRole(role);

        return userRepository.save(user);
    }

    // Delete user
    @Transactional
    public void deleteUser(Long id) {

        User user = getUserById(id);

        if (orderRepository.existsByUserId(id)) {
            throw new RuntimeException(
                    "This user has existing orders and cannot be deleted");
        }

        if (restaurantRepository.existsByOwnerId(id)) {
            throw new RuntimeException(
                    "This user owns restaurants and cannot be deleted");
        }

        Cart cart = cartRepository.findByUserId(id);
        if (cart != null) {
            cartRepository.delete(cart);
        }

        userRepository.delete(user);
    }
}