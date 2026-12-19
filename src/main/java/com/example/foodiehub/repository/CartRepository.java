package com.example.foodiehub.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.foodiehub.entity.Cart;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Cart findByUserId(Long userId);
} 









