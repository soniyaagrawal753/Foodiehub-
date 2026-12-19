package com.example.foodiehub.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.foodiehub.entity.Restaurant;

import java.util.List;

public interface RestaurantRepository extends JpaRepository<Restaurant, Long> {

    List<Restaurant> findByOwnerId(Long ownerId);

    boolean existsByOwnerId(Long ownerId);
}
