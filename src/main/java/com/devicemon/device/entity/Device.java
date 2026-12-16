package com.devicemon.device.entity;

import com.devicemon.common.security.CurrentUser;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.events.DeviceStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Aggregate root. State transitions are explicit methods, not setters. */
@Entity
@Table(name = "device")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA
@Getter
public class Device {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeviceType type;

    @Column(length = 500)
    private String location;

    /** Free-form operator attributes stored as JSONB (indexable with GIN if needed). */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> attributes = new HashMap<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private DeviceStatus status;

    /**
     * Owning customer organization: every CUSTOMER user of that organization sees the device.
     * Null = not yet assigned (stock / commissioning), visible to ADMIN only.
     */
    private UUID customerOrgId;

    /**
     * Technicians assigned to this device. Part of the aggregate on purpose: an assignment
     * change bumps the device version and is published in the same snapshot, so every
     * service's access projection stays consistent with the device it describes.
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "device_technician", joinColumns = @JoinColumn(name = "device_id"))
    @Column(name = "technician_id", nullable = false)
    private Set<UUID> technicianIds = new HashSet<>();

    @Version
    private Long version; // wrapper: null means "new" for Spring Data, avoids a SELECT before INSERT

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    public static Device register(String name, DeviceType type, String location, Map<String, Object> attributes,
                                  UUID customerOrgId) {
        Device d = new Device();
        d.id = UUID.randomUUID();
        d.status = DeviceStatus.ACTIVE;
        d.customerOrgId = customerOrgId;
        d.createdAt = Instant.now();
        d.applyDetails(name, type, location, attributes);
        return d;
    }

    public void updateDetails(String name, DeviceType type, String location, Map<String, Object> attributes) {
        applyDetails(name, type, location, attributes);
    }

    /** Idempotent: deactivating an inactive device is a no-op. Returns true if state changed. */
    public boolean deactivate() {
        if (status == DeviceStatus.INACTIVE) {
            return false;
        }
        status = DeviceStatus.INACTIVE;
        updatedAt = Instant.now();
        return true;
    }

    public boolean activate() {
        if (status == DeviceStatus.ACTIVE) {
            return false;
        }
        status = DeviceStatus.ACTIVE;
        updatedAt = Instant.now();
        return true;
    }

    public void assignOrganization(UUID customerOrgId) {
        this.customerOrgId = customerOrgId;
        this.updatedAt = Instant.now();
    }

    /** Returns true if the assignment was new. */
    public boolean assignTechnician(UUID technicianId) {
        boolean added = technicianIds.add(technicianId);
        if (added) {
            updatedAt = Instant.now();
        }
        return added;
    }

    public boolean unassignTechnician(UUID technicianId) {
        boolean removed = technicianIds.remove(technicianId);
        if (removed) {
            updatedAt = Instant.now();
        }
        return removed;
    }

    /** The single source of truth for "who may see this device". */
    public boolean isVisibleTo(CurrentUser user) {
        return user.isAdmin()
                || user.belongsTo(customerOrgId)
                || technicianIds.contains(user.id());
    }

    /** CUSTOMER users of the owning organization may edit details and manage rules. */
    public boolean isOwnedByOrganizationOf(CurrentUser user) {
        return user.belongsTo(customerOrgId);
    }

    private void applyDetails(String name, DeviceType type, String location, Map<String, Object> attributes) {
        this.name = name;
        this.type = type;
        this.location = location;
        this.attributes = attributes == null ? new HashMap<>() : new HashMap<>(attributes);
        this.updatedAt = Instant.now();
    }

    public Map<String, Object> getAttributes() { return Collections.unmodifiableMap(attributes); } // Map.copyOf rejects null values
    public Set<UUID> getTechnicianIds() { return Set.copyOf(technicianIds); }
    public long getVersion() { return version == null ? 0 : version; }
}
