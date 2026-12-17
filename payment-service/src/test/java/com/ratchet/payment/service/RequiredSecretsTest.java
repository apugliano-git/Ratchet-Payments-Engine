package com.ratchet.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.client.RestTemplateBuilder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** El servicio no debe arrancar con un secreto ausente o conocido por cualquiera que lea el repo. */
class RequiredSecretsTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "placeholder_secret"})
    void refusesToStartWithoutARealWebhookSecret(String secret) {
        assertThatThrownBy(() -> new WebhookSignatureVerifier(secret, new ObjectMapper()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MP_WEBHOOK_SECRET");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void refusesToStartWithoutAnAccessToken(String token) {
        assertThatThrownBy(() -> new MercadoPagoPaymentClient(new RestTemplateBuilder(), "http://mp.test", token))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MP_ACCESS_TOKEN");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  "})
    void refusesToStartWithoutTheInternalToken(String token) {
        assertThatThrownBy(() -> new ReservationConfirmationClient(new RestTemplateBuilder(), "http://res.test", token))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("INTERNAL_AUTH_TOKEN");
    }
}
