package com.amway.calculator.exception;

/**
 * 運算元為 null、空白或非合法數字格式時拋出。
 */
public class InvalidOperandException extends CalculatorException {

    public InvalidOperandException(String message) {
        super(message);
    }

    public InvalidOperandException(String message, Throwable cause) {
        super(message, cause);
    }
}
