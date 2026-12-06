class TokenScanner(val input: String){
    var current = 0
    var col = 1
    var line = 1
    var c: Char = ' '
    var errorOccured = false

    val keywords = mapOf(
        "var" to TokenType.VAR,
        "if" to TokenType.IF,
        "else" to TokenType.ELSE,
        "while" to TokenType.WHILE,
        "true" to TokenType.TRUE,
        "false" to TokenType.FALSE,
        "nil" to TokenType.NIL,
        "fn" to TokenType.FN,
        "val" to TokenType.VAL,
        "ret" to TokenType.RET,
        "and" to TokenType.AND,
        "or" to TokenType.OR
    )


    fun isAtEnd(): Boolean{
        return current >= input.length
    }

    fun peek(): Char{
        return if(!isAtEnd()){
            input[current]
        }else{
            '\u0000'
        }
    }

    fun advance(): Char{
        c = input[current++]
        col++
        return c
    }
    fun scanTokens(): List<Token>{
        val tokens = mutableListOf<Token>()

        while(!isAtEnd()){
            var startCol = col
            val c = advance()

            when {
                c.isWhitespace()->{
                    if(c=='\n'){
                        line++
                        col = 1
                    }
                }
                c.isLetter() || c=='_' ->{
                    var lexemestr = ""
                    lexemestr += c

                    while(peek().isLetter() || peek().isDigit() || peek() == '_'){
                        lexemestr += advance()
                    }

                    val type = keywords[lexemestr]?:TokenType.IDENTIFIER

                    tokens.add(Token(type, lexemestr,null, startCol, line))
                }

                c.isDigit() ->{
                    var lexemestr = ""
                    lexemestr += c
                    while(peek().isDigit()){
                        lexemestr += advance()
                    }
                    if(peek() == '.'){
                        val next = input.getOrNull(current + 1)
                        if(next != null && next.isDigit()){
                            lexemestr += advance()          // consume '.'
                            while(peek().isDigit()){
                                lexemestr += advance()
                            }
                        }
                    }
                    tokens.add(Token(TokenType.NUMBER, lexemestr, lexemestr.toDouble(), startCol, line))
                }

                c == '<' ->{
                    if(peek() == '-'){
                        advance()
                        tokens.add(Token(TokenType.ASSIGN, "<-", null, startCol, line))
                    }else if(peek() == '>'){
                        advance()
                        tokens.add(Token(TokenType.TERMINATOR, "<>", null, startCol, line))
                    }else if(peek() == '='){
                        advance()
                        tokens.add(Token(TokenType.LESS_EQUAL, "<=", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.LESS, "<", null, startCol, line))
                    }
                }
                c == '>' ->{
                    if(peek() == '='){
                        advance()
                        tokens.add(Token(TokenType.GREATER_EQUAL, ">=", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.GREATER, ">", null, startCol, line))
                    }
                }

                //equals and bangs
                c == '=' ->{
                    if(peek() == '='){
                        advance()
                        tokens.add(Token(TokenType.EQUAL_EQUAL, "==", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.EQUAL, "=", null, startCol, line))
                    }
                }

                c == '!' ->{
                    if(peek() == '='){
                        advance()
                        tokens.add(Token(TokenType.BANG_EQUAL, "!=", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.BANG, "!", null, startCol, line))
                    }
                }

                // string handling
                c == '"' -> {
                    val startLine = line
                    var lexemestr = ""
                    while (peek() != '"' && !isAtEnd()) {
                        if (peek() == '\n') {
                            line++
                        }

                        val ch = advance()
                        lexemestr += ch
                        if (ch == '\n') {  
                            col = 1
                        }
                    }

                    if (isAtEnd()) {
                        tokens.add(Token(TokenType.ERROR, "Unterminated string at line: $startLine", null, startCol, startLine))
                        errorOccured = true
                    } else {
                        advance() 
                        tokens.add(Token(TokenType.STRING, "\"$lexemestr\"", lexemestr, startCol, startLine))
                    }
                }

                // comments
                c == '^' -> {
                    val startLine = line
                    if(peek() == '^'){
                        advance()
                        if(peek() == '^'){
                            advance()
                            var closed = false
                            while(!isAtEnd()){
                                if(peek() == '^' &&
                                   current + 1 < input.length && input[current + 1] == '^' &&
                                   current + 2 < input.length && input[current + 2] == '^'){
                                    advance()
                                    advance()
                                    advance()
                                    closed = true
                                    break
                                }
                                val ch = advance()
                                if(ch == '\n'){
                                    line++
                                    col = 1
                                }
                            }
                            if(!closed){
                                tokens.add(Token(TokenType.ERROR, "Unterminated block comment at line: $startLine", null, startCol, startLine))
                                errorOccured = true
                            }
                        }else{
                            while(!isAtEnd() && peek() != '\n'){
                                advance()
                            }
                        }
                    }else{
                        tokens.add(Token(TokenType.ERROR, "Invalid Char: ^ at line: $line", null, startCol, line))
                        errorOccured = true
                    }
                }

                c == ';' -> tokens.add(Token(TokenType.SEMICOLON, ";",null, startCol, line))
                c == '(' -> tokens.add(Token(TokenType.LEFT_PAREN, "(",null, startCol, line))
                c == ')' -> tokens.add(Token(TokenType.RIGHT_PAREN, ")", null, startCol, line))
                c == '+' ->{
                    if(peek() == '<'){
                        advance()
                        tokens.add(Token(TokenType.PLUS_ASSIGN, "+<", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.PLUS, "+", null, startCol, line))
                    }
                }
                c == '-' ->{
                    if(peek() == '>'){
                        advance()
                        tokens.add(Token(TokenType.PIPE, "->", null, startCol, line))
                    }else if(peek() == '<'){
                        advance()
                        tokens.add(Token(TokenType.MINUS_ASSIGN, "-<", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.MINUS, "-", null, startCol, line))
                    }
                }
                c == '*' ->{
                    if(peek() == '<'){
                        advance()
                        tokens.add(Token(TokenType.STAR_ASSIGN, "*<", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.STAR, "*", null, startCol, line))
                    }
                }
                c == '/' ->{
                    if(peek() == '<'){
                        advance()
                        tokens.add(Token(TokenType.SLASH_ASSIGN, "/<", null, startCol, line))
                    }else{
                        tokens.add(Token(TokenType.SLASH, "/", null, startCol, line))
                    }
                }
                c == '{' -> tokens.add(Token(TokenType.LEFT_BRACE, "{", null, startCol, line))
                c == '}' -> tokens.add(Token(TokenType.RIGHT_BRACE, "}", null, startCol, line))
                c == '?' -> tokens.add(Token(TokenType.QUESTION, "?", null, startCol, line))
                else -> {
                    tokens.add(Token(TokenType.ERROR, "Invalid Char: $c at line: $line", null, startCol, line))
                    errorOccured = true
                }
            }
        }

        tokens.add(Token(TokenType.EOF, "empty", null, col, line))
        return tokens
    }
}
