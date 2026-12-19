package com.example.cartService.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
public class RemovePurchasedRequest {
    @Schema(description = "SKUs that were purchased; the selected cart lines with these SKUs are removed")
    @NotNull
    private List<String> skus;
}
