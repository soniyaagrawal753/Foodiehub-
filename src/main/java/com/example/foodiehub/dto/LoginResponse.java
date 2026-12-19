package com.example.foodiehub.dto;

import com.example.foodiehub.enums.Role;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class LoginResponse {

    private String token;

    private String email;

    private String name;

    private Role role;
} 







