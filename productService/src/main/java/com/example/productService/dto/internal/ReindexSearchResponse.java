package com.example.productService.dto.internal;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReindexSearchResponse {
    /** Products read from the database. */
    private long total;
    /** Products accepted by SearchService. */
    private long indexed;
    /** Products that could not be pushed (SearchService down or timed out). */
    private long failed;
}
