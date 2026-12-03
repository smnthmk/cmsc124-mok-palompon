class TokenParser(private val tokens: List<Token>){
    class ParseError: RuntimeException()

    var current = 0
    var hadError = false

    fun isAtEnd(): Boolean{
        return peek().type == TokenType.EOF
    }
    fun peek(): Token{
        return tokens[current]
    }
    fun advance(): Token{
        if(!isAtEnd()) current++
        return previous()
    }
    fun previous(): Token{
        return tokens[current-1]
    }

    fun match(vararg types: TokenType): Boolean {
        for (type in types) {
            if (check(type)) {
                advance()
                return true
            }
        }
        return false
    }

    fun check(type: TokenType): Boolean {
        if (isAtEnd()) return false
        return peek().type == type
    }

    fun expression(): Expr = equality()

    fun equality(): Expr {
        var expr = comparison()
        while (match(TokenType.BANG_EQUAL, TokenType.EQUAL_EQUAL)) {
            val operator = previous()
            val right = comparison()
            expr = Expr.Binary(expr, operator, right)
        }
        return expr
    }

    fun comparison(): Expr {
        var expr = term()
        while (match(TokenType.GREATER, TokenType.GREATER_EQUAL, TokenType.LESS, TokenType.LESS_EQUAL)) {
            val operator = previous()
            val right = term()
            expr = Expr.Binary(expr, operator, right)
        }
        return expr
    }

    fun term(): Expr {
        var expr = factor()
        while (match(TokenType.MINUS, TokenType.PLUS)) {
            val operator = previous()
            val right = factor()
            expr = Expr.Binary(expr, operator, right)
        }
        return expr
    }

    fun consume(type: TokenType, message: String): Token{
        if(check(type)) return advance()
        throw error(peek(), message)
    }

    fun error(token: Token, message: String): ParseError{
        hadError = true
        var where = if(token.type == TokenType.EOF) "At the end" else "at '${token.lexeme}'"

        System.err.println("Error at line ${token.line} $where : $message")

        return ParseError()
    }

    fun synchronize(){
        advance()

        while(!isAtEnd()){
            if(previous().type ==  TokenType.SEMICOLON) return

            advance()
        }
    }

    fun factor(): Expr{

        var expr = unary()

        while(match(TokenType.SLASH, TokenType.STAR)){
            val operator = previous()
            val right = unary()
            expr = Expr.Binary(expr, operator, right)
        }
        return expr
    }

    fun unary(): Expr{
        if(match(TokenType.BANG, TokenType.MINUS)){
            val operator = previous()
            val right = unary()
            return Expr.Unary(operator, right)
        }
        return primary()
    }

    fun primary(): Expr = when{
        match(TokenType.FALSE) -> Expr.Literal(false)
        match(TokenType.TRUE) -> Expr.Literal(true)
        match(TokenType.NIL) -> Expr.Literal(null)
        match(TokenType.NUMBER) -> Expr.Literal(previous().literal)
        match(TokenType.STRING) -> Expr.Literal(previous().literal)
        match(TokenType.LEFT_PAREN) -> {
            val expr = expression()
            consume(TokenType.RIGHT_PAREN, "needs ')' after expression")
            Expr.Grouping(expr)
        }
        else -> throw error(peek(), "needs to be an expression")


    }

    fun parse(): List<Expr>{
        var expressions = mutableListOf<Expr>()

        while(!isAtEnd()){
            try{
                expressions.add(expression())
                match(TokenType.SEMICOLON) //do we need this so it consumes since optional semicolon?

            }catch(error: ParseError){
                synchronize()
            }
        }
        return expressions
    }


}