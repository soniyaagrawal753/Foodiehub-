package com.example.foodiehub.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Getter
@Setter
@NoArgsConstructor
public class UpdateProfileRequest {

    private String name;
    private String phone;
    private Boolean whatsappOptIn;
    private String gender;
}