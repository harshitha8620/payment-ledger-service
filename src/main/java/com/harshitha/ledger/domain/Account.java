package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;

/** An account whose balance is a cached projection of its ledger entries. */
@Entity
@Table(name = "accounts")
public class Account {

    @Id
    private String id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 3)
    private String currency;

    /** Balance in minor units (cents). Always equals sum(credits) - sum(debits). */
    @Column(name = "balance_minor", nullable = false)
    private long balanceMinor;

    @Version
    private long version;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Account() {}

    public Account(String id, String name, String currency) {
        this.id = id;
        this.name = name;
        this.currency = currency;
    }

    public void credit(long amountMinor) { balanceMinor += amountMinor; }
    public void debit(long amountMinor) { balanceMinor -= amountMinor; }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCurrency() { return currency; }
    public long getBalanceMinor() { return balanceMinor; }
    public Instant getCreatedAt() { return createdAt; }
}
