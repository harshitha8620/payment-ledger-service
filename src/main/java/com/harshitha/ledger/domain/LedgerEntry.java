package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Immutable double-entry line. Every posted payment writes exactly one DEBIT and one CREDIT. */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Null for opening-balance entries. */
    @Column(name = "payment_id")
    private UUID paymentId;

    @Column(name = "account_id", nullable = false)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EntryDirection direction;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false)
    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected LedgerEntry() {}

    public LedgerEntry(UUID paymentId, String accountId, EntryDirection direction, long amountMinor, String description) {
        this.paymentId = paymentId;
        this.accountId = accountId;
        this.direction = direction;
        this.amountMinor = amountMinor;
        this.description = description;
    }

    public Long getId() { return id; }
    public UUID getPaymentId() { return paymentId; }
    public String getAccountId() { return accountId; }
    public EntryDirection getDirection() { return direction; }
    public long getAmountMinor() { return amountMinor; }
    public String getDescription() { return description; }
    public Instant getCreatedAt() { return createdAt; }
}
