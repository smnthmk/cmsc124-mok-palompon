import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

private fun fail(message: String): Nothing {
    System.err.println("ERROR: $message")
    exitProcess(65)
}

private fun dumpTokens(tokens: List<Token>) {
    for (token in tokens) {
        println("Token(type=${token.type}, lexeme=${token.lexeme}, literal=${token.literal}, line=${token.line})")
    }
}

// file mode only, the repl prints just the error messages
private fun dumpScanErrors(tokens: List<Token>) {
    System.err.println("XXXXXX ERR TOKEN DUMP XXXXXX")

    for (token in tokens.filter { it.type != TokenType.EOF }) {
        when (token.type) {
            TokenType.ERROR -> System.err.println(token.lexeme)
            else -> System.err.println(token)
        }
    }

    System.err.println("XXXXXXXXXXXXXXXXXXXXXXXXXXXX")
}

// null on a syntax error, the parser has already printed it
private fun parseOrNull(tokens: List<Token>): List<Expr>? {
    val parser = TokenParser(tokens)
    val exprs = parser.parse()
    return if (parser.hadError) null else exprs
}

// shared by the repl and --eval, stops at the first runtime error
private fun runExprs(evaluator: TokenEvaluator, exprs: List<Expr>) {
    for (expr in exprs) {
        if (!evaluator.interpret(expr)) break
    }
}

// one evaluator for the whole session so variables persist between lines
private fun runRepl() {
    val evaluator = TokenEvaluator()
    while (true) {
        print("> ")
        val line = readLine() ?: break
        if (line.isBlank()) continue

        val scanner = TokenScanner(line)
        val tokens = scanner.scanTokens()
        if (scanner.errorOccured) {
            tokens.filter { it.type == TokenType.ERROR }.forEach { System.err.println(it.lexeme) }
            continue
        }

        val exprs = parseOrNull(tokens) ?: continue
        runExprs(evaluator, exprs)
        evaluator.hadError = false   // an error must not end the session
    }
}

fun main(args: Array<String>) {
    val lex = args.contains("--lex")
    val parse = args.contains("--parse")
    val eval = args.contains("--eval")
    val path = args.firstOrNull { !it.startsWith("-") }
    // no file, start the repl
    if (path == null) { runRepl(); return }

    val source = try {
        Files.readString(Path.of(path), StandardCharsets.UTF_8)
    } catch (error: Exception) {
        fail("cannot read '$path': ${error.message}")
    }

    val scanner = TokenScanner(source)
    val tokens = scanner.scanTokens()

    if (scanner.errorOccured) {
        dumpScanErrors(tokens)
        exitProcess(65)
    }

    when {
        parse -> {
            val exprs = parseOrNull(tokens) ?: exitProcess(65)
            if (lex) dumpTokens(tokens)

            val printer = AstPrinter()
            for (expr in exprs) {
                // huge trees can overflow the stack while printing
                try {
                    println(printer.print(expr))
                } catch (e: StackOverflowError) {
                    System.err.println("ERROR: expression nested too deeply to print")
                    exitProcess(65)
                }
            }
        }
        lex -> dumpTokens(tokens)
        eval -> {
            // syntax error exits 65, runtime error exits 70
            val exprs = parseOrNull(tokens) ?: exitProcess(65)
            val evaluator = TokenEvaluator()
            runExprs(evaluator, exprs)
            if (evaluator.hadError) exitProcess(70)
        }
    }
}