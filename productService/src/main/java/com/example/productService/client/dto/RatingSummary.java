package com.example.productService.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class RatingSummary {
    private String productId;
    private Double averageRating;
    private Integer totalReviews;
}
