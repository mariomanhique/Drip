package com.mariomanhique.drip.ui

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.dateWithTimeIntervalSince1970

actual fun formatTimestamp(ms: Long, pattern: String): String =
    NSDateFormatter().apply { dateFormat = pattern }.stringFromDate(NSDate.dateWithTimeIntervalSince1970(ms / 1000.0))
