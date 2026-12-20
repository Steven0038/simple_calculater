package com.amway.calculator.command;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 清除命令：將當前結果歸零，同時保存歸零前的快照，確保清除後仍可透過 Undo 完整復原。
 */
public final class ClearCommand implements CalculationCommand {

    private final BigDecimal previousValue;

    public ClearCommand(BigDecimal previousValue) {
        this.previousValue = Objects.requireNonNull(previousValue, "previousValue 不可為 null");
    }

    @Override
    public BigDecimal execute() {
        return BigDecimal.ZERO;
    }

    @Override
    public BigDecimal undo() {
        return previousValue;
    }

    @Override
    public String describe() {
        return "CLEAR (" + previousValue.toPlainString() + " -> 0)";
    }
}
