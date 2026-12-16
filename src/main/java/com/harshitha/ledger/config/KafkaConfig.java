package com.harshitha.ledger.config;

import com.harshitha.ledger.kafka.Topics;
import com.harshitha.ledger.service.NonRetryableEventException;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaConfig {

    /** Partitioned by payer account id, so events for one account are processed in order. */
    @Bean
    NewTopic paymentsTopic() {
        return TopicBuilder.name(Topics.PAYMENTS).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic paymentsDltTopic() {
        return TopicBuilder.name(Topics.PAYMENTS_DLT).partitions(1).replicas(1).build();
    }

    /**
     * Transient failures (DB blip, lock timeout) retry with exponential backoff.
     * Bad data is not retried. Anything still failing goes to the DLT instead of blocking the partition.
     */
    @Bean
    DefaultErrorHandler errorHandler(KafkaTemplate<String, String> template) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(template,
                // never re-dead-letter a DLT record (returning null drops it after logging)
                (record, ex) -> Topics.PAYMENTS_DLT.equals(record.topic()) ? null : new TopicPartition(Topics.PAYMENTS_DLT, 0));
        ExponentialBackOff backOff = new ExponentialBackOff(500L, 2.0);
        backOff.setMaxElapsedTime(10_000L);
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        handler.addNotRetryableExceptions(NonRetryableEventException.class);
        return handler;
    }
}
