package com.dj.limits.exception;

import java.util.UUID;

public class AccountLimitNotFoundException extends RuntimeException {

    public AccountLimitNotFoundException(UUID accountId) {
        super("No daily limit found for account %s".formatted(accountId));
    }
}
