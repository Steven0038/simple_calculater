# Simple Calculator (Java 21)

**繁體中文** | [English](README.en.md)

純 **Java 21** 實作的高精度計算機，無任何框架依賴，完整實作四則運算、清除、高精度小數、負數處理、異常驗證與 LIFO（先進後出）Undo / Redo 機制。

## 🌐 AWS EKS 公開線上試玩（共用 EKS 與 ALB，零額外 AWS 費用）

- **🧮 互動計算機試玩頁**：http://k8s-spinthew-spinthew-0a6fa3de26-114559061.us-east-1.elb.amazonaws.com/calculator
- **💚 Health Check**：http://k8s-spinthew-spinthew-0a6fa3de26-114559061.us-east-1.elb.amazonaws.com/calculator/health

> 後端僅使用 JDK 21 內建 `com.sun.net.httpserver.HttpServer`（依然零外部框架相依），支援即時按鍵/鍵盤計算、LIFO Undo/Redo 堆疊視覺化，以及「`1 ÷ 3 → × 0 → Undo` 無損還原」與「`÷ 0.00` Fail-Fast 攔截」一鍵示範。

## 系統架構圖

### 1. 模組與設計模式架構（Facade + Command + Memento + Strategy）

```mermaid
flowchart LR
    Client["Client / Caller"] --> Facade["Calculator (Facade)"]

    subgraph Core["Core Domain & Config"]
        Facade --> Config["CalculatorConfig\n(scale, roundingMode, maxHistorySize)"]
        Facade --> Op["Operation (Strategy Enum)\nADD / SUBTRACT / MULTIPLY / DIVIDE"]
    end

    subgraph HistoryLayer["Command & Bounded History Layer"]
        Facade --> History["CommandHistory\n(Bounded ArrayDeque: Undo / Redo)"]
        History --> CmdIface["CalculationCommand (Interface)"]
        CmdIface --> BinCmd["BinaryOperationCommand\n(Memento: previousValue)"]
        CmdIface --> UnaryCmd["UnaryApplyCommand\n(Memento: previousValue)"]
        CmdIface --> ClearCmd["ClearCommand\n(Memento: previousValue)"]
    end

    subgraph Validation["Fail-Fast Validation"]
        Op -.-> DivZero["DivisionByZeroException"]
        Facade -.-> InvalidOp["InvalidOperandException"]
        History -.-> EmptyHist["EmptyHistoryException"]
    end
```

### 2. Undo / Redo 無損快照還原時序（避免逆運算精度遺失）

```mermaid
sequenceDiagram
    actor User
    participant Calc as Calculator
    participant Cmd as CalculationCommand (Memento)
    participant Hist as CommandHistory (ArrayDeque)

    User->>Calc: calculate("1", DIVIDE, "3")
    Calc->>Cmd: execute() [save prev = 0]
    Cmd-->>Calc: result = 0.3333333333
    Calc->>Hist: pushUndo(cmd) & clearRedo()

    User->>Calc: multiply("0")
    Calc->>Cmd: execute() [save prev = 0.3333333333]
    Cmd-->>Calc: result = 0
    Calc->>Hist: pushUndo(cmd) & clearRedo()

    User->>Calc: undo()
    Calc->>Hist: popUndo() -> pushRedo(cmd)
    Calc->>Cmd: undo() [restore Memento]
    Cmd-->>User: 0.3333333333 (Zero Precision Loss)

    User->>Calc: redo()
    Calc->>Hist: popRedo() -> pushUndo(cmd)
    Calc->>Cmd: execute()
    Cmd-->>User: 0
```

## 設計模式與核心架構

| 設計模式 | 對應類別 | 設計動機（為什麼這樣設計） |
| :--- | :--- | :--- |
| **Command Pattern** | `CalculationCommand`、`BinaryOperationCommand`、`UnaryApplyCommand`、`ClearCommand` | 將每次操作封裝為物件，解耦計算機呼叫端與具體運算，使 Undo / Redo 歷史管理清晰且易於擴充新運算（符合 OCP）。 |
| **Lightweight Memento (Snapshot)** | 各 Command 內部的不可變 `previousValue` | **避免逆運算陷阱**：`clear()`、`× 0`、與循環小數除法（如 `1 ÷ 3 = 0.333333`，乘回 `3` 會變成 `0.999999 ≠ 1`）皆無法用逆運算還原；保存執行前快照可達到 $O(1)$ 零損還原。 |
| **Strategy Pattern** | `Operation` Enum | 將 `+`、`-`、`*`、`/` 各自封裝，消除條件判斷膨脹，並集中處理除零檢核（使用 `compareTo(BigDecimal.ZERO) == 0` 攔截 `0`、`0.00`、`-0.0`）。 |
| **Facade** | `Calculator` | 對外提供簡潔直覺 API，同時支援「雙數運算 `calculate(a, op, b)`」與「連續累加 `add/subtract/multiply/divide/clear`」。 |

## 最佳化亮點

1. **使用 `ArrayDeque` 取代過時的 `java.util.Stack`**：`Stack` 繼承自 `Vector` 具有多餘同步鎖且暴露隨機存取方法破壞 LIFO 抽象；`ArrayDeque` 效能更佳並支援 `removeLast()` 實現**有界歷史上限 (`maxHistorySize`)**，避免長時間執行導致記憶體洩漏（OOM）。
2. **內部高精度 vs 顯示精度分離**：全程使用 `BigDecimal`（刻意不開放 `double` 介面以杜絕二進位浮點誤差）；內部除法預設保留 10 位小數（`RoundingMode.HALF_UP`），避免連續運算中途過早捨入，對外保證至少精確至小數點第 6 位。
3. **Fail-Fast 與狀態一致性**：所有 Command 在建構階段即完成輸入與除零驗證，非法運算絕不會污染當前數值或 Undo/Redo 堆疊。
4. **負數與 `-0` 正規化**：統一將數學值為 0 的結果正規化為 `BigDecimal.ZERO`，避免顯示 `-0` 或 `-0.000000`。

## 快速開始

```bash
# 編譯、執行全部單元測試並驗證 JaCoCo 覆蓋率 (>= 90%)
mvn verify
```

測試覆蓋率報表產生於：`target/site/jacoco/index.html`

## 使用範例

```java
Calculator calc = new Calculator();

calc.calculate("1", Operation.DIVIDE, "3"); // 0.3333333333
calc.getDisplayResult();                    // "0.333333"
calc.multiply("0");                         // 0
calc.undo();                                // 0.3333333333（無損還原）
calc.undo();                                // 0
calc.redo();                                // 0.3333333333
```
