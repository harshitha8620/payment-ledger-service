package com.harshitha.ledger.repo;

import com.harshitha.ledger.domain.LedgerEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    List<LedgerEntry> findByAccountIdOrderByIdDesc(String accountId);

    /** Ledger-derived balance per account: credits minus debits. */
    @Query("""
           select e.accountId as accountId,
                  sum(case when e.direction = com.harshitha.ledger.domain.EntryDirection.CREDIT
                           then e.amountMinor else -e.amountMinor end) as balance
           from LedgerEntry e group by e.accountId
           """)
    List<AccountLedgerBalance> ledgerBalances();

    interface AccountLedgerBalance {
        String getAccountId();
        Long getBalance();
    }
}
