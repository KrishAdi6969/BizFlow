package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.exception.InventoryNotFoundException;
import com.bizflow.bizflow.response.ErrorResponse;
import io.jsonwebtoken.ExpiredJwtException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

/**
 * Global exception handler for all RestController classes.
 * {@code @ControllerAdvice(annotations = RestController.class)} applies the handlers in this class to every
 * controller annotated with {@code @RestController}
 *
 * {@code @ExceptionHandler} marks a method that runs when the given exception is thrown from a controller.
 */
@ControllerAdvice(annotations = RestController.class)
public class BizFlowExceptionHandler {

    // ResponseEntity<ErrorResponse> can be any object you want e.g String

    @ExceptionHandler(InventoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleInventoryNotFound(InventoryNotFoundException ex) {
        ErrorResponse response = new ErrorResponse(404, ex.getMessage(), Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(404));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(BadCredentialsException ex) {
        ErrorResponse response = new ErrorResponse(400, "Invalid Email or Password", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(400));
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ErrorResponse> handleExpiredJwtException(ExpiredJwtException ex) {
        ErrorResponse response = new ErrorResponse(400, ex.getMessage(), Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(400));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException ex) {
        ErrorResponse response = new ErrorResponse(ex.getStatusCode().value(), ex.getReason(), Instant.now());
        return new ResponseEntity<>(response, ex.getStatusCode());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex) {
        ErrorResponse response = new ErrorResponse(500, ex.getMessage(), Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(500));
    }
}
