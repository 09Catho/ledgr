package io.ledgr.exception;

public class LedgerException extends RuntimeException {

    private final ErrorCode errorCode;

    public LedgerException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public enum ErrorCode {
        INVALID_TRANSACTION,
        UNBALANCED_TRANSACTION,
        ACCOUNT_NOT_FOUND,
        INVALID_ACCOUNT_CURRENCY,
        INVALID_REQUEST,
        IDEMPOTENCY_KEY_REUSED
    }
}