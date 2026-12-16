package com.example.reviewService.service;

import com.example.reviewService.entity.ReviewRecord;
import com.example.reviewService.entity.ReviewStatus;
import com.example.reviewService.repository.ReviewRecordRepository;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

    private final ReviewRecordRepository reviewRepository;

    public ReviewResponse create(@Valid CreateReviewRequest request, String userId) {
        ReviewRecord review = ReviewRecord.builder()
                .id(UUID.randomUUID().toString())
                .productId(request.getProductId())
                .userId(userId)
                .rating(request.getRating())
                .title(request.getTitle())
                .content(request.getContent())
                .images(request.getImages() != null ? new ArrayList<>(request.getImages()) : new ArrayList<>())
                .helpfulCount(0)
                .reportCount(0)
                .verifiedPurchase(Boolean.TRUE.equals(request.getVerifiedPurchase()))
                .status(ReviewStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        log.info("Creating review {} for product {}", review.getId(), review.getProductId());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    public ReviewResponse update(String reviewId, String userId, @Valid UpdateReviewRequest request) {
        ReviewRecord review = find(reviewId);
        ensureOwner(review, userId);
        if (request.getRating() != null) {
            review.setRating(request.getRating());
        }
        if (request.getTitle() != null) {
            review.setTitle(request.getTitle());
        }
        if (request.getContent() != null) {
            review.setContent(request.getContent());
        }
        if (request.getImages() != null) {
            review.setImages(new ArrayList<>(request.getImages()));
        }
        review.setUpdatedAt(LocalDateTime.now());
        log.info("Updating review {}", review.getId());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    public void delete(String reviewId, String userId) {
        ReviewRecord review = find(reviewId);
        ensureOwner(review, userId);
        log.info("Deleting review {}", reviewId);
        reviewRepository.deleteById(reviewId);
    }

    public List<ReviewResponse> getProductReviews(String productId) {
        return reviewRepository.findByProductId(productId).stream()
                .filter(review -> review.getStatus() != ReviewStatus.REJECTED)
                .map(ReviewResponse::from)
                .toList();
    }

    public ReviewResponse voteHelpful(String reviewId) {
        ReviewRecord review = find(reviewId);
        review.setHelpfulCount(review.getHelpfulCount() + 1);
        review.setUpdatedAt(LocalDateTime.now());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    public ReviewResponse report(String reviewId) {
        ReviewRecord review = find(reviewId);
        review.setReportCount(review.getReportCount() + 1);
        review.setStatus(ReviewStatus.REPORTED);
        review.setUpdatedAt(LocalDateTime.now());
        log.info("Reporting review {}", reviewId);
        return ReviewResponse.from(reviewRepository.save(review));
    }

    public List<AdminReviewResponse> listAdminReviews() {
        return reviewRepository.findAll().stream().map(AdminReviewResponse::from).toList();
    }

    public AdminReviewResponse approve(String reviewId) {
        ReviewRecord review = find(reviewId);
        review.setStatus(ReviewStatus.APPROVED);
        review.setUpdatedAt(LocalDateTime.now());
        log.info("Approving review {}", reviewId);
        return AdminReviewResponse.from(reviewRepository.save(review));
    }

    public AdminReviewResponse reject(String reviewId) {
        ReviewRecord review = find(reviewId);
        review.setStatus(ReviewStatus.REJECTED);
        review.setUpdatedAt(LocalDateTime.now());
        log.info("Rejecting review {}", reviewId);
        return AdminReviewResponse.from(reviewRepository.save(review));
    }

    public RatingSummaryResponse ratingSummary(String productId) {
        List<ReviewRecord> productReviews = reviewRepository.findByProductId(productId);
        double average = productReviews.isEmpty()
                ? 0
                : productReviews.stream().mapToInt(ReviewRecord::getRating).average().orElse(0);
        Map<Integer, Long> byStar = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            final int rating = star;
            byStar.put(star, productReviews.stream().filter(review -> review.getRating() == rating).count());
        }
        return RatingSummaryResponse.builder()
                .productId(productId)
                .averageRating(average)
                .totalReviews(productReviews.size())
                .breakdown(byStar)
                .build();
    }

    public VerifyPurchaseResponse verifyPurchase(@Valid VerifyPurchaseRequest request) {
        boolean verified = reviewRepository.existsByProductIdAndUserId(request.getProductId(), request.getUserId());
        return VerifyPurchaseResponse.builder()
                .userId(request.getUserId())
                .productId(request.getProductId())
                .verified(verified)
                .build();
    }

    private ReviewRecord find(String reviewId) {
        return reviewRepository.findById(reviewId)
                .orElseThrow(() -> new NotFoundException("Review not found"));
    }

    private void ensureOwner(ReviewRecord review, String userId) {
        if (!review.getUserId().equals(userId)) {
            throw new ForbiddenException("Access denied");
        }
    }

    @Data
    public static class CreateReviewRequest {
        @NotBlank
        private String productId;
        @NotNull
        @Min(1)
        @Max(5)
        private Integer rating;
        private String title;
        private String content;
        private List<String> images;
        private Boolean verifiedPurchase;
    }

    @Data
    public static class UpdateReviewRequest {
        @Min(1)
        @Max(5)
        private Integer rating;
        private String title;
        private String content;
        private List<String> images;
    }

    @Data
    @Builder
    public static class ReviewResponse {
        private String id;
        private String productId;
        private String userId;
        private Integer rating;
        private String title;
        private String content;
        private List<String> images;
        private Integer helpfulCount;
        private Integer reportCount;
        private String status;
        private Boolean verifiedPurchase;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        private static ReviewResponse from(ReviewRecord review) {
            return ReviewResponse.builder()
                    .id(review.getId())
                    .productId(review.getProductId())
                    .userId(review.getUserId())
                    .rating(review.getRating())
                    .title(review.getTitle())
                    .content(review.getContent())
                    .images(review.getImages())
                    .helpfulCount(review.getHelpfulCount())
                    .reportCount(review.getReportCount())
                    .status(review.getStatus().name())
                    .verifiedPurchase(review.getVerifiedPurchase())
                    .createdAt(review.getCreatedAt())
                    .updatedAt(review.getUpdatedAt())
                    .build();
        }
    }

    @Data
    @Builder
    public static class AdminReviewResponse {
        private String id;
        private String productId;
        private String userId;
        private Integer rating;
        private String status;
        private Integer reportCount;
        private Integer helpfulCount;

        private static AdminReviewResponse from(ReviewRecord review) {
            return AdminReviewResponse.builder()
                    .id(review.getId())
                    .productId(review.getProductId())
                    .userId(review.getUserId())
                    .rating(review.getRating())
                    .status(review.getStatus().name())
                    .reportCount(review.getReportCount())
                    .helpfulCount(review.getHelpfulCount())
                    .build();
        }
    }

    @Data
    @Builder
    public static class RatingSummaryResponse {
        private String productId;
        private Double averageRating;
        private Integer totalReviews;
        private Map<Integer, Long> breakdown;
    }

    @Data
    @Builder
    public static class VerifyPurchaseResponse {
        private String userId;
        private String productId;
        private Boolean verified;
    }

    @Data
    public static class VerifyPurchaseRequest {
        @NotBlank
        private String userId;
        @NotBlank
        private String productId;
    }
}
