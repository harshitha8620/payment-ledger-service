package com.harshitha.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.harshitha.ledger.domain.OutboxEvent;
import com.harshitha.ledger.domain.Payment;
import com.harshitha.ledger.kafka.Topics;
import com.harshitha.ledger.repo.OutboxEventRepository;
import com.harshitha.ledger.repo.PaymentRepository;
import com.harshitha.ledger.service.IdempotencyConflictException;
import com.harshitha.ledger.service.PaymentService;
import com.harshitha.ledger.service.PaymentService.PaymentCommand;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class PaymentServiceTest {

    private PaymentRepository payments;
    private OutboxEventRepository outbox;
    private PaymentService service;

    private final PaymentCommand command = new PaymentCommand("acct-a", "acct-b", 2_500, "USD");

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        outbox = mock(OutboxEventRepository.class);
        service = new PaymentService(payments, outbox, new ObjectMapper());
        when(payments.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void newKeyCreatesPaymentAndOutboxEventKeyedByPayer() {
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());

        PaymentService.SubmitResult result = service.submit("key-1", command);

        assertThat(result.replayed()).isFalse();
        ArgumentCaptor<OutboxEvent> event = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outbox).save(event.capture());
        assertThat(event.getValue().getTopic()).isEqualTo(Topics.PAYMENTS);
        assertThat(event.getValue().getMessageKey()).isEqualTo("acct-a");
        assertThat(event.getValue().getPayload()).contains("\"amountMinor\":2500");
    }

    @Test
    void retryWithSameKeyAndBodyReturnsOriginalWithoutNewEvent() {
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        Payment original = service.submit("key-1", command).payment();
        reset(outbox);
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.of(original));

        PaymentService.SubmitResult retry = service.submit("key-1", command);

        assertThat(retry.replayed()).isTrue();
        assertThat(retry.payment().getId()).isEqualTo(original.getId());
        verifyNoInteractions(outbox);
    }

    @Test
    void sameKeyWithDifferentBodyIsRejected() {
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        Payment original = service.submit("key-1", command).payment();
        when(payments.findByIdempotencyKey("key-1")).thenReturn(Optional.of(original));

        assertThatThrownBy(() -> service.submit("key-1", new PaymentCommand("acct-a", "acct-b", 9_999, "USD")))
                .isInstanceOf(IdempotencyConflictException.class);
    }
}
