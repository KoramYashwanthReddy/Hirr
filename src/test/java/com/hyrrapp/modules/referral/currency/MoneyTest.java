package com.hyrrapp.modules.referral.currency;

import com.hyrrapp.modules.referral.currency.exception.IncompatibleCurrencyException;
import com.hyrrapp.modules.referral.currency.model.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Money Canonical Value Object Tests")
class MoneyTest {

    @Test
    @DisplayName("Should create Money instance with valid amount and 3-letter currency code")
    void testCreationValid() {
        Money usd = Money.of(new BigDecimal("100.50"), "USD");
        assertEquals(new BigDecimal("100.50"), usd.getAmount());
        assertEquals("USD", usd.getCurrency());

        Money eur = Money.of("250.75", "eur");
        assertEquals("EUR", eur.getCurrency());
        assertEquals(new BigDecimal("250.75"), eur.getAmount());

        Money jpy = Money.of(1500L, "JPY");
        assertEquals("JPY", jpy.getCurrency());
        assertEquals(new BigDecimal("1500"), jpy.getAmount());

        Money zeroUsd = Money.zero("USD");
        assertTrue(zeroUsd.isZero());
        assertEquals("USD", zeroUsd.getCurrency());
    }

    @Test
    @DisplayName("Should reject invalid currency codes or null amount")
    void testCreationInvalid() {
        assertThrows(IllegalArgumentException.class, () -> Money.of((BigDecimal) null, "USD"));
        assertThrows(IllegalArgumentException.class, () -> Money.of(BigDecimal.TEN, null));
        assertThrows(IllegalArgumentException.class, () -> Money.of(BigDecimal.TEN, ""));
        assertThrows(IllegalArgumentException.class, () -> Money.of(BigDecimal.TEN, "US"));
        assertThrows(IllegalArgumentException.class, () -> Money.of(BigDecimal.TEN, "USDT"));
    }

    @Test
    @DisplayName("Should perform exact addition and subtraction within same currency")
    void testArithmeticSameCurrency() {
        Money m1 = Money.of("100.25", "USD");
        Money m2 = Money.of("50.50", "USD");

        Money sum = m1.add(m2);
        assertEquals(new BigDecimal("150.75"), sum.getAmount());
        assertEquals("USD", sum.getCurrency());

        Money diff = m1.subtract(m2);
        assertEquals(new BigDecimal("49.75"), diff.getAmount());
        assertEquals("USD", diff.getCurrency());
    }

    @Test
    @DisplayName("Should reject cross-currency addition and subtraction with IncompatibleCurrencyException")
    void testArithmeticCrossCurrencyRejected() {
        Money usd = Money.of("100.00", "USD");
        Money eur = Money.of("50.00", "EUR");

        IncompatibleCurrencyException addEx = assertThrows(IncompatibleCurrencyException.class, () -> usd.add(eur));
        assertEquals("USD", addEx.getExpectedCurrency());
        assertEquals("EUR", addEx.getActualCurrency());

        IncompatibleCurrencyException subEx = assertThrows(IncompatibleCurrencyException.class, () -> usd.subtract(eur));
        assertEquals("USD", subEx.getExpectedCurrency());
        assertEquals("EUR", subEx.getActualCurrency());
    }

    @Test
    @DisplayName("Should enforce non-negative subtraction when required")
    void testSubtractNonNegative() {
        Money larger = Money.of("100.00", "USD");
        Money smaller = Money.of("40.00", "USD");

        Money result = larger.subtractNonNegative(smaller);
        assertEquals(new BigDecimal("60.00"), result.getAmount());

        assertThrows(IllegalArgumentException.class, () -> smaller.subtractNonNegative(larger));
    }

    @Test
    @DisplayName("Should multiply with scalar, explicit scale, and rounding mode")
    void testMultiplication() {
        Money price = Money.of("33.33", "USD");
        Money doubled = price.multiply(2);
        assertEquals(new BigDecimal("66.66"), doubled.getAmount());

        // 33.33 * 0.15 = 4.9995 -> rounded HALF_UP scale 2 = 5.00
        Money scaled = price.multiply(new BigDecimal("0.15"), 2, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("5.00"), scaled.getAmount());
    }

    @Test
    @DisplayName("Should calculate exact percentage with scale and RoundingMode.HALF_UP")
    void testPercentage() {
        Money gross = Money.of("1000.00", "USD");
        // 12.5% of 1000.00 = 125.00
        Money fee = gross.percentage(new BigDecimal("12.5"), 2, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("125.00"), fee.getAmount());

        // 1/3 percentage test: 100 * 33.33333%
        Money base = Money.of("100.00", "USD");
        Money feeRounded = base.percentage(new BigDecimal("33.3333"), 2, RoundingMode.HALF_UP);
        assertEquals(new BigDecimal("33.33"), feeRounded.getAmount());
    }

    @Test
    @DisplayName("Should correctly compare Money instances of same currency and reject cross-currency")
    void testComparisons() {
        Money m1 = Money.of("100.00", "USD");
        Money m2 = Money.of("50.00", "USD");
        Money m3 = Money.of("100.000", "USD");
        Money eur = Money.of("100.00", "EUR");

        assertTrue(m1.isGreaterThan(m2));
        assertTrue(m2.isLessThan(m1));
        assertTrue(m1.isGreaterThanOrEqual(m3));
        assertTrue(m1.isLessThanOrEqual(m3));
        assertEquals(0, m1.compareTo(m3));

        assertThrows(IncompatibleCurrencyException.class, () -> m1.compareTo(eur));
        assertThrows(IncompatibleCurrencyException.class, () -> m1.isGreaterThan(eur));
    }

    @Test
    @DisplayName("Should satisfy equals, hashCode, and toString contracts")
    void testEqualsAndHashCode() {
        Money m1 = Money.of(new BigDecimal("100.00"), "USD");
        Money m2 = Money.of(new BigDecimal("100"), "USD");
        Money m3 = Money.of(new BigDecimal("100.01"), "USD");
        Money eur = Money.of(new BigDecimal("100.00"), "EUR");

        assertEquals(m1, m2);
        assertEquals(m1.hashCode(), m2.hashCode());
        assertNotEquals(m1, m3);
        assertNotEquals(m1, eur);

        assertEquals("USD 100.00", m1.toString());
    }
}
