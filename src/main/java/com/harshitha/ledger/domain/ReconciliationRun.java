package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "reconciliation_runs")
public class ReconciliationRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt = Instant.now();

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "accounts_checked", nullable = false)
    private int accountsChecked;

    @Column(name = "breaks_found", nullable = false)
    private int breaksFound;

    public void finish(int accountsChecked, int breaksFound) {
        this.accountsChecked = accountsChecked;
        this.breaksFound = breaksFound;
        this.finishedAt = Instant.now();
    }

    public Long getId() { return id; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public int getAccountsChecked() { return accountsChecked; }
    public int getBreaksFound() { return breaksFound; }
}
