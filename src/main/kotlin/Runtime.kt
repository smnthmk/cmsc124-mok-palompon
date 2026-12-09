// runtime values are host types, there is no wrapper class
// number -> Double, string -> String, boolean -> Boolean, nil -> null, function -> MPCallable

// thrown for runtime errors, carries the token so the line number can be reported
class RuntimeError(val token: Token, message: String) : RuntimeException(message)

// function value, a pipe a -> f calls f.call(a)
interface MPCallable {
    fun call(arg: Any?): Any?
}