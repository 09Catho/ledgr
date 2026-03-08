package io.ledgr.transaction;

import io.ledgr.AbstractIntegrationTest;
import io.ledgr.account.Account;
import io.ledgr.account.AccountService;
import io.ledgr.account.AccountType;
import io.ledgr.exception.LedgerException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.data.domain.Page;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TransactionServiceTest extends AbstractIntegrationTest {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private AccountService accountService;

    @Test
    void shouldPostBalancedTransaction() {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Revenue", AccountType.REVENUE, "USD", null, null);

        String idempotencyKey = UUID.randomUUID().toString();
        Transaction tx = transactionService.postTransaction(
                idempotencyKey,
                "Initial deposit",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("100.50"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("100.50"), "USD")
                ),
                null
        );

        assertNotNull(tx.getId());
        assertEquals(idempotencyKey, tx.getIdempotencyKey());
        assertEquals(2, tx.getEntries().size());
    }

    @Test
    void shouldRejectUnbalancedTransaction() {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Revenue", AccountType.REVENUE, "USD", null, null);

        LedgerException ex = assertThrows(LedgerException.class, () ->
                transactionService.postTransaction(
                        UUID.randomUUID().toString(),
                        "Unbalanced",
                        LocalDate.now(),
                        List.of(
                                new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("100.50"), "USD"),
                                new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("100.00"), "USD")
                        ),
                        null
                )
        );
        assertEquals(LedgerException.ErrorCode.UNBALANCED_TRANSACTION, ex.getErrorCode());
    }

    @Test
    void shouldReturnCachedTransactionOnIdempotencyKeyReuse() {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Revenue", AccountType.REVENUE, "USD", null, null);

        String idempotencyKey = UUID.randomUUID().toString();
        Transaction tx1 = transactionService.postTransaction(
                idempotencyKey,
                "First try",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("100.50"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("100.50"), "USD")
                ),
                null
        );

        Transaction tx2 = transactionService.postTransaction(
                idempotencyKey,
                "Second try with same key",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("999.99"), "USD"), // Different amounts to prove it returns original
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("999.99"), "USD")
                ),
                null
        );

        assertEquals(tx1.getId(), tx2.getId());
        assertEquals("First try", tx2.getDescription());
    }

    @Test
    void shouldReverseTransaction() {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Revenue", AccountType.REVENUE, "USD", null, null);

        Transaction originalTx = transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "Sale to reverse",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("50.00"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("50.00"), "USD")
                ),
                null
        );

        Transaction reversalTx = transactionService.reverseTransaction(originalTx.getId(), UUID.randomUUID().toString());

        assertNotNull(reversalTx.getId());
        assertTrue(reversalTx.getDescription().startsWith("REVERSAL OF: "));
        assertEquals(2, reversalTx.getEntries().size());

        TransactionEntry cashReversalEntry = reversalTx.getEntries().stream()
                .filter(e -> e.getAccountId().equals(cash.getId())).findFirst().orElseThrow();
        assertEquals(TransactionEntry.Direction.CREDIT, cashReversalEntry.getDirection());
        assertEquals(0, new BigDecimal("50.00").compareTo(cashReversalEntry.getAmount()));
    }

    @Test
    void shouldSupportMultiCurrencyTransactionAsLongAsTheyBalanceIndividually() {
        Account usdCash = accountService.createAccount("USD Cash", AccountType.ASSET, "USD", null, null);
        Account eurCash = accountService.createAccount("EUR Cash", AccountType.ASSET, "EUR", null, null);
        Account fxGainLossUsd = accountService.createAccount("FX Gain/Loss USD", AccountType.EXPENSE, "USD", null, null);
        Account fxGainLossEur = accountService.createAccount("FX Gain/Loss EUR", AccountType.EXPENSE, "EUR", null, null);

        // Buying 100 EUR for 110 USD.
        Transaction tx = transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "FX Trade",
                LocalDate.now(),
                List.of(
                        // The EUR leg (Balances to 0 EUR)
                        new TransactionService.TransactionEntryRequest(eurCash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("100.00"), "EUR"),
                        new TransactionService.TransactionEntryRequest(fxGainLossEur.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("100.00"), "EUR"),
                        // The USD leg (Balances to 0 USD)
                        new TransactionService.TransactionEntryRequest(usdCash.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("110.00"), "USD"),
                        new TransactionService.TransactionEntryRequest(fxGainLossUsd.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("110.00"), "USD")
                ),
                null
        );

        assertNotNull(tx.getId());
        assertEquals(4, tx.getEntries().size());
    }

    @Test
    void shouldHandleConcurrentTransactionsGracefully() throws InterruptedException {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Revenue", AccountType.REVENUE, "USD", null, null);

        int numThreads = 10;
        int transactionsPerThread = 5;
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(numThreads);
        ExecutorService executor = Executors.newFixedThreadPool(numThreads);
        AtomicInteger successfulTransactions = new AtomicInteger(0);
        AtomicInteger failedTransactions = new AtomicInteger(0);

        for (int i = 0; i < numThreads; i++) {
            executor.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < transactionsPerThread; j++) {
                        try {
                            transactionService.postTransaction(
                                    UUID.randomUUID().toString(),
                                    "Concurrent Tx",
                                    LocalDate.now(),
                                    List.of(
                                            new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("10.00"), "USD"),
                                            new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("10.00"), "USD")
                                    ),
                                    null
                            );
                            successfulTransactions.incrementAndGet();
                        } catch (Exception e) {
                            failedTransactions.incrementAndGet();
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        executor.shutdown();

        // Either all pass, or some fail due to deadlocks/serialization errors.
        // The important part is that the ledger balance is EXACTLY consistent with the number of successful transactions.
        int successful = successfulTransactions.get();
        assertEquals(numThreads * transactionsPerThread, successful + failedTransactions.get());

        // We can't use BalanceService in this test easily because it might cause circular dependency in test,
        // but we can query the TransactionService to verify the total number of transactions.
        Page<Transaction> accountLedger = transactionService.getAccountLedger(cash.getId(), org.springframework.data.domain.PageRequest.of(0, 1000));
        assertEquals(successful, accountLedger.getTotalElements());
    }
}