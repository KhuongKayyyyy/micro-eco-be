package com.example.productService.dto.product;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.util.Set;

@Getter
@Setter
public class ProductFilterRequest {
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("name", "price", "id");

    private String categoryId;
    private String brandId;
    private Boolean available;

    // Attribute search fields (support multi-choice via comma-separated values)
    private String ram;                  // "Dung lượng RAM"
    private String chipset;             // "Chipset"
    private String operatingSystem;     // "Hệ điều hành"
    private String storage;             // "Bộ nhớ trong"
    private String specialFeatures;     // "Tính năng đặc biệt"
    private String cameraFeatures;      // "Tính năng camera"
    private String refreshRate;         // "Tần số quét"
    private String screenType;          // "Kiểu màn hình"
    private String nfc;                 // "Công nghệ NFC"

    @Min(value = 0, message = "minPrice must be greater than or equal to 0")
    private Long minPrice;

    @Min(value = 0, message = "maxPrice must be greater than or equal to 0")
    private Long maxPrice;

    @Min(value = 0, message = "page must be greater than or equal to 0")
    private int page = 0;

    @Min(value = 1, message = "size must be greater than 0")
    @Max(value = 100, message = "size must be less than or equal to 100")
    private int size = 10;

    private String sortBy;

    @Pattern(regexp = "(?i)asc|desc", message = "sortDirection must be 'asc' or 'desc'")
    private String sortDirection;

    @AssertTrue(message = "minPrice must be less than or equal to maxPrice")
    public boolean isPriceRangeValid() {
        if (minPrice == null || maxPrice == null) {
            return true;
        }

        return minPrice.compareTo(maxPrice) <= 0;
    }

    @AssertTrue(message = "sortBy must be one of: id, name, price")
    public boolean isSortByValid() {
        if (sortBy == null || sortBy.isBlank()) {
            return true;
        }

        return ALLOWED_SORT_FIELDS.contains(sortBy);
    }
}

