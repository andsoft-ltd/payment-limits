package com.dj.limits.exception;

public class PaymentReferenceConflictException extends RuntimeException {

    public PaymentReferenceConflictException(String paymentReference) {
        super("Payment reference %s is already used with different details".formatted(paymentReference));
    }
}
