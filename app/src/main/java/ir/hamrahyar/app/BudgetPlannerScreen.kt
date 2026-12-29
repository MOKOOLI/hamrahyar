package ir.hamrahyar.app

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.math.BigInteger

private data class AllocationLine(val key: String, val label: String, val amount: String)

@Composable
fun BudgetPlannerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("hamrahyar_finance_plan", Context.MODE_PRIVATE) }
    val categories = remember {
        listOf(
            "installments" to "اقساط و بدهی‌های ماهانه",
            "housing" to "اجاره و هزینه مسکن",
            "bills" to "قبوض و اینترنت",
            "groceries" to "خریدهای اصلی خانه و خوراک",
            "household" to "سایر خریدهای خانه",
            "transport" to "رفت‌وآمد و خودرو",
            "health" to "درمان و سلامت",
            "personal" to "خریدهای شخصی و تفریح"
        )
    }
    var salary by remember { mutableStateOf(prefs.getString("monthly_salary", "") ?: "") }
    var lines by remember {
        mutableStateOf(categories.map { (key, label) ->
            AllocationLine(key, label, prefs.getString("allocation_$key", "") ?: "")
        })
    }
    val salaryValue = salary.toLongOrNull()?.takeIf { it > 0L } ?: 0L
    val allocated = lines.fold(BigInteger.ZERO) { total, line ->
        total + BigInteger.valueOf(line.amount.toLongOrNull()?.coerceAtLeast(0L) ?: 0L)
    }
    val salaryBig = BigInteger.valueOf(salaryValue)
    val remaining = salaryBig - allocated
    val valid = salaryValue > 0L && remaining.signum() >= 0

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("برنامه‌ریزی حقوق ماهانه", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            TextButton(onClick = onBack) { Text("بازگشت") }
        }
        Text("حقوق خالصی را که هر ماه دریافت می‌کنی وارد کن؛ سپس سهم هر هزینه را مشخص کن. مانده به‌صورت خودکار برای پس‌انداز و بودجه آزاد کنار گذاشته می‌شود.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = salary,
            onValueChange = { salary = it.normalizeDigitsForBudget().filter(Char::isDigit) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("حقوق خالص ماهانه (تومان)") },
            singleLine = true
        )
        Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("تخصیص هزینه‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("مبلغ هر ردیف را بر اساس هزینه واقعی ماهانه وارد کن.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        lines.forEachIndexed { index, line ->
            OutlinedTextField(
                value = line.amount,
                onValueChange = { value ->
                    val updated = lines.toMutableList()
                    updated[index] = line.copy(amount = value.normalizeDigitsForBudget().filter(Char::isDigit))
                    lines = updated
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(line.label + " (تومان)") },
                singleLine = true
            )
        }
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = if (valid) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("خلاصه تخصیص حقوق", fontWeight = FontWeight.Bold)
                Text("حقوق ماهانه: ${salaryValue.toString().toBudgetDigits()} تومان")
                Text("جمع هزینه‌های برنامه‌ریزی‌شده: ${allocated.toString().toBudgetDigits()} تومان")
                Text(
                    if (remaining.signum() >= 0) "پس‌انداز و بودجه آزاد خودکار: ${remaining.toString().toBudgetDigits()} تومان"
                    else "اضافه‌تخصیص: ${remaining.abs().toString().toBudgetDigits()} تومان",
                    fontWeight = FontWeight.Bold,
                    color = if (valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (!valid && salaryValue > 0L) {
                    Text("جمع تخصیص‌ها از حقوق بیشتر است؛ مبالغ را اصلاح کن.", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Button(
            onClick = {
                prefs.edit().putString("monthly_salary", salary).apply {
                    lines.forEach { putString("allocation_${it.key}", it.amount) }
                }.apply()
            },
            enabled = valid,
            modifier = Modifier.fillMaxWidth()
        ) { Text("ذخیره برنامه ماهانه") }
        Text("این برنامه فقط راهنمای تخصیص بودجه است و پرداخت بانکی یا برداشت خودکار انجام نمی‌دهد. هر زمان می‌توانی ارقام را تغییر بدهی.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
    }
}

private fun String.normalizeDigitsForBudget(): String = map { ch ->
    when (ch) {
        in '۰'..'۹' -> ('0'.code + ch.code - '۰'.code).toChar()
        in '٠'..'٩' -> ('0'.code + ch.code - '٠'.code).toChar()
        else -> ch
    }
}.joinToString("")

private fun String.toBudgetDigits(): String = map { ch ->
    if (ch in '0'..'9') "۰۱۲۳۴۵۶۷۸۹"[ch - '0'] else ch
}.joinToString("")

private fun BigInteger.toBudgetDigits(): String = toString().toBudgetDigits()
