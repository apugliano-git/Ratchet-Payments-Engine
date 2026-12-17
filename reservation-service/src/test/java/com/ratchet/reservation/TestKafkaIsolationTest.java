package com.ratchet.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un test que no elige broker no debe publicar eventos sintéticos en el Redpanda de desarrollo.
 * Lee el archivo y no el contexto de Spring: EmbeddedKafka deja su dirección como propiedad del sistema
 * y el resultado dependería del orden de los tests.
 */
class TestKafkaIsolationTest {

    @Test
    void testsDoNotPointToTheDevelopmentBrokerByDefault() throws IOException {
        var testConfig = PropertiesLoaderUtils.loadProperties(new ClassPathResource("config/application.properties"));

        assertThat(testConfig.getProperty("spring.kafka.bootstrap-servers")).isEqualTo("localhost:1");
    }
}
