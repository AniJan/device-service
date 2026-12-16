package com.devicemon.device.controller;

import com.devicemon.common.security.CurrentUser;
import com.devicemon.device.dto.DeviceDtos.AssignOrganizationRequest;
import com.devicemon.device.dto.DeviceDtos.DeviceResponse;
import com.devicemon.device.dto.DeviceDtos.RegisterDeviceRequest;
import com.devicemon.device.dto.DeviceDtos.UpdateDeviceRequest;
import com.devicemon.device.entity.Device;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.device.service.DeviceService;
import com.devicemon.events.DeviceStatus;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Access matrix:
 * <pre>
 *                         ADMIN   CUSTOMER (owning org)   TECHNICIAN (assigned)
 *  register                 ✓            –                       –
 *  read / list              all       org's devices           assigned
 *  edit details             ✓         org's devices               –
 *  organization / techs     ✓            –                       –
 *  (de)activate             ✓            –                       –
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService service;

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DeviceResponse> register(@Valid @RequestBody RegisterDeviceRequest req) {
        var device = service.register(req.name(), req.type(), req.location(), req.attributes(), req.customerOrgId());
        return ResponseEntity.created(URI.create("/api/v1/devices/" + device.getId()))
                .eTag(etag(device)).body(DeviceResponse.from(device));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','CUSTOMER','TECHNICIAN')")
    public ResponseEntity<DeviceResponse> get(CurrentUser user, @PathVariable UUID id) {
        var device = service.get(user, id);
        return ResponseEntity.ok().eTag(etag(device)).body(DeviceResponse.from(device));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','CUSTOMER','TECHNICIAN')")
    public Page<DeviceResponse> search(CurrentUser user,
                                       @RequestParam(required = false) DeviceStatus status,
                                       @RequestParam(required = false) DeviceType type,
                                       @RequestParam(required = false) UUID customerOrgId,
                                       @PageableDefault(size = 50) Pageable pageable) {
        return service.search(user, status, type, customerOrgId, pageable).map(DeviceResponse::from);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','CUSTOMER')")
    public ResponseEntity<DeviceResponse> update(CurrentUser user, @PathVariable UUID id,
                                                 @RequestHeader(value = "If-Match", required = false) String ifMatch,
                                                 @Valid @RequestBody UpdateDeviceRequest req) {
        var device = service.updateDetails(user, id, parseVersion(ifMatch), req.name(), req.type(),
                req.location(), req.attributes());
        return ResponseEntity.ok().eTag(etag(device)).body(DeviceResponse.from(device));
    }

    @PutMapping("/{id}/organization")
    @PreAuthorize("hasRole('ADMIN')")
    public DeviceResponse assignOrganization(@PathVariable UUID id, @RequestBody AssignOrganizationRequest req) {
        return DeviceResponse.from(service.assignOrganization(id, req.customerOrgId()));
    }

    @PutMapping("/{id}/technicians/{technicianId}")
    @PreAuthorize("hasRole('ADMIN')")
    public DeviceResponse assignTechnician(@PathVariable UUID id, @PathVariable UUID technicianId) {
        return DeviceResponse.from(service.assignTechnician(id, technicianId));
    }

    @DeleteMapping("/{id}/technicians/{technicianId}")
    @PreAuthorize("hasRole('ADMIN')")
    public DeviceResponse unassignTechnician(@PathVariable UUID id, @PathVariable UUID technicianId) {
        return DeviceResponse.from(service.unassignTechnician(id, technicianId));
    }

    /** Deactivation is a state transition, not a DELETE: history (metrics, alerts) stays valid. */
    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public DeviceResponse deactivate(@PathVariable UUID id) {
        return DeviceResponse.from(service.deactivate(id));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public DeviceResponse activate(@PathVariable UUID id) {
        return DeviceResponse.from(service.activate(id));
    }

    private static String etag(Device device) {
        return "\"" + device.getVersion() + "\"";
    }

    private static Long parseVersion(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            return null;
        }
        return Long.parseLong(ifMatch.replace("W/", "").replace("\"", "").trim());
    }
}
