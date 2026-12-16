package com.example.reviewService.controller;

import com.example.reviewService.service.ReviewService;
import com.example.reviewService.service.ReviewService.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @PostMapping("/api/v1/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@RequestHeader("X-User-Id") String userId,
                                 @RequestBody @Valid CreateReviewRequest request) {
        return reviewService.create(request, userId);
    }

    @PutMapping("/api/v1/reviews/{reviewId}")
    public ReviewResponse update(@RequestHeader("X-User-Id") String userId,
                                 @PathVariable String reviewId,
                                 @RequestBody @Valid UpdateReviewRequest request) {
        return reviewService.update(reviewId, userId, request);
    }

    @DeleteMapping("/api/v1/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") String userId,
                       @PathVariable String reviewId) {
        reviewService.delete(reviewId, userId);
    }

    @GetMapping("/api/v1/products/{productId}/reviews")
    public List<ReviewResponse> getByProduct(@PathVariable String productId) {
        return reviewService.getProductReviews(productId);
    }

    @PostMapping("/api/v1/reviews/{reviewId}/vote-helpful")
    public ReviewResponse voteHelpful(@PathVariable String reviewId) {
        return reviewService.voteHelpful(reviewId);
    }

    @PostMapping("/api/v1/reviews/{reviewId}/report")
    public ReviewResponse report(@PathVariable String reviewId) {
        return reviewService.report(reviewId);
    }

    @GetMapping("/api/v1/admin/reviews")
    public List<AdminReviewResponse> listAdminReviews() {
        return reviewService.listAdminReviews();
    }

    @PatchMapping("/api/v1/admin/reviews/{reviewId}/approve")
    public AdminReviewResponse approve(@PathVariable String reviewId) {
        return reviewService.approve(reviewId);
    }

    @PatchMapping("/api/v1/admin/reviews/{reviewId}/reject")
    public AdminReviewResponse reject(@PathVariable String reviewId) {
        return reviewService.reject(reviewId);
    }

    @GetMapping("/internal/v1/reviews/products/{productId}/rating-summary")
    public RatingSummaryResponse ratingSummary(@PathVariable String productId) {
        return reviewService.ratingSummary(productId);
    }

    @PostMapping("/internal/v1/reviews/verify-purchase")
    public VerifyPurchaseResponse verifyPurchase(@RequestBody @Valid VerifyPurchaseRequest request) {
        return reviewService.verifyPurchase(request);
    }
}
