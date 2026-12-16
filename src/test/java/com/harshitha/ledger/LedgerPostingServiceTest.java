package com.harshitha.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.EntryDirection;
import com.harshitha.ledger.domain.LedgerEntry;
import com.harshitha.ledger.domain.Payment;
import com.harshitha.ledger.domain.PaymentStatus;
import com.harshitha.ledger.kafka.PaymentEvent;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import com.harshitha.ledger.repo.PaymentRepository;
import com.harshitha.ledger.repo.ProcessedEventRepository;
import com.harshitha.ledger.service.LedgerPostingService;
import com.harshitha.ledger.service.LedgerPostingService.Outcome;
import com.harshitha.ledger.service.NonRetryableEventException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LedgerPostingServiceTest {

    private AccountRepository accounts;
    private PaymentRepository payments;
    private LedgerEntryRepository entries;
    private ProcessedEventRepository processed;
    private LedgerPostingService service;

    private Account payer;
    private Account payee;
    private Payment payment;
    private PaymentEvent event;

    @BeforeEach
    void setUp() {
        accounts = mock(AccountRepository.class);
        payments = mock(PaymentRepository.class);
        entries = mock(LedgerEntryRepository.class);
        processed = mock(ProcessedEventRepository.class);
        service = new LedgerPostingService(accounts, payments, entries, processed, new SimpleMeterRegistry());

        payer = new Account("acct-a", "Guest A", "USD");
        payer.credit(10_000);
        payee = new Account("acct-b", "Merchant B", "USD");
        UUID id = UUID.randomUUID();
        payment = new Payment(id, "key", "hash", "acct-a", "acct-b", 2_500, "USD");
        event = new PaymentEvent(id, id, "acct-a", "acct-b", 2_500, "USD");

        when(payments.findById(id)).thenReturn(Optional.of(payment));
        when(accounts.findForUpdate("acct-a")).thenReturn(Optional.of(payer));
        when(accounts.findForUpdate("acct-b")).thenReturn(Optional.of(payee));
    }

    @Test
    void postsBalancedDebitAndCredit() {
        assertThat(service.post(event)).isEqualTo(Outcome.POSTED);

        assertThat(payer.getBalanceMinor()).isEqualTo(7_500);
        assertThat(payee.getBalanceMinor()).isEqualTo(2_500);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.POSTED);

        ArgumentCaptor<LedgerEntry> saved = ArgumentCaptor.forClass(LedgerEntry.class);
        verify(entries, times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(LedgerEntry::getDirection)
                .containsExactly(EntryDirection.DEBIT, EntryDirection.CREDIT);
        verify(processed).save(any());
    }

    @Test
    void redeliveredEventIsSkipped() {
        when(processed.existsById(event.eventId())).thenReturn(true);

        assertThat(service.post(event)).isEqualTo(Outcome.DUPLICATE);

        verifyNoInteractions(entries);
        assertThat(payer.getBalanceMinor()).isEqualTo(10_000);
    }

    @Test
    void insufficientFundsRejectsWithoutTouchingTheLedger() {
        UUID id = UUID.randomUUID();
        Payment big = new Payment(id, "key-2", "hash", "acct-a", "acct-b", 50_000, "USD");
        when(payments.findById(id)).thenReturn(Optional.of(big));

        Outcome outcome = service.post(new PaymentEvent(id, id, "acct-a", "acct-b", 50_000, "USD"));

        assertThat(outcome).isEqualTo(Outcome.REJECTED);
        assertThat(big.getRejectReason()).isEqualTo("INSUFFICIENT_FUNDS");
        verifyNoInteractions(entries);
    }

    @Test
    void unknownAccountIsNonRetryable() {
        when(accounts.findForUpdate("acct-b")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.post(event)).isInstanceOf(NonRetryableEventException.class);
    }
}
