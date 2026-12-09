# Mopal

## Overview

Mopal (MP) is a compact, general-purpose language that uses ASCII typography — arrows, carets, and directional compounds — to make data flow visible in source code. It borrows familiar structure from Kotlin and Python (`var`/`val`, `fn`, braces, prefix-parenthesized parse output) while adding directional operators (`<-`, `->`, `+<`, `-<`, `*<`, `/<`) that carry both syntax and intent. The design bet: a program that reads like a flowchart is easier to reason about than one that reads like prose.

**Status convention.** Parts marked *(planned, Lab N)* are specified but not implemented yet. Everything else describes what the implementation does today (through Lab 3).

## Host language and build

- **Host language:** Kotlin 2.0.20
- **Version metadata:** `build.gradle.kts`
- **Build:** `./build.sh`
- **Setup:** A fresh clone requires JDK 21+ and Gradle. Run `./build.sh` to download dependencies and compile the Kotlin source into an executable JAR.

## Running it

| Command | What it does |
| :--- | :--- |
| `./run <file>` | Executes a program. *(planned, Lab 4)* Today the file is read, scanned and discarded: nothing runs and the exit code is `0`. Use `--eval`. |
| `./run --lex <file>` | Prints the token stream (see *Token output format*). |
| `./run --parse <file>` | Prints the parsed tree. With `--lex` as well, the token stream is printed first (only if parsing succeeded), then the tree. |
| `./run --eval <file>` | Evaluates each expression in order and prints its value. Stops at the first runtime error. |
| `./run` | Starts the REPL (prompt `> `). Every expression's value is printed; errors are printed and the prompt returns. |

**Exit codes:** `0` on success, `65` on lexical or syntax error (also when the file cannot be read), `70` on runtime error.

## File extension

`.mp`

---

## Lexical structure

### Keywords

Reserved; cannot be used as identifiers.

| Keyword | Purpose |
| :--- | :--- |
| `var` | declare a mutable variable *(planned, Lab 4)* |
| `val` | declare an immutable value; cannot be reassigned *(planned, Lab 4)* |
| `fn` | declare a function *(planned, Lab 5)* |
| `ret` | return a value from a function *(planned, Lab 5)* |
| `if` | conditional statement *(planned, Lab 5)* |
| `else` | alternative branch of an `if` *(planned, Lab 5)* |
| `while` | loop while the condition is true *(planned, Lab 5)* |
| `and` | logical operator |
| `or` | logical operator |
| `true` / `false` | boolean literals |
| `nil` | nil literal (lowercase) |

The keywords marked *planned* are already scanned as keywords, so they cannot be used as identifiers, but the parser does not accept them yet.

`print` and `err` are not keywords. They are native functions provided in the global environment (see *Native functions*) and are reached with the pipe: `expr -> print`, `"message" -> err`.

### Operators

Listed from lowest to highest precedence. Higher numbers bind tighter.

| Operator | Category | Operands | Associativity | Precedence |
| :--- | :--- | :--- | :--- | :--- |
| `<-` | assignment | binary | right | 1 |
| `+<` | compound assign (add) | binary | right | 1 |
| `-<` | compound assign (sub) | binary | right | 1 |
| `*<` | compound assign (mul) | binary | right | 1 |
| `/<` | compound assign (div) | binary | right | 1 |
| `->` | function pipe | binary | left | 2 |
| `or` | logical | binary | left | 3 |
| `and` | logical | binary | left | 4 |
| `==` | equality | binary | left | 5 |
| `!=` | equality | binary | left | 5 |
| `<` | relational | binary | left | 6 |
| `>` | relational | binary | left | 6 |
| `<=` | relational | binary | left | 6 |
| `>=` | relational | binary | left | 6 |
| `+` | arithmetic | binary | left | 7 |
| `-` | arithmetic | binary | left | 7 |
| `*` | arithmetic | binary | left | 8 |
| `/` | arithmetic | binary | left | 8 |
| `-` | negation | unary | right | 9 |
| `!` | logical negation | unary | right | 9 |

Notes:

