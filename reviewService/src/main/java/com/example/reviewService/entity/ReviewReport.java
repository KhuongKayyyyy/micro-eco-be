package com.example.reviewService.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * A single report filed against a review, embedded in {@link ReviewRecord}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewReport {
    private String userId;
    private ReportReason reason;
    private String text;
    private LocalDateTime createdAt;
}
