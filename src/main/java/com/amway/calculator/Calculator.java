package com.amway.calculator;

import com.amway.calculator.command.BinaryOperationCommand;
import com.amway.calculator.command.CalculationCommand;
import com.amway.calculator.command.ClearCommand;
import com.amway.calculator.command.CommandHistory;
import com.amway.calculator.command.UnaryApplyCommand;
import com.amway.calculator.exception.InvalidOperandException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * 高精度計算機（Facade / Invoker）。
 *
 * <p>設計重點：
 * <ul>
 *   <li>支援「雙數直接運算」({@link #calculate(BigDecimal, Operation, BigDecimal)})
 *       與「連續累加運算」({@link #add}, {@link #subtract}, {@link #multiply}, {@link #divide})
 *       以及 {@link #clear()}，所有操作皆納入 LIFO Undo / Redo 歷史管理。</li>
 *   <li>所有數值輸入統一採用 {@link BigDecimal} 或 {@link String}（刻意不提供 {@code double} 多載，
 *       避免呼叫端誤傳 IEEE-754 浮點數造成 {@code 0.1 + 0.2 != 0.3} 的精度污染）。</li>
 *   <li>非執行緒安全設計：計算機屬於有狀態的單一工作階段物件（Session-scoped），刻意不加無謂的全局鎖；
 *       若多執行緒共享同一實例，應由呼叫端進行外部同步。</li>
 * </ul>
 */
public class Calculator {

    private final CalculatorConfig config;
    private final CommandHistory history;
    private BigDecimal currentValue;

    public Calculator() {
        this(CalculatorConfig.defaults());
    }

    public Calculator(CalculatorConfig config) {
        this.config = Objects.requireNonNull(config, "config 不可為 null");
        this.history = new CommandHistory(config.maxHistorySize());
        this.currentValue = BigDecimal.ZERO;
    }

    /**
     * 執行兩個數的四則運算，並將結果設為當前數值。
     */
    public BigDecimal calculate(BigDecimal left, Operation operation, BigDecimal right) {
        validateOperation(operation);
        BigDecimal normalizedLeft = requireValidOperand(left, "左運算元");
        BigDecimal normalizedRight = requireValidOperand(right, "右運算元");

        CalculationCommand command = new BinaryOperationCommand(
                currentValue, normalizedLeft, operation, normalizedRight, config);
        return executeAndRecord(command);
    }

    /**
     * 以字串形式執行兩個數的四則運算，避免呼叫端自行轉換 BigDecimal 的負擔。
     */
    public BigDecimal calculate(String left, Operation operation, String right) {
        return calculate(parseOperand(left, "左運算元"), operation, parseOperand(right, "右運算元"));
    }

    public BigDecimal add(BigDecimal operand) {
        return applyToCurrent(Operation.ADD, operand);
    }

    public BigDecimal add(String operand) {
        return add(parseOperand(operand, "運算元"));
    }

    public BigDecimal subtract(BigDecimal operand) {
        return applyToCurrent(Operation.SUBTRACT, operand);
    }

    public BigDecimal subtract(String operand) {
        return subtract(parseOperand(operand, "運算元"));
    }

    public BigDecimal multiply(BigDecimal operand) {
        return applyToCurrent(Operation.MULTIPLY, operand);
    }

    public BigDecimal multiply(String operand) {
        return multiply(parseOperand(operand, "運算元"));
    }

    public BigDecimal divide(BigDecimal operand) {
        return applyToCurrent(Operation.DIVIDE, operand);
    }

    public BigDecimal divide(String operand) {
        return divide(parseOperand(operand, "運算元"));
    }

    /**
     * 清除當前數值為 0（此動作本身可透過 {@link #undo()} 還原）。
     */
    public BigDecimal clear() {
        CalculationCommand command = new ClearCommand(currentValue);
        return executeAndRecord(command);
    }

    /**
     * 復原上一次操作（LIFO 先進後出）。
     */
    public BigDecimal undo() {
        CalculationCommand command = history.popForUndo();
        currentValue = command.undo();
        return currentValue;
    }

    /**
     * 取消上次復原（重做，LIFO 先進後出）。
     */
    public BigDecimal redo() {
        CalculationCommand command = history.popForRedo();
        currentValue = command.execute();
        return currentValue;
    }

    public boolean canUndo() {
        return history.canUndo();
    }

    public boolean canRedo() {
        return history.canRedo();
    }

    public int undoHistorySize() {
        return history.undoSize();
    }

    public int redoHistorySize() {
        return history.redoSize();
    }

    /**
     * 取得目前精確的內部運算結果（已正規化 {@code -0} 為 {@code 0}）。
     */
    public BigDecimal getResult() {
        return currentValue;
    }

    /**
     * 取得顯示用結果字串（絕不使用科學記號）：
     * <ul>
     *   <li>若結果為整數或小數位少於 {@code displayMinScale}，仍以乾淨的十進位字串呈現（例如 {@code 15}、{@code -3.5}）。</li>
     *   <li>若結果為高精度小數（例如 {@code 1 / 3}），會至少精確至 {@code displayMinScale}（預設 6 位）以上並依 {@code roundingMode} 捨入。</li>
     * </ul>
     */
    public String getDisplayResult() {
        BigDecimal display = currentValue.scale() > config.displayMinScale()
                ? Operation.normalizeZero(currentValue.setScale(config.displayMinScale(), config.roundingMode()))
                : currentValue;
        return display.toPlainString();
    }

    /**
     * 取得固定小數位（至少 {@code displayMinScale}，預設 6 位）的顯示字串，適用於財務或對齊格式需求。
     */
    public String getFixedScaleDisplayResult() {
        BigDecimal scaled = currentValue.setScale(config.displayMinScale(), config.roundingMode());
        if (scaled.compareTo(BigDecimal.ZERO) == 0) {
            scaled = BigDecimal.ZERO.setScale(config.displayMinScale(), config.roundingMode());
        }
        return scaled.toPlainString();
    }

    public List<String> getUndoHistoryDescriptions() {
        return history.undoDescriptions();
    }

    private BigDecimal applyToCurrent(Operation operation, BigDecimal operand) {
        validateOperation(operation);
        BigDecimal normalizedOperand = requireValidOperand(operand, "運算元");
        CalculationCommand command = new UnaryApplyCommand(currentValue, operation, normalizedOperand, config);
        return executeAndRecord(command);
    }

    private BigDecimal executeAndRecord(CalculationCommand command) {
        BigDecimal nextValue = command.execute();
        history.record(command);
        currentValue = nextValue;
        return currentValue;
    }

    private void validateOperation(Operation operation) {
        if (operation == null) {
            throw new InvalidOperandException("運算子 (Operation) 不可為 null");
        }
    }

    private BigDecimal requireValidOperand(BigDecimal operand, String label) {
        if (operand == null) {
            throw new InvalidOperandException(label + "不可為 null");
        }
        return Operation.normalizeZero(operand);
    }

    private BigDecimal parseOperand(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidOperandException(label + "不可為 null 或空白");
        }
        try {
            return Operation.normalizeZero(new BigDecimal(raw.trim()));
        } catch (NumberFormatException ex) {
            throw new InvalidOperandException(label + "格式錯誤: '" + raw + "'", ex);
        }
    }
}
