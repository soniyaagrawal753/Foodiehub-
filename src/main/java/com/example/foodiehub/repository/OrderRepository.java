package com.example.foodiehub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.foodiehub.entity.Order;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByUserIdOrderByOrderDateDesc(Long userId);

    Optional<Order> findByIdAndUserId(Long orderId, Long userId);

    boolean existsByUserId(Long userId);

    boolean existsByRestaurantId(Long restaurantId);

    List<Order> findByRestaurant_Owner_IdOrderByOrderDateDesc(Long ownerId);

    List<Order> findAllByOrderByOrderDateDesc();

    Optional<Order> findByGatewayOrderId(String gatewayOrderId);
} 



