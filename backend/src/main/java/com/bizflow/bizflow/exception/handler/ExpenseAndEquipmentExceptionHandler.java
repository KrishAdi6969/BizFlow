package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.controller.EquipmentController;
import com.bizflow.bizflow.controller.ExpenseController;
import com.bizflow.bizflow.controller.OtherExpenseController;
import com.bizflow.bizflow.response.ErrorResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.server.ResponseStatusException;

import static com.bizflow.bizflow.exception.handler.ExceptionResponses.error;
import static com.bizflow.bizflow.exception.handler.ExceptionResponses.sortedFieldMessages;
import static org.springframework.http.HttpStatus.BAD_REQUEST;

@RestControllerAdvice(assignableTypes = {EquipmentController.class, ExpenseController.class, OtherExpenseController.class})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ExpenseAndEquipmentExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException exception) {
        String message = sortedFieldMessages(exception.getBindingResult());
        return error(BAD_REQUEST, message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableRequest(HandlerMethod handler) {
        if (EquipmentController.class.isAssignableFrom(handler.getBeanType())) {
            return error(BAD_REQUEST, "Provide valid JSON with name, company and a numeric cost.");
        }
        if (OtherExpenseController.class.isAssignableFrom(handler.getBeanType())) {
            String message = "Provide valid JSON with name, description, numeric amount and expenseDate in YYYY-MM-DD format.";
            return error(BAD_REQUEST, message);
        }
        String message = "Provide valid JSON with the required expense fields, numeric amounts and dates in YYYY-MM-DD format.";
        return error(BAD_REQUEST, message);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleStatus(ResponseStatusException exception) {
        return error(exception.getStatusCode(), exception.getReason());
    }
}
