package com.hyrrapp.modules.referral.currency.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.currency.dto.CurrencyMetadataDto;
import com.hyrrapp.modules.referral.currency.dto.CurrencyValidationResultDto;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountRequest;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountResponse;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Controller exposing endpoints for supported currency metadata, scale precision checks,
 * and monetary normalization across the referral financial lifecycle (Module 41 & Module 91).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referral/currency")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CurrencyPrecisionController {

    private final CurrencyPrecisionService currencyPrecisionService;

    @GetMapping("/supported")
    public ResponseEntity<ApiResponse<List<CurrencyMetadataDto>>> getSupportedCurrencies() {
        List<CurrencyMetadataDto> currencies = currencyPrecisionService.getSupportedCurrencies();
        return ResponseEntity.ok(ApiResponse.success(currencies));
    }

    @GetMapping("/validate")
    public ResponseEntity<ApiResponse<CurrencyValidationResultDto>> validateCurrency(
            @RequestParam("currency") String currency,
            @RequestParam(value = "amount", required = false) BigDecimal amount
    ) {
        CurrencyValidationResultDto result = currencyPrecisionService.validate(currency, amount);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping("/normalize")
    public ResponseEntity<ApiResponse<NormalizeAmountResponse>> normalizeAmount(
            @Valid @RequestBody NormalizeAmountRequest request
    ) {
        NormalizeAmountResponse response = currencyPrecisionService.normalize(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getGlobalCurrencyConfig() {
        Map<String, Object> config = Map.of(
                "defaultCurrency", "USD",
                "defaultRoundingMode", "HALF_UP",
                "supportedCurrenciesCount", currencyPrecisionService.getSupportedCurrencies().size(),
                "strictInputScaleEnforcement", true,
                "module", "Module 41: Multi-Currency Money Representation & Currency Precision Controls"
        );
        return ResponseEntity.ok(ApiResponse.success(config));
    }
}
