package com.ratchet.reservation;

import com.ratchet.reservation.repository.HoldRepository;
import com.ratchet.reservation.repository.ResourceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class InternalEndpointsTest {

    private static final String TOKEN = "test-internal-token";

    @Container
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", redis::getFirstMappedPort);
    }

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private ResourceRepository resourceRepository;

    @Autowired
    private HoldRepository holdRepository;

    @MockBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void setUp() {
        holdRepository.deleteAll();
        resourceRepository.deleteAll();
    }

    @Test
    void rejectsRequestsWithoutTheToken() {
        assertThat(createResource(new HttpHeaders())).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resourceRepository.count()).isZero();
    }

    @Test
    void rejectsAWrongToken() {
        assertThat(createResource(withToken("wrong"))).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resourceRepository.count()).isZero();
    }

    @Test
    void rejectsAUserJwt() {
        Mockito.when(jwtDecoder.decode("user-jwt"))
                .thenReturn(Jwt.withTokenValue("user-jwt").header("alg", "none").subject("user-A").build());
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("user-jwt");

        assertThat(createResource(headers)).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(resourceRepository.count()).isZero();
    }

    @Test
    void acceptsTheSharedToken() {
        assertThat(createResource(withToken(TOKEN))).isEqualTo(HttpStatus.OK);
        assertThat(resourceRepository.count()).isEqualTo(1);
    }

    private HttpStatusCode createResource(HttpHeaders headers) {
        return post("/internal/resources", "{\"availableUnits\": 5}", headers);
    }

    private HttpStatusCode post(String path, String body, HttpHeaders headers) {
        headers.setContentType(MediaType.APPLICATION_JSON);
        return http.postForEntity(path, new HttpEntity<>(body, headers), String.class).getStatusCode();
    }

    private static HttpHeaders withToken(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-Internal-Token", token);
        return headers;
    }
}