- **Compound assignment:** `x +< 5` ≡ `x <- x + 5`, `x *< n` ≡ `x <- x * n`. The left side must be a name, otherwise it is a syntax error (exit 65). Assignment is strict: the name must already exist, otherwise it is a runtime error (exit 70). Assigning to a `val` is also a runtime error (exit 70).
- **Maximal munch:** `<-`, `->`, `<=`, `>=`, `==`, `!=`, and every compound-assign form are single tokens. `x<-1` is assignment; write `x < -1` to compare against a negative number.
- **No chained comparisons:** `a < b < c` parses as `(a < b) < c` and compares a boolean against `c`, which is a runtime error. Write `a < b and b < c`.
- **Two unary operators.** `-` negates numbers (any other operand is a runtime error). `!` follows truthiness: it accepts any value and always returns a boolean (see *Semantics*). No `not` keyword — `!` is the symbol for logical negation.
- **`->` precedence:** `->` binds *looser* than comparison and arithmetic. `a + b -> f` is `(a + b) -> f`; `a > b -> f` is `(a > b) -> f`. This makes `cond -> print` and `cond -> err` read as intended. Chained pipes are left-associative: `a -> f -> g` = `(a -> f) -> g` = `g(f(a))`.

### Literals

| Kind | Syntax | Produces |
| :--- | :--- | :--- |
| number | `42`, `3.14` | floating-point value (all numbers are floats) |
| string | `"hello"` | string value; may span lines; no escapes |
| boolean | `true`, `false` | boolean value |
| nil | `nil` | null value |

- **Negative numbers:** `-1` is *not* a literal; it is unary `-` applied to `1`.
- **Casing matters:** `true`, `false` and `nil` are all lowercase.
- **Number syntax:** digits, optionally followed by `.` and more digits. `.5` and `5.` are scan errors (the `.` is an invalid character). Exponents are not supported: `1e5` scans as the number `1` followed by the identifier `e5`.

### Identifiers

- **Start characters:** letters (any Unicode letter), underscores
- **Continue characters:** letters, digits, underscores
- **Case-sensitive:** yes
- **Restrictions:** cannot match a keyword; cannot start with a number or symbol

### Comments

- **Line comments:** `^^` to end of line
- **Block comments:** `^^^` to open and `^^^` to close (non-nesting)
- **Unterminated block comment:** scan error
- A single `^` is a scan error.
- *Harness note:* `comment_prefix` in `tests/lab*/manifest.json` is set to `^^`.

### Whitespace and termination

- **Whitespace significant:** no
- **Expression separator:** `<>` — **optional**. Expressions are split greedily: after parsing one expression, the parser stops as soon as the next token cannot continue it (i.e. is not a binary operator, `<-`-family operator, or `->`). `<>` may be written after any expression and is silently consumed. At most one `<>` is consumed after an expression; a second one in a row (or one at the start of the file) is a syntax error (`Expect expression.`).
- **Block delimiters:** curly braces `{ }` — scanned as tokens, but no grammar rule uses them yet *(planned, Lab 4)*
- **Grouping delimiters:** parentheses `( )`
- **Consequence of greedy split:** a binary operator at the start of a line *continues* the previous expression. `1` followed by `-2` on the next line parses as `1 - 2`. Write `(-1)` or append `<>` when two separate expressions are intended.

### Characters not in the language

Any character not listed above produces a scan error (`Invalid Char: <c> at line: N`), including `,` and `.`.

`=`, `;` and `?` are a special case. The scanner currently turns them into tokens (`EQUAL`, `SEMICOLON`, `QUESTION`) instead of rejecting them, but no grammar rule accepts any of these tokens, so a program containing one is a **syntax error** (exit 65) when it is parsed, not a scan error. Under `--lex` they are printed as ordinary tokens and the exit code is `0`. `==` and `!=` are the only accepted forms using those symbols.

---

## Token output format

`--lex` prints one line per token, **including the final EOF token**:

```
Token(type=<TYPE>, lexeme=<lexeme>, literal=<literal>, line=<line>)
```

`literal` is `null` except for numbers (the `Double` value, e.g. `1.0`) and strings (the text without quotes). A string token's lexeme keeps its quotes. The EOF token has lexeme `empty`.

```
var res <- 1
```

prints:

