package com.example.shared.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Structured error payload embedded in an {@link ApiResponse}.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiError {

    private String code;
    private String message;
    private int status;
    private String path;
    /** Optional structured details, e.g. a list of {sku, requested, available} objects for stock conflicts. */
    private List<?> details;
    private Map<String, String> fieldErrors;

    public static ApiError of(String code, String message, int status) {
        return ApiError.builder()
                .code(code)
                .message(message)
                .status(status)
                .build();
    }
}
