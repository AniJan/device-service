package com.devicemon.device.entity;

import static org.assertj.core.api.Assertions.assertThat;

import com.devicemon.common.security.CurrentUser;
import com.devicemon.common.security.Roles;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.devicemon.device.enums.DeviceType;
import org.junit.jupiter.api.Test;

class DeviceAccessTest {

    private final UUID acme = UUID.randomUUID();
    private final UUID technicianId = UUID.randomUUID();
    private final Device device = Device.register("Warehouse-A Temp Sensor", DeviceType.SENSOR, "Building 3",
                                                  Map.of(), acme);

    @Test
    void adminSeesEveryDevice() {
        assertThat(device.isVisibleTo(user(UUID.randomUUID(), Roles.ADMIN, null))).isTrue();
    }

    @Test
    void everyCustomerUserOfTheOwningOrganizationSeesAndManagesTheDevice() {
        CurrentUser carl = user(UUID.randomUUID(), Roles.CUSTOMER, acme);
        CurrentUser carla = user(UUID.randomUUID(), Roles.CUSTOMER, acme);

        assertThat(device.isVisibleTo(carl)).isTrue();
        assertThat(device.isVisibleTo(carla)).isTrue();
        assertThat(device.isOwnedByOrganizationOf(carla)).isTrue();
    }

    @Test
    void customerOfAnotherOrganizationSeesNothing() {
        CurrentUser globex = user(UUID.randomUUID(), Roles.CUSTOMER, UUID.randomUUID());
        assertThat(device.isVisibleTo(globex)).isFalse();
    }

    @Test
    void orgClaimWithoutCustomerRoleGrantsNothing() {
        CurrentUser tech = user(technicianId, Roles.TECHNICIAN, acme);
        assertThat(device.isVisibleTo(tech)).isFalse();
    }

    @Test
    void technicianSeesDeviceOnlyWhileAssignedAndNeverManagesIt() {
        CurrentUser tech = user(technicianId, Roles.TECHNICIAN, null);
        assertThat(device.isVisibleTo(tech)).isFalse();

        assertThat(device.assignTechnician(technicianId)).isTrue();
        assertThat(device.isVisibleTo(tech)).isTrue();
        assertThat(device.isOwnedByOrganizationOf(tech)).isFalse();
        assertThat(device.assignTechnician(technicianId)).as("idempotent").isFalse();

        device.unassignTechnician(technicianId);
        assertThat(device.isVisibleTo(tech)).isFalse();
    }

    @Test
    void unassignedDeviceIsVisibleToAdminOnly() {
        device.assignOrganization(null);
        assertThat(device.isVisibleTo(user(UUID.randomUUID(), Roles.CUSTOMER, acme))).isFalse();
        assertThat(device.isVisibleTo(user(UUID.randomUUID(), Roles.ADMIN, null))).isTrue();
    }

    private static CurrentUser user(UUID id, String role, UUID orgId) {
        return new CurrentUser(id, "u", Set.of(role), orgId, Instant.now());
    }
}
