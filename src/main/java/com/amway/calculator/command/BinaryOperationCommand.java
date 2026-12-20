package com.amway.calculator.command;

import com.amway.calculator.CalculatorConfig;
import com.amway.calculator.Operation;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 雙數運算命令（例如 {@code 10 / 3}），保留執行前的計算機數值快照以支援無損 Undo。
 */
public final class BinaryOperationCommand implements CalculationCommand {

    private final BigDecimal previousValue;
    private final BigDecimal leftOperand;
    private final Operation operation;
    private final BigDecimal rightOperand;
    private final BigDecimal resultValue;

    public BinaryOperationCommand(
            BigDecimal previousValue,
            BigDecimal leftOperand,
            Operation operation,
            BigDecimal rightOperand,
            CalculatorConfig config
    ) {
        this.previousValue = Objects.requireNonNull(previousValue, "previousValue 不可為 null");
        this.leftOperand = Objects.requireNonNull(leftOperand, "leftOperand 不可為 null");
        this.operation = Objects.requireNonNull(operation, "operation 不可為 null");
        this.rightOperand = Objects.requireNonNull(rightOperand, "rightOperand 不可為 null");
        // 在建構階段即完成驗證與計算（Fail-Fast），確保非法操作（如除零）絕不會污染歷史堆疊
        this.resultValue = operation.apply(leftOperand, rightOperand, config);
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
        return leftOperand.toPlainString() + " " + operation.symbol() + " "
                + rightOperand.toPlainString() + " = " + resultValue.toPlainString();
    }
}
