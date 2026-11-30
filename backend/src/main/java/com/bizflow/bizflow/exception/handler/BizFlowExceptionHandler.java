package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.exception.InventoryNotFoundException;
import com.bizflow.bizflow.response.ErrorResponse;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Global exception handler.
 * {@code @ControllerAdvice} without selectors applies the handlers in this class to every controller, and also
 * to errors raised before a controller is chosen (e.g. 405 for a wrong HTTP method, 404 for an unknown path),
 * so those get the same {@link ErrorResponse} body.
 *
 * {@code @ExceptionHandler} marks a method that runs when the given exception is thrown from a controller.
 */
@Slf4j
@ControllerAdvice
public class BizFlowExceptionHandler {

    // ResponseEntity<ErrorResponse> can be any object you want e.g String

    @ExceptionHandler(InventoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleInventoryNotFound(InventoryNotFoundException ex) {
        ErrorResponse response = new ErrorResponse(404, ex.getMessage(), Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(404));
    }

    /** Unique-constraint races (e.g. two sign-ups with the same email at once); details are not exposed. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException() {
        ErrorResponse response = new ErrorResponse(409, "Recheck your details", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(409));
    }

    /**
     * Failed login (wrong password, unknown email, locked or disabled account). One generic message
     * for all cases so callers cannot tell which emails are registered.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException() {
        ErrorResponse response = new ErrorResponse(401, "Invalid email or password", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(401));
    }

    /** Rejected Google sign-in. The cause (bad token, wrong audience, locked account...) is only logged. */
    @ExceptionHandler(GoogleAuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleGoogleAuthenticationException(GoogleAuthenticationException ex) {
        log.info("Google sign-in rejected: {}", ex.getMessage());
        ErrorResponse response = new ErrorResponse(401, "Google sign-in failed", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(401));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException() {
        ErrorResponse response = new ErrorResponse(403, "You do not have permission to perform this action", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(403));
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ErrorResponse> handleExpiredJwtException(ExpiredJwtException ex) {
        ErrorResponse response = new ErrorResponse(401, ex.getMessage(), Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(401));
    }

    /** Bean validation failures: a summary message plus {@code errors} keyed by field name. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(FieldError::getField,
                        error -> String.valueOf(error.getDefaultMessage()),
                        (first, second) -> first + "; " + second,
                        LinkedHashMap::new));
        String message = ex.getAllErrors().stream()
                .map(error -> error instanceof FieldError f
                        ? f.getField() + ": " + f.getDefaultMessage()
                        : error.getDefaultMessage())
                .collect(Collectors.joining("; "));

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(400, message, Instant.now(), fieldErrors));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException() {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(400, "Request body is missing or malformed", Instant.now()));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorResponse(400, "Invalid value for '" + ex.getName() + "'", Instant.now()));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException ex) {
        ErrorResponse response = new ErrorResponse(ex.getStatusCode().value(), ex.getReason(), Instant.now());
        return new ResponseEntity<>(response, ex.getStatusCode());
    }

    /**
     * Spring MVC client errors (wrong method, unsupported Content-Type, missing parameter...) carry their own
     * 4xx status, detail and headers (e.g. {@code Allow}); they are passed through in our body format.
     * Anything else is unexpected: logged in full, but only a generic message goes to the client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception ex) {
        if (ex instanceof org.springframework.web.ErrorResponse springError
                && springError.getStatusCode().is4xxClientError()) {
            return handleSpringClientError(springError);
        }
        log.error("Unhandled exception", ex);
        ErrorResponse response = new ErrorResponse(500, "An unexpected error occurred", Instant.now());
        return new ResponseEntity<>(response, HttpStatusCode.valueOf(500));
    }

    private ResponseEntity<ErrorResponse> handleSpringClientError(org.springframework.web.ErrorResponse springError) {
        HttpStatusCode status = springError.getStatusCode();
        String detail = springError.getBody().getDetail();
        ErrorResponse response = new ErrorResponse(status.value(), detail, Instant.now());
        return ResponseEntity.status(status).headers(springError.getHeaders()).body(response);
    }
}
