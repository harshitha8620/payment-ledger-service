package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** An account whose cached balance does not match the sum of its ledger entries. */
@Entity
@Table(name = "reconciliation_breaks")
public class ReconciliationBreak {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false)
    private Long runId;

    @Column(name = "account_id", nullable = false)
    private String accountId;

    @Column(name = "stored_balance_minor", nullable = false)
    private long storedBalanceMinor;

    @Column(name = "ledger_balance_minor", nullable = false)
    private long ledgerBalanceMinor;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected ReconciliationBreak() {}

    public ReconciliationBreak(Long runId, String accountId, long storedBalanceMinor, long ledgerBalanceMinor) {
        this.runId = runId;
        this.accountId = accountId;
        this.storedBalanceMinor = storedBalanceMinor;
        this.ledgerBalanceMinor = ledgerBalanceMinor;
    }

    public Long getId() { return id; }
    public Long getRunId() { return runId; }
    public String getAccountId() { return accountId; }
    public long getStoredBalanceMinor() { return storedBalanceMinor; }
    public long getLedgerBalanceMinor() { return ledgerBalanceMinor; }
    public long getDifferenceMinor() { return storedBalanceMinor - ledgerBalanceMinor; }
}
