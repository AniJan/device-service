package com.devicemon.device.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.devicemon.common.CommonAutoConfiguration;
import com.devicemon.common.security.CommonSecurityAutoConfiguration;
import com.devicemon.device.entity.Device;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.device.service.DeviceService;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Verifies the role part of the access matrix at the HTTP boundary. */
@WebMvcTest(DeviceController.class)
@Import({CommonSecurityAutoConfiguration.class, CommonAutoConfiguration.class})
class DeviceControllerSecurityTest {

    private static final String BODY = """
            {"name":"Warehouse-A Temp Sensor","type":"SENSOR","location":"Building 3"}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean DeviceService service;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void anonymousRequestIsRejected() throws Exception {
        mvc.perform(get("/api/v1/devices")).andExpect(status().isUnauthorized());
    }

    @Test
    void onlyAdminCanRegisterDevices() throws Exception {
        when(service.register(any(), any(), any(), any(), any()))
                .thenReturn(Device.register("Warehouse-A Temp Sensor", DeviceType.SENSOR, "Building 3", Map.of(), null));

        mvc.perform(post("/api/v1/devices").with(as("CUSTOMER")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/devices").with(as("TECHNICIAN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/devices").with(as("ADMIN")).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isCreated());
    }

    @Test
    void technicianCannotEditDevices() throws Exception {
        mvc.perform(put("/api/v1/devices/" + UUID.randomUUID()).with(as("TECHNICIAN"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyAdminAssignsOrganizationsAndTechnicians() throws Exception {
        mvc.perform(put("/api/v1/devices/" + UUID.randomUUID() + "/organization").with(as("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"customerOrgId\":null}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/devices/" + UUID.randomUUID() + "/technicians/" + UUID.randomUUID())
                        .with(as("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    private static JwtRequestPostProcessor as(String role) {
        return jwt()
                .jwt(j -> j.subject(UUID.randomUUID().toString())
                        .claim("realm_access", Map.of("roles", List.of(role))))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
