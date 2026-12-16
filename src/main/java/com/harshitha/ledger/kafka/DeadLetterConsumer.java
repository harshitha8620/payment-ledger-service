package com.harshitha.ledger.kafka;

import com.harshitha.ledger.service.DeadLetterService;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.stereotype.Component;

/** Stores dead-lettered events so ops can inspect and replay them through the admin API. */
@Component
public class DeadLetterConsumer {

    private final DeadLetterService deadLetters;

    public DeadLetterConsumer(DeadLetterService deadLetters) {
        this.deadLetters = deadLetters;
    }

    @KafkaListener(topics = Topics.PAYMENTS_DLT, groupId = "ledger-dlt")
    public void onDeadLetter(ConsumerRecord<String, String> record) {
        Header error = record.headers().lastHeader(KafkaHeaders.DLT_EXCEPTION_MESSAGE);
        String message = error == null ? "unknown" : new String(error.value(), StandardCharsets.UTF_8);
        deadLetters.record(Topics.PAYMENTS, record.key(), record.value(), message);
    }
}
