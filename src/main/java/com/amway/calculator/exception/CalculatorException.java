package com.amway.calculator.exception;

/**
 * 計算機領域基礎執行期異常，便於呼叫端統一捕獲所有業務錯誤。
 */
public class CalculatorException extends RuntimeException {

    public CalculatorException(String message) {
        super(message);
    }

    public CalculatorException(String message, Throwable cause) {
        super(message, cause);
    }
}
