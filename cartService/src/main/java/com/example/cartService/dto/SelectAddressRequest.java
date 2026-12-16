package com.example.cartService.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SelectAddressRequest {
    @NotBlank
    private String addressId;
}