```
Token(type=VAR, lexeme=var, literal=null, line=1)
Token(type=IDENTIFIER, lexeme=res, literal=null, line=1)
Token(type=ASSIGN, lexeme=<-, literal=null, line=1)
Token(type=NUMBER, lexeme=1, literal=1.0, line=1)
Token(type=EOF, lexeme=empty, literal=null, line=1)
```

Each token carries: `type`, `lexeme`, `literal` (parsed value when applicable), `col`, `line`. The `col` field exists but `--lex` does not print it. Frozen as of Lab 1; changes are recorded in the changelog.

---

## Grammar

### Expression grammar (Lab 2)

```text
expression  → assignment ;
assignment  → pipe ( ( "<-" | "+<" | "-<" | "*<" | "/<" ) assignment )? ;
pipe        → logic_or ( "->" logic_or )* ;
logic_or    → logic_and ( "or" logic_and )* ;
logic_and   → equality ( "and" equality )* ;
equality    → comparison ( ( "==" | "!=" ) comparison )* ;
comparison  → term ( ( "<" | ">" | "<=" | ">=" ) term )* ;
term        → factor ( ( "+" | "-" ) factor )* ;
factor      → unary ( ( "*" | "/" ) unary )* ;
unary       → ( "-" | "!" ) unary | primary ;
primary     → NUMBER | STRING | "true" | "false" | "nil"
            | IDENTIFIER | "(" expression ")" ;
```

Precedence is encoded by rule order (lowest first). Left-associative levels loop (`( op next )*`); `assignment` and `unary` call themselves, making them right-associative.

The left side of an assignment is parsed as a normal expression and then checked: if it is not a plain name the parser reports `Invalid assignment target.` (syntax error, exit 65).

**Calls are not wired in yet** *(planned, Lab 5)*. The intended rule is:

```text
call        → primary ( "(" ( expression ( "," expression )* )? ")" )* ;
unary       → ( "-" | "!" ) unary | call ;
```

Until then `unary` goes straight to `primary`, so `f(5)` parses as two expressions, `f` and `(5)`. The scanner also has no `,` token yet, so a comma is a scan error.

### Statement grammar *(planned, Lab 4 onward)*

```text
program     → ( statement )* EOF ;
statement   → decl | fnDecl | ifStmt | whileStmt | retStmt | block | exprStmt ;
decl        → ( "var" | "val" ) IDENTIFIER "<-" expression "<>"? ;
fnDecl      → "fn" IDENTIFIER "(" ( IDENTIFIER ( "," IDENTIFIER )* )? ")" block ;
ifStmt      → "if" "(" expression ")" block ( "else" ( block | ifStmt ) )? ;
whileStmt   → "while" "(" expression ")" block ;
retStmt     → "ret" expression "<>"? ;
block       → "{" ( statement )* "}" ;
exprStmt    → expression "<>"? ;
```

Conditions are always parenthesized. Blocks are always braces. The dangling `else` binds to the nearest unmatched `if`. Today the parser's top level is a sequence of expressions only.

### Multiple expressions in one file

A file is a sequence of expressions (Lab 2) or statements (Lab 4+), each optionally followed by `<>`. `--parse` prints one line per expression.

### AST node types

| Node | Fields | Notes |
| :--- | :--- | :--- |
| `Literal` | `value: Any?` | number, string, boolean, or null |
| `Variable` | `name: Token` | an identifier reference; prints as the lexeme |
| `Unary` | `operator: Token`, `right: Expr` | prefix `-` and `!` |
| `Binary` | `left: Expr`, `operator: Token`, `right: Expr` | every binary operator except the assignment family: arithmetic, comparison, equality, `and`, `or`, `->` |
| `Assign` | `name: Token`, `operator: Token`, `value: Expr` | `<-`, `+<`, `-<`, `*<`, `/<`; the target is always a name |
| `Grouping` | `expression: Expr` | source parentheses |
| `Call` | `callee: Expr`, `args: List<Expr>` | function invocation *(planned, Lab 5)* |

The `operator` field stores the **whole token**, not just the lexeme, so the line and column survive for runtime error messages.

---

## Parse output format

Prefix parenthesized form: the operator first, then operands.

