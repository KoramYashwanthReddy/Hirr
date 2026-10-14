package com.hyrrapp.modules.follow.domain;

import lombok.EqualsAndHashCode;
import lombok.Getter;

import java.io.Serializable;
import java.util.Objects;

/**
 * Immutable canonical Value Object representing a distinct profile identity in HirrApp.
 * Disambiguates personal user profiles from organizational company profiles,
 * guaranteeing that identical raw database primary keys (e.g., USER:42 vs COMPANY:42)
 * are never conflated or considered equal.
 */
@Getter
@EqualsAndHashCode
public final class ProfileIdentity implements Serializable, Comparable<ProfileIdentity> {

    private static final long serialVersionUID = 1L;

    private final ProfileType type;
    private final Long id;

    public ProfileIdentity(ProfileType type, Long id) {
        if (type == null) {
            throw new IllegalArgumentException("ProfileType must not be null");
        }
        if (id == null) {
            throw new IllegalArgumentException("Profile id must not be null");
        }
        if (id <= 0) {
            throw new IllegalArgumentException("Profile id must be positive, got: " + id);
        }
        this.type = type;
        this.id = id;
    }

    public static ProfileIdentity user(Long userId) {
        return new ProfileIdentity(ProfileType.USER, userId);
    }

    public static ProfileIdentity company(Long companyId) {
        return new ProfileIdentity(ProfileType.COMPANY, companyId);
    }

    public static ProfileIdentity of(ProfileType type, Long id) {
        return new ProfileIdentity(type, id);
    }

    /**
     * Parses a string representation formatted as "TYPE:ID" (e.g., "USER:42" or "COMPANY:10").
     */
    public static ProfileIdentity parse(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Cannot parse empty profile identity");
        }
        String[] parts = value.trim().split(":", 2);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid profile identity format (expected TYPE:ID, e.g. USER:42): " + value);
        }
        ProfileType type = ProfileType.valueOf(parts[0].trim().toUpperCase());
        Long id = Long.valueOf(parts[1].trim());
        return new ProfileIdentity(type, id);
    }

    public boolean isUser() {
        return this.type == ProfileType.USER;
    }

    public boolean isCompany() {
        return this.type == ProfileType.COMPANY;
    }

    @Override
    public int compareTo(ProfileIdentity other) {
        Objects.requireNonNull(other, "Cannot compare to null ProfileIdentity");
        int typeCompare = this.type.compareTo(other.type);
        if (typeCompare != 0) {
            return typeCompare;
        }
        return this.id.compareTo(other.id);
    }

    @Override
    public String toString() {
        return type.name() + ":" + id;
    }
}
