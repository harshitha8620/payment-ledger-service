package com.harshitha.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.ReconciliationBreak;
import com.harshitha.ledger.domain.ReconciliationRun;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository.AccountLedgerBalance;
import com.harshitha.ledger.repo.ReconciliationBreakRepository;
import com.harshitha.ledger.repo.ReconciliationRunRepository;
import com.harshitha.ledger.service.ReconciliationService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ReconciliationServiceTest {

    @Test
    void flagsOnlyAccountsWhoseBalanceDiffersFromLedger() {
        AccountRepository accounts = mock(AccountRepository.class);
        LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
        ReconciliationRunRepository runs = mock(ReconciliationRunRepository.class);
        ReconciliationBreakRepository breaks = mock(ReconciliationBreakRepository.class);
        when(runs.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Account good = new Account("good", "Good", "USD");
        good.credit(1_000);
        Account drifted = new Account("drifted", "Drifted", "USD");
        drifted.credit(5_000);
        when(accounts.findAll()).thenReturn(List.of(good, drifted));
        when(entries.ledgerBalances()).thenReturn(List.of(balance("good", 1_000), balance("drifted", 4_200)));

        ReconciliationRun run = new ReconciliationService(accounts, entries, runs, breaks, new SimpleMeterRegistry()).run();

        assertThat(run.getAccountsChecked()).isEqualTo(2);
        assertThat(run.getBreaksFound()).isEqualTo(1);
        ArgumentCaptor<ReconciliationBreak> saved = ArgumentCaptor.forClass(ReconciliationBreak.class);
        verify(breaks).save(saved.capture());
        assertThat(saved.getValue().getAccountId()).isEqualTo("drifted");
        assertThat(saved.getValue().getDifferenceMinor()).isEqualTo(800);
    }

    private static AccountLedgerBalance balance(String id, long amount) {
        return new AccountLedgerBalance() {
            public String getAccountId() { return id; }
            public Long getBalance() { return amount; }
        };
    }
}
