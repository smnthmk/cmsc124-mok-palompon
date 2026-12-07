class TokenEvaluator{
    class EvalError: RuntimeException()

    var hadError = false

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


    fun evalUnaryMinus(op: Token, right: Any?): Any = TODO()
    fun evalPlus(op: Token, left: Any?, right: Any?): Any = TODO()
    fun evalMinus(op: Token, left: Any?, right: Any?): Any = TODO()
    fun evalMultiply(op: Token, left: Any?, right: Any?): Any = TODO()
    fun evalDivide(op: Token, left: Any?, right: Any?): Any = TODO()
    fun evalGreater(op: Token, left: Any?, right: Any?): Boolean = TODO()
    fun evalGreaterEqual(op: Token, left: Any?, right: Any?): Boolean = TODO()
    fun evalLess(op: Token, left: Any?, right: Any?): Boolean = TODO()
    fun evalLessEqual(op: Token, left: Any?, right: Any?): Boolean = TODO()
    


    fun evaluate(expr: Expr): Any?
    = when(expr){
        is Expr.Literal -> expr.value
        is Expr.Grouping -> evaluate(expr.expression)
        is Expr.Unary -> evalUnary(expr)
        is Expr.Binary -> evalBinary(expr)
        is Expr.Variable -> throw error(expr.name, "Undefined variable")
    }

    fun evalUnary(expr: Expr.Unary): Any?{
        var right = evaluate(expr.right)

        return when(expr.operator.type){
            TokenType.BANG -> !isTrue(right)
            TokenType.MINUS -> evalUnaryMinus(expr.operator, right)
            else -> throw error(expr.operator, "Unknown operator")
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

            else -> throw error(expr.operator, "Unkown operator")
        }
    }

}