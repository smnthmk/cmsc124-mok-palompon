class Environment(val enclose: Environment? = null){
    var values = mutableMapOf<String, TokenEvaluator.Binding>()


    //for built ins
    fun define(name: String, value: Any?, mutable: Boolean){
        TODO()
    }

    //for declared
    fun define(name: Token, value: Any?, mutable: Boolean){
        TODO()
    }


    fun get(name: Token): Any?{
        TODO()
    }


    fun assign(name: Token, value: Any?){
        TODO()
    }

}
