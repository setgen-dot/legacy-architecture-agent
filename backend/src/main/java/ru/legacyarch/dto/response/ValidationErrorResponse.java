package ru.legacyarch.dto.response;

import java.time.Instant;
import java.util.List;

public record ValidationErrorResponse(String code, List<FieldErrorResponse> errors, Instant timestamp) {
    public ValidationErrorResponse(List<FieldErrorResponse> errors) {
        this("VALIDATION_ERROR", errors, Instant.now());
    }
}
