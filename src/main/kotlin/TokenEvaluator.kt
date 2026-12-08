class TokenEvaluator{
    class EvalError: RuntimeException()

    var hadError = false

    // slot for a variable, mutable is false for print and err
    class Binding(var value: Any?, val mutable: Boolean)

    // global environment, name -> binding
    val globals = mutableMapOf<String, Binding>()

    // native functions are immutable globals, so x -> print is a lookup plus a call
    init {
        // writes to stdout, returns nil
        globals["print"] = Binding(object : MPCallable {
            override fun call(arg: Any?): Any? { println(stringify(arg)); return null }
        }, false)
        // writes to stderr, returns nil
        globals["err"] = Binding(object : MPCallable {
            override fun call(arg: Any?): Any? { System.err.println(stringify(arg)); return null }
        }, false)
    }

    fun isTrue(value: Any?): Boolean
    = when(value){
        null -> false
        is Boolean -> value
        else -> true
    }

    fun isEqual(a: Any?, b: Any?): Boolean{
        if(a==null && b==null) return true
        if(a==null) return false
        return a==b
    }

    fun error(token: Token, message: String): EvalError {
        hadError = true
        val where = if (token.type == TokenType.EOF) "end" else "'${token.lexeme}'"
        System.err.println("[line ${token.line}] Error at $where: $message")
        return EvalError()
    }


    // type checks, throw a RuntimeError with the operator token
    private fun checkNumber(op: Token, v: Any?): Double =
        v as? Double ?: throw RuntimeError(op, "Operand must be a number.")

    private fun checkNumbers(op: Token, l: Any?, r: Any?): Pair<Double, Double> {
        if (l is Double && r is Double) return Pair(l, r)
        throw RuntimeError(op, "Operands must be numbers.")
    }

    fun evalUnaryMinus(op: Token, right: Any?): Any = -checkNumber(op, right)
    // numbers add, strings concatenate, anything else is an error
    fun evalPlus(op: Token, left: Any?, right: Any?): Any {
        if (left is Double && right is Double) return left + right
        if (left is String && right is String) return left + right
        throw RuntimeError(op, "Operands must be two numbers or two strings.")
    }
    fun evalMinus(op: Token, left: Any?, right: Any?): Any {
        val (l, r) = checkNumbers(op, left, right); return l - r
    }
    fun evalMultiply(op: Token, left: Any?, right: Any?): Any {
        val (l, r) = checkNumbers(op, left, right); return l * r
    }
    fun evalDivide(op: Token, left: Any?, right: Any?): Any {
        val (l, r) = checkNumbers(op, left, right)
        // division by zero is an error, not Infinity
        if (r == 0.0) throw RuntimeError(op, "Division by zero.")
        return l / r
    }
    fun evalGreater(op: Token, left: Any?, right: Any?): Boolean {
        val (l, r) = checkNumbers(op, left, right); return l > r
    }
    fun evalGreaterEqual(op: Token, left: Any?, right: Any?): Boolean {
        val (l, r) = checkNumbers(op, left, right); return l >= r
    }
    fun evalLess(op: Token, left: Any?, right: Any?): Boolean {
        val (l, r) = checkNumbers(op, left, right); return l < r
    }
    fun evalLessEqual(op: Token, left: Any?, right: Any?): Boolean {
        val (l, r) = checkNumbers(op, left, right); return l <= r
    }
    


    // strict: name must exist and be mutable, x +< 5 is x <- x + 5
    fun evalAssign(expr: Expr.Assign): Any? {
        val name = expr.name.lexeme
        val binding = globals[name]
            ?: throw RuntimeError(expr.name, "Undefined variable '$name'.")
        if (!binding.mutable)
            throw RuntimeError(expr.name, "Cannot assign to immutable '$name'.")

        // evaluate right first, it may change this variable
        val right = evaluate(expr.value)
        val value = when (expr.operator.type) {
            TokenType.ASSIGN -> right
            TokenType.PLUS_ASSIGN -> evalPlus(expr.operator, binding.value, right)
            TokenType.MINUS_ASSIGN -> evalMinus(expr.operator, binding.value, right)
            TokenType.STAR_ASSIGN -> evalMultiply(expr.operator, binding.value, right)
            else -> evalDivide(expr.operator, binding.value, right)
        }
        binding.value = value
        return value
    }

    // a -> f calls f with a, piping into a non-function is an error
    fun evalPipe(op: Token, left: Any?, right: Any?): Any? {
        if (right is MPCallable) return right.call(left)
        throw RuntimeError(op, "Can only pipe into a function.")
    }

    // nil prints nil, numbers in plain decimal without .0, strings without quotes
    fun stringify(value: Any?): String = when (value) {
        null -> "nil"
        is Double ->
            // BigDecimal throws on NaN and Infinity
            if (value.isNaN() || value.isInfinite()) value.toString()
            else java.math.BigDecimal(value.toString()).stripTrailingZeros().toPlainString()
        is MPCallable -> "<native fn>"
        else -> value.toString()
    }

    // prints the value, returns false on a runtime error so the caller can exit 70
    fun interpret(expr: Expr): Boolean {
        return try {
            println(stringify(evaluate(expr)))
            true
        } catch (e: RuntimeError) {
            System.err.println("[line ${e.token.line}] Runtime error: ${e.message}")
            hadError = true
            false
        } catch (e: StackOverflowError) {
            System.err.println("[line ${lineOf(expr)}] Runtime error: Expression nested too deeply.")
            hadError = true
            false
        }
    }

    // walks down without recursion, safe to call after a stack overflow
    private fun lineOf(expr: Expr): Int {
        var e = expr
        while (e is Expr.Grouping) e = e.expression
        return when (e) {
            is Expr.Unary -> e.operator.line
            is Expr.Binary -> e.operator.line
            is Expr.Assign -> e.name.line
            is Expr.Variable -> e.name.line
            is Expr.Grouping, is Expr.Literal -> 1
        }
    }

    fun evaluate(expr: Expr): Any?
    = when(expr){
        is Expr.Literal -> expr.value
        is Expr.Grouping -> evaluate(expr.expression)
        is Expr.Unary -> evalUnary(expr)
        is Expr.Binary -> evalBinary(expr)
        // variable must exist in globals
        is Expr.Variable -> (globals[expr.name.lexeme]
            ?: throw RuntimeError(expr.name, "Undefined variable '${expr.name.lexeme}'.")).value
        // target is a name, not a value, so it is not evaluated first
        is Expr.Assign -> evalAssign(expr)
    }

    fun evalUnary(expr: Expr.Unary): Any?{
        var right = evaluate(expr.right)

        return when(expr.operator.type){
            TokenType.BANG -> !isTrue(right)
            TokenType.MINUS -> evalUnaryMinus(expr.operator, right)
            else -> throw RuntimeError(expr.operator, "Unknown operator")
        }
    }

    fun evalBinary(expr: Expr.Binary): Any?{
        var left = evaluate(expr.left)

        // if left side already gives result, no need to evaluate right side
        if(expr.operator.type == TokenType.OR){
            return if(isTrue(left)) left else evaluate(expr.right)
        }

        if(expr.operator.type == TokenType.AND){
            return if(!isTrue(left)) left else evaluate(expr.right)
        }


        var right = evaluate(expr.right)
        

        return when(expr.operator.type){
            TokenType.EQUAL_EQUAL -> isEqual(left, right)
            TokenType.BANG_EQUAL -> !isEqual(left, right)

            TokenType.PLUS -> evalPlus(expr.operator, left, right)
            TokenType.MINUS -> evalMinus(expr.operator, left, right)
            TokenType.STAR -> evalMultiply(expr.operator, left, right)
            TokenType.SLASH -> evalDivide(expr.operator, left, right)
            TokenType.GREATER -> evalGreater(expr.operator, left, right)
            TokenType.GREATER_EQUAL -> evalGreaterEqual(expr.operator, left, right)
            TokenType.LESS -> evalLess(expr.operator, left, right)
            TokenType.LESS_EQUAL -> evalLessEqual(expr.operator, left, right)
            // both sides evaluated, call right with left
            TokenType.PIPE -> evalPipe(expr.operator, left, right)

            else -> throw RuntimeError(expr.operator, "Unkown operator")
        }
    }

}