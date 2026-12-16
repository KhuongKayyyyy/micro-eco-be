package com.example.productService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.util.List;

@Document(collection = "product")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@CompoundIndex(
        name = "category_brand_idx",
        def = "{'categoryId': 1, 'brandId': 1}"
)
@CompoundIndex(
        name = "attributes_idx",
        def = "{'attributes.name': 1, 'attributes.value': 1}"
)
public class Product {
    @Id
    private String id;
    private String name;
    private String description;
    private BigDecimal price;
    private String videoURL;
    @Indexed
    private String brandId;
    @Indexed
    private String categoryId;
    private List<ProductAttribute> attributes;
    private List<ProductVariant> variants;
    private List<String> images;
    private ProductStatus status;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductAttribute {
        private String group;
        private String name;
        private String value;
    }


    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ProductVariant {
        private String name;
        private BigDecimal price;
        private String image;
    }

    public enum ProductStatus {
        ACTIVE, INACTIVE, DISCONTINUED
    }

}
