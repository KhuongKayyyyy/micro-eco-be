package com.example.productService.entity;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.util.List;

/**
 * One sellable configuration of a model (e.g. "iPhone 17 Pro Max 256GB").
 * Configurations of the same model share {@link #groupKey}; each colour of a configuration is a {@link ProductSku}.
 */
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
    /** Current selling price of the default SKU. */
    private BigDecimal price;
    /** Original price before discount. Null when there is no discount. */
    private BigDecimal listPrice;
    private String videoURL;
    /** Source URL on cellphones.com.vn; used as the upsert key by the crawler importer. */
    @Indexed(sparse = true)
    private String link;
    @Indexed
    private String brandId;
    /** Root category (Phone, Laptop, Tablet, Smartwatch, Sound, Camera, Accessory). */
    @Indexed
    private String categoryId;
    /** Sub-categories / collections the product belongs to (many-to-many, e.g. Gaming, Student). */
    @Indexed
    private List<String> subCategoryIds;
    /** Shared by all configurations of the same model (256GB, 512GB, 1TB...). */
    @Indexed(sparse = true)
    private String groupKey;
    /** Configuration label inside the group, e.g. "256GB" or "16GB - 512GB". */
    private String configName;
    private List<ProductAttribute> attributes;
    /** Sellable units of this configuration, one per colour (at least one). */
    private List<ProductSku> skus;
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
    public static class ProductSku {
        /** Globally unique stock keeping unit code (used by cart, order and inventory). */
        @Indexed(unique = true, sparse = true)
        private String sku;
        /** Colour / option label; null for the default SKU of a product without colours. */
        private String color;
        private BigDecimal price;
        private BigDecimal listPrice;
        private String image;
    }

    public enum ProductStatus {
        ACTIVE, INACTIVE, DISCONTINUED
    }

}
