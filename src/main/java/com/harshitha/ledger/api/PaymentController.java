package com.harshitha.ledger.api;

import com.harshitha.ledger.api.Dtos.CreatePaymentRequest;
import com.harshitha.ledger.api.Dtos.PaymentResponse;
import com.harshitha.ledger.service.PaymentService;
import com.harshitha.ledger.service.PaymentService.PaymentCommand;
import com.harshitha.ledger.service.PaymentService.SubmitResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@Validated
public class PaymentController {

    private final PaymentService payments;

    public PaymentController(PaymentService payments) {
        this.payments = payments;
    }

    /**
     * 202 Accepted for a new payment (posting happens asynchronously via Kafka).
     * 200 OK with the original payment when the same Idempotency-Key is retried.
     */
    @PostMapping
    public ResponseEntity<PaymentResponse> create(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody CreatePaymentRequest request) {
        if (request.payerAccountId().equals(request.payeeAccountId())) {
            throw new IllegalArgumentException("Payer and payee must be different accounts");
        }
        SubmitResult result = payments.submit(idempotencyKey, new PaymentCommand(
                request.payerAccountId(), request.payeeAccountId(), request.amountMinor(), request.currency()));
        return ResponseEntity.status(result.replayed() ? HttpStatus.OK : HttpStatus.ACCEPTED)
                .header("Idempotent-Replayed", String.valueOf(result.replayed()))
                .body(PaymentResponse.from(result.payment()));
    }

    @GetMapping("/{id}")
    public PaymentResponse get(@PathVariable UUID id) {
        return PaymentResponse.from(payments.get(id));
    }
}
