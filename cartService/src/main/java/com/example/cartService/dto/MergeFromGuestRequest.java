package com.example.cartService.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MergeFromGuestRequest {
    @Schema(description = "Guest user id (GUEST_<uuid>) returned by the guest-token endpoint, i.e. the subject of the guest access token", example = "GUEST_3f2b8c1e-0000-0000-0000-000000000000")
    @NotBlank
    private String guestId;
}
