package io.ledgr.balance;

import io.ledgr.account.Account;
import io.ledgr.account.AccountRepository;
import io.ledgr.account.AccountType;
import io.ledgr.exception.LedgerException;
import io.ledgr.transaction.TransactionEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BalanceService {

    private final JdbcTemplate jdbcTemplate;
    private final AccountRepository accountRepository;

    public BalanceService(JdbcTemplate jdbcTemplate, AccountRepository accountRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.accountRepository = accountRepository;
    }

    public BigDecimal getBalance(UUID accountId) {
        return getPointInTimeBalance(accountId, LocalDate.now());
    }

    public BigDecimal getPointInTimeBalance(UUID accountId, LocalDate atDate) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new LedgerException(LedgerException.ErrorCode.ACCOUNT_NOT_FOUND, "Account not found: " + accountId));

        String sql = """
                SELECT te.direction, SUM(te.amount) as total
                FROM transaction_entry te
                JOIN transaction t ON te.transaction_id = t.id
                WHERE te.account_id = ? AND t.effective_date <= ?
                GROUP BY te.direction
                """;

        List<Map<String, Object>> results = jdbcTemplate.queryForList(sql, accountId, atDate);

        BigDecimal debits = BigDecimal.ZERO;
        BigDecimal credits = BigDecimal.ZERO;

        for (Map<String, Object> row : results) {
            String directionStr = (String) row.get("direction");
            BigDecimal total = (BigDecimal) row.get("total");

            if (TransactionEntry.Direction.DEBIT.name().equals(directionStr)) {
                debits = debits.add(total);
            } else if (TransactionEntry.Direction.CREDIT.name().equals(directionStr)) {
                credits = credits.add(total);
            }
        }

        if (account.getType().getNormalBalance() == AccountType.NormalBalance.DEBIT) {
            return debits.subtract(credits);
        } else {
            return credits.subtract(debits);
        }
    }

    public BigDecimal getAggregateBalance(UUID parentId, LocalDate atDate) {
        BigDecimal total = getPointInTimeBalance(parentId, atDate);
        List<Account> children = accountRepository.findByParentId(parentId);
        for (Account child : children) {
            total = total.add(getAggregateBalance(child.getId(), atDate));
        }
        return total;
    }
}