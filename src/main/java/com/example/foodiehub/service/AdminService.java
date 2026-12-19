package com.example.foodiehub.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.example.foodiehub.dto.AdminDashboard;
import com.example.foodiehub.repository.UserRepository;
import com.example.foodiehub.repository.RestaurantRepository;
import com.example.foodiehub.repository.FoodRepository;
import com.example.foodiehub.repository.OrderRepository;

@Service
public class AdminService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RestaurantRepository restaurantRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private OrderRepository orderRepository;

    public AdminDashboard getDashboard() {

        AdminDashboard dashboard = new AdminDashboard();

        dashboard.setTotalUsers(userRepository.count());

        dashboard.setTotalRestaurants(restaurantRepository.count());

        dashboard.setTotalFoodItems(foodRepository.count());

        dashboard.setTotalOrders(orderRepository.count());

        return dashboard;
    }
}