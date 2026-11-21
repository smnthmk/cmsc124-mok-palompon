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

    fun match(vararg types: TokenType): Boolean = TODO() //advance if match
    fun check(type: TokenType): Boolean = TODO() // return true without consuming

    fun expression(): Expr = TODO() 
    fun equality(): Expr = TODO()
    fun comparison(): Expr = TODO()
    fun term(): Expr = TODO()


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