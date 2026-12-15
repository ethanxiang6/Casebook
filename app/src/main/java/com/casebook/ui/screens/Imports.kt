package com.casebook.ui.screens

// Shared helpers for the screens in this package.

import com.casebook.domain.BannerKind
import com.casebook.domain.KindStats
import com.casebook.domain.PullLog
import com.casebook.domain.UserState

fun UserState.stats(kind: BannerKind): KindStats = PullLog.stats(kind, sessions, startPity[kind] ?: 0)

fun pct(x: Double, digits: Int = 0): String = if (digits == 0) "${(x * 100).toInt().coerceIn(0, 100)}%" else "%.${digits}f%%".format(x * 100)

fun Int.grouped(): String = "%,d".format(this)
fun Long.grouped(): String = "%,d".format(this)
