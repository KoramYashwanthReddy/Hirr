package com.hyrrapp.common.iam.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.hyrrapp.common.iam.entity.UserSecurityProfileEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JdbcUserSecurityProfileRepository implements UserSecurityProfileRepository {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public Optional<UserSecurityProfileEntity> findByUserId(Long userId) {
        return find(userId, false);
    }

    @Override
    public Optional<UserSecurityProfileEntity> findByUserIdForUpdate(Long userId) {
        return find(userId, true);
    }

    private Optional<UserSecurityProfileEntity> find(Long userId, boolean lock) {
        String sql = "SELECT security_profile::text, failed_auth_count, locked_until FROM users WHERE id = ?"
                + (lock ? " FOR UPDATE" : "");
        return jdbcTemplate.query(sql, rs -> {
            if (!rs.next()) return Optional.empty();
            try {
                UserSecurityProfileEntity profile = mapper().readValue(rs.getString(1), UserSecurityProfileEntity.class);
                profile.setUserId(userId);
                profile.setFailedLoginCount(rs.getInt(2));
                java.sql.Timestamp lockedUntil = rs.getTimestamp(3);
                profile.setLockedUntil(lockedUntil == null ? null : lockedUntil.toInstant());
                return Optional.of(profile);
            } catch (JsonProcessingException ex) {
                throw new IllegalStateException("Invalid user security profile", ex);
            }
        }, userId);
    }

    @Override
    public UserSecurityProfileEntity save(UserSecurityProfileEntity profile) {
        if (profile.getUserId() == null) throw new IllegalArgumentException("Security profile user ID is required");
        profile.onUpdate();
        try {
            String json = mapper().writeValueAsString(profile);
            int changed = jdbcTemplate.update(
                    "UPDATE users SET security_profile = (?::jsonb - 'failed_login_count' - 'locked_until') WHERE id = ?",
                    json, profile.getUserId());
            if (changed != 1) throw new IllegalStateException("Security profile user was not found");
            return profile;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize user security profile", ex);
        }
    }

    private ObjectMapper mapper() {
        return objectMapper.copy().setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE);
    }
}
