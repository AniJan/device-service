package com.devicemon.device.dto;

import com.devicemon.device.entity.Device;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.events.DeviceStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class DeviceDtos {

    private DeviceDtos() {
    }

    public record RegisterDeviceRequest(
            @NotBlank @Size(max = 200) String name,
            @NotNull DeviceType type,
            @Size(max = 500) String location,
            @Size(max = 50, message = "at most 50 attributes") Map<String, Object> attributes,
            UUID customerOrgId) {
    }

    public record UpdateDeviceRequest(
            @NotBlank @Size(max = 200) String name,
            @NotNull DeviceType type,
            @Size(max = 500) String location,
            @Size(max = 50, message = "at most 50 attributes") Map<String, Object> attributes) {
    }

    /** Null customerOrgId = take the device back into stock (ADMIN-only visibility). */
    public record AssignOrganizationRequest(UUID customerOrgId) {
    }

    public record DeviceResponse(
            UUID id,
            String name,
            DeviceType type,
            String location,
            Map<String, Object> attributes,
            DeviceStatus status,
            UUID customerOrgId,
            Set<UUID> technicianIds,
            long version,
            Instant createdAt,
            Instant updatedAt) {

        public static DeviceResponse from(Device d) {
            return new DeviceResponse(d.getId(), d.getName(), d.getType(), d.getLocation(), d.getAttributes(),
                    d.getStatus(), d.getCustomerOrgId(), d.getTechnicianIds(), d.getVersion(), d.getCreatedAt(),
                    d.getUpdatedAt());
        }
    }
}
