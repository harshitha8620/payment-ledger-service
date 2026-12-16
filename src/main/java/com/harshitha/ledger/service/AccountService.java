package com.harshitha.ledger.service;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.EntryDirection;
import com.harshitha.ledger.domain.LedgerEntry;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;

    public AccountService(AccountRepository accounts, LedgerEntryRepository entries) {
        this.accounts = accounts;
        this.entries = entries;
    }

    /** Opening balances are recorded as a ledger entry too, so reconciliation always balances. */
    @Transactional
    public Account open(String id, String name, String currency, long openingBalanceMinor) {
        if (accounts.existsById(id)) {
            throw new IllegalArgumentException("Account " + id + " already exists");
        }
        Account account = new Account(id, name, currency);
        if (openingBalanceMinor > 0) {
            account.credit(openingBalanceMinor);
        }
        // Insert the account row first: ledger_entries.account_id has a foreign key to accounts.
        accounts.saveAndFlush(account);
        if (openingBalanceMinor > 0) {
            entries.save(new LedgerEntry(null, id, EntryDirection.CREDIT, openingBalanceMinor, "Opening balance"));
        }
        return account;
    }

    @Transactional(readOnly = true)
    public Account get(String id) {
        return accounts.findById(id).orElseThrow(() -> new NotFoundException("Account " + id + " not found"));
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> entries(String id) {
        get(id);
        return entries.findByAccountIdOrderByIdDesc(id);
    }
}
