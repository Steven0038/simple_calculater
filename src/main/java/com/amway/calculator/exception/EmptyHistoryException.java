package com.amway.calculator.exception;

/**
 * 當 Undo 或 Redo 堆疊為空卻嘗試復原／重做時拋出。
 */
public class EmptyHistoryException extends CalculatorException {

    public EmptyHistoryException(String message) {
        super(message);
    }
}
