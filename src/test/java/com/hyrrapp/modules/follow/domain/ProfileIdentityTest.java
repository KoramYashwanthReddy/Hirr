package com.hyrrapp.modules.follow.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfileIdentityTest {

    @Test
    @DisplayName("USER and COMPANY identities with identical numeric IDs are NOT equal")
    void testDistinguishableIdentitiesWithSameNumericId() {
        ProfileIdentity user42 = ProfileIdentity.user(42L);
        ProfileIdentity company42 = ProfileIdentity.company(42L);

        assertThat(user42).isNotNull();
        assertThat(company42).isNotNull();
        assertThat(user42).isNotEqualTo(company42);
        assertThat(user42.hashCode()).isNotEqualTo(company42.hashCode());
        assertThat(user42.getType()).isEqualTo(ProfileType.USER);
        assertThat(company42.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(user42.getId()).isEqualTo(42L);
        assertThat(company42.getId()).isEqualTo(42L);
    }

    @Test
    @DisplayName("Identical identities evaluate as equal")
    void testEqualityForIdenticalIdentities() {
        ProfileIdentity id1 = ProfileIdentity.user(100L);
        ProfileIdentity id2 = ProfileIdentity.user(100L);

        assertThat(id1).isEqualTo(id2);
        assertThat(id1.hashCode()).isEqualTo(id2.hashCode());
    }

    @Test
    @DisplayName("Type checkers isUser() and isCompany() return correct booleans")
    void testTypeCheckers() {
        ProfileIdentity user = ProfileIdentity.user(5L);
        ProfileIdentity company = ProfileIdentity.company(12L);

        assertThat(user.isUser()).isTrue();
        assertThat(user.isCompany()).isFalse();

        assertThat(company.isUser()).isFalse();
        assertThat(company.isCompany()).isTrue();
    }

    @Test
    @DisplayName("String formatting produces canonical TYPE:ID representation")
    void testToStringFormatting() {
        assertThat(ProfileIdentity.user(99L).toString()).isEqualTo("USER:99");
        assertThat(ProfileIdentity.company(7L).toString()).isEqualTo("COMPANY:7");
    }

    @Test
    @DisplayName("String parsing accurately parses TYPE:ID into ProfileIdentity")
    void testParseValidIdentities() {
        ProfileIdentity parsedUser = ProfileIdentity.parse("USER:123");
        assertThat(parsedUser.getType()).isEqualTo(ProfileType.USER);
        assertThat(parsedUser.getId()).isEqualTo(123L);

        ProfileIdentity parsedCompany = ProfileIdentity.parse("COMPANY:456");
        assertThat(parsedCompany.getType()).isEqualTo(ProfileType.COMPANY);
        assertThat(parsedCompany.getId()).isEqualTo(456L);
    }

    @Test
    @DisplayName("String parsing rejects invalid formats and empty strings")
    void testParseInvalidIdentities() {
        assertThatThrownBy(() -> ProfileIdentity.parse(null))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> ProfileIdentity.parse("   "))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> ProfileIdentity.parse("INVALID_FORMAT"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> ProfileIdentity.parse("UNKNOWN:123"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> ProfileIdentity.parse("USER:notanumber"))
                .isInstanceOf(NumberFormatException.class);
    }

    @Test
    @DisplayName("Constructor rejects null type, null id, and non-positive IDs")
    void testConstructorValidation() {
        assertThatThrownBy(() -> new ProfileIdentity(null, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ProfileType must not be null");

        assertThatThrownBy(() -> new ProfileIdentity(ProfileType.USER, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Profile id must not be null");

        assertThatThrownBy(() -> new ProfileIdentity(ProfileType.USER, 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Profile id must be positive");

        assertThatThrownBy(() -> new ProfileIdentity(ProfileType.USER, -5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Profile id must be positive");
    }

    @Test
    @DisplayName("Comparable ordering is deterministic by type then ID")
    void testComparableOrdering() {
        ProfileIdentity user1 = ProfileIdentity.user(1L);
        ProfileIdentity user2 = ProfileIdentity.user(2L);
        ProfileIdentity company1 = ProfileIdentity.company(1L);

        assertThat(user1.compareTo(user2)).isNegative();
        assertThat(user2.compareTo(user1)).isPositive();
        assertThat(user1.compareTo(company1)).isNegative(); // USER before COMPANY in enum order
    }
}
