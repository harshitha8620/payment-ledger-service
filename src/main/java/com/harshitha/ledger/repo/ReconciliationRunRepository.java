package com.harshitha.ledger.repo;

import com.harshitha.ledger.domain.ReconciliationRun;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReconciliationRunRepository extends JpaRepository<ReconciliationRun, Long> {
    Optional<ReconciliationRun> findTopByOrderByIdDesc();
}
