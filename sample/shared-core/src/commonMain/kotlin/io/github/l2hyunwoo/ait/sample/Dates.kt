package io.github.l2hyunwoo.ait.sample

import kotlin.time.Clock
import kotlin.time.Instant

internal const val DAY_MILLIS = 24 * 60 * 60 * 1000L

/** 기기의 시간대가 UTC보다 앞선 만큼. 날짜 라이브러리를 넣지 않으려고 이것만 플랫폼에서 가져온다. */
expect fun utcOffsetMillis(at: Long): Long

fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** 목록에 보일 날짜. 오늘, 어제, 엿새 전까지는 요일, 그보다 오래되면 월과 일, 해가 다르면 연도까지다. */
fun dayLabel(
    at: Long,
    now: Long = currentTimeMillis(),
    offset: (Long) -> Long = ::utcOffsetMillis,
): String {
    val day = (at + offset(at)).floorDiv(DAY_MILLIS)
    val today = (now + offset(now)).floorDiv(DAY_MILLIS)
    return when (today - day) {
        0L -> {
            "오늘"
        }

        1L -> {
            "어제"
        }

        // 1970년 1월 1일은 목요일이다.
        in 2L..6L -> {
            "목금토일월화수"[day.mod(7)] + "요일"
        }

        else -> {
            val (year, month, date) = isoDate(day).split('-')
            val label = "${month.toInt()}월 ${date.toInt()}일"
            if (isoDate(today).startsWith(year)) label else "${year}년 $label"
        }
    }
}

private fun isoDate(day: Long) = Instant.fromEpochMilliseconds(day * DAY_MILLIS).toString().substringBefore('T')
