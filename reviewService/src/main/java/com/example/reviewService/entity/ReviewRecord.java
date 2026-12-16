package com.example.reviewService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Document(collection = "reviews")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRecord {

    @Id
    private String id;

    @Indexed
    private String productId;

    @Indexed
    private String userId;

    private Integer rating;
    private String title;
    private String content;

    @Builder.Default
    private List<String> images = new ArrayList<>();

    private Integer helpfulCount;
    private Integer reportCount;
    private ReviewStatus status;
    private Boolean verifiedPurchase;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
