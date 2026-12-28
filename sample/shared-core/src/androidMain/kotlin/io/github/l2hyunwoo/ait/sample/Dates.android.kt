package io.github.l2hyunwoo.ait.sample

import java.util.TimeZone

actual fun utcOffsetMillis(at: Long): Long = TimeZone.getDefault().getOffset(at).toLong()
