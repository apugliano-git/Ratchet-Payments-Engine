package com.ratchet.payment.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratchet.payment.domain.PaymentEvent;
import com.ratchet.payment.domain.PaymentEventStatus;
import com.ratchet.payment.repository.PaymentEventRepository;
import com.ratchet.payment.service.PaymentProcessor;
import com.ratchet.payment.service.WebhookSignatureVerifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/webhooks/mercadopago")
public class PaymentWebhookController {

    private final WebhookSignatureVerifier signatureVerifier;
    private final PaymentEventRepository paymentEventRepository;
    private final PaymentProcessor paymentProcessor;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(
            WebhookSignatureVerifier signatureVerifier,
            PaymentEventRepository paymentEventRepository,
            PaymentProcessor paymentProcessor,
            ObjectMapper objectMapper) {
        this.signatureVerifier = signatureVerifier;
        this.paymentEventRepository = paymentEventRepository;
        this.paymentProcessor = paymentProcessor;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    public ResponseEntity<Void> handleWebhook(
            @RequestBody String rawPayload,
            @RequestHeader(value = "x-signature", required = false) String xSignature,
            @RequestHeader(value = "x-request-id", required = false) String xRequestId) {

        if (!signatureVerifier.verifySignature(rawPayload, xSignature, xRequestId)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!isPaymentNotification(rawPayload)) {
            return ResponseEntity.ok().build();
        }

        // La firma solo cubre el id: del cuerpo no se usa nada más. El estado y la reserva los da la API.
        String paymentId = signatureVerifier.extractId(rawPayload);

        // Un mismo pago genera varios avisos con el mismo id (creado, aprobado...). Solo se ignoran
        // los que llegan después de haber confirmado la reserva.
        PaymentEvent event = paymentEventRepository.findByExternalEventId(paymentId)
                .orElseGet(() -> new PaymentEvent(paymentId, null, PaymentEventStatus.RECEIVED, rawPayload));
        if (event.getStatus() == PaymentEventStatus.PROCESSED) {
            return ResponseEntity.ok().build();
        }

        event.setStatus(PaymentEventStatus.RECEIVED);
        try {
            event = paymentEventRepository.save(event);
        } catch (DataIntegrityViolationException | ObjectOptimisticLockingFailureException e) {
            // Otro aviso del mismo pago se está procesando; si algo queda pendiente, lo toma el scheduler.
            return ResponseEntity.ok().build();
        }

        paymentProcessor.process(event);
        return ResponseEntity.ok().build();
    }

    private boolean isPaymentNotification(String rawPayload) {
        try {
            return "payment".equals(objectMapper.readTree(rawPayload).path("type").asText());
        } catch (JsonProcessingException e) {
            return false;
        }
    }
}
