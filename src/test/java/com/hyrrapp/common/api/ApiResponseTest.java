package com.hyrrapp.common.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ApiResponseTest {

    @Test
    @DisplayName("Should create ApiResponse with message and data")
    void testSuccessWithMessageAndData() {
        String data = "test-payload";
        ApiResponse<String> response = ApiResponse.success("Operation successful", data);

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getMessage()).isEqualTo("Operation successful");
        assertThat(response.getData()).isEqualTo(data);
        assertThat(response.getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("Should create ApiResponse with data only")
    void testSuccessWithData() {
        Integer data = 42;
        ApiResponse<Integer> response = ApiResponse.success(data);

        assertThat(response).isNotNull();
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.getData()).isEqualTo(42);
        assertThat(response.getTimestamp()).isNotNull();
    }
}
