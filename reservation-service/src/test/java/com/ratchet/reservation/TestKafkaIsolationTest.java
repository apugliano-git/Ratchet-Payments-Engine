package com.ratchet.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/** Un test que no elige broker no debe publicar eventos sintéticos en el Redpanda de desarrollo. */
@SpringJUnitConfig(initializers = ConfigDataApplicationContextInitializer.class)
class TestKafkaIsolationTest {

    @Configuration
    static class OnlyTheConfigFiles {
    }

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Test
    void testsDoNotPointToTheDevelopmentBrokerByDefault() {
        assertThat(bootstrapServers).isEqualTo("localhost:1");
    }
}