```
(+ 1.0 (* 2.0 3.0))
```

- **Groupings** print as `(group <expr>)`.
- **Numbers** print as floating-point (`1` → `1.0`, `3.14` → `3.14`). This is the *parse* format only; evaluated values print differently (see *Value printing*).
- **Strings** print without surrounding quotes.
- **Booleans** print as `true` / `false`.
- **Nil** prints as `nil`.
- **Variables** print as their lexeme.
- **Calls** print as `(call <callee> <arg1> <arg2> …)` *(planned, Lab 5)*.
- **Operators** print using the operator's lexeme, e.g. `(<- x 1.0)`, `(- 5.0)`, `(-> a f)`, `(*< x 2.0)`.

| Source | `--parse` output |
| :--- | :--- |
| `1 + 2 * 3` | `(+ 1.0 (* 2.0 3.0))` |
| `1 - 2 - 3` | `(- (- 1.0 2.0) 3.0)` |
| `-(1 + 2)` | `(- (group (+ 1.0 2.0)))` |
| `!true` | `(! true)` |
| `a or b and c` | `(or a (and b c))` |
| `a == b < c` | `(== a (< b c))` |
| `x <- y <- 1` | `(<- x (<- y 1.0))` |
| `a -> f -> g` | `(-> (-> a f) g)` |
| `x *< 2` | `(*< x 2.0)` |
| `"hi" -> print` | `(-> hi print)` |
| `factorial(5)` | *(planned, Lab 5: `(call factorial 5.0)`)*. Today: two lines, `factorial` and `(group 5.0)`. |

---

## Semantics

### Values and types

Four runtime types: **number** (Kotlin `Double`), **string** (`String`), **boolean** (`Boolean`), **nil** (`null`). Functions are also values. Today the only functions are the native `print` and `err`, represented by the `MPCallable` interface. User-defined functions, represented by a `Closure` holding the parameter list, body, and enclosing environment, are *(planned, Lab 5)*.

### Value printing

Applies to `--eval`, the REPL, and `print`.

- **Numbers:** printed in plain decimal notation, never scientific. Whole numbers drop the trailing `.0` (`2 + 3` prints `5`); other numbers print normally (`3.5`, `0.0001`). Very large results print every digit (`10000000000 * 10000000000` prints `100000000000000000000`). `-0` prints `0`. A result past the double range prints `Infinity`.
- **Nil:** `nil`
- **Strings:** printed without quotes (`"hi" + " there"` prints `hi there`)
- **Booleans:** `true` / `false`
- **Functions:** `<native fn>`

### Truthiness

Only `false` and `nil` are falsey. `0`, `""`, and empty strings are **truthy**. Truthiness is used by `!`, `and`, `or`, and, once they exist, `if` and `while` conditions. *(planned, Lab 5)* A condition of any type is accepted and tested for truthiness; it is not a runtime error.

### Operator semantics

- **Arithmetic** `+ - * /`: numeric operands only. `+` on two strings concatenates. Mixing a number and a string is a runtime error (no implicit coercion).
- **Comparison** `< > <= >=`: both operands must be numbers; strings and booleans are not ordered. Always returns a boolean.
- **Equality** `== !=`: defined across all types; different types are never equal. `nil == nil` is `true`. `nil == 0` is `false`. Numbers are compared as host `Double` objects, so `0 == -0` is `false`.
- **`!` negation:** follows truthiness. `!x` evaluates to `true` when `x` is `false` or `nil`, and to `false` for every other value. `!0` is `false`, `!"hi"` is `false`, `!nil` is `true`. Always returns a boolean.
- **Unary `-`:** number operand only.
- **Division by zero:** runtime error (exit 70), not IEEE 754 `Infinity`. Reason: `Infinity` silently flows through later arithmetic and hides the bug, while an error points at the line where the program went wrong. The check is on the divisor, so `x /< 0` is also an error.
- **`and` / `or`:** short-circuit; return the last evaluated operand. `x and y` evaluates `y` only when `x` is truthy.
- **`->` pipe:** `a -> f` calls `f(a)`. Chained: `a -> f -> g` means `g(f(a))`. Both sides are evaluated first, left then right; piping into something that is not a function is a runtime error (`Can only pipe into a function.`).

