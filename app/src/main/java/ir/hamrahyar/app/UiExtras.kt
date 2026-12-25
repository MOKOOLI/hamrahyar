package ir.hamrahyar.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

val AppDark = mutableStateOf(false)

/** Keeps the light palette as is and derives a readable dark variant. */
fun adaptive(argb: Long): Color {
    val color = Color(argb)
    if (!AppDark.value) return color
    val light = color.luminance()
    return when {
        light > 0.6f -> lerp(Color(0xFF1A2224), color, 0.10f)
        light < 0.12f -> lerp(color, Color.White, 0.70f)
        else -> color
    }
}

@Composable
fun VoiceInputButton(onText: (String) -> Unit) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onText)
    }
    OutlinedButton(onClick = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "بگو چه چیزی را یادت بیندازم")
        try {
            launcher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "تشخیص گفتار روی این گوشی در دسترس نیست.", Toast.LENGTH_LONG).show()
        }
    }) {
        Icon(Icons.Default.Mic, contentDescription = null)
        Text("  ثبت با صدا")
    }
}

private val pages = listOf(
    "خوش آمدی 🌷" to "هر چیزی که نباید فراموش کنی را با دکمه + ثبت کن؛ با نوشتن یا با صدا.",
    "سر وقت خبرت می‌کنیم ⏰" to "اعلان و آلارم دقیق را فعال کن و یک بار «آزمایش یادآور» را بزن.",
    "همیشه جلوی چشم 📌" to "ویجت همراه‌یار را به صفحه اصلی گوشی اضافه کن."
)

@Composable
fun FirstRunGuide() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("first_run", Context.MODE_PRIVATE) }
    var page by rememberSaveable { mutableStateOf(if (prefs.getBoolean("done", false)) -1 else 0) }
    if (page !in pages.indices) return
    fun finish() {
        prefs.edit().putBoolean("done", true).apply()
        page = -1
    }
    AlertDialog(
        onDismissRequest = { finish() },
        title = { Text(pages[page].first) },
        text = { Text(pages[page].second) },
        confirmButton = {
            TextButton(onClick = { if (page == pages.lastIndex) finish() else page++ }) {
                Text(if (page == pages.lastIndex) "شروع" else "بعدی")
            }
        },
        dismissButton = { TextButton(onClick = { finish() }) { Text("رد کردن") } }
    )
}
