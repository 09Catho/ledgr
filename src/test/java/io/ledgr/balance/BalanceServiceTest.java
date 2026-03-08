package io.ledgr.balance;

import io.ledgr.AbstractIntegrationTest;
import io.ledgr.account.Account;
import io.ledgr.account.AccountService;
import io.ledgr.account.AccountType;
import io.ledgr.transaction.TransactionEntry;
import io.ledgr.transaction.TransactionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class BalanceServiceTest extends AbstractIntegrationTest {

    @Autowired
    private BalanceService balanceService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private TransactionService transactionService;

    @Test
    void shouldCalculateBalance() {
        Account cash = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Sales", AccountType.REVENUE, "USD", null, null);

        // Transaction 1: $1000 cash from sales
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "Initial Sales",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("1000.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("1000.0000"), "USD")
                ),
                null
        );

        // Transaction 2: $200 more cash from sales
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "More Sales",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("200.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("200.0000"), "USD")
                ),
                null
        );

        BigDecimal cashBalance = balanceService.getBalance(cash.getId());
        BigDecimal revenueBalance = balanceService.getBalance(revenue.getId());

        assertEquals(0, new BigDecimal("1200.0000").compareTo(cashBalance));
        assertEquals(0, new BigDecimal("1200.0000").compareTo(revenueBalance));
    }

    @Test
    void shouldCalculatePointInTimeBalance() {
        Account cash = accountService.createAccount("Cash PIT", AccountType.ASSET, "USD", null, null);
        Account revenue = accountService.createAccount("Sales PIT", AccountType.REVENUE, "USD", null, null);

        LocalDate yesterday = LocalDate.now().minusDays(1);
        LocalDate today = LocalDate.now();

        // Transaction 1: yesterday $1000
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "Yesterday Sales",
                yesterday,
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("1000.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("1000.0000"), "USD")
                ),
                null
        );

        // Transaction 2: today $200
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "Today Sales",
                today,
                List.of(
                        new TransactionService.TransactionEntryRequest(cash.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("200.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("200.0000"), "USD")
                ),
                null
        );

        BigDecimal balanceYesterday = balanceService.getPointInTimeBalance(cash.getId(), yesterday);
        BigDecimal balanceToday = balanceService.getPointInTimeBalance(cash.getId(), today);

        assertEquals(0, new BigDecimal("1000.0000").compareTo(balanceYesterday));
        assertEquals(0, new BigDecimal("1200.0000").compareTo(balanceToday));
    }

    @Test
    void shouldCalculateAggregateBalance() {
        Account parent = accountService.createAccount("Parent Asset", AccountType.ASSET, "USD", null, null);
        Account child1 = accountService.createAccount("Child 1 Asset", AccountType.ASSET, "USD", parent.getId(), null);
        Account child2 = accountService.createAccount("Child 2 Asset", AccountType.ASSET, "USD", parent.getId(), null);
        Account revenue = accountService.createAccount("Revenue Agg", AccountType.REVENUE, "USD", null, null);

        // Deposit $500 in child 1
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "To child 1",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(child1.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("500.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("500.0000"), "USD")
                ),
                null
        );

        // Deposit $300 in child 2
        transactionService.postTransaction(
                UUID.randomUUID().toString(),
                "To child 2",
                LocalDate.now(),
                List.of(
                        new TransactionService.TransactionEntryRequest(child2.getId(), TransactionEntry.Direction.DEBIT, new BigDecimal("300.0000"), "USD"),
                        new TransactionService.TransactionEntryRequest(revenue.getId(), TransactionEntry.Direction.CREDIT, new BigDecimal("300.0000"), "USD")
                ),
                null
        );

        BigDecimal aggBalance = balanceService.getAggregateBalance(parent.getId(), LocalDate.now());
        assertEquals(0, new BigDecimal("800.0000").compareTo(aggBalance));
        assertEquals(0, new BigDecimal("500.0000").compareTo(balanceService.getBalance(child1.getId())));
        assertEquals(0, new BigDecimal("300.0000").compareTo(balanceService.getBalance(child2.getId())));
    }
}