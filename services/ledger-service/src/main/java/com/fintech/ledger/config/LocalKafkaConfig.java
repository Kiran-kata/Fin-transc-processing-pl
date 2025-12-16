package com.fintech.ledger.config;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

@Configuration
@Profile("local")
public class LocalKafkaConfig {

    @Bean
    @ServiceConnection
    public KafkaContainer kafkaContainer() {
        // Reuse the same container if already running
        KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.5.0"))
                .withReuse(true);
        kafka.start();
        return kafka;
    }
}
