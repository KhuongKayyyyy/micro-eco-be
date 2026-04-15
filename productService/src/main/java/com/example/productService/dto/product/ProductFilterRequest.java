package com.example.productService.dto.product;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProductFilterRequest {
    private String categoryId;
    private String brandId;

    @Min(value = 0, message = "minPrice must be greater than or equal to 0")
    private Long minPrice;

    @Min(value = 0, message = "maxPrice must be greater than or equal to 0")
    private Long maxPrice;

    @Min(value = 0, message = "page must be greater than or equal to 0")
    private int page = 0;

    @Min(value = 1, message = "size must be greater than 0")
    @Max(value = 100, message = "size must be less than or equal to 100")
    private int size = 10;

    @AssertTrue(message = "minPrice must be less than or equal to maxPrice")
    public boolean isPriceRangeValid() {
        if (minPrice == null || maxPrice == null) {
            return true;
        }

        return minPrice.compareTo(maxPrice) <= 0;
    }
}

