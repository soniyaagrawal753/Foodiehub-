package com.example.foodiehub.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.foodiehub.entity.Food;

public interface FoodRepository extends JpaRepository<Food, Long> {

    List<Food> findByRestaurantId(Long restaurantId);

}
