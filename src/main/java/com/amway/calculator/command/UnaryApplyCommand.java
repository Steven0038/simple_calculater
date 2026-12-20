package com.amway.calculator.command;

import com.amway.calculator.CalculatorConfig;
import com.amway.calculator.Operation;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 基於當前累計結果的連續運算命令（例如 {@code current + 5}）。
 */
public final class UnaryApplyCommand implements CalculationCommand {

    private final BigDecimal previousValue;
    private final Operation operation;
    private final BigDecimal operand;
    private final BigDecimal resultValue;

    public UnaryApplyCommand(
            BigDecimal currentValue,
            Operation operation,
            BigDecimal operand,
            CalculatorConfig config
    ) {
        this.previousValue = Objects.requireNonNull(currentValue, "currentValue 不可為 null");
        this.operation = Objects.requireNonNull(operation, "operation 不可為 null");
        this.operand = Objects.requireNonNull(operand, "operand 不可為 null");
        this.resultValue = operation.apply(currentValue, operand, config);
    }

    @Override
    public BigDecimal execute() {
        return resultValue;
    }

    @Override
    public BigDecimal undo() {
        return previousValue;
    }

    @Override
    public String describe() {
        return previousValue.toPlainString() + " " + operation.symbol() + " "
                + operand.toPlainString() + " = " + resultValue.toPlainString();
    }
}
