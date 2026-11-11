package com.hyrrapp.modules.referral.currency;

import com.hyrrapp.modules.referral.currency.entity.SupportedCurrencyEntity;
import com.hyrrapp.modules.referral.currency.exception.ExcessCurrencyPrecisionException;
import com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException;
import com.hyrrapp.modules.referral.currency.exception.UnsupportedCurrencyException;
import com.hyrrapp.modules.referral.currency.model.Money;
import com.hyrrapp.modules.referral.currency.repository.SupportedCurrencyRepository;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.currency.service.impl.CurrencyPrecisionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Currency Precision Service Tests")
class CurrencyPrecisionServiceTest {

    @Mock
    private SupportedCurrencyRepository supportedCurrencyRepository;

    private CurrencyPrecisionService currencyPrecisionService;

    @BeforeEach
    void setUp() {
        currencyPrecisionService = new CurrencyPrecisionServiceImpl(supportedCurrencyRepository);
    }

    @Test
    @DisplayName("Should return configured precision for standard 2-decimal currency (USD)")
    void testPrecisionUsd() {
        SupportedCurrencyEntity usd = SupportedCurrencyEntity.builder()
                .currencyCode("USD")
                .currencyName("US Dollar")
                .minorUnitPrecision(2)
                .currencySymbol("$")
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("USD")).thenReturn(Optional.of(usd));

        int precision = currencyPrecisionService.getPrecision("USD");
        assertEquals(2, precision);
    }

    @Test
    @DisplayName("Should return 0 decimals precision for zero-decimal currency (JPY)")
    void testPrecisionJpy() {
        SupportedCurrencyEntity jpy = SupportedCurrencyEntity.builder()
                .currencyCode("JPY")
                .currencyName("Japanese Yen")
                .minorUnitPrecision(0)
                .currencySymbol("¥")
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("JPY")).thenReturn(Optional.of(jpy));

        int precision = currencyPrecisionService.getPrecision("JPY");
        assertEquals(0, precision);
    }

    @Test
    @DisplayName("Should return 3 decimals precision for three-decimal currency (KWD)")
    void testPrecisionKwd() {
        SupportedCurrencyEntity kwd = SupportedCurrencyEntity.builder()
                .currencyCode("KWD")
                .currencyName("Kuwaiti Dinar")
                .minorUnitPrecision(3)
                .currencySymbol("KD")
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("KWD")).thenReturn(Optional.of(kwd));

        int precision = currencyPrecisionService.getPrecision("KWD");
        assertEquals(3, precision);
    }

    @Test
    @DisplayName("Should fallback gracefully to ISO-4217 standard precision when currency is not in DB cache")
    void testFallbackPrecision() {
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("CAD")).thenReturn(Optional.empty());

        int precision = currencyPrecisionService.getPrecision("CAD");
        assertEquals(2, precision);
    }

    @Test
    @DisplayName("Should accept valid input scale and reject excess fractional digits with ExcessCurrencyPrecisionException")
    void testValidateInputPrecision() {
        SupportedCurrencyEntity usd = SupportedCurrencyEntity.builder()
                .currencyCode("USD")
                .minorUnitPrecision(2)
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("USD")).thenReturn(Optional.of(usd));

        // Exact 2 decimals
        assertDoesNotThrow(() -> currencyPrecisionService.validateInputPrecision(new BigDecimal("100.50"), "USD"));
        // Trailing zeros stripped: 100.500 has effective scale 1 <= 2 -> valid
        assertDoesNotThrow(() -> currencyPrecisionService.validateInputPrecision(new BigDecimal("100.500"), "USD"));

        // 3 actual decimals: 100.555 -> excess precision!
        ExcessCurrencyPrecisionException ex = assertThrows(ExcessCurrencyPrecisionException.class,
                () -> currencyPrecisionService.validateInputPrecision(new BigDecimal("100.555"), "USD"));
        assertEquals("USD", ex.getCurrency());
        assertEquals(2, ex.getAllowedPrecision());
        assertEquals(3, ex.getActualScale());
    }

    @Test
    @DisplayName("Should reject any fractional digits for zero-decimal currency (JPY)")
    void testValidateInputPrecisionJpy() {
        SupportedCurrencyEntity jpy = SupportedCurrencyEntity.builder()
                .currencyCode("JPY")
                .minorUnitPrecision(0)
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("JPY")).thenReturn(Optional.of(jpy));

        // Valid whole integer
        assertDoesNotThrow(() -> currencyPrecisionService.validateInputPrecision(new BigDecimal("5000"), "JPY"));
        // Valid with zero decimals
        assertDoesNotThrow(() -> currencyPrecisionService.validateInputPrecision(new BigDecimal("5000.00"), "JPY"));

        // Invalid with fractional part
        assertThrows(ExcessCurrencyPrecisionException.class,
                () -> currencyPrecisionService.validateInputPrecision(new BigDecimal("5000.5"), "JPY"));
    }

    @Test
    @DisplayName("Should round derived amounts to configured currency scale with HALF_UP")
    void testRoundToCurrencyPrecision() {
        SupportedCurrencyEntity usd = SupportedCurrencyEntity.builder()
                .currencyCode("USD")
                .minorUnitPrecision(2)
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("USD")).thenReturn(Optional.of(usd));

        BigDecimal unrounded = new BigDecimal("123.456");
        BigDecimal rounded = currencyPrecisionService.roundToCurrencyPrecision(unrounded, "USD", RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("123.46"), rounded);
    }

    @Test
    @DisplayName("Should assert same currency and reject mismatched currencies with IncompatibleCurrencyException")
    void testAssertSameCurrency() {
        assertDoesNotThrow(() -> currencyPrecisionService.assertSameCurrency("USD", "USD", "test-operation"));
        assertDoesNotThrow(() -> currencyPrecisionService.assertSameCurrency("usd", "USD", "test-operation"));

        IncompatibleCurrencyException ex = assertThrows(IncompatibleCurrencyException.class,
                () -> currencyPrecisionService.assertSameCurrency("USD", "EUR", "budget-reservation"));
        assertEquals("USD", ex.getExpectedCurrency());
        assertEquals("EUR", ex.getActualCurrency());
    }

    @Test
    @DisplayName("Should reject unsupported inactive currency with UnsupportedCurrencyException")
    void testUnsupportedCurrency() {
        SupportedCurrencyEntity inactive = SupportedCurrencyEntity.builder()
                .currencyCode("XYZ")
                .isActive(false)
                .isOperational(false)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("XYZ")).thenReturn(Optional.of(inactive));

        assertThrows(UnsupportedCurrencyException.class,
                () -> currencyPrecisionService.validateSupportedCurrency("XYZ"));
    }

    @Test
    @DisplayName("Should create canonical Money object with strict scale validation")
    void testCreateMoney() {
        SupportedCurrencyEntity usd = SupportedCurrencyEntity.builder()
                .currencyCode("USD")
                .minorUnitPrecision(2)
                .isActive(true)
                .isOperational(true)
                .build();
        when(supportedCurrencyRepository.findByCurrencyCodeIgnoreCase("USD")).thenReturn(Optional.of(usd));

        Money validMoney = currencyPrecisionService.createMoney(new BigDecimal("500.25"), "USD");
        assertEquals(new BigDecimal("500.25"), validMoney.getAmount());
        assertEquals("USD", validMoney.getCurrency());

        assertThrows(ExcessCurrencyPrecisionException.class,
                () -> currencyPrecisionService.createMoney(new BigDecimal("500.255"), "USD"));
    }
}
