package com.harshitha.ledger.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harshitha.ledger.domain.OutboxEvent;
import com.harshitha.ledger.domain.Payment;
import com.harshitha.ledger.kafka.PaymentEvent;
import com.harshitha.ledger.kafka.Topics;
import com.harshitha.ledger.repo.OutboxEventRepository;
import com.harshitha.ledger.repo.PaymentRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    public record PaymentCommand(String payerAccountId, String payeeAccountId, long amountMinor, String currency) {
        String canonical() {
            return payerAccountId + "|" + payeeAccountId + "|" + amountMinor + "|" + currency;
        }
    }

    /** replayed=true means the client retried and got the original payment back. */
    public record SubmitResult(Payment payment, boolean replayed) {}

    private final PaymentRepository payments;
    private final OutboxEventRepository outbox;
    private final ObjectMapper objectMapper;

    public PaymentService(PaymentRepository payments, OutboxEventRepository outbox, ObjectMapper objectMapper) {
        this.payments = payments;
        this.outbox = outbox;
        this.objectMapper = objectMapper;
    }

    /**
     * Accepts a payment exactly once per Idempotency-Key.
     * The payment row and its outbox event are written in one transaction.
     */
    @Transactional
    public SubmitResult submit(String idempotencyKey, PaymentCommand command) {
        String hash = RequestHasher.sha256(command.canonical());

        Optional<Payment> existing = payments.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return replay(existing.get(), idempotencyKey, hash);
        }

        Payment payment = new Payment(UUID.randomUUID(), idempotencyKey, hash,
                command.payerAccountId(), command.payeeAccountId(), command.amountMinor(), command.currency());
        // If two requests with the same key race past the lookup above, the unique constraint
        // on idempotency_key rejects the loser; the API maps that to 409 so the client retries
        // and then receives the original payment.
        payments.saveAndFlush(payment);

        PaymentEvent event = new PaymentEvent(payment.getId(), payment.getId(), payment.getPayerAccountId(),
                payment.getPayeeAccountId(), payment.getAmountMinor(), payment.getCurrency());
        outbox.save(new OutboxEvent(payment.getId(), Topics.PAYMENTS, payment.getPayerAccountId(), toJson(event)));
        return new SubmitResult(payment, false);
    }

    @Transactional(readOnly = true)
    public Payment get(UUID id) {
        return payments.findById(id).orElseThrow(() -> new NotFoundException("Payment " + id + " not found"));
    }

    private SubmitResult replay(Payment payment, String key, String hash) {
        if (!payment.getRequestHash().equals(hash)) {
            throw new IdempotencyConflictException(key);
        }
        return new SubmitResult(payment, true);
    }

    private String toJson(PaymentEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
    }
}
