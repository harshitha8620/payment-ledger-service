package com.harshitha.ledger.api;

import com.harshitha.ledger.domain.Account;
import com.harshitha.ledger.domain.DeadLetter;
import com.harshitha.ledger.domain.LedgerEntry;
import com.harshitha.ledger.domain.Payment;
import com.harshitha.ledger.domain.ReconciliationBreak;
import com.harshitha.ledger.domain.ReconciliationRun;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class Dtos {

    private Dtos() {}

    public record CreateAccountRequest(
            @NotBlank String id,
            @NotBlank String name,
            @Pattern(regexp = "[A-Z]{3}") String currency,
            @PositiveOrZero long openingBalanceMinor) {}

    public record AccountResponse(String id, String name, String currency, long balanceMinor) {
        static AccountResponse from(Account a) {
            return new AccountResponse(a.getId(), a.getName(), a.getCurrency(), a.getBalanceMinor());
        }
    }

    public record EntryResponse(Long id, UUID paymentId, String direction, long amountMinor, String description, Instant createdAt) {
        static EntryResponse from(LedgerEntry e) {
            return new EntryResponse(e.getId(), e.getPaymentId(), e.getDirection().name(), e.getAmountMinor(),
                    e.getDescription(), e.getCreatedAt());
        }
    }

    public record CreatePaymentRequest(
            @NotBlank String payerAccountId,
            @NotBlank String payeeAccountId,
            @Positive long amountMinor,
            @Pattern(regexp = "[A-Z]{3}") String currency) {}

    public record PaymentResponse(UUID id, String status, String payerAccountId, String payeeAccountId,
                                  long amountMinor, String currency, String rejectReason, Instant createdAt) {
        static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getStatus().name(), p.getPayerAccountId(), p.getPayeeAccountId(),
                    p.getAmountMinor(), p.getCurrency(), p.getRejectReason(), p.getCreatedAt());
        }
    }

    public record DeadLetterResponse(Long id, String messageKey, String payload, String errorMessage,
                                     Instant createdAt, Instant replayedAt) {
        static DeadLetterResponse from(DeadLetter d) {
            return new DeadLetterResponse(d.getId(), d.getMessageKey(), d.getPayload(), d.getErrorMessage(),
                    d.getCreatedAt(), d.getReplayedAt());
        }
    }

    public record BreakResponse(String accountId, long storedBalanceMinor, long ledgerBalanceMinor, long differenceMinor) {
        static BreakResponse from(ReconciliationBreak b) {
            return new BreakResponse(b.getAccountId(), b.getStoredBalanceMinor(), b.getLedgerBalanceMinor(),
                    b.getDifferenceMinor());
        }
    }

    public record ReconciliationResponse(Long runId, Instant startedAt, Instant finishedAt, int accountsChecked,
                                         int breaksFound, List<BreakResponse> breaks) {
        static ReconciliationResponse from(ReconciliationRun r, List<ReconciliationBreak> breaks) {
            return new ReconciliationResponse(r.getId(), r.getStartedAt(), r.getFinishedAt(), r.getAccountsChecked(),
                    r.getBreaksFound(), breaks.stream().map(BreakResponse::from).toList());
        }
    }
}
