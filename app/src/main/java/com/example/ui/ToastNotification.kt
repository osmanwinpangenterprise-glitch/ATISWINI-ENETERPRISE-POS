package com.example.ui

import androidx.compose.animation.*
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.service.LocalToastNotification
import com.example.service.ToastMessage
import com.example.service.ToastSeverity

@Composable
fun CentralToastContainer(
    modifier: Modifier = Modifier
) {
    val toastService = LocalToastNotification.current
    val toasts = toastService.activeToasts

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .padding(top = 48.dp), // Avoid notch clipping
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            toasts.forEach { toast ->
                ToastItem(
                    toast = toast,
                    onDismiss = { toastService.dismissToast(toast.id) }
                )
            }
        }
    }
}

@Composable
fun ToastItem(
    toast: ToastMessage,
    onDismiss: () -> Unit
) {
    // Determine background, text and icon colors based on severity
    val (backgroundColor, contentColor, icon, iconColor) = when (toast.severity) {
        ToastSeverity.SUCCESS -> Quadruple(
            Color(0xFFE8F8F0), // clean light green
            Color(0xFF0F5132), // deep dark green
            Icons.Default.CheckCircle,
            Color(0xFF198754) // emerald green
        )
        ToastSeverity.ERROR -> Quadruple(
            Color(0xFFFDF2F2), // clean light red
            Color(0xFF842029), // deep dark red
            Icons.Default.Error,
            Color(0xFFDC3545) // bright red
        )
        ToastSeverity.INFO -> Quadruple(
            Color(0xFFE8F4FD), // clean light blue
            Color(0xFF084298), // deep dark blue
            Icons.Default.Info,
            Color(0xFF0D6EFD) // bright blue
        )
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        modifier = Modifier
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .border(1.dp, contentColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
            .testTag("toast_notification_${toast.severity.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = toast.severity.name,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = when (toast.severity) {
                        ToastSeverity.SUCCESS -> "Success Alert"
                        ToastSeverity.ERROR -> "System Error"
                        ToastSeverity.INFO -> "Notification"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = toast.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor.copy(alpha = 0.9f),
                    fontSize = 13.sp
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("dismiss_toast_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = contentColor.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
