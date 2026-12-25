package ir.hamrahyar.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val profileThemes = listOf(
    "teal" to "فیروزه‌ای",
    "violet" to "بنفش",
    "ocean" to "آبی اقیانوسی",
    "sunset" to "مرجانی"
)

fun profilePrimaryColor(theme: String): Color = when (theme) {
    "violet" -> adaptive(0xFF6954A5)
    "ocean" -> adaptive(0xFF176B87)
    "sunset" -> adaptive(0xFFB85C45)
    else -> adaptive(0xFF087F72)
}

fun profilePrimaryContainerColor(theme: String): Color = when (theme) {
    "violet" -> adaptive(0xFFEDE7FA)
    "ocean" -> adaptive(0xFFDDEFF5)
    "sunset" -> adaptive(0xFFFFE8DF)
    else -> adaptive(0xFFD8F3ED)
}

fun profileOnPrimaryContainerColor(theme: String): Color = when (theme) {
    "violet" -> adaptive(0xFF38285F)
    "ocean" -> adaptive(0xFF103E50)
    "sunset" -> adaptive(0xFF612B20)
    else -> adaptive(0xFF064B43)
}

@Composable
fun ProfileSetupDialog(
    initialName: String,
    initialTheme: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var theme by remember(initialTheme) { mutableStateOf(initialTheme) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialName.isBlank()) "به همراه‌یار خوش آمدی 🌿" else "پروفایل و رنگ‌بندی") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("دوست داری با چه نامی صدایت کنیم؟")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("نام شما") },
                    singleLine = true
                )
                Text("رنگ دلخواه برنامه", fontWeight = FontWeight.SemiBold)
                profileThemes.forEach { (key, label) ->
                    OutlinedButton(
                        onClick = { theme = key },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (theme == key) "✓  $label" else label,
                            color = if (theme == key) profilePrimaryColor(key) else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), theme) }) { Text("شروع کنیم") }
        },
        dismissButton = {
            if (initialName.isNotBlank()) TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}
