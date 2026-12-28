@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.l2hyunwoo.ait.sample

import kotlin.js.js

private fun timezoneOffsetMinutes(at: Double): Int = js("new Date(at).getTimezoneOffset()")

actual fun utcOffsetMillis(at: Long): Long = timezoneOffsetMinutes(at.toDouble()) * -60_000L
