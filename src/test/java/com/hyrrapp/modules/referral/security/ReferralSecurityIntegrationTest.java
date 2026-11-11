package com.hyrrapp.modules.referral.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.GlobalExceptionHandler;
import com.hyrrapp.modules.referral.credits.controller.HirrCreditHistoryAndStatementController;
import com.hyrrapp.modules.referral.credits.service.HirrCreditHistoryAndStatementService;
import com.hyrrapp.modules.referral.exception.ReferralValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 91: Referral Security Slice Integration Tests")
class ReferralSecurityIntegrationTest {

    private MockMvc mockMvc;

    @Mock
    private HirrCreditHistoryAndStatementService historyService;

    @Mock
    private ReferralSecurityInputValidator inputValidator;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        HirrCreditHistoryAndStatementController controller =
                new HirrCreditHistoryAndStatementController(historyService, inputValidator);

        MappingJackson2HttpMessageConverter converter = new MappingJackson2HttpMessageConverter();
        converter.setObjectMapper(objectMapper);

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setMessageConverters(converter)
                .build();
    }

    @Test
    @DisplayName("Invalid sort property rejected by input validator returns HTTP 400 with VALIDATION_ERROR")
    void testInvalidSortProperty_Returns400() throws Exception {
        when(inputValidator.validateAndSanitizePageable(any(), any()))
                .thenThrow(new ReferralValidationException("ERR_INVALID_SORT_PROPERTY", "Invalid sort property: maliciousField"));

        mockMvc.perform(get("/api/v1/credit-history/transactions")
                        .param("sort", "maliciousField,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Invalid sort property: maliciousField"));
    }
}
