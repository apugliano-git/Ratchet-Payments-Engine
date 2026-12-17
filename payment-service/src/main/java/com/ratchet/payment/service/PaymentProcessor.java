package com.ratchet.payment.service;

import com.ratchet.payment.domain.PaymentEvent;
import com.ratchet.payment.domain.PaymentEventStatus;
import com.ratchet.payment.repository.PaymentEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.UUID;

/**
 * Decide qué hacer con un pago a partir de lo que responde Mercado Pago, nunca de lo que dice el webhook.
 * Lo usan el webhook y el scheduler. Un evento que queda en RECEIVED se vuelve a consultar más tarde.
 */
@Service
public class PaymentProcessor {

    private static final Logger log = LoggerFactory.getLogger(PaymentProcessor.class);

    private final MercadoPagoPaymentClient mercadoPagoClient;
    private final ReservationConfirmationClient confirmationClient;
    private final PaymentEventRepository paymentEventRepository;

    public PaymentProcessor(MercadoPagoPaymentClient mercadoPagoClient,
                            ReservationConfirmationClient confirmationClient,
                            PaymentEventRepository paymentEventRepository) {
        this.mercadoPagoClient = mercadoPagoClient;
        this.confirmationClient = confirmationClient;
        this.paymentEventRepository = paymentEventRepository;
    }

    public void process(PaymentEvent event) {
        String paymentId = event.getExternalEventId();

        MercadoPagoPayment payment;
        try {
            payment = mercadoPagoClient.getPayment(paymentId);
        } catch (HttpClientErrorException.NotFound e) {
            log.error("Payment {} does not exist in Mercado Pago. Marked as FAILED.", paymentId);
            finish(event, PaymentEventStatus.FAILED);
            return;
        } catch (RestClientException e) {
            log.warn("Could not look up payment {} in Mercado Pago. Will retry via scheduler.", paymentId, e);
            return;
        }

        switch (payment.status()) {
            case "approved" -> confirm(event, payment);
            case "rejected", "cancelled", "refunded", "charged_back" -> {
                log.info("Payment {} is {}: its hold will not be confirmed.", paymentId, payment.status());
                finish(event, PaymentEventStatus.FAILED);
            }
            default -> log.info("Payment {} is {}: waiting for approval.", paymentId, payment.status());
        }
    }

    private void confirm(PaymentEvent event, MercadoPagoPayment payment) {
        UUID holdId = parseHoldId(payment.externalReference());
        if (holdId == null) {
            log.error("CRITICAL: payment {} is approved but its external_reference is not a hold id. "
                    + "Marked as FAILED, requires manual investigation.", event.getExternalEventId());
            finish(event, PaymentEventStatus.FAILED);
            return;
        }
        event.setHoldId(holdId);

        // Confirmar dos veces da éxito, así que un segundo pago de la misma reserva se detecta acá.
        if (paymentEventRepository.existsByHoldIdAndStatusAndExternalEventIdNot(
                holdId, PaymentEventStatus.PROCESSED, event.getExternalEventId())) {
            log.error("CRITICAL: payment {} is approved but hold {} was already paid by another payment. "
                    + "Marked as FAILED, requires a refund.", event.getExternalEventId(), holdId);
            finish(event, PaymentEventStatus.FAILED);
            return;
        }

        switch (confirmationClient.confirmHold(holdId)) {
            case SUCCESS -> finish(event, PaymentEventStatus.PROCESSED);
            case PERMANENT_FAILURE -> {
                log.error("CRITICAL: payment {} is approved but hold {} could not be confirmed. "
                        + "Marked as FAILED, requires manual investigation.", event.getExternalEventId(), holdId);
                finish(event, PaymentEventStatus.FAILED);
            }
            case TRANSIENT_FAILURE ->
                    log.warn("Transient failure confirming hold {}. Will retry via scheduler.", holdId);
        }
    }

    /** El webhook y el scheduler pueden coincidir en el mismo evento: una confirmación exitosa siempre gana. */
    private void finish(PaymentEvent event, PaymentEventStatus status) {
        try {
            event.setStatus(status);
            paymentEventRepository.save(event);
        } catch (ObjectOptimisticLockingFailureException e) {
            log.info("Concurrent modification detected for event {}. Resolving state.", event.getExternalEventId());
            if (status == PaymentEventStatus.PROCESSED) {
                paymentEventRepository.findById(event.getId()).ifPresent(latest -> {
                    latest.setHoldId(event.getHoldId());
                    latest.setStatus(PaymentEventStatus.PROCESSED);
                    paymentEventRepository.save(latest);
                });
            }
        }
    }

    private static UUID parseHoldId(String externalReference) {
        try {
            return externalReference == null ? null : UUID.fromString(externalReference);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
