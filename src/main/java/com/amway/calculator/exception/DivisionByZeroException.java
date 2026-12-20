package com.amway.calculator.exception;

/**
 * 除數為零異常。
 */
public class DivisionByZeroException extends CalculatorException {

    public DivisionByZeroException(String message) {
        super(message);
    }
}
