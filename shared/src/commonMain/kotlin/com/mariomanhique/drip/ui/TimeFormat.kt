package com.mariomanhique.drip.ui

/** Formats epoch millis in the device time zone; [pattern] uses SimpleDateFormat/NSDateFormatter syntax. */
expect fun formatTimestamp(ms: Long, pattern: String): String
