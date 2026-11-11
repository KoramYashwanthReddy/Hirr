package com.hyrrapp.modules.referral.currency.service;

import com.hyrrapp.modules.referral.currency.dto.CurrencyMetadataDto;
import com.hyrrapp.modules.referral.currency.dto.CurrencyValidationResultDto;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountRequest;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountResponse;
import com.hyrrapp.modules.referral.currency.model.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Authoritative financial service for multi-currency precision resolution,
 * scale validation, and currency compatibility verification across referral financial operations.
 */
public interface CurrencyPrecisionService {

    /**
     * Resolves the standard minor-unit decimal precision for a currency (e.g. USD=2, JPY=0, KWD=3).
     */
    int getPrecision(String currency);

    /**
     * Checks if a currency code is currently recognized, active, and operational.
     */
    boolean isSupported(String currency);

    /**
     * Validates that the currency code is recognized and operational, throwing UnsupportedCurrencyException if not.
     */
    void validateSupportedCurrency(String currency);

    /**
     * Strictly validates that an authoritative input amount does not exceed the currency's minor-unit precision.
     * Throws ExcessCurrencyPrecisionException if excess fractional digits are present.
     */
    void validateInputPrecision(BigDecimal amount, String currency);

    /**
     * Deterministically rounds a derived monetary amount (e.g. from percentage or formula calculation)
     * to the target currency's scale using the explicit rounding mode.
     */
    BigDecimal roundToCurrencyPrecision(BigDecimal amount, String currency, RoundingMode roundingMode);

    /**
     * Asserts that two currencies are identical, preventing cross-currency operations.
     * Throws IncompatibleCurrencyException if they differ.
     */
    void assertSameCurrency(String currency1, String currency2, String operationContext);

    /**
     * Creates an authoritative Money value object after verifying supported currency and input precision.
     */
    Money createMoney(BigDecimal amount, String currency);

    /**
     * Creates a Money value object by rounding the provided amount to the target currency's precision.
     */
    Money roundMoney(BigDecimal amount, String currency, RoundingMode roundingMode);

    /**
     * Returns all active operational currencies registered in the platform.
     */
    List<CurrencyMetadataDto> getSupportedCurrencies();

    /**
     * Validates a currency and optional amount for client API requests.
     */
    CurrencyValidationResultDto validate(String currency, BigDecimal amount);

    /**
     * Normalizes an amount to the currency's precision for preview or derivation.
     */
    NormalizeAmountResponse normalize(NormalizeAmountRequest request);

    /**
     * Formats an amount with currency symbol and exact decimal precision for consistent display.
     */
    String formatAmount(BigDecimal amount, String currency);
}

