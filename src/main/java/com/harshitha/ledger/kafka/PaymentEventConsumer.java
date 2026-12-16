package com.harshitha.ledger.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.harshitha.ledger.service.LedgerPostingService;
import com.harshitha.ledger.service.NonRetryableEventException;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventConsumer {

    private final LedgerPostingService posting;
    private final ObjectMapper objectMapper;

    public PaymentEventConsumer(LedgerPostingService posting, ObjectMapper objectMapper) {
        this.posting = posting;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = Topics.PAYMENTS, groupId = "ledger-posting")
    public void onPayment(ConsumerRecord<String, String> record) {
        PaymentEvent event;
        try {
            event = objectMapper.readValue(record.value(), PaymentEvent.class);
        } catch (JsonProcessingException e) {
            throw new NonRetryableEventException("Malformed payment event at offset " + record.offset(), e);
        }
        posting.post(event);
    }
}
