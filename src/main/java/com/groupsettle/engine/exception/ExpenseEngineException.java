package com.groupsettle.engine.exception;

/**
 * Base runtime exception for all deterministic domain and validation errors
 * inside the Group Expense Settlement Engine.
 */
public class ExpenseEngineException extends RuntimeException {

    public ExpenseEngineException(String message) {
        super(message);
    }

    public ExpenseEngineException(String message, Throwable cause) {
        super(message, cause);
    }
}
