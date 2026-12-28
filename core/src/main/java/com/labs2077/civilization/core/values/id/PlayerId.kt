package com.labs2077.civilization.core.values.id

import kotlin.uuid.Uuid

@JvmInline
value class PlayerId(
    val value: Uuid = Uuid.random(),
)
