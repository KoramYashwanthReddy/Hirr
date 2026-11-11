package com.hyrrapp.modules.referral.currency;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.currency.controller.CurrencyPrecisionController;
import com.hyrrapp.modules.referral.currency.dto.CurrencyMetadataDto;
import com.hyrrapp.modules.referral.currency.dto.CurrencyValidationResultDto;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountRequest;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountResponse;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Currency Precision REST Controller Tests")
class CurrencyPrecisionControllerTest {

    @Mock
    private CurrencyPrecisionService currencyPrecisionService;

    @InjectMocks
    private CurrencyPrecisionController controller;

    @Test
    @DisplayName("GET /supported - returns list of supported currencies")
    void testGetSupportedCurrencies() {
        CurrencyMetadataDto usd = CurrencyMetadataDto.builder()
                .currencyCode("USD")
                .currencyName("US Dollar")
                .minorUnitPrecision(2)
                .currencySymbol("$")
                .isActive(true)
                .isOperational(true)
                .build();
        CurrencyMetadataDto jpy = CurrencyMetadataDto.builder()
                .currencyCode("JPY")
                .currencyName("Japanese Yen")
                .minorUnitPrecision(0)
                .currencySymbol("¥")
                .isActive(true)
                .isOperational(true)
                .build();

        when(currencyPrecisionService.getSupportedCurrencies()).thenReturn(List.of(usd, jpy));

        ResponseEntity<ApiResponse<List<CurrencyMetadataDto>>> response = controller.getSupportedCurrencies();
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        List<CurrencyMetadataDto> data = response.getBody().getData();
        assertEquals(2, data.size());
        assertEquals("USD", data.get(0).getCurrencyCode());
        assertEquals(2, data.get(0).getMinorUnitPrecision());
        assertEquals("JPY", data.get(1).getCurrencyCode());
        assertEquals(0, data.get(1).getMinorUnitPrecision());
    }

    @Test
    @DisplayName("GET /validate - returns validation result")
    void testValidateCurrency() {
        CurrencyValidationResultDto result = CurrencyValidationResultDto.builder()
                .currency("USD")
                .originalAmount(new BigDecimal("100.50"))
                .valid(true)
                .isOperational(true)
                .minorUnitPrecision(2)
                .build();

        when(currencyPrecisionService.validate("USD", new BigDecimal("100.50"))).thenReturn(result);

        ResponseEntity<ApiResponse<CurrencyValidationResultDto>> response = controller.validateCurrency("USD", new BigDecimal("100.50"));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        CurrencyValidationResultDto data = response.getBody().getData();
        assertTrue(data.isValid());
        assertEquals(2, data.getMinorUnitPrecision());
    }

    @Test
    @DisplayName("POST /normalize - rounds amount to currency precision")
    void testNormalizeAmount() {
        NormalizeAmountRequest request = NormalizeAmountRequest.builder()
                .currency("USD")
                .amount(new BigDecimal("100.556"))
                .roundingMode(RoundingMode.HALF_UP)
                .build();

        NormalizeAmountResponse normRes = NormalizeAmountResponse.builder()
                .currency("USD")
                .originalAmount(new BigDecimal("100.556"))
                .normalizedAmount(new BigDecimal("100.56"))
                .precision(2)
                .roundingMode(RoundingMode.HALF_UP)
                .formatted("$ 100.56")
                .build();

        when(currencyPrecisionService.normalize(any())).thenReturn(normRes);

        ResponseEntity<ApiResponse<NormalizeAmountResponse>> response = controller.normalizeAmount(request);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        NormalizeAmountResponse data = response.getBody().getData();
        assertEquals("USD", data.getCurrency());
        assertEquals(new BigDecimal("100.56"), data.getNormalizedAmount());
    }
}
