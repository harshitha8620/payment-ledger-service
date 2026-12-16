package com.harshitha.ledger.repo;

import com.harshitha.ledger.domain.ReconciliationBreak;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationBreakRepository extends JpaRepository<ReconciliationBreak, Long> {
    List<ReconciliationBreak> findByRunId(Long runId);
}
