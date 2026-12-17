package com.ratchet.payment.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Duration;

/** Consulta un pago en la API de Mercado Pago, que es la única fuente confiable de su estado. */
@Service
public class MercadoPagoPaymentClient {

    private final RestTemplate restTemplate;
    private final String apiUrl;

    public MercadoPagoPaymentClient(
            RestTemplateBuilder restTemplateBuilder,
            @Value("${mercadopago.api.url:https://api.mercadopago.com}") String apiUrl,
            @Value("${mercadopago.access-token:}") String accessToken) {
        if (accessToken.isBlank()) {
            throw new IllegalStateException("MP_ACCESS_TOKEN must be set to look up payments");
        }
        // Mercado Pago espera la respuesta del webhook hasta 22 segundos: los timeouts tienen que entrar ahí.
        this.restTemplate = restTemplateBuilder
                .setConnectTimeout(Duration.ofSeconds(3))
                .setReadTimeout(Duration.ofSeconds(5))
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
        this.apiUrl = apiUrl;
    }

    /**
     * @throws RestClientException si no se pudo obtener el pago. Un 404 llega como HttpClientErrorException.NotFound.
     */
    public MercadoPagoPayment getPayment(String paymentId) {
        URI uri = UriComponentsBuilder.fromHttpUrl(apiUrl)
                .pathSegment("v1", "payments", paymentId)
                .encode()
                .build()
                .toUri();
        MercadoPagoPayment payment = restTemplate.getForObject(uri, MercadoPagoPayment.class);
        if (payment == null || payment.status() == null) {
            throw new RestClientException("Mercado Pago returned payment " + paymentId + " without a status");
        }
        return payment;
    }
}
