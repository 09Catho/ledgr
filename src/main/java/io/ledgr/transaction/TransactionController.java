package io.ledgr.transaction;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Transaction postTransaction(@RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey,
                                       @Valid @RequestBody PostTransactionRequest request) {
        return transactionService.postTransaction(
                idempotencyKey,
                request.description(),
                request.effectiveDate() != null ? request.effectiveDate() : LocalDate.now(),
                request.entries(),
                request.metadata()
        );
    }

    @GetMapping("/{id}")
    public Transaction getTransaction(@PathVariable UUID id) {
        return transactionService.getTransaction(id);
    }

    @GetMapping
    public Page<Transaction> getTransactions(Pageable pageable) {
        return transactionService.getTransactions(pageable);
    }

    @PostMapping("/{id}/reverse")
    @ResponseStatus(HttpStatus.CREATED)
    public Transaction reverseTransaction(@PathVariable UUID id,
                                          @RequestHeader("Idempotency-Key") @NotBlank String idempotencyKey) {
        return transactionService.reverseTransaction(id, idempotencyKey);
    }

    public record PostTransactionRequest(
            @NotBlank String description,
            LocalDate effectiveDate,
            @NotEmpty List<TransactionService.TransactionEntryRequest> entries,
            Map<String, Object> metadata
    ) {}
}