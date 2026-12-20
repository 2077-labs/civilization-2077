package com.labs2077.civilization.core.polyfill

import kotlin.properties.Delegates
import kotlin.reflect.KProperty

class DerivedProperty<T, R>(
    val source: () -> T,
    val transform: (T) -> R,
) {
    private var previousSource: T = source()
    private var previousValue: R = transform(previousSource)

    operator fun getValue(thisRef: Any?, property: KProperty<*>): R {
        val currentSource = source()

        if (currentSource != previousSource) {
            previousValue = transform(currentSource)
            previousSource = currentSource
        }
        return previousValue
    }
}

@Suppress("UnusedReceiverParameter")
fun <T, R> Delegates.derived(source: () -> T, transform: (T) -> R): DerivedProperty<T, R> {
    return DerivedProperty(source, transform)
}
