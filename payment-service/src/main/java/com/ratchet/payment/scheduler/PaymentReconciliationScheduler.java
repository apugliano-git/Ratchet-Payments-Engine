package com.ratchet.payment.scheduler;

import com.ratchet.payment.domain.PaymentEvent;
import com.ratchet.payment.domain.PaymentEventStatus;
import com.ratchet.payment.repository.PaymentEventRepository;
import com.ratchet.payment.service.PaymentProcessor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PaymentReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentReconciliationScheduler.class);

    private final PaymentEventRepository paymentEventRepository;
    private final PaymentProcessor paymentProcessor;

    public PaymentReconciliationScheduler(PaymentEventRepository paymentEventRepository,
                                          PaymentProcessor paymentProcessor) {
        this.paymentEventRepository = paymentEventRepository;
        this.paymentProcessor = paymentProcessor;
    }

    @Scheduled(fixedRate = 30000)
    public void reconcilePendingPayments() {
        // En una app real esto debería buscar con paginación
        List<PaymentEvent> pendingEvents = paymentEventRepository.findAll().stream()
                .filter(e -> e.getStatus() == PaymentEventStatus.RECEIVED)
                .toList();

        if (pendingEvents.isEmpty()) {
            return;
        }

        log.info("Found {} pending payment events to reconcile", pendingEvents.size());
        pendingEvents.forEach(paymentProcessor::process);
    }
}
