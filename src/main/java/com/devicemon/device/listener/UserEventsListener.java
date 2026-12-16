package com.devicemon.device.listener;

import com.devicemon.common.kafka.EventJson;
import com.devicemon.device.repository.KnownOrganizationStore;
import com.devicemon.device.repository.KnownUserStore;
import com.devicemon.events.OrganizationSnapshotEvent;
import com.devicemon.events.Topics;
import com.devicemon.events.UserSnapshotEvent;
import lombok.RequiredArgsConstructor;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/** Keeps the user / organization read models used to validate assignments. */
@Component
@RequiredArgsConstructor
public class UserEventsListener {

    private final EventJson json;
    private final KnownUserStore users;
    private final KnownOrganizationStore organizations;

    @KafkaListener(topics = Topics.USER_EVENTS, groupId = "device-service.user-projection")
    public void onUser(ConsumerRecord<String, String> record) {
        if (record.value() != null) {
            var e = json.read(record.value(), UserSnapshotEvent.class);
            users.upsert(e.userId(), e.role(), e.activityStatus(), e.version());
        }
    }

    @KafkaListener(topics = Topics.ORGANIZATION_EVENTS, groupId = "device-service.organization-projection")
    public void onOrganization(ConsumerRecord<String, String> record) {
        if (record.value() != null) {
            var e = json.read(record.value(), OrganizationSnapshotEvent.class);
            organizations.upsert(e.organizationId(), e.status(), e.version());
        }
    }
}
