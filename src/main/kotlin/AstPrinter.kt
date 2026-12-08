class AstPrinter{

    fun print(expr: Expr): String = when(expr){
        // prints like the old binary form so --parse output is unchanged
        is Expr.Assign -> parenthesize(expr.operator.lexeme, Expr.Variable(expr.name), expr.value)
        is Expr.Binary -> parenthesize(expr.operator.lexeme, expr.left, expr.right)
        is Expr.Grouping -> parenthesize("group", expr.expression)
        is Expr.Literal -> expr.value?.toString() ?: "nil"
        is Expr.Unary -> parenthesize(expr.operator.lexeme, expr.right)
        is Expr.Variable -> expr.name.lexeme
    }

    fun parenthesize(name: String, vararg exprs: Expr): String{
        val strbuilder = StringBuilder()
        strbuilder.append("(").append(name)
        for(expr in exprs){
            strbuilder.append(" ").append(print(expr))

        }
        strbuilder.append(")")
        return strbuilder.toString()
    }
}