package io.ledgr.balance;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import io.ledgr.transaction.TransactionService;
import io.ledgr.transaction.Transaction;

@RestController
@RequestMapping("/api/v1/accounts/{accountId}")
public class BalanceController {

    private final BalanceService balanceService;
    private final TransactionService transactionService;

    public BalanceController(BalanceService balanceService, TransactionService transactionService) {
        this.balanceService = balanceService;
        this.transactionService = transactionService;
    }

    @GetMapping("/balance")
    public BalanceResponse getBalance(
            @PathVariable UUID accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate at) {

        LocalDate effectiveDate = at != null ? at : LocalDate.now();
        BigDecimal balance = balanceService.getPointInTimeBalance(accountId, effectiveDate);
        return new BalanceResponse(accountId, balance, effectiveDate);
    }

    @GetMapping("/ledger")
    public Page<Transaction> getAccountLedger(@PathVariable UUID accountId, Pageable pageable) {
        return transactionService.getAccountLedger(accountId, pageable);
    }

    public record BalanceResponse(UUID accountId, BigDecimal balance, LocalDate effectiveDate) {}
}