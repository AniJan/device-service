package com.devicemon.device.repository;

import com.devicemon.events.UserRole;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Read model of users fed by user.events: lets device-service verify that a technicianId belongs
 * to an active TECHNICIAN, without calling user-service.
 */
@Repository
@RequiredArgsConstructor
public class KnownUserStore {

    private final JdbcTemplate jdbc;

    public void upsert(UUID userId, UserRole role, String activityStatus, long version) {
        jdbc.update("""
                INSERT INTO known_user (user_id, role, activity_status, version) VALUES (?, ?, ?, ?)
                ON CONFLICT (user_id) DO UPDATE
                   SET role = EXCLUDED.role, activity_status = EXCLUDED.activity_status, version = EXCLUDED.version
                 WHERE known_user.version < EXCLUDED.version
                """, userId, role.name(), activityStatus, version);
    }

    public Optional<KnownUser> find(UUID userId) {
        return jdbc.query("SELECT role, activity_status FROM known_user WHERE user_id = ?",
                (rs, i) -> new KnownUser(userId, UserRole.valueOf(rs.getString(1)), rs.getString(2)),
                userId).stream().findFirst();
    }

    public record KnownUser(UUID id, UserRole role, String activityStatus) {
        public boolean isActive() {
            return "ACTIVE".equals(activityStatus);
        }
    }
}
