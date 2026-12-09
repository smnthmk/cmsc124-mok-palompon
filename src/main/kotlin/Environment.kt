class Environment(val enclose: Environment? = null){
    var values = mutableMapOf<String, TokenEvaluator.Binding>()

    // for built-ins: no Token, so there is no line to report; just (over)write
    fun define(name: String, value: Any?, mutable: Boolean){
        values[name] = TokenEvaluator.Binding(value, mutable)
    }

    // for declared (var / val): called from the Stmt.Var case in the evaluator
    fun define(name: Token, value: Any?, mutable: Boolean){
        if (values.containsKey(name.lexeme)) {
            throw TokenEvaluator.RuntimeError(name, "Variable '${name.lexeme}' is already declared in this scope.")
        }
        values[name.lexeme] = TokenEvaluator.Binding(value, mutable)
    }

    // for Expr.Variable: walks outward through enclosing scopes
    fun get(name: Token): Any? {
        // containsKey, not `?: `, because nil is a legit stored value (null)
        values[name.lexeme]?.let { return it.value }
        if (enclose != null) return enclose.get(name)
        throw TokenEvaluator.RuntimeError(name, "Undefined variable '${name.lexeme}'.")
    }

    // for Expr.Assign: finds the nearest scope that owns the name
    fun assign(name: Token, value: Any?) {
        val binding = values[name.lexeme]
        if (binding != null) {
            if (!binding.mutable) {
                throw TokenEvaluator.RuntimeError(name, "Cannot assign to immutable variable '${name.lexeme}'.")
            }
            binding.value = value
            return
        }
        if (enclose != null) {
            enclose.assign(name, value)
            return
        }
        throw TokenEvaluator.RuntimeError(name, "Undefined variable '${name.lexeme}'.")
    }
}