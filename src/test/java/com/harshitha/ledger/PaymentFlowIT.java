package com.harshitha.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.harshitha.ledger.api.Dtos.AccountResponse;
import com.harshitha.ledger.api.Dtos.PaymentResponse;
import com.harshitha.ledger.api.Dtos.ReconciliationResponse;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

/** End-to-end: HTTP -> Postgres + outbox -> Kafka -> ledger posting -> reconciliation. Needs Docker. */
@Tag("integration")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "ledger.outbox.poll-ms=100")
class PaymentFlowIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    @ServiceConnection
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @Autowired
    TestRestTemplate http;

    @Test
    void paymentIsPostedExactlyOnceEvenWhenClientRetries() {
        assertThat(http.postForEntity("/api/v1/accounts",
                Map.of("id", "guest-1", "name", "Guest", "currency", "USD", "openingBalanceMinor", 10_000), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(http.postForEntity("/api/v1/accounts",
                Map.of("id", "spa", "name", "Onboard Spa", "currency", "USD", "openingBalanceMinor", 0), Map.class)
                .getStatusCode()).isEqualTo(HttpStatus.CREATED);

        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", "order-123");
        HttpEntity<Map<String, Object>> request = new HttpEntity<>(Map.of(
                "payerAccountId", "guest-1", "payeeAccountId", "spa", "amountMinor", 2_500, "currency", "USD"), headers);

        ResponseEntity<PaymentResponse> first = http.postForEntity("/api/v1/payments", request, PaymentResponse.class);
        ResponseEntity<PaymentResponse> retry = http.postForEntity("/api/v1/payments", request, PaymentResponse.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(retry.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(retry.getBody().id()).isEqualTo(first.getBody().id());

        await().atMost(Duration.ofSeconds(45)).untilAsserted(() ->
                assertThat(http.getForObject("/api/v1/payments/" + first.getBody().id(), PaymentResponse.class).status())
                        .isEqualTo("POSTED"));

        assertThat(http.getForObject("/api/v1/accounts/guest-1", AccountResponse.class).balanceMinor()).isEqualTo(7_500);
        assertThat(http.getForObject("/api/v1/accounts/spa", AccountResponse.class).balanceMinor()).isEqualTo(2_500);

        ReconciliationResponse recon = http.postForObject("/api/v1/ops/reconciliation/run", null, ReconciliationResponse.class);
        assertThat(recon.breaksFound()).isZero();
    }
}
