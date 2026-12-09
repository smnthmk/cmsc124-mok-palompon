sealed interface Stmt{
    data class Expression(val expression: Expr): Stmt
    data class Var(val name: Token, val inits: Expr, val isMutable: Boolean): Stmt
    data class Block(val statements: List<Stmt>): Stmt

    //print already implemented
}