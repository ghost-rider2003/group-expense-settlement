package com.groupsettle.engine.exception;

/**
 * Thrown when an inactive or unknown member is referenced in an expense.
 */
public class InactiveMemberException extends ExpenseEngineException {

    public InactiveMemberException(String message) {
        super(message);
    }
}
