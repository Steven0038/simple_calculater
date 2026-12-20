# Simple Calculator (Java 21)

[繁體中文](README.md) | **English**

A pure **Java 21**, zero-framework high-precision calculator featuring arithmetic operations (`+`, `-`, `*`, `/`), clear, high-precision decimals (`BigDecimal`), negative / `-0` normalization, fail-fast validation, and bounded LIFO Undo / Redo history.

## 🌐 Live Demo on AWS EKS (Shared EKS Cluster & ALB — Zero Extra Cost)

- **🧮 Interactive Calculator UI**: http://k8s-spinthew-spinthew-0a6fa3de26-114559061.us-east-1.elb.amazonaws.com/calculator
- **💚 Health Check**: http://k8s-spinthew-spinthew-0a6fa3de26-114559061.us-east-1.elb.amazonaws.com/calculator/health

> Powered purely by JDK 21's built-in `com.sun.net.httpserver.HttpServer` (zero external runtime dependencies), featuring real-time keypad/keyboard input, live LIFO Undo/Redo stack inspection, and one-click demos for lossless snapshot restoration (`1 ÷ 3 → × 0 → Undo`) and fail-fast division-by-zero protection.

## Architecture Diagrams

### 1. Component & Design Pattern Architecture (Facade + Command + Memento + Strategy)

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

### 2. Lossless Undo / Redo Snapshot Sequence (Avoiding Inverse-Operation Precision Loss)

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

## Design Patterns & Architecture Rationale

| Pattern | Classes | Motivation |
| :--- | :--- | :--- |
| **Command Pattern** | `CalculationCommand`, `BinaryOperationCommand`, `UnaryApplyCommand`, `ClearCommand` | Encapsulates every operation as an object, decoupling callers from execution logic and enabling clean, extensible Undo / Redo (Open-Closed Principle). |
| **Lightweight Memento (Snapshot)** | Immutable `previousValue` inside each Command | **Avoids inverse-operation pitfalls**: `clear()`, `× 0`, and repeating decimals (e.g., `1 ÷ 3 = 0.333333`, multiplying back by `3` yields `0.999999 ≠ 1`) cannot be losslessly reversed via inverse math; snapshotting the pre-execution value guarantees $O(1)$ exact restoration. |
| **Strategy Pattern** | `Operation` Enum | Encapsulates `+`, `-`, `*`, `/` without sprawling conditionals and centralizes division-by-zero checks (`compareTo(BigDecimal.ZERO) == 0` catches `0`, `0.00`, `-0.0`). |
| **Facade** | `Calculator` | Exposes an intuitive API supporting both binary operations (`calculate(a, op, b)`) and chained stateful operations (`add`, `subtract`, `multiply`, `divide`, `clear`). |

## Engineering Highlights

1. **Bounded `ArrayDeque` instead of legacy `java.util.Stack`**: Avoids `Vector`'s unnecessary synchronization overhead and enforces a configurable `maxHistorySize` (`removeLast()`), preventing unbounded memory growth (OOM) in long-running processes.
2. **Internal vs. Display Precision Separation**: Uses `BigDecimal` exclusively (no `double` API to eliminate IEEE-754 binary floating-point drift). Internal division keeps 10 decimal places (`RoundingMode.HALF_UP`) to avoid intermediate rounding errors while guaranteeing at least 6 decimal digits of display precision.
3. **Fail-Fast State Integrity**: All commands validate operands and division-by-zero upon construction; invalid operations never corrupt the current value or Undo / Redo stacks.
4. **Negative & `-0` Normalization**: Mathematically zero values are normalized to `BigDecimal.ZERO`, eliminating `-0` or `-0.000000` artifacts.

## Quick Start

```bash
# Compile, run all unit tests, and enforce JaCoCo coverage (>= 90%)
mvn verify
```

Coverage report is generated at: `target/site/jacoco/index.html`

## Usage Example

```java
Calculator calc = new Calculator();

calc.calculate("1", Operation.DIVIDE, "3"); // 0.3333333333
calc.getDisplayResult();                    // "0.333333"
calc.multiply("0");                         // 0
calc.undo();                                // 0.3333333333 (lossless restore)
calc.undo();                                // 0
calc.redo();                                // 0.3333333333
```
