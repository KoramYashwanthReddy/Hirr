package com.hyrrapp.libtemplate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LibrarySampleUtilTest {

    @Test
    @DisplayName("formatResourceIdentifier generates expected canonical URN")
    void testFormatResourceIdentifier() {
        String urn = LibrarySampleUtil.formatResourceIdentifier("candidate", 101L);
        assertThat(urn).isEqualTo("urn:hyrrapp:candidate:101");
    }

    @Test
    @DisplayName("formatResourceIdentifier throws IllegalArgumentException on invalid input")
    void testInvalidInputThrows() {
        assertThatThrownBy(() -> LibrarySampleUtil.formatResourceIdentifier(null, 101L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

