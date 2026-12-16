package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
public class Payment {

    @Id
    private UUID id;

    /** Client-supplied key; a retried request with the same key never creates a second payment. */
    @Column(name = "idempotency_key", nullable = false, unique = true)
    private String idempotencyKey;

    /** SHA-256 of the request body, used to detect a key reused with a different payload. */
    @Column(name = "request_hash", nullable = false)
    private String requestHash;

    @Column(name = "payer_account_id", nullable = false)
    private String payerAccountId;

    @Column(name = "payee_account_id", nullable = false)
    private String payeeAccountId;

    @Column(name = "amount_minor", nullable = false)
    private long amountMinor;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status = PaymentStatus.RECEIVED;

    @Column(name = "reject_reason")
    private String rejectReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Payment() {}

    public Payment(UUID id, String idempotencyKey, String requestHash, String payerAccountId,
                   String payeeAccountId, long amountMinor, String currency) {
        this.id = id;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.payerAccountId = payerAccountId;
        this.payeeAccountId = payeeAccountId;
        this.amountMinor = amountMinor;
        this.currency = currency;
    }

    public void markPosted() { status = PaymentStatus.POSTED; updatedAt = Instant.now(); }
    public void reject(String reason) { status = PaymentStatus.REJECTED; rejectReason = reason; updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestHash() { return requestHash; }
    public String getPayerAccountId() { return payerAccountId; }
    public String getPayeeAccountId() { return payeeAccountId; }
    public long getAmountMinor() { return amountMinor; }
    public String getCurrency() { return currency; }
    public PaymentStatus getStatus() { return status; }
    public String getRejectReason() { return rejectReason; }
    public Instant getCreatedAt() { return createdAt; }
}
