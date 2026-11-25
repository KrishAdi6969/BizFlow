package com.bizflow.bizflow.exception.handler;

import com.bizflow.bizflow.response.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class BizFlowExceptionHandlerTest {

    private final BizFlowExceptionHandler handler = new BizFlowExceptionHandler();

    @Test
    void handleException_Should_Return400_When_RequestParameterIsMissing() {
        // Given
        MissingServletRequestParameterException ex = new MissingServletRequestParameterException("page", "int");

        // When
        ResponseEntity<ErrorResponse> response = handler.handleException(ex);

        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo(400);
        assertThat(response.getBody().message()).contains("page");
    }

    @Test
    void handleException_Should_Return500WithGenericMessage_When_ExceptionIsUnexpected() {
        // Given
        IOException ex = new IOException("disk on fire at /var/secret");

        // When
        ResponseEntity<ErrorResponse> response = handler.handleException(ex);

        // Then
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().message()).isEqualTo("An unexpected error occurred");
    }
}
