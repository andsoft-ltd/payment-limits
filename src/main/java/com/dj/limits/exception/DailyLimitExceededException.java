package com.dj.limits.exception;

import java.math.BigDecimal;

public class DailyLimitExceededException extends RuntimeException {

    public DailyLimitExceededException(BigDecimal amount, BigDecimal remaining) {
        super("Amount %s GBP exceeds the remaining daily limit of %s GBP"
                .formatted(amount.toPlainString(), remaining.toPlainString()));
    }
}
