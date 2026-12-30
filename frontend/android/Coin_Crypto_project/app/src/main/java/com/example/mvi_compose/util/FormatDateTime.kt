package com.example.mvi_compose.util

import android.os.Build
import androidx.annotation.RequiresApi
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter


@RequiresApi(Build.VERSION_CODES.O)
fun formatDateTime(dateTime: String): String {
    val parsedDateTime = LocalDateTime.parse(dateTime) // Accepts any number of decimals
    val outputFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    return parsedDateTime.format(outputFormatter)
}