package com.bizflow.bizflow.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

import java.time.Instant;
import java.util.Map;

/**
 * Standard error body returned by the API.
 *
 * @param code      HTTP status code, e.g. 404
 * @param message   human-readable description of what went wrong
 * @param timestamp when the error occurred (UTC)
 * @param errors    field name -> validation message; only present for validation errors
 */
public record ErrorResponse(int code, String message, Instant timestamp,
                            @JsonInclude(JsonInclude.Include.NON_EMPTY) Map<String, String> errors) {

    public ErrorResponse(int code, String message, Instant timestamp) {
        this(code, message, timestamp, null);
    }

    public static ErrorResponse of(HttpStatus status, String message) {
        return new ErrorResponse(status.value(), message, Instant.now());
    }
}