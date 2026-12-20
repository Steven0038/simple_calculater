package com.amway.calculator;

import com.amway.calculator.exception.DivisionByZeroException;
import com.amway.calculator.exception.EmptyHistoryException;
import com.amway.calculator.exception.InvalidOperandException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Calculator 完整單元測試")
class CalculatorTest {

    private Calculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new Calculator();
    }

    @Nested
    @DisplayName("1. 基本四則運算、清除與結果顯示")
    class BasicOperationsTest {

        @ParameterizedTest(name = "{0} {1} {2} = {3}")
        @CsvSource({
                "10, ADD, 5, 15",
                "10, SUBTRACT, 5, 5",
                "10, MULTIPLY, 5, 50",
                "10, DIVIDE, 4, 2.5",
                "0, ADD, 0, 0",
                "999999999999999999, ADD, 1, 1000000000000000000"
        })
        void shouldCalculateTwoNumbersAccurately(String left, Operation op, String right, String expected) {
            BigDecimal result = calculator.calculate(left, op, right);

            assertThat(result).isEqualByComparingTo(expected);
            assertThat(calculator.getResult()).isEqualByComparingTo(expected);
            assertThat(calculator.getDisplayResult()).isEqualTo(expected);
        }

        @Test
        @DisplayName("支援基於當前結果的連續四則運算")
        void shouldSupportChainedOperations() {
            calculator.add("10");
            calculator.subtract("3");
            calculator.multiply("4");
            calculator.divide("2");

            assertThat(calculator.getResult()).isEqualByComparingTo("14");
            assertThat(calculator.getDisplayResult()).isEqualTo("14");
            assertThat(calculator.getFixedScaleDisplayResult()).isEqualTo("14.000000");
        }

        @Test
        @DisplayName("clear() 應將當前結果歸零")
        void shouldResetToZeroOnClear() {
            calculator.calculate("123.45", Operation.ADD, "67.89");
            BigDecimal cleared = calculator.clear();

            assertThat(cleared).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(calculator.getDisplayResult()).isEqualTo("0");
        }
    }

    @Nested
    @DisplayName("2. 高精度小數處理（至少精確到小數點第 6 位）")
    class PrecisionTest {

        @Test
        @DisplayName("0.1 + 0.2 必須精確等於 0.3（無浮點誤差）")
        void shouldAvoidFloatingPointPrecisionError() {
            BigDecimal result = calculator.calculate("0.1", Operation.ADD, "0.2");

            assertThat(result).isEqualByComparingTo("0.3");
            assertThat(calculator.getDisplayResult()).isEqualTo("0.3");
        }

        @Test
        @DisplayName("1 / 3 結果至少精確至小數點第 6 位且內部保留 10 位")
        void shouldPreserveAtLeastSixDecimalPlacesForRepeatingDecimals() {
            BigDecimal result = calculator.calculate("1", Operation.DIVIDE, "3");

            assertThat(result).isEqualByComparingTo("0.3333333333");
            assertThat(calculator.getDisplayResult()).isEqualTo("0.333333");
            assertThat(calculator.getFixedScaleDisplayResult()).isEqualTo("0.333333");
        }

        @Test
        @DisplayName("2 / 3 依 HALF_UP 四捨五入至小數點第 6 位應為 0.666667")
        void shouldRoundHalfUpProperly() {
            calculator.calculate("2", Operation.DIVIDE, "3");

            assertThat(calculator.getResult()).isEqualByComparingTo("0.6666666667");
            assertThat(calculator.getDisplayResult()).isEqualTo("0.666667");
        }

        @Test
        @DisplayName("支援極小數字精確乘法而不以科學記號顯示")
        void shouldFormatVerySmallDecimalsWithoutScientificNotation() {
            calculator.calculate("0.001", Operation.MULTIPLY, "0.001");

            assertThat(calculator.getResult()).isEqualByComparingTo("0.000001");
            assertThat(calculator.getDisplayResult()).isEqualTo("0.000001");
        }

        @Test
        @DisplayName("自訂精度設定 (例如內部 12 位、顯示 8 位)")
        void shouldSupportCustomPrecisionConfig() {
            Calculator customCalc = new Calculator(
                    new CalculatorConfig(12, 8, RoundingMode.HALF_UP, 50));

            customCalc.calculate("1", Operation.DIVIDE, "7");

            assertThat(customCalc.getResult()).isEqualByComparingTo("0.142857142857");
            assertThat(customCalc.getDisplayResult()).isEqualTo("0.14285714");
        }
    }

    @Nested
    @DisplayName("3. 負數運算與顯示處理")
    class NegativeNumbersTest {

        @ParameterizedTest(name = "{0} {1} {2} = {3}")
        @CsvSource({
                "-5, ADD, -3, -8",
                "-5, SUBTRACT, -3, -2",
                "3, SUBTRACT, 10, -7",
                "-4, MULTIPLY, -2.5, 10",
                "-4, MULTIPLY, 2.5, -10",
                "-10, DIVIDE, 4, -2.5",
                "-10, DIVIDE, -4, 2.5"
        })
        void shouldHandleNegativeNumbersCorrectly(String left, Operation op, String right, String expected) {
            BigDecimal result = calculator.calculate(left, op, right);

            assertThat(result).isEqualByComparingTo(expected);
            assertThat(calculator.getDisplayResult()).isEqualTo(expected);
        }

        @Test
        @DisplayName("負數乘以 0 必須正規化為 0，不可顯示 -0")
        void shouldNormalizeNegativeZero() {
            calculator.calculate("-5.123456", Operation.MULTIPLY, "0");

            assertThat(calculator.getResult()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(calculator.getDisplayResult()).isEqualTo("0");
            assertThat(calculator.getFixedScaleDisplayResult()).isEqualTo("0.000000");
        }

        @Test
        @DisplayName("負循環小數 -1 / 3 應正確保留負號與 6 位以上精度")
        void shouldHandleNegativeRepeatingDecimal() {
            calculator.calculate("-1", Operation.DIVIDE, "3");

            assertThat(calculator.getResult()).isEqualByComparingTo("-0.3333333333");
            assertThat(calculator.getDisplayResult()).isEqualTo("-0.333333");
        }
    }

    @Nested
    @DisplayName("4. Undo / Redo 先進後出 (LIFO) 與歷史最佳化測試")
    class UndoRedoTest {

        @Test
        @DisplayName("多步驟操作應嚴格遵守 LIFO 順序進行 undo 與 redo")
        void shouldFollowLifoOrderForUndoAndRedo() {
            calculator.add("10");       // 0 -> 10
            calculator.multiply("2");   // 10 -> 20
            calculator.subtract("5");   // 20 -> 15
            calculator.divide("3");     // 15 -> 5

            assertThat(calculator.getResult()).isEqualByComparingTo("5");
            assertThat(calculator.undoHistorySize()).isEqualTo(4);
            assertThat(calculator.canUndo()).isTrue();
            assertThat(calculator.canRedo()).isFalse();

            // 逐步 Undo (LIFO)
            assertThat(calculator.undo()).isEqualByComparingTo("15");
            assertThat(calculator.undo()).isEqualByComparingTo("20");
            assertThat(calculator.undo()).isEqualByComparingTo("10");
            assertThat(calculator.undo()).isEqualByComparingTo("0");
            assertThat(calculator.canUndo()).isFalse();
            assertThat(calculator.redoHistorySize()).isEqualTo(4);

            // 逐步 Redo (LIFO)
            assertThat(calculator.redo()).isEqualByComparingTo("10");
            assertThat(calculator.redo()).isEqualByComparingTo("20");
            assertThat(calculator.redo()).isEqualByComparingTo("15");
            assertThat(calculator.redo()).isEqualByComparingTo("5");
            assertThat(calculator.canRedo()).isFalse();
        }

        @Test
        @DisplayName("Undo 後執行新操作必須清空 Redo 堆疊（時間線分支語意）")
        void shouldClearRedoStackWhenNewOperationExecutedAfterUndo() {
            calculator.add("10");
            calculator.add("20"); // 30
            calculator.undo();    // 回到 10，redoStack 有 [+20]
            assertThat(calculator.canRedo()).isTrue();

            calculator.multiply("5"); // 新分支：10 * 5 = 50
            assertThat(calculator.getResult()).isEqualByComparingTo("50");
            assertThat(calculator.canRedo()).isFalse();
            assertThat(calculator.redoHistorySize()).isZero();
        }

        @Test
        @DisplayName("無損還原：clear()、* 0 與不可逆除法 (1 / 3) 執行 Undo 後皆精確還原原值")
        void shouldLosslesslyUndoIrreversibleOperations() {
            calculator.add("1");
            calculator.divide("3");     // 0.3333333333（存在捨入截斷）
            calculator.multiply("0");   // 0（不可用 / 0 反推）
            calculator.clear();         // 0（清除無法反推）

            assertThat(calculator.undo()).isEqualByComparingTo("0");
            assertThat(calculator.undo()).isEqualByComparingTo("0.3333333333");
            assertThat(calculator.undo()).isEqualByComparingTo("1"); // 精確還原為 1，而非 0.9999999999！
            assertThat(calculator.undo()).isEqualByComparingTo("0");
        }

        @Test
        @DisplayName("有界歷史上限 (maxHistorySize) 應淘汰最舊紀錄防止記憶體洩漏")
        void shouldEvictOldestCommandWhenMaxHistoryExceeded() {
            Calculator bounded = new Calculator(
                    new CalculatorConfig(10, 6, RoundingMode.HALF_UP, 3));

            bounded.add("1"); // 1 (將被淘汰)
            bounded.add("2"); // 3
            bounded.add("3"); // 6
            bounded.add("4"); // 10

            assertThat(bounded.undoHistorySize()).isEqualTo(3);
            assertThat(bounded.getUndoHistoryDescriptions()).hasSize(3);

            assertThat(bounded.undo()).isEqualByComparingTo("6");
            assertThat(bounded.undo()).isEqualByComparingTo("3");
            assertThat(bounded.undo()).isEqualByComparingTo("1");
            assertThat(bounded.canUndo()).isFalse();
        }
    }

    @Nested
    @DisplayName("5. 異常驗證與邊界案例")
    class ExceptionAndBoundaryTest {

        @ParameterizedTest
        @ValueSource(strings = {"0", "0.0", "0.000000", "-0", "-0.00"})
        @DisplayName("任何形式的零作為除數都必須拋出 DivisionByZeroException 且不污染歷史")
        void shouldRejectAllFormsOfZeroDivisor(String zeroDivisor) {
            calculator.add("10");

            assertThatThrownBy(() -> calculator.divide(zeroDivisor))
                    .isInstanceOf(DivisionByZeroException.class);
            assertThatThrownBy(() -> calculator.calculate("10", Operation.DIVIDE, zeroDivisor))
                    .isInstanceOf(DivisionByZeroException.class);

            // 確認狀態與歷史未被失敗操作破壞
            assertThat(calculator.getResult()).isEqualByComparingTo("10");
            assertThat(calculator.undoHistorySize()).isEqualTo(1);
        }

        @Test
        @DisplayName("空堆疊呼叫 undo() 或 redo() 應拋出 EmptyHistoryException")
        void shouldThrowWhenUndoingOrRedoingOnEmptyStack() {
            assertThatThrownBy(() -> calculator.undo())
                    .isInstanceOf(EmptyHistoryException.class);
            assertThatThrownBy(() -> calculator.redo())
                    .isInstanceOf(EmptyHistoryException.class);
        }

        @Test
        @DisplayName("null 運算元、null 運算子或非法數字字串應拋出 InvalidOperandException")
        void shouldRejectNullAndMalformedInputs() {
            assertThatThrownBy(() -> calculator.add((BigDecimal) null))
                    .isInstanceOf(InvalidOperandException.class);
            assertThatThrownBy(() -> calculator.calculate((BigDecimal) null, Operation.ADD, BigDecimal.ONE))
                    .isInstanceOf(InvalidOperandException.class);
            assertThatThrownBy(() -> calculator.calculate(BigDecimal.ONE, null, BigDecimal.ONE))
                    .isInstanceOf(InvalidOperandException.class);
            assertThatThrownBy(() -> calculator.add("   "))
                    .isInstanceOf(InvalidOperandException.class);
            assertThatThrownBy(() -> calculator.add("12.34.56"))
                    .isInstanceOf(InvalidOperandException.class);
            assertThatThrownBy(() -> calculator.add("abc"))
                    .isInstanceOf(InvalidOperandException.class);
        }

        @Test
        @DisplayName("非法 CalculatorConfig 參數應立即拒絕 (Fail-Fast)")
        void shouldRejectInvalidConfiguration() {
            assertThatThrownBy(() -> new CalculatorConfig(5, 6, RoundingMode.HALF_UP, 10))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CalculatorConfig(10, 5, RoundingMode.HALF_UP, 10))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CalculatorConfig(8, 9, RoundingMode.HALF_UP, 10))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CalculatorConfig(10, 6, null, 10))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> new CalculatorConfig(10, 6, RoundingMode.HALF_UP, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
