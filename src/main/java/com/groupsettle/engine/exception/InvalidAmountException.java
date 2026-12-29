package com.groupsettle.engine.exception;

/**
 * Thrown when a monetary amount (in paise) is non-positive or overflows integer bounds.
 */
public class InvalidAmountException extends ExpenseEngineException {

    public InvalidAmountException(String message) {
        super(message);
    }
}
