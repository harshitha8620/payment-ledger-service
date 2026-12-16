package com.harshitha.ledger.kafka;

import java.util.UUID;

/** Event published once per accepted payment. eventId == paymentId, which makes consumer dedup trivial. */
public record PaymentEvent(
        UUID eventId,
        UUID paymentId,
        String payerAccountId,
        String payeeAccountId,
        long amountMinor,
        String currency) {}
