package com.devicemon.device.repository;

import com.devicemon.device.entity.Device;
import com.devicemon.device.enums.DeviceType;
import com.devicemon.events.DeviceStatus;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceRepository extends JpaRepository<Device, UUID> {

    /**
     * Row-level security in the query itself: an ADMIN sees all, a CUSTOMER the devices of his
     * organization, a TECHNICIAN the devices assigned to him. Filtering happens in the DB, so paging and
     * counts are correct, which post-filtering in Java could not guarantee.
     */
    @Query("""
            SELECT d FROM Device d
             WHERE (:status IS NULL OR d.status = :status)
               AND (:type IS NULL OR d.type = :type)
               AND (:customerOrgId IS NULL OR d.customerOrgId = :customerOrgId)
               AND (:admin = TRUE
                    OR (:callerOrgId IS NOT NULL AND d.customerOrgId = :callerOrgId)
                    OR :userId MEMBER OF d.technicianIds)
            """)
    Page<Device> searchVisible(@Param("status") DeviceStatus status,
                               @Param("type") DeviceType type,
                               @Param("customerOrgId") UUID customerOrgId,
                               @Param("admin") boolean admin,
                               @Param("callerOrgId") UUID callerOrgId,
                               @Param("userId") UUID userId,
                               Pageable pageable);
}
