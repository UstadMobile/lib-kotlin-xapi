package org.openeel.lib.xapi.ext

import io.ktor.http.ParametersBuilder
import io.ktor.util.StringValuesBuilder
import kotlin.uuid.Uuid

internal fun StringValuesBuilder.appendIfNotNull(
    name: String,
    value: String?
) {
    value?.also { append(name, it) }
}

internal fun ParametersBuilder.appendIfNotNull(
    name: String,
    value: Uuid?
) {
    value?.also { append(name, it.toString()) }
}