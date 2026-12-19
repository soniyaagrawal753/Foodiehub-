package com.example.foodiehub.dto;

import com.example.foodiehub.enums.Role;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class UserResponse {

    private Long id;

    private String name;

    private String email;

    private String phone;

    private Role role;

    private boolean whatsappOptIn;

    private String gender;
} 





