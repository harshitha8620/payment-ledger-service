package com.harshitha.ledger.service;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.ReconciliationBreak;
import com.harshitha.ledger.domain.ReconciliationRun;
import com.harshitha.ledger.repo.AccountRepository;
import com.harshitha.ledger.repo.LedgerEntryRepository;
import com.harshitha.ledger.repo.ReconciliationBreakRepository;
import com.harshitha.ledger.repo.ReconciliationRunRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Compares every account's cached balance with the balance rebuilt from its ledger entries.
 * Any difference is a "break" that finance needs to look at before close.
 */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final AccountRepository accounts;
    private final LedgerEntryRepository entries;
    private final ReconciliationRunRepository runs;
    private final ReconciliationBreakRepository breaks;
    private final AtomicInteger lastBreaks = new AtomicInteger();

    public ReconciliationService(AccountRepository accounts, LedgerEntryRepository entries,
                                 ReconciliationRunRepository runs, ReconciliationBreakRepository breaks,
                                 MeterRegistry meters) {
        this.accounts = accounts;
        this.entries = entries;
        this.runs = runs;
        this.breaks = breaks;
        meters.gauge("ledger.reconciliation.breaks", lastBreaks);
    }

    @Scheduled(cron = "${ledger.reconciliation.cron:0 0 2 * * *}")
    public void scheduledRun() {
        run();
    }

    @Transactional
    public ReconciliationRun run() {
        ReconciliationRun run = runs.save(new ReconciliationRun());

        Map<String, Long> ledger = entries.ledgerBalances().stream()
                .collect(Collectors.toMap(LedgerEntryRepository.AccountLedgerBalance::getAccountId,
                        b -> b.getBalance() == null ? 0L : b.getBalance()));

        List<Account> all = accounts.findAll();
        int found = 0;
        for (Account account : all) {
            long ledgerBalance = ledger.getOrDefault(account.getId(), 0L);
            if (ledgerBalance != account.getBalanceMinor()) {
                breaks.save(new ReconciliationBreak(run.getId(), account.getId(), account.getBalanceMinor(), ledgerBalance));
                found++;
            }
        }
        run.finish(all.size(), found);
        lastBreaks.set(found);
        log.info("Reconciliation run {} checked {} accounts, {} breaks", run.getId(), all.size(), found);
        return run;
    }

    @Transactional(readOnly = true)
    public ReconciliationRun latest() {
        return runs.findTopByOrderByIdDesc().orElseThrow(() -> new NotFoundException("No reconciliation runs yet"));
    }

    @Transactional(readOnly = true)
    public List<ReconciliationBreak> breaksFor(Long runId) {
        return breaks.findByRunId(runId);
    }
}
