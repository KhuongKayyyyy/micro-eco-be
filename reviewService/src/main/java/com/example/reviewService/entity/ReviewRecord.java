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

    /** Display name of the author, captured at creation; null on legacy documents. */
    private String authorName;

    private Integer helpfulCount;
    private Integer reportCount;

    @Builder.Default
    private List<String> helpfulVoterIds = new ArrayList<>();

    @Builder.Default
    private List<ReviewReport> reports = new ArrayList<>();

    private ReviewStatus status;
    private Boolean verifiedPurchase;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
