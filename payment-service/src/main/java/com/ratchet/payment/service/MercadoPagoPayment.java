package com.ratchet.payment.service;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Los datos del pago que Ratchet necesita, tal como los devuelve GET /v1/payments/{id}. */
public record MercadoPagoPayment(String status, @JsonProperty("external_reference") String externalReference) {
}
