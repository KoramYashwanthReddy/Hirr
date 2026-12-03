package com.hyrrapp.common.contract.permission;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PermissionIdentifierNormalizerTest {
    private final PermissionIdentifierNormalizer normalizer = new PermissionIdentifierNormalizer();

    @Test
    void normalizesCaseWhitespaceAndUnicodeCompatibilityCharacters() {
        assertEquals("platform.role.read", normalizer.normalize("  PLATFORM.ROLE.READ  "));
        assertEquals("platform.role.read", normalizer.normalize("ＰＬＡＴＦＯＲＭ.ＲＯＬＥ.ＲＥＡＤ"));
    }

    @Test
    void rejectsMalformedAndWildcardKeys() {
        assertFalse(normalizer.validate("platform..read").valid());
        assertFalse(normalizer.validate("platform.role.*").valid());
        assertFalse(normalizer.validate("PLATFORM ROLE READ").valid());
    }

    @Test
    void acceptsCanonicalThreeSegmentKey() {
        assertTrue(normalizer.validate("platform.permission.register").valid());
    }
}
