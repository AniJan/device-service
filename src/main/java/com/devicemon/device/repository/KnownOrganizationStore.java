package com.devicemon.device.repository;

import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read model of customer organizations (from organization.events) to validate device ownership. */
@Repository
@RequiredArgsConstructor
public class KnownOrganizationStore {

    private final JdbcTemplate jdbc;

    public void upsert(UUID organizationId, String status, long version) {
        jdbc.update("""
                INSERT INTO known_organization (organization_id, status, version) VALUES (?, ?, ?)
                ON CONFLICT (organization_id) DO UPDATE SET status = EXCLUDED.status, version = EXCLUDED.version
                 WHERE known_organization.version < EXCLUDED.version
                """, organizationId, status, version);
    }

    public Optional<String> findStatus(UUID organizationId) {
        return jdbc.query("SELECT status FROM known_organization WHERE organization_id = ?",
                (rs, i) -> rs.getString(1), organizationId).stream().findFirst();
    }
}
