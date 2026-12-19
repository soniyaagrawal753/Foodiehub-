package com.example.foodiehub.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.foodiehub.entity.OrderItem;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByFood_Id(Long foodId);
}
