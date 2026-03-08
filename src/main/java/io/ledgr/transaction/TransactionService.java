package io.ledgr.transaction;

import io.ledgr.account.Account;
import io.ledgr.account.AccountRepository;
import io.ledgr.audit.AuditEvent;
import io.ledgr.audit.AuditRepository;
import io.ledgr.exception.LedgerException;
import io.ledgr.idempotency.IdempotencyService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;
    private final AuditRepository auditRepository;
    private final IdempotencyService idempotencyService;

    public TransactionService(TransactionRepository transactionRepository,
                              AccountRepository accountRepository,
                              AuditRepository auditRepository,
                              IdempotencyService idempotencyService) {
        this.transactionRepository = transactionRepository;
        this.accountRepository = accountRepository;
        this.auditRepository = auditRepository;
        this.idempotencyService = idempotencyService;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Transaction postTransaction(String idempotencyKey, String description, LocalDate effectiveDate, List<TransactionEntryRequest> entryRequests, Map<String, Object> metadata) {

        // 1. Check Idempotency (Synchronous handling for simplicity, robust impl should handle locks better)
        Object cachedResult = idempotencyService.getResult(idempotencyKey);
        if (cachedResult != null) {
            // Re-fetch transaction from DB to return complete object as it might be serialized as ID only in cache
            UUID txId = UUID.fromString(cachedResult.toString());
            return getTransaction(txId);
        }

        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }

        if (entryRequests == null || entryRequests.size() < 2) {
            throw new LedgerException(LedgerException.ErrorCode.INVALID_TRANSACTION, "Transaction must have at least 2 entries.");
        }

        // 2. Validate Currencies and Balances
        Map<String, BigDecimal> currencyBalances = new HashMap<>();

        for (TransactionEntryRequest req : entryRequests) {
            Account account = accountRepository.findById(req.accountId())
                    .orElseThrow(() -> new LedgerException(LedgerException.ErrorCode.ACCOUNT_NOT_FOUND, "Account not found: " + req.accountId()));

            if (!account.getCurrency().equals(req.currency())) {
                throw new LedgerException(LedgerException.ErrorCode.INVALID_ACCOUNT_CURRENCY, "Entry currency " + req.currency() + " does not match account currency " + account.getCurrency());
            }

            BigDecimal netImpact = req.direction() == TransactionEntry.Direction.DEBIT ? req.amount() : req.amount().negate();
            currencyBalances.merge(req.currency(), netImpact, BigDecimal::add);
        }

        // Check if all currency buckets sum to zero
        for (Map.Entry<String, BigDecimal> balanceEntry : currencyBalances.entrySet()) {
            if (balanceEntry.getValue().compareTo(BigDecimal.ZERO) != 0) {
                throw new LedgerException(LedgerException.ErrorCode.UNBALANCED_TRANSACTION, "Transaction is unbalanced for currency: " + balanceEntry.getKey());
            }
        }

        // 3. Create Transaction
        UUID txId = UUID.randomUUID();
        Transaction transaction = new Transaction(txId, idempotencyKey, description, effectiveDate, Instant.now(), metadata);

        for (TransactionEntryRequest req : entryRequests) {
            TransactionEntry entry = new TransactionEntry(
                    UUID.randomUUID(),
                    req.accountId(),
                    req.direction(),
                    req.amount(),
                    req.currency()
            );
            transaction.addEntry(entry);
        }

        Transaction savedTx = transactionRepository.save(transaction);

        // 4. Cache idempotency key
        idempotencyService.cacheResult(idempotencyKey, savedTx.getId().toString());

        // 5. Audit
        Map<String, Object> fullRequest = new HashMap<>();
        fullRequest.put("idempotencyKey", idempotencyKey);
        fullRequest.put("description", description);
        fullRequest.put("effectiveDate", effectiveDate != null ? effectiveDate.toString() : null);
        fullRequest.put("entries", entryRequests);
        fullRequest.put("metadata", metadata);

        auditRepository.save(new AuditEvent(
                UUID.randomUUID(),
                "POST_TRANSACTION",
                savedTx.getId(),
                "TRANSACTION",
                "system",
                Instant.now(),
                fullRequest
        ));

        // Also log an audit event for each account affected, so we can query by accountId easily
        for (TransactionEntryRequest req : entryRequests) {
            auditRepository.save(new AuditEvent(
                    UUID.randomUUID(),
                    "ACCOUNT_TRANSACTION_POSTED",
                    req.accountId(),
                    "ACCOUNT",
                    "system",
                    Instant.now(),
                    fullRequest
            ));
        }

        return savedTx;
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public Transaction reverseTransaction(UUID originalTransactionId, String idempotencyKey) {
        Transaction originalTx = getTransaction(originalTransactionId);

        List<TransactionEntryRequest> reversalEntries = originalTx.getEntries().stream()
                .map(e -> new TransactionEntryRequest(
                        e.getAccountId(),
                        e.getDirection().opposite(),
                        e.getAmount(),
                        e.getCurrency()
                )).collect(Collectors.toList());

        return postTransaction(
                idempotencyKey,
                "REVERSAL OF: " + originalTx.getDescription(),
                LocalDate.now(), // or original effective date? spec says new tx
                reversalEntries,
                Map.of("reverses", originalTransactionId.toString())
        );
    }

    @Transactional(readOnly = true)
    public Transaction getTransaction(UUID id) {
        return transactionRepository.findById(id)
                .orElseThrow(() -> new LedgerException(LedgerException.ErrorCode.INVALID_TRANSACTION, "Transaction not found: " + id));
    }

    @Transactional(readOnly = true)
    public Page<Transaction> getTransactions(Pageable pageable) {
        return transactionRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Page<Transaction> getAccountLedger(UUID accountId, Pageable pageable) {
        // verify account exists
        accountRepository.findById(accountId)
                .orElseThrow(() -> new LedgerException(LedgerException.ErrorCode.ACCOUNT_NOT_FOUND, "Account not found: " + accountId));
        return transactionRepository.findByAccountId(accountId, pageable);
    }

    public record TransactionEntryRequest(UUID accountId, TransactionEntry.Direction direction, BigDecimal amount, String currency) {}
}