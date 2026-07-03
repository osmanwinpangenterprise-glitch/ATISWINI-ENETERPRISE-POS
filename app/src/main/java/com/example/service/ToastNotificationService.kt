package com.example.service

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

enum class ToastSeverity {
    INFO, SUCCESS, ERROR
}

data class ToastMessage(
    val id: String = UUID.randomUUID().toString(),
    val message: String,
    val severity: ToastSeverity = ToastSeverity.INFO,
    val durationMs: Long = 3000L
)

class ToastNotificationService {
    val activeToasts = mutableStateListOf<ToastMessage>()
    private val scope = CoroutineScope(Dispatchers.Main)

    fun showToast(message: String, severity: ToastSeverity = ToastSeverity.INFO) {
        val toast = ToastMessage(message = message, severity = severity)
        activeToasts.add(toast)
        scope.launch {
            delay(toast.durationMs)
            dismissToast(toast.id)
        }
    }

    fun dismissToast(id: String) {
        activeToasts.removeAll { it.id == id }
    }
}

val LocalToastNotification = staticCompositionLocalOf { ToastNotificationService() }
