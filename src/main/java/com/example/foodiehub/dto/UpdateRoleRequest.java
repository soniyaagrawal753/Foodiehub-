package com.example.foodiehub.dto;

import com.example.foodiehub.enums.Role;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class UpdateRoleRequest {

    private Role role;
}