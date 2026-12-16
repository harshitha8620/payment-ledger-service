package com.harshitha.ledger.repo;

import com.harshitha.ledger.domain.DeadLetter;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeadLetterRepository extends JpaRepository<DeadLetter, Long> {
    List<DeadLetter> findByReplayedAtIsNullOrderByIdAsc();
}
