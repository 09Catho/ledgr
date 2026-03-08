package io.ledgr.account;

import io.ledgr.AbstractIntegrationTest;
import io.ledgr.exception.LedgerException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class AccountServiceTest extends AbstractIntegrationTest {

    @Autowired
    private AccountService accountService;

    @Test
    void shouldCreateAccount() {
        Account account = accountService.createAccount("Cash", AccountType.ASSET, "USD", null, Map.of("branch", "NYC"));

        assertNotNull(account.getId());
        assertEquals("Cash", account.getName());
        assertEquals(AccountType.ASSET, account.getType());
        assertEquals("USD", account.getCurrency());
        assertEquals("NYC", account.getMetadata().get("branch"));
    }

    @Test
    void shouldFailWhenParentAccountNotFound() {
        UUID fakeParentId = UUID.randomUUID();
        LedgerException ex = assertThrows(LedgerException.class, () ->
                accountService.createAccount("Sub-Cash", AccountType.ASSET, "USD", fakeParentId, null));
        assertEquals(LedgerException.ErrorCode.ACCOUNT_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void shouldCreateHierarchy() {
        Account parent = accountService.createAccount("Parent", AccountType.ASSET, "USD", null, null);
        Account child1 = accountService.createAccount("Child 1", AccountType.ASSET, "USD", parent.getId(), null);
        Account child2 = accountService.createAccount("Child 2", AccountType.ASSET, "USD", parent.getId(), null);

        assertEquals(parent.getId(), child1.getParentId());
        assertEquals(parent.getId(), child2.getParentId());

        var children = accountService.getChildren(parent.getId());
        assertEquals(2, children.size());
    }
}