package com.example.reviewService.service;

import com.example.reviewService.client.OrderClient;
import com.example.reviewService.client.UserClient;
import com.example.reviewService.entity.ReportReason;
import com.example.reviewService.entity.ReviewRecord;
import com.example.reviewService.entity.ReviewReport;
import com.example.reviewService.entity.ReviewStatus;
import com.example.reviewService.repository.ReviewRecordRepository;
import com.example.shared.exception.ConflictException;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.NotFoundException;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Builder;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    static final String DEFAULT_AUTHOR_NAME = "Customer";
    static final String CONTENT_REGEX = "^$|^[\\s\\S]{15,2000}$";
    static final String HTTP_URL_REGEX = "^https?://\\S+$";

    private final ReviewRecordRepository reviewRepository;
    private final OrderClient orderClient;
    private final UserClient userClient;
    private final int reportHideThreshold;

    public ReviewService(ReviewRecordRepository reviewRepository,
                         OrderClient orderClient,
                         UserClient userClient,
                         @Value("${reviews.report-hide-threshold:3}") int reportHideThreshold) {
        this.reviewRepository = reviewRepository;
        this.orderClient = orderClient;
        this.userClient = userClient;
        this.reportHideThreshold = reportHideThreshold;
    }

    public ReviewResponse create(@Valid CreateReviewRequest request, String userId) {
        if (reviewRepository.existsByProductIdAndUserId(request.getProductId(), userId)) {
            throw new ConflictException("You have already reviewed this product");
        }
        ReviewRecord review = ReviewRecord.builder()
                .id(UUID.randomUUID().toString())
                .productId(request.getProductId())
                .userId(userId)
                .authorName(resolveAuthorName(userId))
                .rating(request.getRating())
                .title(request.getTitle())
                .content(request.getContent())
                .images(request.getImages() != null ? new ArrayList<>(request.getImages()) : new ArrayList<>())
                .helpfulCount(0)
                .reportCount(0)
                .verifiedPurchase(isPurchased(userId, request.getProductId()))
                .status(ReviewStatus.APPROVED)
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

    public List<ReviewResponse> getProductReviews(String productId, String viewerId, Integer rating, Boolean withImages) {
        return filterVisible(productId, viewerId, rating, withImages).stream()
                .map(ReviewResponse::from)
                .toList();
    }

    public ReviewPageResponse getProductReviewsPage(String productId, String viewerId, Integer rating,
                                                    Boolean withImages, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        List<ReviewRecord> all = filterVisible(productId, viewerId, rating, withImages);
        long total = all.size();
        long from = (long) safePage * safeSize;
        List<ReviewResponse> items = from >= total
                ? List.of()
                : all.subList((int) from, (int) Math.min(from + safeSize, total)).stream().map(ReviewResponse::from).toList();
        int totalPages = (int) ((total + safeSize - 1) / safeSize);
        return ReviewPageResponse.builder()
                .items(items)
                .page(safePage)
                .size(safeSize)
                .totalElements(total)
                .totalPages(totalPages)
                .hasNext(safePage + 1 < totalPages)
                .build();
    }

    private List<ReviewRecord> filterVisible(String productId, String viewerId, Integer rating, Boolean withImages) {
        return reviewRepository.findByProductId(productId).stream()
                .filter(review -> review.getStatus() == ReviewStatus.APPROVED
                        || (viewerId != null && viewerId.equals(review.getUserId())))
                .filter(review -> rating == null || rating.equals(review.getRating()))
                .filter(review -> !Boolean.TRUE.equals(withImages)
                        || (review.getImages() != null && !review.getImages().isEmpty()))
                .sorted(Comparator.comparing(ReviewRecord::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /** Idempotent: a second vote by the same user returns the current state without counting again. */
    public ReviewResponse voteHelpful(String reviewId, String userId) {
        ReviewRecord review = find(reviewId);
        if (review.getHelpfulVoterIds() == null) {
            review.setHelpfulVoterIds(new ArrayList<>());
        }
        if (review.getHelpfulVoterIds().contains(userId)) {
            return ReviewResponse.from(review);
        }
        review.getHelpfulVoterIds().add(userId);
        review.setHelpfulCount((review.getHelpfulCount() == null ? 0 : review.getHelpfulCount()) + 1);
        review.setUpdatedAt(LocalDateTime.now());
        return ReviewResponse.from(reviewRepository.save(review));
    }

    /**
     * Idempotent per reporter. Once the number of distinct reporters reaches the configured
     * threshold, an APPROVED/PENDING review becomes REPORTED and is no longer public.
     */
    public ReviewResponse report(String reviewId, String userId, ReportReviewRequest request) {
        ReviewRecord review = find(reviewId);
        if (review.getReports() == null) {
            review.setReports(new ArrayList<>());
        }
        if (review.getReports().stream().anyMatch(item -> userId.equals(item.getUserId()))) {
            return ReviewResponse.from(review);
        }
        review.getReports().add(ReviewReport.builder()
                .userId(userId)
                .reason(request != null && request.getReason() != null ? request.getReason() : ReportReason.OTHER)
                .text(request != null ? request.getText() : null)
                .createdAt(LocalDateTime.now())
                .build());
        review.setReportCount((review.getReportCount() == null ? 0 : review.getReportCount()) + 1);
        if (review.getReports().size() >= reportHideThreshold
                && (review.getStatus() == ReviewStatus.APPROVED || review.getStatus() == ReviewStatus.PENDING)) {
            review.setStatus(ReviewStatus.REPORTED);
        }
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
        List<ReviewRecord> productReviews = reviewRepository.findByProductId(productId).stream()
                .filter(review -> review.getStatus() == ReviewStatus.APPROVED)
                .toList();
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
        boolean verified = isPurchased(request.getUserId(), request.getProductId());
        return VerifyPurchaseResponse.builder()
                .userId(request.getUserId())
                .productId(request.getProductId())
                .verified(verified)
                .build();
    }

    private boolean isPurchased(String userId, String productId) {
        try {
            OrderClient.PurchasedResponse response = orderClient.hasPurchased(userId, productId);
            return response != null && response.isPurchased();
        } catch (Exception e) {
            log.warn("Purchase check failed for product {} and user {}: {}", productId, userId, e.getMessage());
            return false;
        }
    }

    private String resolveAuthorName(String userId) {
        try {
            UserClient.UserSummary summary = userClient.getSummary(userId);
            if (summary != null && summary.getFullName() != null && !summary.getFullName().isBlank()) {
                return summary.getFullName().trim();
            }
        } catch (Exception e) {
            log.warn("Author name lookup failed for user {}: {}", userId, e.getMessage());
        }
        return DEFAULT_AUTHOR_NAME;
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
        @Pattern(regexp = CONTENT_REGEX, message = "must be empty or between 15 and 2000 characters")
        private String content;
        @Size(max = 5, message = "must contain at most 5 images")
        private List<@Pattern(regexp = HTTP_URL_REGEX, message = "must be an http(s) URL") String> images;
    }

    @Data
    public static class UpdateReviewRequest {
        @Min(1)
        @Max(5)
        private Integer rating;
        private String title;
        @Pattern(regexp = CONTENT_REGEX, message = "must be empty or between 15 and 2000 characters")
        private String content;
        @Size(max = 5, message = "must contain at most 5 images")
        private List<@Pattern(regexp = HTTP_URL_REGEX, message = "must be an http(s) URL") String> images;
    }

    @Data
    public static class ReportReviewRequest {
        @Schema(description = "SPAM, OFFENSIVE, INCORRECT or OTHER; defaults to OTHER")
        private ReportReason reason;
        @Size(max = 500)
        private String text;
    }

    @Data
    @Builder
    public static class ReviewPageResponse {
        private List<ReviewResponse> items;
        private int page;
        private int size;
        private long totalElements;
        private int totalPages;
        private boolean hasNext;
    }

    @Data
    @Builder
    public static class ReviewResponse {
        private String id;
        private String productId;
        private String userId;
        @Schema(description = "Author display name captured at creation; defaults to Customer")
        private String authorName;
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
                    .authorName(review.getAuthorName() != null ? review.getAuthorName() : DEFAULT_AUTHOR_NAME)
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
