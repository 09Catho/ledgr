package io.ledgr.integration;

import io.ledgr.AbstractIntegrationTest;
import io.ledgr.account.AccountController;
import io.ledgr.account.AccountType;
import io.ledgr.balance.BalanceController;
import io.ledgr.transaction.TransactionController;
import io.ledgr.transaction.TransactionEntry;
import io.ledgr.transaction.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public class LedgrIntegrationTest extends AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void completeLedgerFlow() {
        String baseUrl = "http://localhost:" + port + "/api/v1";

        // 1. Create Assets Account
        AccountController.CreateAccountRequest createAssetReq = new AccountController.CreateAccountRequest(
                "Corporate Cash", AccountType.ASSET, "USD", null, null);
        ResponseEntity<Map> assetResp = restTemplate.postForEntity(baseUrl + "/accounts", createAssetReq, Map.class);
        assertEquals(HttpStatus.CREATED, assetResp.getStatusCode());
        UUID assetId = UUID.fromString((String) assetResp.getBody().get("id"));

        // 2. Create Revenue Account
        AccountController.CreateAccountRequest createRevReq = new AccountController.CreateAccountRequest(
                "Product Sales", AccountType.REVENUE, "USD", null, null);
        ResponseEntity<Map> revResp = restTemplate.postForEntity(baseUrl + "/accounts", createRevReq, Map.class);
        assertEquals(HttpStatus.CREATED, revResp.getStatusCode());
        UUID revId = UUID.fromString((String) revResp.getBody().get("id"));

        // 3. Post Transaction
        TransactionController.PostTransactionRequest postTxReq = new TransactionController.PostTransactionRequest(
                "Initial client payment",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(assetId, TransactionEntry.Direction.DEBIT, new BigDecimal("5000.00"), "USD"),
                        new TransactionService.TransactionEntryRequest(revId, TransactionEntry.Direction.CREDIT, new BigDecimal("5000.00"), "USD")
                ),
                null
        );

        HttpHeaders headers = new HttpHeaders();
        headers.set("Idempotency-Key", UUID.randomUUID().toString());
        HttpEntity<TransactionController.PostTransactionRequest> txEntity = new HttpEntity<>(postTxReq, headers);

        ResponseEntity<Map> txResp = restTemplate.exchange(baseUrl + "/transactions", HttpMethod.POST, txEntity, Map.class);
        assertEquals(HttpStatus.CREATED, txResp.getStatusCode());
        assertNotNull(txResp.getBody().get("id"));

        // 4. Check Balance
        ResponseEntity<BalanceController.BalanceResponse> balResp = restTemplate.getForEntity(
                baseUrl + "/accounts/" + assetId + "/balance", BalanceController.BalanceResponse.class);
        assertEquals(HttpStatus.OK, balResp.getStatusCode());
        assertEquals(0, new BigDecimal("5000.00").compareTo(balResp.getBody().balance()));
    }
}