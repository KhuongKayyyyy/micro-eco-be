package com.example.cartService.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ApplyVoucherRequest {
    @NotBlank
    private String voucherCode;
}
