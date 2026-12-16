package com.harshitha.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import com.harshitha.ledger.service.AccountService;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class AccountServiceTest {

    @Test
    void accountRowIsWrittenBeforeOpeningBalanceEntry() {
        AccountRepository accounts = mock(AccountRepository.class);
        LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
        when(accounts.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        Account account = new AccountService(accounts, entries).open("guest-1", "Guest", "USD", 10_000);

        assertThat(account.getBalanceMinor()).isEqualTo(10_000);
        InOrder order = inOrder(accounts, entries);
        order.verify(accounts).saveAndFlush(any());
        order.verify(entries).save(any());
    }
}
