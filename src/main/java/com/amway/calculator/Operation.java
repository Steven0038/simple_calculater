package com.amway.calculator;

import com.amway.calculator.exception.DivisionByZeroException;
import com.amway.calculator.exception.InvalidOperandException;

import java.math.BigDecimal;

/**
 * 運算策略枚舉（Strategy Pattern）。
 *
 * <p>設計考量：
 * <ul>
 *   <li>將加、減、乘、除各自封裝在獨立常數的方法中，消除大量 if-else / switch，符合開放封閉原則。</li>
 *   <li>除法嚴格以 {@code compareTo(BigDecimal.ZERO) == 0} 判斷除數為 0：
 *       因為 {@code new BigDecimal("0.00").equals(BigDecimal.ZERO)} 會回傳 false（scale 不同），
 *       使用 {@code compareTo} 才能準確攔截 0、0.0、-0.00 等所有零值表示法。</li>
 *   <li>所有結果統一正規化 {@code -0} 為 {@code BigDecimal.ZERO}，避免負數運算後顯示 {@code -0.000000}。</li>
 * </ul>
 */
public enum Operation {

    ADD("+") {
        @Override
        protected BigDecimal doApply(BigDecimal left, BigDecimal right, CalculatorConfig config) {
            return left.add(right);
        }
    },

    SUBTRACT("-") {
        @Override
        protected BigDecimal doApply(BigDecimal left, BigDecimal right, CalculatorConfig config) {
            return left.subtract(right);
        }
    },

    MULTIPLY("*") {
        @Override
        protected BigDecimal doApply(BigDecimal left, BigDecimal right, CalculatorConfig config) {
            return left.multiply(right);
        }
    },

    DIVIDE("/") {
        @Override
        protected BigDecimal doApply(BigDecimal left, BigDecimal right, CalculatorConfig config) {
            if (right.compareTo(BigDecimal.ZERO) == 0) {
                throw new DivisionByZeroException("除數不可為 0");
            }
            return left.divide(right, config.internalScale(), config.roundingMode());
        }
    };

    private final String symbol;

    Operation(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }

    public BigDecimal apply(BigDecimal left, BigDecimal right, CalculatorConfig config) {
        if (left == null || right == null) {
            throw new InvalidOperandException("運算元不可為 null");
        }
        if (config == null) {
            throw new IllegalArgumentException("CalculatorConfig 不可為 null");
        }
        return normalizeZero(doApply(left, right, config));
    }

    protected abstract BigDecimal doApply(BigDecimal left, BigDecimal right, CalculatorConfig config);

    /**
     * 去除負零與多餘尾零，確保數學值為 0 時永遠回傳標準 {@link BigDecimal#ZERO}。
     */
    public static BigDecimal normalizeZero(BigDecimal value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal stripped = value.stripTrailingZeros();
        // BigDecimal.stripTrailingZeros() 在整數如 100 時可能產生負 scale (1E+2)，轉回 scale 0 保持直覺
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }
}
