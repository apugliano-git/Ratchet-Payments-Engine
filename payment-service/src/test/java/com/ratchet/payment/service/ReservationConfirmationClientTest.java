package com.ratchet.payment.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatusCode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.util.ReflectionTestUtils.getField;

class ReservationConfirmationClientTest {

    @Test
    void postsToConfiguredReservationServicePort() {
        ReservationConfirmationClient client = new ReservationConfirmationClient(
                new RestTemplateBuilder(), "http://localhost:8082", "test-internal-token");
        RestTemplate restTemplate = (RestTemplate) getField(client, "restTemplate");
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        UUID holdId = UUID.randomUUID();

        server.expect(requestTo("http://localhost:8082/internal/holds/" + holdId + "/confirm"))
                .andExpect(method(POST))
                .andExpect(header("X-Ratchet-Service-Token", "test-internal-token"))
                .andRespond(withSuccess());

        assertThat(client.confirmHold(holdId)).isEqualTo(ConfirmationResult.SUCCESS);
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(ints = {401, 403, 408, 429, 500, 503})
    void keepsRetryingWhenTheAnswerSaysNothingAboutTheHold(int status) {
        assertThat(confirmWithAnswer(status)).isEqualTo(ConfirmationResult.TRANSIENT_FAILURE);
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 409})
    void stopsRetryingWhenTheHoldCannotBeConfirmed(int status) {
        assertThat(confirmWithAnswer(status)).isEqualTo(ConfirmationResult.PERMANENT_FAILURE);
    }

    private static ConfirmationResult confirmWithAnswer(int status) {
        ReservationConfirmationClient client = new ReservationConfirmationClient(
                new RestTemplateBuilder(), "http://localhost:8082", "test-internal-token");
        MockRestServiceServer.bindTo((RestTemplate) getField(client, "restTemplate")).build()
                .expect(method(POST)).andRespond(withStatus(HttpStatusCode.valueOf(status)));
        return client.confirmHold(UUID.randomUUID());
    }
}
