package com.bizflow.bizflow.response;

import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Standard error body returned by the API.
 *
 * @param code      HTTP status code, e.g. 404
 * @param message   human-readable description of what went wrong
 * @param timestamp when the error occurred (UTC)
 */
public record ErrorResponse(int code, String message, Instant timestamp) {

    public static ErrorResponse of(HttpStatus status, String message) {
        return new ErrorResponse(status.value(), message, Instant.now());
    }
}