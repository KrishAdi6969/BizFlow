package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.exception.GoogleAuthenticationException;
import com.bizflow.bizflow.exception.InventoryNotFoundException;
import com.bizflow.bizflow.response.ErrorResponse;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import static com.bizflow.bizflow.exception.handler.ExceptionResponses.error;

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

    @ExceptionHandler(InventoryNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleInventoryNotFound(InventoryNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /** Unique-constraint races (e.g. two sign-ups with the same email at once); details are not exposed. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException() {
        return error(HttpStatus.CONFLICT, "Recheck your details");
    }

    /**
     * Failed login (wrong password, unknown email, locked or disabled account). One generic message
     * for all cases so callers cannot tell which emails are registered.
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException() {
        return error(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    /** Rejected Google sign-in. The cause (bad token, wrong audience, locked account...) is only logged. */
    @ExceptionHandler(GoogleAuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleGoogleAuthenticationException(GoogleAuthenticationException ex) {
        log.info("Google sign-in rejected: {}", ex.getMessage());
        return error(HttpStatus.UNAUTHORIZED, "Google sign-in failed");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException() {
        return error(HttpStatus.FORBIDDEN, "You do not have permission to perform this action");
    }

    @ExceptionHandler(ExpiredJwtException.class)
    public ResponseEntity<ErrorResponse> handleExpiredJwtException(ExpiredJwtException ex) {
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    /** Bean validation failures: a summary message plus {@code errors} keyed by field name. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError field : ex.getBindingResult().getFieldErrors()) {
            String detail = String.valueOf(field.getDefaultMessage());
            fieldErrors.merge(field.getField(), detail, (first, second) -> first + "; " + second);
        }

        var messages = ex.getAllErrors().stream().map(BizFlowExceptionHandler::validationMessage);
        String message = messages.collect(Collectors.joining("; "));
        ErrorResponse response = new ErrorResponse(HttpStatus.BAD_REQUEST.value(), message, Instant.now(), fieldErrors);
        return ResponseEntity.badRequest().body(response);
    }

    private static String validationMessage(ObjectError error) {
        String message = error.getDefaultMessage();
        return error instanceof FieldError field ? field.getField() + ": " + message : message;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException() {
        return error(HttpStatus.BAD_REQUEST, "Request body is missing or malformed");
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException ex) {
        return error(HttpStatus.BAD_REQUEST, "Invalid value for '" + ex.getName() + "'");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException ex) {
        return error(ex.getStatusCode(), ex.getReason());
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
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }

    private ResponseEntity<ErrorResponse> handleSpringClientError(org.springframework.web.ErrorResponse springError) {
        HttpStatusCode status = springError.getStatusCode();
        String detail = springError.getBody().getDetail();
        ErrorResponse response = new ErrorResponse(status.value(), detail, Instant.now());
        return ResponseEntity.status(status).headers(springError.getHeaders()).body(response);
    }
}
