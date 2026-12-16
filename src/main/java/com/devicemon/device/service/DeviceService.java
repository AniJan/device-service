package com.devicemon.device.service;

import com.devicemon.common.outbox.OutboxWriter;
import com.devicemon.common.security.CurrentUser;
import com.devicemon.common.security.Roles;
import com.devicemon.common.web.BusinessRuleException;
import com.devicemon.common.web.NotFoundException;
import com.devicemon.device.entity.Device;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.device.repository.DeviceRepository;
import com.devicemon.device.repository.KnownOrganizationStore;
import com.devicemon.device.repository.KnownUserStore;
import com.devicemon.events.DeviceSnapshotEvent;
import com.devicemon.events.DeviceStatus;
import com.devicemon.events.Topics;
import com.devicemon.events.UserRole;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role checks (who may call an operation at all) are on the controller via @PreAuthorize;
 * object-level checks (may THIS user touch THIS device) are here, next to the data.
 */
@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository repository;
    private final KnownUserStore users;
    private final KnownOrganizationStore organizations;
    private final OutboxWriter outbox;

    @Transactional
    public Device register(String name, DeviceType type, String location, Map<String, Object> attributes,
                           UUID customerOrgId) {
        if (customerOrgId != null) {
            requireActiveOrganization(customerOrgId);
        }
        Device device = repository.saveAndFlush(Device.register(name, type, location, attributes, customerOrgId));
        publish(device);
        return device;
    }

    @Transactional(readOnly = true)
    public Device get(CurrentUser user, UUID id) {
        return loadVisible(user, id);
    }

    @Transactional(readOnly = true)
    public Page<Device> search(CurrentUser user, DeviceStatus status, DeviceType type, UUID customerOrgId,
                               Pageable pageable) {
        UUID callerOrgId = user.hasRole(Roles.CUSTOMER) ? user.customerOrgId() : null;
        return repository.searchVisible(status, type, customerOrgId, user.isAdmin(), callerOrgId, user.id(),
                pageable);
    }

    /** ADMIN, or a CUSTOMER of the owning organization. Technicians have read access only. */
    @Transactional
    public Device updateDetails(CurrentUser user, UUID id, Long expectedVersion, String name, DeviceType type,
                                String location, Map<String, Object> attributes) {
        Device device = loadVisible(user, id);
        if (!user.isAdmin() && !device.isOwnedByOrganizationOf(user)) {
            throw new AccessDeniedException("Only an admin or the owning customer organization can edit a device");
        }
        if (expectedVersion != null && expectedVersion != device.getVersion()) {
            throw new ObjectOptimisticLockingFailureException(Device.class, id);
        }
        device.updateDetails(name, type, location, attributes);
        return flushAndPublish(device);
    }

    @Transactional
    public Device assignOrganization(UUID id, UUID customerOrgId) {
        Device device = load(id);
        if (customerOrgId != null) {
            requireActiveOrganization(customerOrgId);
        }
        device.assignOrganization(customerOrgId);
        return flushAndPublish(device);
    }

    @Transactional
    public Device assignTechnician(UUID id, UUID technicianId) {
        Device device = load(id);
        requireActiveUser(technicianId, UserRole.TECHNICIAN);
        return device.assignTechnician(technicianId) ? flushAndPublish(device) : device;
    }

    @Transactional
    public Device unassignTechnician(UUID id, UUID technicianId) {
        Device device = load(id);
        return device.unassignTechnician(technicianId) ? flushAndPublish(device) : device;
    }

    @Transactional
    public Device deactivate(UUID id) {
        Device device = load(id);
        return device.deactivate() ? flushAndPublish(device) : device;
    }

    @Transactional
    public Device activate(UUID id) {
        Device device = load(id);
        return device.activate() ? flushAndPublish(device) : device;
    }

    private Device load(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Device", id));
    }

    /** 404 for devices the caller cannot see: existence is not disclosed. */
    private Device loadVisible(CurrentUser user, UUID id) {
        Device device = load(id);
        if (!device.isVisibleTo(user)) {
            throw new NotFoundException("Device", id);
        }
        return device;
    }

    private void requireActiveOrganization(UUID organizationId) {
        String status = organizations.findStatus(organizationId).orElseThrow(() -> new BusinessRuleException(
                "organization-unknown",
                "Organization %s is unknown (it may have been created a moment ago, retry shortly)"
                        .formatted(organizationId)));
        if (!"ACTIVE".equals(status)) {
            throw new BusinessRuleException("organization-inactive", "Organization %s is not active"
                    .formatted(organizationId));
        }
    }

    private void requireActiveUser(UUID userId, UserRole role) {
        var known = users.find(userId).orElseThrow(() -> new BusinessRuleException("user-unknown",
                "User %s is unknown (it may have been created a moment ago, retry shortly)".formatted(userId)));
        if (known.role() != role) {
            throw new BusinessRuleException("user-wrong-role", "User %s is not a %s".formatted(userId, role));
        }
        if (!known.isActive()) {
            throw new BusinessRuleException("user-inactive", "User %s is not active".formatted(userId));
        }
    }

    private Device flushAndPublish(Device device) {
        repository.flush(); // bump @Version before building the event
        publish(device);
        return device;
    }

    private void publish(Device d) {
        var event = new DeviceSnapshotEvent(UUID.randomUUID(), d.getId(), d.getVersion(), d.getName(),
                d.getType().name(), d.getStatus(), d.getCustomerOrgId(), d.getTechnicianIds(), Instant.now());
        outbox.append(Topics.DEVICE_EVENTS, d.getId().toString(), event);
    }
}