### Scope and bindings

Implemented (Lab 3):

- **One global environment.** Name → binding, where each binding records whether it is mutable. In the REPL one environment lasts for the whole session, so bindings survive between lines.
- **Pre-defined bindings:** `print` and `err`, both immutable.
- **Undefined name:** runtime error (exit 70) when read (`Undefined variable 'x'.`).
- **Assignment is strict:** the name must already exist (`Undefined variable 'x'.` otherwise) and must be mutable (`Cannot assign to immutable 'x'.`). Compound forms read the current value, apply the operator, and store the result. An assignment evaluates to the new value.
- **Assigning to a non-name:** `1 <- 2` is a static error at parse time (`Invalid assignment target.`, exit 65).
- Because declarations do not exist yet, no user-defined variable can be created, so every assignment to a user name currently fails.

Planned (Lab 4):

- **Mutable declaration:** `var name <- expr` introduces a rebindable binding.
- **Immutable declaration:** `val name <- expr` introduces a binding that cannot be reassigned. Assigning to a `val` is a runtime error (exit 70).
- **Redeclaration in the same scope:** static where detectable, otherwise runtime error.
- **Shadowing:** allowed in nested scopes; the inner binding hides the outer until scope exit.
- **Uninitialized variable:** impossible — every declaration requires an initializer.

### Control flow and functions *(planned, Lab 5)*

- **Logical operators return:** the last evaluated operand, not a coerced boolean *(implemented)*.
- **Dangling else:** binds to the nearest unmatched `if`.
- **Closure capture of a loop variable:** shared per loop (single binding reused). Per-iteration capture is deferred.
- **Function with no `ret`:** returns `nil`.
- **Arity mismatch:** runtime error with message `"expected N arguments but got M"` (exit 70).

### Native functions

| Name | Arguments | Returns | Notes |
| :--- | :--- | :--- | :--- |
| `print` | 1 (any) | `nil` | Writes the printed form of the argument (see *Value printing*) to stdout followed by newline. |
| `err` | 1 (any) | `nil` | Writes the printed form of the argument to stderr followed by newline. It does **not** raise a runtime error and does not change the exit code. |

Reach them with the pipe: `expr -> print`, `"message" -> err`.

Both return `nil`, and `--eval` and the REPL print the value of every expression, so `"hi" -> print` outputs `hi` and then `nil`.

---

Messages: `Expect expression.`, `Expect ')' after expression.`, `Invalid assignment target.`, `Expression nested too deeply.`

Syntax errors:

```
[line 3] Error at 'foo': Expect expression.
[line 7] Error at end: Expect ')' after expression.
```

Messages: `Expect expression.`, `Expect ')' after expression.`, `Invalid assignment target.`, `Expression nested too deeply.`

Runtime errors print a `[line N]` prefix, `Runtime error:` and a message to stderr:

```
[line 4] Runtime error: Division by zero.
```

The line is the line of the offending operator (or of the name, for variable errors). Messages: `Operand must be a number.`, `Operands must be numbers.`, `Operands must be two numbers or two strings.`, `Division by zero.`, `Undefined variable 'x'.`, `Cannot assign to immutable 'x'.`, `Can only pipe into a function.`, `Expression nested too deeply.`

Lexical errors (`Invalid Char: @ at line: 2`, `Unterminated string at line: 5`, `Unterminated block comment at line: 3`) are reported on stderr. In file mode the output is a framed dump of the scanned tokens, with each error token shown as its message, and nothing is parsed:

```
XXXXXX ERR TOKEN DUMP XXXXXX
...
XXXXXXXXXXXXXXXXXXXXXXXXXXXX
```

An unreadable file prints `ERROR: cannot read '<path>': <reason>`. In the REPL only the error messages are printed.

| Failure | Exit code |
| :--- | :--- |
| lexical error (invalid char, unterminated string/comment) | 65 |
| syntax error | 65 |
| file cannot be read | 65 |
| runtime error | 70 |

**File mode** stops at the first runtime error: earlier output stays, later expressions are not evaluated, and the exit code is 70. **REPL mode** prints the error and returns to the prompt; the rest of that line is skipped and earlier bindings are kept.

