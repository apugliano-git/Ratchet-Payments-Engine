package com.ratchet.reservation;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** "5432:5432" abre el puerto a toda la red; "127.0.0.1:5432:5432", solo a esta máquina. */
class ComposePortsTest {

    @Test
    void publishesEveryPortOnLoopbackOnly() throws Exception {
        List<String> ports = new ArrayList<>();
        try (Reader reader = Files.newBufferedReader(Path.of("../infra/docker-compose.yml"))) {
            Map<String, Map<String, Map<String, List<Object>>>> compose = new Yaml().load(reader);
            compose.get("services").values()
                    .forEach(service -> service.getOrDefault("ports", List.of()).forEach(port -> ports.add(port.toString())));
        }

        assertThat(ports).isNotEmpty().allMatch(port -> port.startsWith("127.0.0.1:"));
    }
}
