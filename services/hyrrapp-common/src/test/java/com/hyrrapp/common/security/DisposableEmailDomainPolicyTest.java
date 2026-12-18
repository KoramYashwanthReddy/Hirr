package com.hyrrapp.common.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DisposableEmailDomainPolicyTest {
    @Test
    void rejectsKnownDomainsAndTheirSubdomainsCaseInsensitively() {
        assertTrue(DisposableEmailDomainPolicy.isDisposable("person@MAILINATOR.com"));
        assertTrue(DisposableEmailDomainPolicy.isDisposable("person@sub.mailinator.com"));
        assertFalse(DisposableEmailDomainPolicy.isDisposable("person@example.com"));
    }

    @Test
    void treatsMalformedInputAsNotClassifiedAndLeavesValidationToEmailContract() {
        assertFalse(DisposableEmailDomainPolicy.isDisposable(null));
        assertFalse(DisposableEmailDomainPolicy.isDisposable("not-an-email"));
    }
}
