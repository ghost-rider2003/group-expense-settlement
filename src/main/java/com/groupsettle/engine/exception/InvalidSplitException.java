package com.groupsettle.engine.exception;

/**
 * Thrown when expense payers or shares fail conservation, participant, or split rules.
 */
public class InvalidSplitException extends ExpenseEngineException {

    public InvalidSplitException(String message) {
        super(message);
    }
}