**Deep nesting:** an expression nested deeper than the host stack allows is reported instead of crashing: a syntax error (65) from the parser, a runtime error (70) from the evaluator, and an `ERROR:` message with exit 65 when `--parse` prints it.

Error recovery: after a parse error, the parser discards tokens up to the next `<>` **or** to a token that plausibly begins a new statement (`var`, `val`, `fn`, `if`, `while`, `ret`, `{`, `}`). One bad expression does not lose the rest of the file.

---

## Testing conventions

| Folder | Activity | Mode | Flag |
| :--- | :--- | :--- | :--- |
| `tests/lab1` | Scanner | sidecar | `--lex` |
| `tests/lab2` | Parser | sidecar | `--parse` |
| `tests/lab3` | Evaluator | inline | `--eval` |
| `tests/lab4` | Context | inline | nil |
| `tests/lab5` | Functions | inline | nil |

`tests/lab4` and `tests/lab5` run `./run <file>` with no flag, which is not implemented yet.

Run locally with:

```bash
curl -sSL https://raw.githubusercontent.com/WhiteLicorice/cmsc-124-harness/v1.1/run_tests.py -o run_tests.py
./build.sh
python3 run_tests.py tests/lab1
```

Specific tests: `tests/lab1/operators.mp`, `tests/lab1/comments.mp`, `tests/lab2/precedence.mp`, `tests/lab2/pipe.mp`, `tests/lab2/calls.mp`.

---

## Sample code

This program needs Lab 4 (`var`, `val`, `while`, blocks) and Lab 5 (`fn`, `if`, calls), so it does not run yet.

```text
fn factorial(n) {
  var res <- 1
  while (n > 1) {
    res *< n
    n -< 1
  }
  ret res
}

val ans <- factorial(5)
if (ans > 100) { ans -> print } else { "Too small" -> err }
```

Intended output (stdout):

```text
120
```

What runs today, with `--eval`:

```text
(2 + 3) * 4 -> print
```

prints `20` and then `nil`.

---

## Design rationale

- **`fn` and `val`** — kept over `funct` and (dropped) `val`. `fn` is short, familiar from Rust/Zig, and matches the sample. `val`/`var` is a well-known mutability distinction (Kotlin, Scala); dropping `val` would cost expressiveness for no payoff, and `<-` naturally marks the "write into" direction that a `val` forbids.
- **`print` and `err` as native functions rather than keywords** — the language is pipe-shaped. `expr -> print` composes with the operator the language is built around; a keyword `print` would force a second syntactic form (`>>` or `print expr`) and complicate `pipe`'s grammar. Making them functions means the sample `ans -> print` and `"Too small" -> err` are single expressions, not statement special-cases.
- **Braces and parenthesized conditions** — chosen over indentation because error recovery needs an explicit sync token, and because conditions in `if (…)` / `while (…)` avoid the `a > b -> f` precedence trap when a comparison result is piped. Wrapping the condition in `()` makes intent impossible to misread.
- **`<>` optional** — the spec's grammar already permits `"<>"?`. Writing it on every line is friction with no payoff given greedy expression parsing. It remains a real token so error recovery has something to sync on, and so ambiguous cases like `1` followed by `-2` can be disambiguated by appending it.
- **Standard C-style precedence** for logical and comparison operators: `or` < `and` < `==`/`!=` < `<`/`>`/`<=`/`>=`. The original draft put `and`/`or` at the same level and `==`/`<` at the same level; splitting them matches what programmers expect from every mainstream language and makes `a or b and c` = `(or a (and b c))` and `a == b < c` = `(== a (< b c))` intuitive.
- **`->` binds looser than comparison and arithmetic** — put at precedence 2, between assignment and `or`. `a + b -> f` = `(a + b) -> f`; `a > b -> f` = `(a > b) -> f`. This is what the pipe-to-`print`/`err` idiom demands.
- **Compound assignments** `+<` `-<` `*<` `/<` — the trailing `<` marks "write into" and preserves the directional theme. Right-associative: `x +< y +< z` reads as `x <- x + (y <- y + z)`, which is what the operator chain naturally suggests.
- **`!` for negation, no `not` keyword** — `!` is the only logical negation form and follows truthiness. `-` negates numbers and `!` negates truthiness, so there are two unary symbols and no keyword spelling of either.
- **Division by zero is an error** — see *Operator semantics*. It keeps a silent `Infinity` from spreading and keeps the error at the line that caused it.
- **Strict assignment** — assigning to an undeclared name is an error rather than creating it, so a typo like `cnt <- 1` is caught instead of silently making a new variable.
- **Features cut:** string escapes (source strings are literal), chained comparison, closures over loop variables per-iteration, and implicit type coercion. Each was cut to keep the evaluator to a weekend.
- **Reversed decisions:** an earlier draft used `funct`, made `print` a keyword with `>>` as alternate spelling, and put `and`/`or` at the same precedence. Each was reverted: `fn` is shorter and standard; `print` as a function composes with the pipe the language is built on; standard C-style precedence is what users expect.

