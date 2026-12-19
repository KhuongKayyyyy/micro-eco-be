package com.example.reviewService.controller;

import com.example.reviewService.service.ReviewService;
import com.example.reviewService.service.ReviewService.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Review", description = "Product reviews: customers create, edit, delete, vote and report; admins moderate. Internal endpoints are service-to-service only and blocked by the API gateway.")
@RequiredArgsConstructor
public class ReviewController {
    private final ReviewService reviewService;

    @Operation(summary = "Create a review", description = "Creates a review on behalf of the signed-in user and publishes it immediately (status APPROVED). Rating 1-5; content empty or 15-2000 characters; at most 5 image URLs, each http(s). verifiedPurchase is decided by the server from order history. One review per user per product.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Review created")
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. rating outside 1-5, blank productId, bad content length, too many or non-http images)")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "409", description = "The user already reviewed this product")
    @PostMapping("/api/v1/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@Parameter(description = "Id of the signed-in user, injected by the API gateway", required = true) @RequestHeader("X-User-Id") String userId,
                                 @RequestBody @Valid CreateReviewRequest request) {
        return reviewService.create(request, userId);
    }

    @Operation(summary = "Update a review", description = "Updates the rating, title or content of a review. Only the author can update it.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "The review belongs to another user")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PutMapping("/api/v1/reviews/{reviewId}")
    public ReviewResponse update(@Parameter(description = "Id of the signed-in user, injected by the API gateway", required = true) @RequestHeader("X-User-Id") String userId,
                                 @Parameter(description = "Review id") @PathVariable String reviewId,
                                 @RequestBody @Valid UpdateReviewRequest request) {
        return reviewService.update(reviewId, userId, request);
    }

    @Operation(summary = "Delete a review", description = "Deletes a review. Only the author can delete it.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "204", description = "Review deleted")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "The review belongs to another user")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @DeleteMapping("/api/v1/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@Parameter(description = "Id of the signed-in user, injected by the API gateway", required = true) @RequestHeader("X-User-Id") String userId,
                       @Parameter(description = "Review id") @PathVariable String reviewId) {
        reviewService.delete(reviewId, userId);
    }

    @Operation(summary = "List reviews of a product", description = "Public. Returns APPROVED reviews of the product, newest first, plus the caller's own non-approved reviews when X-User-Id is sent. "
            + "Filters: rating (1-5) and withImages=true. Without paged=true the full filtered list is returned (backward compatible; page and size are ignored). "
            + "With paged=true a page object {items, page, size, totalElements, totalPages, hasNext} is returned using page (default 0) and size (default 10, max 100).")
    @GetMapping("/api/v1/products/{productId}/reviews")
    public Object getByProduct(@Parameter(description = "Product id") @PathVariable String productId,
                               @Parameter(description = "Id of the signed-in user, if any; lets the caller see their own non-approved review") @RequestHeader(value = "X-User-Id", required = false) String userId,
                               @Parameter(description = "Only reviews with this star rating (1-5)") @RequestParam(required = false) Integer rating,
                               @Parameter(description = "When true, only reviews that have images") @RequestParam(required = false) Boolean withImages,
                               @Parameter(description = "When true, return a page object instead of a plain list") @RequestParam(defaultValue = "false") boolean paged,
                               @Parameter(description = "Zero-based page index (paged=true only)") @RequestParam(defaultValue = "0") int page,
                               @Parameter(description = "Page size, default 10, max 100 (paged=true only)") @RequestParam(defaultValue = "10") int size) {
        if (paged) {
            return reviewService.getProductReviewsPage(productId, userId, rating, withImages, page, size);
        }
        return reviewService.getProductReviews(productId, userId, rating, withImages);
    }

    @Operation(summary = "Vote a review as helpful", description = "Counts one helpful vote per user. Idempotent: voting again returns 200 with the unchanged review.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PostMapping("/api/v1/reviews/{reviewId}/vote-helpful")
    public ReviewResponse voteHelpful(@Parameter(description = "Id of the signed-in user, injected by the API gateway", required = true) @RequestHeader("X-User-Id") String userId,
                                      @Parameter(description = "Review id") @PathVariable String reviewId) {
        return reviewService.voteHelpful(reviewId, userId);
    }

    @Operation(summary = "Report a review", description = "Reports a review. Optional body {reason: SPAM|OFFENSIVE|INCORRECT|OTHER, text}. One report per user; reporting again returns 200 with the unchanged review. "
            + "When 3 distinct users (reviews.report-hide-threshold) have reported it, the review becomes REPORTED and is hidden from public lists.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. unknown reason)")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PostMapping("/api/v1/reviews/{reviewId}/report")
    public ReviewResponse report(@Parameter(description = "Id of the signed-in user, injected by the API gateway", required = true) @RequestHeader("X-User-Id") String userId,
                                 @Parameter(description = "Review id") @PathVariable String reviewId,
                                 @RequestBody(required = false) @Valid ReportReviewRequest request) {
        return reviewService.report(reviewId, userId, request);
    }

    @Operation(summary = "List all reviews (admin)", description = "ADMIN role required. Returns every review with moderation status and counters.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @GetMapping("/api/v1/admin/reviews")
    public List<AdminReviewResponse> listAdminReviews() {
        return reviewService.listAdminReviews();
    }

    @Operation(summary = "Approve a review (admin)", description = "ADMIN role required. Marks the review as approved.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PatchMapping("/api/v1/admin/reviews/{reviewId}/approve")
    public AdminReviewResponse approve(@Parameter(description = "Review id") @PathVariable String reviewId) {
        return reviewService.approve(reviewId);
    }

    @Operation(summary = "Reject a review (admin)", description = "ADMIN role required. Marks the review as rejected.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "403", description = "ADMIN role required")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PatchMapping("/api/v1/admin/reviews/{reviewId}/reject")
    public AdminReviewResponse reject(@Parameter(description = "Review id") @PathVariable String reviewId) {
        return reviewService.reject(reviewId);
    }

    @Tag(name = "Internal - Review", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Rating summary of a product", description = "Service-to-service only, blocked by the API gateway. Average rating, review count and star histogram (breakdown {5: n, ..., 1: n}) over APPROVED reviews only.")
    @GetMapping("/internal/v1/reviews/products/{productId}/rating-summary")
    public RatingSummaryResponse ratingSummary(@Parameter(description = "Product id") @PathVariable String productId) {
        return reviewService.ratingSummary(productId);
    }

    @Tag(name = "Internal - Review", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Verify a purchase", description = "Service-to-service only, blocked by the API gateway. Checks via orderService whether the user purchased the product; false if orderService is unavailable.")
    @ApiResponse(responseCode = "400", description = "Validation failed (blank userId or productId)")
    @PostMapping("/internal/v1/reviews/verify-purchase")
    public VerifyPurchaseResponse verifyPurchase(@RequestBody @Valid VerifyPurchaseRequest request) {
        return reviewService.verifyPurchase(request);
    }
}
