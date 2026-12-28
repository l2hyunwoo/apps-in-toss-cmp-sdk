package __PACKAGE_NAME__

import java.util.TimeZone

actual fun utcOffsetMillis(at: Long): Long = TimeZone.getDefault().getOffset(at).toLong()