---

## Known limitations

- Strings have no escape sequences, so a `"` inside a string is impossible.
- Block comments do not nest; `^^^` inside a block comment terminates it.
- Evaluated numbers print without a trailing `.0` but `--parse` still prints them in float form (`5` → `5.0`).
- Comparison operators are restricted to numeric operands; string ordering is not yet defined.
- Numbers are compared as host `Double` objects, so `0 == -0` is `false`.
- A number that overflows the double range becomes `Infinity` and prints as such.
- There are no declarations yet, so variables cannot be created; only the global `print` and `err` exist. Bindings do persist between REPL lines.
- There are no calls and no user-defined functions yet; `-> print` and `-> err` are the only function use. Blocks, `if` and `while` are also not parsed yet.
- `=`, `;` and `?` are scanned as tokens and rejected by the parser instead of by the scanner (see *Characters not in the language*).
- `./run <file>` without a flag does nothing yet; use `--eval`.

---

## Changelog

**Lab 1 (scanner)** — initial design:

- Keywords: `var`, `funct`, `if`, `else`, `while`, `and`, `or`.
- Operators: `<-` assignment and the compound forms `+<`, `-<`, `*<`, `/<` (right-associative, lowest precedence). `and` and `or` share one level, and `==`, `!=`, `<`, `>`, `<=`, `>=` share one level. `->` ("function output", left-associative) sits above those and below `+` and `-`. Then `+`/`-`, then `*`/`/`, then unary `-`. There is no `!`.
- Literals: numbers `42`, `3.14` and `-1` (integer or float values), strings `"hello"`, `true` / `false`, and nil written `NONE`.
- Identifiers start with a letter or underscore and continue with letters, digits and underscores. They are case-sensitive and cannot match a keyword.
- Comments: `^^` line comments; `^^^` opens and closes block comments, which do not nest.
- Whitespace is not significant. `<>` is the statement terminator. Curly braces delimit blocks and parentheses group.
- Printing: integers print whole (`5`), floats as `5.0`, nil as `NONE`, and strings inside double quotes. `+` on strings concatenates, equality across types is false, and division by zero is a runtime error.
- Running: `./run <file>` (from Lab 4), `--lex`, `--parse`, `--eval`, and `./run` for the REPL. The testing table called the scanner flag `--tokenize`. Exit codes: `0` success, `65` syntax error, `70` runtime error.
- File extension `.mp`; host language Kotlin 2.0.20.
- Token output format, grammar, parse output, truthiness, scope, control flow, native functions, errors, sample code, rationale and limitations were still template placeholders.

**Lab 2 (parser)** — language changed from the initial design:

