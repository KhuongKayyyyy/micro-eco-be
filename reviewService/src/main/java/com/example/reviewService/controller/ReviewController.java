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

    @Operation(summary = "Create a review", description = "Creates a review for a product on behalf of the signed-in user. Rating must be between 1 and 5.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "201", description = "Review created")
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. rating outside 1-5, blank productId)")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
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

    @Operation(summary = "List reviews of a product", description = "Public. Returns the reviews of one product.")
    @GetMapping("/api/v1/products/{productId}/reviews")
    public List<ReviewResponse> getByProduct(@Parameter(description = "Product id") @PathVariable String productId) {
        return reviewService.getProductReviews(productId);
    }

    @Operation(summary = "Vote a review as helpful", description = "Increments the helpful counter of a review.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PostMapping("/api/v1/reviews/{reviewId}/vote-helpful")
    public ReviewResponse voteHelpful(@Parameter(description = "Review id") @PathVariable String reviewId) {
        return reviewService.voteHelpful(reviewId);
    }

    @Operation(summary = "Report a review", description = "Increments the report counter of a review so admins can moderate it.")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "401", description = "Missing or invalid access token")
    @ApiResponse(responseCode = "404", description = "Review not found")
    @PostMapping("/api/v1/reviews/{reviewId}/report")
    public ReviewResponse report(@Parameter(description = "Review id") @PathVariable String reviewId) {
        return reviewService.report(reviewId);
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
    @Operation(summary = "Rating summary of a product", description = "Service-to-service only, blocked by the API gateway. Average rating and review count of a product.")
    @GetMapping("/internal/v1/reviews/products/{productId}/rating-summary")
    public RatingSummaryResponse ratingSummary(@Parameter(description = "Product id") @PathVariable String productId) {
        return reviewService.ratingSummary(productId);
    }

    @Tag(name = "Internal - Review", description = "Service-to-service only. Blocked by the API gateway.")
    @Operation(summary = "Verify a purchase", description = "Service-to-service only, blocked by the API gateway. Checks whether a user bought a product.")
    @ApiResponse(responseCode = "400", description = "Validation failed (blank userId or productId)")
    @PostMapping("/internal/v1/reviews/verify-purchase")
    public VerifyPurchaseResponse verifyPurchase(@RequestBody @Valid VerifyPurchaseRequest request) {
        return reviewService.verifyPurchase(request);
    }
}
