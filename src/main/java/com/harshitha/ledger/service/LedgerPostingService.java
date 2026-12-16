package com.harshitha.ledger.service;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.EntryDirection;
import com.harshitha.ledger.domain.LedgerEntry;
import com.harshitha.ledger.domain.Payment;
import com.harshitha.ledger.domain.PaymentStatus;
import com.harshitha.ledger.domain.ProcessedEvent;
import com.harshitha.ledger.kafka.PaymentEvent;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import com.harshitha.ledger.repo.PaymentRepository;
import com.harshitha.ledger.repo.ProcessedEventRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns a PaymentEvent into two balanced ledger entries.
 * Safe under Kafka at-least-once delivery: the event id is recorded in the same
 * transaction as the entries, so a redelivered event is skipped.
 */
@Service
public class LedgerPostingService {

    public enum Outcome { POSTED, REJECTED, DUPLICATE }

    private static final Logger log = LoggerFactory.getLogger(LedgerPostingService.class);

    private final AccountRepository accounts;
    private final PaymentRepository payments;
    private final LedgerEntryRepository entries;
    private final ProcessedEventRepository processed;
    private final Counter posted;
    private final Counter rejected;
    private final Counter duplicates;

    public LedgerPostingService(AccountRepository accounts, PaymentRepository payments,
                                LedgerEntryRepository entries, ProcessedEventRepository processed,
                                MeterRegistry meters) {
        this.accounts = accounts;
        this.payments = payments;
        this.entries = entries;
        this.processed = processed;
        this.posted = meters.counter("ledger.postings", "outcome", "posted");
        this.rejected = meters.counter("ledger.postings", "outcome", "rejected");
        this.duplicates = meters.counter("ledger.postings", "outcome", "duplicate");
    }

    @Transactional
    public Outcome post(PaymentEvent event) {
        if (processed.existsById(event.eventId())) {
            duplicates.increment();
            log.info("Skipping duplicate event {}", event.eventId());
            return Outcome.DUPLICATE;
        }

        Payment payment = payments.findById(event.paymentId())
                .orElseThrow(() -> new NonRetryableEventException("Unknown payment " + event.paymentId()));
        if (payment.getStatus() != PaymentStatus.RECEIVED) {
            processed.save(new ProcessedEvent(event.eventId()));
            duplicates.increment();
            return Outcome.DUPLICATE;
        }

        // Lock both accounts in a fixed (alphabetical) order to avoid deadlocks between opposite transfers.
        boolean payerFirst = event.payerAccountId().compareTo(event.payeeAccountId()) < 0;
        Account first = lock(payerFirst ? event.payerAccountId() : event.payeeAccountId());
        Account second = lock(payerFirst ? event.payeeAccountId() : event.payerAccountId());
        Account payer = payerFirst ? first : second;
        Account payee = payerFirst ? second : first;

        if (!payer.getCurrency().equals(event.currency()) || !payee.getCurrency().equals(event.currency())) {
            throw new NonRetryableEventException("Currency mismatch for payment " + event.paymentId());
        }

        if (payer.getBalanceMinor() < event.amountMinor()) {
            payment.reject("INSUFFICIENT_FUNDS");
            processed.save(new ProcessedEvent(event.eventId()));
            rejected.increment();
            return Outcome.REJECTED;
        }

        payer.debit(event.amountMinor());
        payee.credit(event.amountMinor());
        entries.save(new LedgerEntry(payment.getId(), payer.getId(), EntryDirection.DEBIT,
                event.amountMinor(), "Payment to " + payee.getId()));
        entries.save(new LedgerEntry(payment.getId(), payee.getId(), EntryDirection.CREDIT,
                event.amountMinor(), "Payment from " + payer.getId()));
        payment.markPosted();
        processed.save(new ProcessedEvent(event.eventId()));
        posted.increment();
        return Outcome.POSTED;
    }

    private Account lock(String accountId) {
        return accounts.findForUpdate(accountId)
                .orElseThrow(() -> new NonRetryableEventException("Unknown account " + accountId));
    }
}
