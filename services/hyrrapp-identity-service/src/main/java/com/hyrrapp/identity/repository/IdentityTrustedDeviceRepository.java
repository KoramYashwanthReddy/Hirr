package com.hyrrapp.identity.repository;

import com.hyrrapp.identity.entity.IdentityTrustedDevice;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** JDBC adapter to the canonical relation; it does not make Hibernate require the table at startup. */
@Repository
@RequiredArgsConstructor
public class IdentityTrustedDeviceRepository {
    private static final RowMapper<IdentityTrustedDevice> ROW_MAPPER = (rs, row) -> {
        IdentityTrustedDevice device = new IdentityTrustedDevice();
        device.setId(rs.getLong("id"));
        device.setUserId(rs.getLong("user_id"));
        device.setTokenHash(rs.getString("token_hash"));
        device.setDeviceName(rs.getString("device_name"));
        device.setCreatedAt(toInstant(rs.getTimestamp("created_at")));
        device.setExpiresAt(toInstant(rs.getTimestamp("expires_at")));
        device.setLastUsedAt(toInstant(rs.getTimestamp("last_used_at")));
        device.setRevokedAt(toInstant(rs.getTimestamp("revoked_at")));
        return device;
    };

    private final JdbcTemplate jdbc;

    public Optional<IdentityTrustedDevice> findByUser_IdAndTokenHashAndRevokedAtIsNullAndExpiresAtAfter(
            Long userId, String tokenHash, Instant now) {
        return jdbc.query("""
                SELECT id,user_id,token_hash,device_name,created_at,expires_at,last_used_at,revoked_at
                FROM auth_trusted_devices
                WHERE user_id=? AND token_hash=? AND revoked_at IS NULL AND expires_at>?
                """, ROW_MAPPER, userId, tokenHash, Timestamp.from(now)).stream().findFirst();
    }

    public Optional<IdentityTrustedDevice> findByIdAndUser_IdAndRevokedAtIsNull(Long id, Long userId) {
        return jdbc.query("""
                SELECT id,user_id,token_hash,device_name,created_at,expires_at,last_used_at,revoked_at
                FROM auth_trusted_devices WHERE id=? AND user_id=? AND revoked_at IS NULL
                """, ROW_MAPPER, id, userId).stream().findFirst();
    }

    public List<IdentityTrustedDevice> findAllByUser_IdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(
            Long userId, Instant now) {
        return jdbc.query("""
                SELECT id,user_id,token_hash,device_name,created_at,expires_at,last_used_at,revoked_at
                FROM auth_trusted_devices
                WHERE user_id=? AND revoked_at IS NULL AND expires_at>?
                ORDER BY created_at DESC,id DESC
                """, ROW_MAPPER, userId, Timestamp.from(now));
    }

    public IdentityTrustedDevice save(IdentityTrustedDevice device) {
        if (device.getCreatedAt() == null) device.setCreatedAt(Instant.now());
        if (device.getId() == null) {
            KeyHolder key = new GeneratedKeyHolder();
            jdbc.update(connection -> {
                PreparedStatement statement = connection.prepareStatement("""
                        INSERT INTO auth_trusted_devices
                        (user_id,token_hash,device_name,created_at,expires_at,last_used_at,revoked_at)
                        VALUES (?,?,?,?,?,?,?)
                        """, Statement.RETURN_GENERATED_KEYS);
                statement.setLong(1, device.getUserId());
                statement.setString(2, device.getTokenHash());
                statement.setString(3, device.getDeviceName());
                statement.setTimestamp(4, Timestamp.from(device.getCreatedAt()));
                statement.setTimestamp(5, Timestamp.from(device.getExpiresAt()));
                statement.setTimestamp(6, timestamp(device.getLastUsedAt()));
                statement.setTimestamp(7, timestamp(device.getRevokedAt()));
                return statement;
            }, key);
            Number id = key.getKey();
            if (id == null) throw new IllegalStateException("Trusted-device insert did not return an ID");
            device.setId(id.longValue());
            return device;
        }
        jdbc.update("""
                UPDATE auth_trusted_devices SET token_hash=?,device_name=?,expires_at=?,last_used_at=?,revoked_at=?
                WHERE id=? AND user_id=?
                """, device.getTokenHash(), device.getDeviceName(), Timestamp.from(device.getExpiresAt()),
                timestamp(device.getLastUsedAt()), timestamp(device.getRevokedAt()), device.getId(), device.getUserId());
        return device;
    }

    public int revokeAllForUser(Long userId, Instant now) {
        return jdbc.update("UPDATE auth_trusted_devices SET revoked_at=? WHERE user_id=? AND revoked_at IS NULL",
                Timestamp.from(now), userId);
    }

    private static Instant toInstant(Timestamp value) { return value == null ? null : value.toInstant(); }
    private static Timestamp timestamp(Instant value) { return value == null ? null : Timestamp.from(value); }
}
