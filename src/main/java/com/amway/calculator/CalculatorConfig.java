package com.amway.calculator;

import java.math.RoundingMode;

/**
 * 計算機不可變設定物件（使用 Java 21 record）。
 *
 * <p>設計考量：
 * <ul>
 *   <li>將「內部除法運算精度 (internalScale)」與「顯示最低小數位 (displayMinScale)」分離：
 *       內部預設保留 10 位小數，避免連續運算中途過早捨入造成累積誤差，同時嚴格保證結果至少精確到小數點第 6 位。</li>
 *   <li>透過 {@code maxHistorySize} 限制 Undo 堆疊上限，避免長時間操作造成記憶體無限成長 (OOM)。</li>
 * </ul>
 */
public record CalculatorConfig(
        int internalScale,
        int displayMinScale,
        RoundingMode roundingMode,
        int maxHistorySize
) {
    public static final int MIN_REQUIRED_SCALE = 6;
    public static final int DEFAULT_INTERNAL_SCALE = 10;
    public static final int DEFAULT_DISPLAY_MIN_SCALE = 6;
    public static final int DEFAULT_MAX_HISTORY_SIZE = 1000;

    public CalculatorConfig {
        if (internalScale < MIN_REQUIRED_SCALE) {
            throw new IllegalArgumentException(
                    "internalScale 必須至少為 " + MIN_REQUIRED_SCALE + "，實際值: " + internalScale);
        }
        if (displayMinScale < MIN_REQUIRED_SCALE) {
            throw new IllegalArgumentException(
                    "displayMinScale 必須至少為 " + MIN_REQUIRED_SCALE + "，實際值: " + displayMinScale);
        }
        if (displayMinScale > internalScale) {
            throw new IllegalArgumentException(
                    "displayMinScale (" + displayMinScale + ") 不可大於 internalScale (" + internalScale + ")");
        }
        if (roundingMode == null) {
            throw new IllegalArgumentException("roundingMode 不可為 null");
        }
        if (maxHistorySize <= 0) {
            throw new IllegalArgumentException("maxHistorySize 必須大於 0，實際值: " + maxHistorySize);
        }
    }

    public static CalculatorConfig defaults() {
        return new CalculatorConfig(
                DEFAULT_INTERNAL_SCALE,
                DEFAULT_DISPLAY_MIN_SCALE,
                RoundingMode.HALF_UP,
                DEFAULT_MAX_HISTORY_SIZE
        );
    }
}
