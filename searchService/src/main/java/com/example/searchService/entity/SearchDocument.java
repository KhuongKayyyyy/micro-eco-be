package com.example.searchService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "search_documents")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchDocument {

    @Id
    private String productId;

    private String name;

    @Indexed
    private String brandId;

    private String brandName;

    @Indexed
    private String categoryId;

    private String categoryName;
    private String description;
    private BigDecimal price;
    private String thumbnail;

    @Builder.Default
    private List<String> keywords = new ArrayList<>();

    private LocalDateTime updatedAt;
}
