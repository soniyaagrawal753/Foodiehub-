package com.example.foodiehub.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.example.foodiehub.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    User findByEmail(String email);

}