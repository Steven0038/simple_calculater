package com.amway.calculator.command;

import com.amway.calculator.exception.EmptyHistoryException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/**
 * 命令歷史管理器，使用雙 {@link ArrayDeque} 實作嚴格 LIFO（先進後出）的 Undo / Redo 機制。
 *
 * <p>設計考量：
 * <ul>
 *   <li>為什麼選 {@code ArrayDeque} 而不是 {@code java.util.Stack}？
 *       {@code Stack} 繼承自過時的 {@code Vector}，每次操作都帶有不必要的 synchronized 鎖開銷，
 *       且暴露了 {@code get(index)} 破壞堆疊抽象；{@code ArrayDeque} 是 JDK 官方推薦的 LIFO 實作，
 *       並且支援 {@code removeLast()} 在 O(1) 時間內淘汰超出容量上限的最舊紀錄，防止長時間操作 OOM。</li>
 *   <li>時間線分支不變量：一旦執行新命令，{@code redoStack} 必須清空，符合所有編輯器與計算機的標準語意。</li>
 * </ul>
 */
public final class CommandHistory {

    private final Deque<CalculationCommand> undoStack = new ArrayDeque<>();
    private final Deque<CalculationCommand> redoStack = new ArrayDeque<>();
    private final int maxHistorySize;

    public CommandHistory(int maxHistorySize) {
        if (maxHistorySize <= 0) {
            throw new IllegalArgumentException("maxHistorySize 必須大於 0");
        }
        this.maxHistorySize = maxHistorySize;
    }

    /**
     * 記錄新執行的命令，清空 Redo 歷史，並於超出容量上限時從底端淘汰最舊紀錄。
     */
    public void record(CalculationCommand command) {
        Objects.requireNonNull(command, "command 不可為 null");
        if (undoStack.size() >= maxHistorySize) {
            undoStack.removeLast();
        }
        undoStack.push(command);
        redoStack.clear();
    }

    /**
     * 彈出最近一次執行的命令並移入 Redo 堆疊（LIFO）。
     */
    public CalculationCommand popForUndo() {
        if (undoStack.isEmpty()) {
            throw new EmptyHistoryException("沒有可復原 (undo) 的操作紀錄");
        }
        CalculationCommand command = undoStack.pop();
        redoStack.push(command);
        return command;
    }

    /**
     * 彈出最近一次被復原的命令並移回 Undo 堆疊（LIFO）。
     */
    public CalculationCommand popForRedo() {
        if (redoStack.isEmpty()) {
            throw new EmptyHistoryException("沒有可取消復原 (redo) 的操作紀錄");
        }
        CalculationCommand command = redoStack.pop();
        undoStack.push(command);
        return command;
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public int undoSize() {
        return undoStack.size();
    }

    public int redoSize() {
        return redoStack.size();
    }

    /**
     * 回傳不可變的 Undo 歷史描述清單（由最新到最舊），供除錯與顯示用。
     */
    public List<String> undoDescriptions() {
        return undoStack.stream().map(CalculationCommand::describe).toList();
    }
}
