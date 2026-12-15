package com.casebook.data

import kotlinx.serialization.json.Json

val CaseJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
    isLenient = true
}
