package com.harshitha.ledger.service;

import com.harshitha.ledger.domain.DeadLetter;
import com.harshitha.ledger.repo.DeadLetterRepository;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeadLetterService {

    private final DeadLetterRepository deadLetters;
    private final KafkaTemplate<String, String> kafka;

    public DeadLetterService(DeadLetterRepository deadLetters, KafkaTemplate<String, String> kafka) {
        this.deadLetters = deadLetters;
        this.kafka = kafka;
    }

    @Transactional
    public DeadLetter record(String originalTopic, String key, String payload, String error) {
        return deadLetters.save(new DeadLetter(originalTopic, key, payload, error));
    }

    @Transactional(readOnly = true)
    public List<DeadLetter> pending() {
        return deadLetters.findByReplayedAtIsNullOrderByIdAsc();
    }

    /** Re-publishes a dead letter to its original topic after the underlying problem is fixed. */
    @Transactional
    public DeadLetter replay(Long id) throws Exception {
        DeadLetter letter = deadLetters.findById(id)
                .orElseThrow(() -> new NotFoundException("Dead letter " + id + " not found"));
        if (letter.getReplayedAt() != null) {
            throw new IllegalStateException("Dead letter " + id + " was already replayed");
        }
        kafka.send(letter.getOriginalTopic(), letter.getMessageKey(), letter.getPayload()).get(5, TimeUnit.SECONDS);
        letter.markReplayed();
        return letter;
    }
}
