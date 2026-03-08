package io.ledgr.account;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Account createAccount(@Valid @RequestBody CreateAccountRequest request) {
        return accountService.createAccount(
                request.name(),
                request.type(),
                request.currency(),
                request.parentId(),
                request.metadata()
        );
    }

    @GetMapping("/{id}")
    public Account getAccount(@PathVariable UUID id) {
        return accountService.getAccount(id);
    }

    @GetMapping
    public Page<Account> getAccounts(Pageable pageable) {
        return accountService.getAccounts(pageable);
    }

    @GetMapping("/{id}/children")
    public List<Account> getChildren(@PathVariable UUID id) {
        return accountService.getChildren(id);
    }

    public record CreateAccountRequest(
            @NotBlank String name,
            @NotNull AccountType type,
            @NotBlank String currency,
            UUID parentId,
            Map<String, Object> metadata
    ) {}
}