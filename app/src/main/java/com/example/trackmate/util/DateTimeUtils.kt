package com.example.trackmate.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateTimeUtils {

    private val dateTimeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
    }

    private val shortTimeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    }

    fun formatDateTime(timestampMillis: Long): String {
        return dateTimeFormat.get()?.format(Date(timestampMillis)).orEmpty()
    }

    fun formatShortTime(timestampMillis: Long): String {
        return shortTimeFormat.get()?.format(Date(timestampMillis)).orEmpty()
    }

    fun formatCoordinates(lat: Double, lng: Double): String {
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }
}

