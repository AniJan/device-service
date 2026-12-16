package com.devicemon.device.config;

import com.devicemon.events.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** The producing service owns its topic definition. In production this lives in IaC (Terraform/Strimzi). */
@Configuration
public class KafkaTopicsConfig {

    @Bean
    NewTopic deviceEventsTopic() {
        return TopicBuilder.name(Topics.DEVICE_EVENTS)
                .partitions(6)
                .replicas(1)
                .config(TopicConfig.CLEANUP_POLICY_CONFIG, TopicConfig.CLEANUP_POLICY_COMPACT)
                .build();
    }
}
