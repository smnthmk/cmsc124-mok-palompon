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
        return if (current > 0) tokens[current - 1] else tokens[0]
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

    fun expression(): Expr = assignment()

    fun assignment(): Expr {
        val expr = pipe()
        if (match(TokenType.ASSIGN, TokenType.PLUS_ASSIGN, TokenType.MINUS_ASSIGN,
                TokenType.STAR_ASSIGN, TokenType.SLASH_ASSIGN)) {
            val op = previous()
            val value = assignment()       // right-assoc
            // only a name can be assigned to
            if (expr is Expr.Variable) return Expr.Assign(expr.name, op, value)
            error(op, "Invalid assignment target.")   // reported, not thrown: no resync needed
            return expr
        }
        return expr
    }

    fun pipe(): Expr {
        var expr = logic_or()
        while (match(TokenType.PIPE)) {
            val op = previous()
            expr = Expr.Binary(expr, op, logic_or())
        }
        return expr
    }

    fun logic_or(): Expr {
        var expr = logic_and()
        while (match(TokenType.OR)) {
            val op = previous()
            expr = Expr.Binary(expr, op, logic_and())
        }
        return expr
    }

    fun logic_and(): Expr {
        var expr = equality()
        while (match(TokenType.AND)) {
            val op = previous()
            expr = Expr.Binary(expr, op, equality())
        }
        return expr
    }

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

    fun error(token: Token, message: String): ParseError {
        hadError = true
        val where = if (token.type == TokenType.EOF) "end" else "'${token.lexeme}'"
        System.err.println("[line ${token.line}] Error at $where: $message")
        return ParseError()
    }

    fun synchronize() {
        advance()
        while (!isAtEnd()) {
            when (previous().type) {
                TokenType.TERMINATOR -> return
                else -> {}
            }
            when (peek().type) {
                TokenType.VAR, TokenType.VAL, TokenType.FN, TokenType.IF,
                TokenType.WHILE, TokenType.RET, TokenType.LEFT_BRACE, TokenType.RIGHT_BRACE -> return
                else -> advance()
            }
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
            consume(TokenType.RIGHT_PAREN, "Expect ')' after expression.")
            Expr.Grouping(expr)
        }
        match(TokenType.IDENTIFIER) -> Expr.Variable(previous())
        else -> throw error(peek(), "Expect expression.")
    }

    fun parse(): List<Expr>{
        var expressions = mutableListOf<Expr>()

        while(!isAtEnd()){
            try{
                expressions.add(expression())
                match(TokenType.TERMINATOR)

            }catch(error: ParseError){
                synchronize()
            // nested too deeply for the host stack
            }catch(overflow: StackOverflowError){
                error(peek(), "Expression nested too deeply.")
                synchronize()
            }
        }
        return expressions
    }

    fun declaration(): Stmt?{
        return try{
            when{
                match(TokenType.VAR) -> vardeclaration(isMutable = true)
                match(TokenType.VAL) -> vardeclaration(isMutable = false)
                else -> statement()
            }
        }catch(e: ParseError){
            synchronize()
            null
        }
    }

    fun vardeclaration(isMutable: Boolean): Stmt{
        var name = consume(TokenType.IDENTIFIER, "Expect variable name")
        consume(TokenType.ASSIGN, "Expect <- after")



        var inits = expression()

        match(TokenType.TERMINATOR)
        return Stmt.Var(name, inits, isMutable)
    }

    fun statement(): Stmt{
        if(match(TokenType.LEFT_BRACE)) return Stmt.Block(block())
        return exppressionstatement()
    }

    fun block(): List<Stmt>{
        var statements = mutableListOf<Stmt>()

        while(!check(TokenType.RIGHT_BRACE) && !isAtEnd()){
            declaration()?.let{statements.add(it)}
        }

        consume(TokenType.RIGHT_BRACE, "Expect } after")
        return statements
    }

    fun exppressionstatement(): Stmt{
        var expr = expression()
        match(TokenType.TERMINATOR)
        return Stmt.Expression(expr)
    }

    fun parseprogram(): List<Stmt>{
        var statements = mutableListOf<Stmt>()

        while(!isAtEnd()){
            declaration()?.let{statements.add(it)}
        }

        return statements
    }



}