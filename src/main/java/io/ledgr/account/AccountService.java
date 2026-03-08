package io.ledgr.account;

import io.ledgr.audit.AuditEvent;
import io.ledgr.audit.AuditRepository;
import io.ledgr.exception.LedgerException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final AuditRepository auditRepository;

    public AccountService(AccountRepository accountRepository, AuditRepository auditRepository) {
        this.accountRepository = accountRepository;
        this.auditRepository = auditRepository;
    }

    @Transactional
    public Account createAccount(String name, AccountType type, String currency, UUID parentId, Map<String, Object> metadata) {
        UUID accountId = UUID.randomUUID();

        if (parentId != null) {
            getAccount(parentId); // verify parent exists
        }

        Account account = new Account(accountId, name, type, currency, parentId, Instant.now(), metadata);
        Account savedAccount = accountRepository.save(account);

        AuditEvent auditEvent = new AuditEvent(
                UUID.randomUUID(),
                "CREATE_ACCOUNT",
                accountId,
                "ACCOUNT",
                "system", // Ideally from security context
                Instant.now(),
                Map.of(
                        "name", name,
                        "type", type.name(),
                        "currency", currency,
                        "parentId", parentId != null ? parentId.toString() : "null",
                        "metadata", metadata != null ? metadata : Map.of()
                )
        );
        auditRepository.save(auditEvent);

        return savedAccount;
    }

    @Transactional(readOnly = true)
    public Account getAccount(UUID id) {
        return accountRepository.findById(id)
                .orElseThrow(() -> new LedgerException(LedgerException.ErrorCode.ACCOUNT_NOT_FOUND, "Account not found: " + id));
    }

    @Transactional(readOnly = true)
    public Page<Account> getAccounts(Pageable pageable) {
        return accountRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public List<Account> getChildren(UUID parentId) {
        return accountRepository.findByParentId(parentId);
    }
}