- Keywords: `funct` is now `fn`; `val` and `ret` added; `true`, `false` and `nil` are reserved words.
- `print` and `err` are not keywords. They are native functions reached with the pipe (an earlier draft had `print` as a keyword with `>>` as an alternate spelling).
- The nil literal is spelled `nil`, not `NONE`, and prints as `nil`.
- `-1` is no longer a literal: it is unary `-` applied to `1`. All numbers are floats (no separate integer type), so `5` prints as `5.0` (revised again in Lab 3). `.5`, `5.` and exponents are not numbers.
- Strings may span lines and have no escape sequences. An unterminated string is a scan error. An unterminated block comment is a scan error, and so is a single `^`.
- Maximal munch: `<-`, `->`, `+<`, `-<`, `*<`, `/<`, `<=`, `>=`, `==`, `!=` and `<>` are single tokens, so `x<-1` is an assignment and a comparison with a negative number is written `x < -1`.
- `=`, `;` and `?` declared not part of the language. The scanner still emits tokens for them (see *Characters not in the language*).
- The scanner flag is `--lex` throughout (the testing table said `--tokenize`). Each token carries `type`, `lexeme`, `literal`, `col` and `line`, and the format is frozen. Exit code `65` now covers lexical errors as well as syntax errors.
- Precedence redesigned. `or` is now below `and` (they shared one level). Equality (`==`, `!=`) is now below the relational operators (`<`, `>`, `<=`, `>=`); they shared one level. Arithmetic and unary were renumbered.
- `->` moved from above comparison to below `or` (precedence 2, left-associative), so `a + b -> f` is `(a + b) -> f` and `cond -> print` reads as intended. It is now called the function pipe: `a -> f` means `f(a)`.
- `!` added as a second unary operator beside `-`, with the same right-associativity and precedence. It follows truthiness.
- Assignment (`<-`) and the compound forms (`+<`, `-<`, `*<`, `/<`) are right-associative at the lowest precedence. `x +< 5` means `x <- x + 5`. The left side must be a name; the parser enforces this from Lab 3, when the `Assign` node is added.
- `<>` changed from the statement terminator to an optional expression separator. Expressions are split greedily, so a binary operator at the start of a line continues the previous expression, and `<>` disambiguates when two expressions are intended.
- Error recovery: after a syntax error the parser skips to the next `<>` or to a statement-starting token (`var`, `val`, `fn`, `if`, `while`, `ret`, `{`, `}`). Syntax errors print as `[line N] Error at 'x': message` (or `at end`).
- `--parse` output defined: prefix-parenthesized form, groupings as `(group …)`, numbers in float form, strings without quotes, one line per expression.
- AST node types defined (`Literal`, `Variable`, `Unary`, `Binary`, `Grouping`, `Call`); the operator field stores the whole token so line numbers survive to runtime errors.
- Statement grammar sketched for Lab 4 onward, with parenthesized conditions, brace blocks and `else` binding to the nearest `if`. The `call` rule is specified but not wired into `unary` yet.
- Placeholder sections filled in: truthiness (only `false` and `nil` are falsey), equality (different types are never equal, `nil == nil` is true), scope, control flow and native functions.

**Lab 3 (evaluator)** — decide language name

- `nil` is lowercase everywhere (the keyword table and the casing note said uppercase).
- `--lex` format changed from "lexemes on one line" to one `Token(...)` line per token including EOF; `col` is not printed.
- `=`, `;`, `?` documented as tokens that the parser rejects, not scan errors; `,` and `.` documented as scan errors.
- `!` documented as following truthiness (the operator notes said "negates booleans").
- `Assign` node added to the AST table; `Binary` no longer covers the assignment family; `Call` marked planned.
- The `call` grammar rule is marked planned and removed from the live expression grammar (it was never referenced by `unary`).
- Value printing: numbers drop `.0` and never use scientific notation; strings print without quotes; functions print `<native fn>`. This replaces "5 prints 5.0" and "strings are quoted by print".
- `err` writes to stderr and returns `nil`; it does not raise a runtime error. `print` and `err` accept any value.
- Runtime error text updated to the real messages (`Division by zero.`, etc.); file-mode and REPL behavior, scan error dump, and unreadable-file exit code documented.
- Truthiness: `if`/`while` conditions are tested for truthiness instead of raising an error for non-booleans.
- Scope section split into implemented (one strict global environment, persistent in the REPL) and planned (declarations, shadowing).
- The known limitations about REPL bindings, `5.0` printing and `--eval` function calls are replaced with the current ones.
- Division-by-zero rationale, strict assignment and the `!` rationale added; the `x == false` negation line is removed.
- Identifier rule documented as any Unicode letter, digit or underscore.
- `<>` rule: at most one is consumed after an expression.
- `./run <file>` documented as not implemented yet.
