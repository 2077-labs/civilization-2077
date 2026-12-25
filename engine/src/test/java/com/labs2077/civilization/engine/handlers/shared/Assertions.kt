package com.labs2077.civilization.engine.handlers.shared

import com.labs2077.civilization.core.api.Event
import com.labs2077.civilization.core.common.Result
import com.labs2077.civilization.core.models.Error
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.opentest4j.AssertionFailedError

inline fun <reified E : Error> Result<List<Event>, Error>.assertError(): E {
    if (this !is Result.Error) {
        throw AssertionFailedError(
            /* message = */ "Result should be an error.",
            /* expected = */ Result.Error::class.simpleName,
            /* actual = */ this::class.simpleName,
        )
    }
    return assertInstanceOf(E::class.java, error)
}

fun Result<List<Event>, Error>.assertSuccess(): List<Event> {
    if (this !is Result.Success) {
        throw AssertionFailedError(
            /* message = */ "Result should be a success.",
            /* expected = */ Result.Success::class.simpleName,
            /* actual = */ this::class.simpleName,
        )
    }
    return this.value
}
