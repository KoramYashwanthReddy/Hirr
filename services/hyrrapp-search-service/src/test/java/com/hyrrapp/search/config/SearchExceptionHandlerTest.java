package com.hyrrapp.search.config;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Module 05: Search Exception Handler & Error Standards Test")
class SearchExceptionHandlerTest {

    private final SearchExceptionHandler handler = new SearchExceptionHandler();

    @Test
    @DisplayName("404 Error Contract: ResourceNotFoundException returns HTTP 404 and RESOURCE_NOT_FOUND")
    void testResourceNotFoundException() {
        ResourceNotFoundException ex = new ResourceNotFoundException("Search entity not found with id 123");
        ResponseEntity<ApiResponse<Void>> response = handler.handleResourceNotFound(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(response.getBody().getMessage()).contains("Search entity not found with id 123");
    }

    @Test
    @DisplayName("403 Error Contract: AccessDeniedException returns HTTP 403 and ACCESS_DENIED")
    void testAccessDeniedException() {
        AccessDeniedException ex = new AccessDeniedException("User lacks candidate search permissions");
        ResponseEntity<ApiResponse<Void>> response = handler.handleAccessDenied(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("ACCESS_DENIED");
        assertThat(response.getBody().getMessage()).isEqualTo("Access denied: insufficient permissions to access search domain");
    }

    @Test
    @DisplayName("400 Error Contract: IllegalArgumentException returns HTTP 400 and INVALID_PARAMETER")
    void testIllegalArgumentException() {
        IllegalArgumentException ex = new IllegalArgumentException("Query term contains invalid characters");
        ResponseEntity<ApiResponse<Void>> response = handler.handleIllegalArgument(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("INVALID_PARAMETER");
        assertThat(response.getBody().getMessage()).isEqualTo("Query term contains invalid characters");
    }

    @Test
    @DisplayName("400 Error Contract: MethodArgumentTypeMismatchException returns HTTP 400 and safe parameter message")
    void testMethodArgumentTypeMismatchException() {
        MethodArgumentTypeMismatchException ex = mock(MethodArgumentTypeMismatchException.class);
        when(ex.getName()).thenReturn("page");
        when(ex.getMessage()).thenReturn("Failed to convert 'abc' to int");

        ResponseEntity<ApiResponse<Void>> response = handler.handleTypeMismatch(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("INVALID_PARAMETER");
        assertThat(response.getBody().getMessage()).isEqualTo("Invalid parameter format for 'page'");
    }

    @Test
    @DisplayName("400 Error Contract: HttpMessageNotReadableException returns HTTP 400 and MALFORMED_JSON")
    void testHttpMessageNotReadableException() {
        HttpMessageNotReadableException ex = mock(HttpMessageNotReadableException.class);
        when(ex.getMessage()).thenReturn("JSON parse error: Unexpected character");

        ResponseEntity<ApiResponse<Void>> response = handler.handleUnreadableMessage(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("MALFORMED_JSON");
    }

    @Test
    @DisplayName("405 Error Contract: HttpRequestMethodNotSupportedException returns HTTP 405 and METHOD_NOT_ALLOWED")
    void testHttpRequestMethodNotSupportedException() {
        HttpRequestMethodNotSupportedException ex = new HttpRequestMethodNotSupportedException("PUT");
        ResponseEntity<ApiResponse<Void>> response = handler.handleMethodNotSupported(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("METHOD_NOT_ALLOWED");
        assertThat(response.getBody().getMessage()).contains("HTTP method 'PUT' is not supported");
    }

    @Test
    @DisplayName("500 Error Contract: Generic Exception masks internal stack traces and returns INTERNAL_SERVER_ERROR")
    void testGenericException_sanitizesStackTrace() {
        NullPointerException ex = new NullPointerException("Null pointer in internal database pool");
        ResponseEntity<ApiResponse<Void>> response = handler.handleGenericException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().isSuccess()).isFalse();
        assertThat(response.getBody().getCode()).isEqualTo("INTERNAL_SERVER_ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("An unexpected error occurred while processing the search request");
        assertThat(response.getBody().getMessage()).doesNotContain("database pool");
    }
}

