package com.example.foodiehub.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.foodiehub.entity.CartItem;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    void deleteByFood_Id(Long foodId);
}
