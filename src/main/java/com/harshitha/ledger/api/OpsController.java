package com.harshitha.ledger.api;

import com.harshitha.ledger.api.Dtos.DeadLetterResponse;
import com.harshitha.ledger.api.Dtos.ReconciliationResponse;
import com.harshitha.ledger.domain.ReconciliationRun;
import com.harshitha.ledger.service.DeadLetterService;
import com.harshitha.ledger.service.ReconciliationService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/** Operational endpoints: reconciliation and dead-letter inspection/replay. */
@RestController
@RequestMapping("/api/v1/ops")
public class OpsController {

    private final ReconciliationService reconciliation;
    private final DeadLetterService deadLetters;

    public OpsController(ReconciliationService reconciliation, DeadLetterService deadLetters) {
        this.reconciliation = reconciliation;
        this.deadLetters = deadLetters;
    }

    @PostMapping("/reconciliation/run")
    public ReconciliationResponse runReconciliation() {
        ReconciliationRun run = reconciliation.run();
        return ReconciliationResponse.from(run, reconciliation.breaksFor(run.getId()));
    }

    @GetMapping("/reconciliation/latest")
    public ReconciliationResponse latestReconciliation() {
        ReconciliationRun run = reconciliation.latest();
        return ReconciliationResponse.from(run, reconciliation.breaksFor(run.getId()));
    }

    @GetMapping("/dead-letters")
    public List<DeadLetterResponse> deadLetters() {
        return deadLetters.pending().stream().map(DeadLetterResponse::from).toList();
    }

    @PostMapping("/dead-letters/{id}/replay")
    public DeadLetterResponse replay(@PathVariable Long id) throws Exception {
        return DeadLetterResponse.from(deadLetters.replay(id));
    }
}
