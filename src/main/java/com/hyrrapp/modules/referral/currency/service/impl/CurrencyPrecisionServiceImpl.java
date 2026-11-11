package com.hyrrapp.modules.referral.currency.service.impl;

import com.hyrrapp.modules.referral.currency.dto.CurrencyMetadataDto;
import com.hyrrapp.modules.referral.currency.dto.CurrencyValidationResultDto;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountRequest;
import com.hyrrapp.modules.referral.currency.dto.NormalizeAmountResponse;
import com.hyrrapp.modules.referral.currency.entity.SupportedCurrencyEntity;
import com.hyrrapp.modules.referral.currency.exception.ExcessCurrencyPrecisionException;
import com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException;
import com.hyrrapp.modules.referral.currency.exception.UnsupportedCurrencyException;
import com.hyrrapp.modules.referral.currency.model.Money;
import com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class CurrencyPrecisionServiceImpl implements CurrencyPrecisionService {

    private final SupportedCurrencyRepository supportedCurrencyRepository;

    private static final Map<String, Integer> DEFAULT_PRECISIONS = new ConcurrentHashMap<>();
    private static final Map<String, String> DEFAULT_SYMBOLS = new ConcurrentHashMap<>();
    private static final Map<String, String> DEFAULT_NAMES = new ConcurrentHashMap<>();

    static {
        // Standard ISO Currencies default cache
        registerDefault("USD", 2, "$", "United States Dollar");
        registerDefault("EUR", 2, "€", "Euro");
        registerDefault("GBP", 2, "£", "British Pound Sterling");
        registerDefault("INR", 2, "₹", "Indian Rupee");
        registerDefault("JPY", 0, "¥", "Japanese Yen");
        registerDefault("KWD", 3, "KD", "Kuwaiti Dinar");
        registerDefault("CAD", 2, "CA$", "Canadian Dollar");
        registerDefault("AUD", 2, "A$", "Australian Dollar");
        registerDefault("SGD", 2, "S$", "Singapore Dollar");
        registerDefault("BHD", 3, "BD", "Bahraini Dinar");
        registerDefault("OMR", 3, "OMR", "Omani Rial");
        registerDefault("KRW", 0, "₩", "South Korean Won");
    }

    private static void registerDefault(String code, int precision, String symbol, String name) {
        DEFAULT_PRECISIONS.put(code, precision);
        DEFAULT_SYMBOLS.put(code, symbol);
        DEFAULT_NAMES.put(code, name);
    }

    @Override
    @Transactional(readOnly = true)
    public int getPrecision(String currency) {
        if (currency == null || currency.isBlank()) {
            return 2;
        }
        String normalized = currency.trim().toUpperCase();

        try {
            Optional<SupportedCurrencyEntity> entity = supportedCurrencyRepository.findByCurrencyCodeIgnoreCase(normalized);
            if (entity.isPresent()) {
                return entity.get().getMinorUnitPrecision();
            }
        } catch (Exception ex) {
            log.debug("Database currency lookup failed for '{}', falling back to in-memory metadata: {}", normalized, ex.getMessage());
        }

        if (DEFAULT_PRECISIONS.containsKey(normalized)) {
            return DEFAULT_PRECISIONS.get(normalized);
        }

        try {
            Currency javaCurr = Currency.getInstance(normalized);
            return Math.max(0, javaCurr.getDefaultFractionDigits());
        } catch (Exception e) {
            return 2;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSupported(String currency) {
        if (currency == null || currency.isBlank()) {
            return false;
        }
        String normalized = currency.trim().toUpperCase();
        if (normalized.length() != 3) {
            return false;
        }

        try {
            Optional<SupportedCurrencyEntity> entity = supportedCurrencyRepository.findByCurrencyCodeIgnoreCase(normalized);
            if (entity.isPresent()) {
                return Boolean.TRUE.equals(entity.get().getIsOperational()) && Boolean.TRUE.equals(entity.get().getIsActive());
            }
        } catch (Exception ex) {
            log.debug("Database currency check failed for '{}', falling back to defaults: {}", normalized, ex.getMessage());
        }

        return DEFAULT_PRECISIONS.containsKey(normalized);
    }

    @Override
    public void validateSupportedCurrency(String currency) {
        if (!isSupported(currency)) {
            throw new UnsupportedCurrencyException(currency != null ? currency : "null");
        }
    }

    @Override
    public void validateInputPrecision(BigDecimal amount, String currency) {
        if (amount == null) {
            return;
        }
        String normalized = currency != null ? currency.trim().toUpperCase() : Money.DEFAULT_CURRENCY;
        validateSupportedCurrency(normalized);

        int allowedPrecision = getPrecision(normalized);
        int effectiveScale = Math.max(0, amount.stripTrailingZeros().scale());

        if (effectiveScale > allowedPrecision) {
            throw new ExcessCurrencyPrecisionException(normalized, amount, allowedPrecision, effectiveScale);
        }
    }

    @Override
    public BigDecimal roundToCurrencyPrecision(BigDecimal amount, String currency, RoundingMode roundingMode) {
        if (amount == null) {
            return BigDecimal.ZERO;
        }
        int precision = getPrecision(currency);
        RoundingMode rm = roundingMode != null ? roundingMode : Money.DEFAULT_ROUNDING;
        return amount.setScale(precision, rm);
    }

    @Override
    public void assertSameCurrency(String currency1, String currency2, String operationContext) {
        if (currency1 == null || currency2 == null) {
            throw new IllegalArgumentException("Currency codes cannot be null for context: " + operationContext);
        }
        String c1 = currency1.trim().toUpperCase();
        String c2 = currency2.trim().toUpperCase();
        if (!c1.equals(c2)) {
            throw new IncompatibleCurrencyException(c1, c2, operationContext);
        }
    }

    @Override
    public Money createMoney(BigDecimal amount, String currency) {
        String normalized = currency != null ? currency.trim().toUpperCase() : Money.DEFAULT_CURRENCY;
        validateSupportedCurrency(normalized);
        validateInputPrecision(amount, normalized);
        int precision = getPrecision(normalized);
        BigDecimal scaled = amount != null ? amount.setScale(precision, RoundingMode.UNNECESSARY) : BigDecimal.ZERO;
        return Money.of(scaled, normalized);
    }

    @Override
    public Money roundMoney(BigDecimal amount, String currency, RoundingMode roundingMode) {
        String normalized = currency != null ? currency.trim().toUpperCase() : Money.DEFAULT_CURRENCY;
        validateSupportedCurrency(normalized);
        BigDecimal rounded = roundToCurrencyPrecision(amount, normalized, roundingMode);
        return Money.of(rounded, normalized);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CurrencyMetadataDto> getSupportedCurrencies() {
        try {
            List<SupportedCurrencyEntity> entities = supportedCurrencyRepository.findAllByIsOperationalTrueAndIsActiveTrue();
            if (!entities.isEmpty()) {
                return entities.stream()
                        .map(e -> CurrencyMetadataDto.builder()
                                .currencyCode(e.getCurrencyCode())
                                .currencyName(e.getCurrencyName())
                                .currencySymbol(e.getCurrencySymbol())
                                .minorUnitPrecision(e.getMinorUnitPrecision())
                                .isOperational(e.getIsOperational())
                                .isActive(e.getIsActive())
                                .updatedAt(e.getUpdatedAt())
                                .build())
                        .sorted(Comparator.comparing(CurrencyMetadataDto::getCurrencyCode))
                        .toList();
            }
        } catch (Exception ex) {
            log.debug("Database load for supported currencies failed, falling back to static defaults: {}", ex.getMessage());
        }

        return DEFAULT_PRECISIONS.keySet().stream()
                .sorted()
                .map(code -> CurrencyMetadataDto.builder()
                        .currencyCode(code)
                        .currencyName(DEFAULT_NAMES.get(code))
                        .currencySymbol(DEFAULT_SYMBOLS.get(code))
                        .minorUnitPrecision(DEFAULT_PRECISIONS.get(code))
                        .isOperational(true)
                        .isActive(true)
                        .build())
                .toList();
    }

    @Override
    public CurrencyValidationResultDto validate(String currency, BigDecimal amount) {
        if (currency == null || currency.isBlank()) {
            return CurrencyValidationResultDto.builder()
                    .valid(false)
                    .message("Currency code is missing or blank")
                    .build();
        }
        String normalized = currency.trim().toUpperCase();
        boolean supported = isSupported(normalized);
        int precision = getPrecision(normalized);

        if (!supported) {
            return CurrencyValidationResultDto.builder()
                    .valid(false)
                    .currency(normalized)
                    .minorUnitPrecision(precision)
                    .isOperational(false)
                    .message(String.format("Currency '%s' is not an active operational currency", normalized))
                    .build();
        }

        if (amount != null) {
            int effectiveScale = Math.max(0, amount.stripTrailingZeros().scale());
            if (effectiveScale > precision) {
                return CurrencyValidationResultDto.builder()
                        .valid(false)
                        .currency(normalized)
                        .minorUnitPrecision(precision)
                        .isOperational(true)
                        .originalAmount(amount)
                        .message(String.format("Amount exceeds permitted precision (%d digits allowed, got %d)", precision, effectiveScale))
                        .build();
            }
            BigDecimal normalizedAmount = amount.setScale(precision, RoundingMode.HALF_UP);
            return CurrencyValidationResultDto.builder()
                    .valid(true)
                    .currency(normalized)
                    .minorUnitPrecision(precision)
                    .isOperational(true)
                    .originalAmount(amount)
                    .normalizedAmount(normalizedAmount)
                    .formattedSample(formatAmount(normalizedAmount, normalized))
                    .message("Currency and amount precision are valid")
                    .build();
        }

        return CurrencyValidationResultDto.builder()
                .valid(true)
                .currency(normalized)
                .minorUnitPrecision(precision)
                .isOperational(true)
                .message("Currency is valid and operational")
                .build();
    }

    @Override
    public NormalizeAmountResponse normalize(NormalizeAmountRequest request) {
        if (request == null || request.getAmount() == null || request.getCurrency() == null) {
            throw new IllegalArgumentException("NormalizeAmountRequest amount and currency must not be null");
        }
        String curr = request.getCurrency().trim().toUpperCase();
        validateSupportedCurrency(curr);
        int precision = getPrecision(curr);
        RoundingMode rm = request.getRoundingMode() != null ? request.getRoundingMode() : Money.DEFAULT_ROUNDING;

        BigDecimal normalized = roundToCurrencyPrecision(request.getAmount(), curr, rm);
        return NormalizeAmountResponse.builder()
                .originalAmount(request.getAmount())
                .normalizedAmount(normalized)
                .currency(curr)
                .precision(precision)
                .roundingMode(rm)
                .formatted(formatAmount(normalized, curr))
                .build();
    }

    @Override
    public String formatAmount(BigDecimal amount, String currency) {
        if (amount == null) {
            return "--";
        }
        String curr = currency != null ? currency.trim().toUpperCase() : Money.DEFAULT_CURRENCY;
        int precision = getPrecision(curr);
        String symbol = DEFAULT_SYMBOLS.getOrDefault(curr, curr + " ");
        BigDecimal scaled = amount.setScale(precision, RoundingMode.HALF_UP);
        return String.format("%s %s", symbol, scaled.toPlainString());
    }
}

