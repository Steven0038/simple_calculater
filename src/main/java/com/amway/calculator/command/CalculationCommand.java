package com.amway.calculator.command;

import java.math.BigDecimal;

/**
 * 運算命令介面（Command Pattern）。
 *
 * <p>每個命令物件皆同時具備「執行 ({@link #execute()})」與「復原 ({@link #undo()})」能力，
 * 並於內部保存不可變的前次狀態快照（輕量 Memento Pattern），
 * 確保如 {@code clear}、{@code * 0} 與除法精度捨入 ({@code 1 / 3}) 皆可達到 O(1) 零損還原。
 */
public interface CalculationCommand {

    /**
     * 執行（或重做）命令並回傳執行後的結果。
     */
    BigDecimal execute();

    /**
     * 復原至執行此命令前的數值快照。
     */
    BigDecimal undo();

    /**
     * 回傳可讀的操作摘要，便於除錯與歷史紀錄檢視。
     */
    String describe();
}
