package com.bizflow.bizflow.response;

//public record ErrorResponse() {
//}

import org.springframework.http.HttpStatus;

import java.time.Instant;

/**
 * Standard error body returned by the API.
 *
 * @param errorCode    HTTP status code, e.g. 404
 * @param errorMessage human-readable description of what went wrong
 * @param timestamp    when the error occurred (UTC)
 */
public record ErrorResponse(int errorCode, String errorMessage, Instant timestamp) {

    public static ErrorResponse of(HttpStatus status, String message) {
        return new ErrorResponse(status.value(), message, Instant.now());
    }
}