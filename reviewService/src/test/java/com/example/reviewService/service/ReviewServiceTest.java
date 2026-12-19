package com.example.reviewService.service;

import com.example.reviewService.client.OrderClient;
import com.example.reviewService.client.UserClient;
import com.example.reviewService.entity.ReviewRecord;
import com.example.reviewService.entity.ReviewStatus;
import com.example.reviewService.repository.ReviewRecordRepository;
import com.example.shared.exception.ConflictException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewServiceTest {

    private final ReviewRecordRepository repository = mock(ReviewRecordRepository.class);
    private final OrderClient orderClient = mock(OrderClient.class);
    private final UserClient userClient = mock(UserClient.class);
    private final ReviewService service = new ReviewService(repository, orderClient, userClient, 3);

    private ReviewRecord review(String id, String userId, int rating, ReviewStatus status, int minutesAgo, List<String> images) {
        return ReviewRecord.builder().id(id).productId("p1").userId(userId).rating(rating)
                .status(status).images(images).helpfulCount(0).reportCount(0)
                .createdAt(LocalDateTime.now().minusMinutes(minutesAgo)).build();
    }

    private ReviewService.CreateReviewRequest createRequest() {
        ReviewService.CreateReviewRequest req = new ReviewService.CreateReviewRequest();
        req.setProductId("p1");
        req.setRating(5);
        req.setContent("A perfectly fine review text");
        return req;
    }

    @Test
    void create_isApproved_withServerSideVerifiedPurchaseAndAuthorName() {
        when(repository.existsByProductIdAndUserId("p1", "u1")).thenReturn(false);
        when(orderClient.hasPurchased("u1", "p1")).thenReturn(new OrderClient.PurchasedResponse(true));
        UserClient.UserSummary summary = new UserClient.UserSummary();
        summary.setFullName("Jane Doe");
        when(userClient.getSummary("u1")).thenReturn(summary);
        when(repository.save(any(ReviewRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewService.ReviewResponse response = service.create(createRequest(), "u1");

        assertEquals("APPROVED", response.getStatus());
        assertTrue(response.getVerifiedPurchase());
        assertEquals("Jane Doe", response.getAuthorName());
    }

    @Test
    void create_whenOrderAndUserServicesFail_fallsBackToDefaults() {
        when(orderClient.hasPurchased("u1", "p1")).thenThrow(new RuntimeException("down"));
        when(userClient.getSummary("u1")).thenReturn(null);
        when(repository.save(any(ReviewRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        ReviewService.ReviewResponse response = service.create(createRequest(), "u1");

        assertFalse(response.getVerifiedPurchase());
        assertEquals("Customer", response.getAuthorName());
    }

    @Test
    void create_duplicate_throwsConflict() {
        when(repository.existsByProductIdAndUserId("p1", "u1")).thenReturn(true);

        assertThrows(ConflictException.class, () -> service.create(createRequest(), "u1"));
        verify(repository, never()).save(any());
    }

    @Test
    void publicList_hidesNonApproved_exceptOwn_andSortsNewestFirst() {
        when(repository.findByProductId("p1")).thenReturn(List.of(
                review("old", "a", 5, ReviewStatus.APPROVED, 30, List.of()),
                review("new", "b", 4, ReviewStatus.APPROVED, 5, List.of("https://x/i.png")),
                review("mine", "me", 3, ReviewStatus.PENDING, 10, List.of()),
                review("other", "c", 3, ReviewStatus.REPORTED, 1, List.of())));

        assertEquals(List.of("new", "old"),
                service.getProductReviews("p1", null, null, null).stream().map(ReviewService.ReviewResponse::getId).toList());
        assertEquals(List.of("new", "mine", "old"),
                service.getProductReviews("p1", "me", null, null).stream().map(ReviewService.ReviewResponse::getId).toList());
        assertEquals(List.of("new"),
                service.getProductReviews("p1", null, null, true).stream().map(ReviewService.ReviewResponse::getId).toList());
        assertEquals(List.of("old"),
                service.getProductReviews("p1", null, 5, null).stream().map(ReviewService.ReviewResponse::getId).toList());
    }

    @Test
    void paging_slicesAndReportsTotals() {
        List<ReviewRecord> all = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            all.add(review("r" + i, "u" + i, 5, ReviewStatus.APPROVED, i, List.of()));
        }
        when(repository.findByProductId("p1")).thenReturn(all);

        ReviewService.ReviewPageResponse page = service.getProductReviewsPage("p1", null, null, null, 2, 10);

        assertEquals(5, page.getItems().size());
        assertEquals(25, page.getTotalElements());
        assertEquals(3, page.getTotalPages());
        assertFalse(page.isHasNext());
    }

    @Test
    void voteHelpful_isIdempotentPerUser() {
        ReviewRecord record = review("r1", "a", 5, ReviewStatus.APPROVED, 1, List.of());
        when(repository.findById("r1")).thenReturn(java.util.Optional.of(record));
        when(repository.save(any(ReviewRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        service.voteHelpful("r1", "u1");
        ReviewService.ReviewResponse second = service.voteHelpful("r1", "u1");
        ReviewService.ReviewResponse third = service.voteHelpful("r1", "u2");

        assertEquals(1, second.getHelpfulCount().intValue());
        assertEquals(2, third.getHelpfulCount().intValue());
    }

    @Test
    void report_hidesReviewAfterThreeDistinctReporters_andIgnoresDuplicates() {
        ReviewRecord record = review("r1", "a", 5, ReviewStatus.APPROVED, 1, List.of());
        when(repository.findById("r1")).thenReturn(java.util.Optional.of(record));
        when(repository.save(any(ReviewRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        service.report("r1", "u1", null);
        service.report("r1", "u1", null);
        assertEquals("APPROVED", service.report("r1", "u2", null).getStatus());
        ReviewService.ReviewResponse hidden = service.report("r1", "u3", null);

        assertEquals("REPORTED", hidden.getStatus());
        assertEquals(3, hidden.getReportCount().intValue());
    }

    @Test
    void ratingSummary_countsOnlyApproved() {
        when(repository.findByProductId("p1")).thenReturn(List.of(
                review("a", "1", 5, ReviewStatus.APPROVED, 1, List.of()),
                review("b", "2", 3, ReviewStatus.APPROVED, 1, List.of()),
                review("c", "3", 1, ReviewStatus.REPORTED, 1, List.of())));

        ReviewService.RatingSummaryResponse summary = service.ratingSummary("p1");

        assertEquals(2, summary.getTotalReviews().intValue());
        assertEquals(4.0, summary.getAverageRating().doubleValue());
        assertEquals(1L, summary.getBreakdown().get(5).longValue());
        assertEquals(0L, summary.getBreakdown().get(1).longValue());
    }

    @Test
    void verifyPurchase_usesOrderCheck() {
        when(orderClient.hasPurchased("u1", "p1")).thenReturn(new OrderClient.PurchasedResponse(true));
        ReviewService.VerifyPurchaseRequest req = new ReviewService.VerifyPurchaseRequest();
        req.setUserId("u1");
        req.setProductId("p1");

        assertTrue(service.verifyPurchase(req).getVerified());
    }

    @Test
    void requestValidation_enforcesContentAndImageRules() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        ReviewService.CreateReviewRequest req = createRequest();
        assertTrue(validator.validate(req).isEmpty());

        req.setContent("too short");
        assertEquals(1, validator.validate(req).size());
        req.setContent("");
        assertTrue(validator.validate(req).isEmpty());

        req.setImages(List.of("https://a/1", "https://a/2", "https://a/3", "https://a/4", "https://a/5", "https://a/6"));
        assertEquals(1, validator.validate(req).size());
        req.setImages(List.of("ftp://a/1"));
        assertEquals(1, validator.validate(req).size());
    }
}
