package com.ratchet.payment.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.test.util.ReflectionTestUtils.getField;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Usa un servidor simulado: nunca se conecta con Mercado Pago. */
class MercadoPagoPaymentClientTest {

    private MercadoPagoPaymentClient client;
    private MockRestServiceServer server;

    @BeforeEach
    void setUp() {
        client = new MercadoPagoPaymentClient(new RestTemplateBuilder(), "http://mp.test", "test-token");
        server = MockRestServiceServer.bindTo((RestTemplate) getField(client, "restTemplate")).build();
    }

    @Test
    void readsStatusAndExternalReferenceUsingTheAccessToken() {
        server.expect(requestTo("http://mp.test/v1/payments/999"))
                .andExpect(method(GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                .andRespond(withSuccess(
                        "{\"id\":999,\"status\":\"approved\",\"external_reference\":\"ref-1\",\"currency_id\":\"ARS\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(client.getPayment("999")).isEqualTo(new MercadoPagoPayment("approved", "ref-1"));
        server.verify();
    }

    @Test
    void doesNotLetAnIdEscapeThePaymentsPath() {
        server.expect(requestTo("http://mp.test/v1/payments/1%2Frefunds")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> client.getPayment("1/refunds"))
                .isInstanceOf(HttpClientErrorException.NotFound.class);
    }

    @Test
    void treatsAnAnswerWithoutStatusAsAnError() {
        server.expect(requestTo("http://mp.test/v1/payments/999"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getPayment("999")).isInstanceOf(RestClientException.class);
    }
}
