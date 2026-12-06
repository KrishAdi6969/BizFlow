package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.response.ErrorResponse;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

import java.time.Instant;
import java.util.stream.Collectors;

final class ExceptionResponses {
    private ExceptionResponses() {
    }

    static ResponseEntity<ErrorResponse> error(HttpStatusCode status, String message) {
        ErrorResponse response = new ErrorResponse(status.value(), message, Instant.now());
        return ResponseEntity.status(status).body(response);
    }

    static String sortedFieldMessages(BindingResult bindingResult) {
        var messages = bindingResult.getFieldErrors().stream().map(ExceptionResponses::fieldMessage);
        return messages.sorted().collect(Collectors.joining(" "));
    }

    private static String fieldMessage(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }
}
