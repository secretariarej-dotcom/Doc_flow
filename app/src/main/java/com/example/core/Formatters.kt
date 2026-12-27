package com.example.core

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ptBrLocale = Locale("pt", "BR")

fun formatCurrencyBrl(value: Double): String {
    return NumberFormat.getCurrencyInstance(ptBrLocale).format(value)
}

fun formatTimestampPtBr(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return "Agora"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", ptBrLocale).format(date)
}

fun formatDateShortPtBr(timestamp: Timestamp?): String {
    val date: Date = timestamp?.toDate() ?: return "Hoje"
    return SimpleDateFormat("dd/MM/yyyy", ptBrLocale).format(date)
}

fun parsePtBrDouble(raw: String): Double {
    val cleaned = raw
        .replace("R$", "")
        .replace(" ", "")
        .trim()
    if (cleaned.isEmpty()) return 0.0
    val normalized = if (cleaned.contains(",") && cleaned.contains(".")) {
        cleaned.replace(".", "").replace(",", ".")
    } else if (cleaned.contains(",")) {
        cleaned.replace(",", ".")
    } else {
        cleaned
    }
    return normalized.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
}

fun validateSafeHttpUrl(rawUrl: String): Boolean {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return false
    return try {
        val uri = java.net.URI(trimmed)
        val scheme = uri.scheme?.lowercase()
        (scheme == "https" || scheme == "http") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}
