package ir.hamrahyar.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.res.Configuration
import android.app.Activity
import android.app.TimePickerDialog
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import ir.hamrahyar.app.calendar.PersianDateFormatter
import ir.hamrahyar.app.data.DatabaseBackup
import ir.hamrahyar.app.data.BudgetEntity
import ir.hamrahyar.app.data.ExpenseEntity
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ObligationEntity
import ir.hamrahyar.app.data.LifeEntryEntity
import ir.hamrahyar.app.data.TaskEntity
import ir.hamrahyar.app.reminders.ReminderScheduler
import ir.hamrahyar.app.reminders.ReminderAudioSettings
import ir.hamrahyar.app.reminders.ReminderAudioStore
import ir.hamrahyar.app.reminders.ScheduledCommunicationsScreen
import ir.hamrahyar.app.documents.DocumentHubScreen
import ir.hamrahyar.app.shopping.ShoppingHubScreen
import ir.hamrahyar.app.vehicles.VehicleHubScreen
import ir.hamrahyar.app.documents.DocumentExpirationScheduler
import ir.hamrahyar.app.reminders.ReminderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt
import java.util.Locale

private data class PendingReminder(
    val id: Long,
    val title: String,
    val dueAtMillis: Long,
    val message: String,
    val repeatIntervalDays: Int? = null,
    val soundPreset: String = ReminderAudioSettings.SOUND_NOTIFICATION,
    val vibrationPattern: String = ReminderAudioSettings.VIBRATION_DEFAULT,
    val customSoundUri: String? = null,
    val customSoundFileName: String? = null
)

private fun enqueueReminder(context: Context, reminder: PendingReminder) {
    if (reminder.repeatIntervalDays != null) {
        ReminderScheduler.scheduleRecurring(
            context, reminder.id, reminder.title, reminder.dueAtMillis,
            reminder.repeatIntervalDays, reminder.message,
            reminder.soundPreset, reminder.vibrationPattern, reminder.customSoundUri, reminder.customSoundFileName
        )
    } else {
        ReminderScheduler.schedule(
            context, reminder.id, reminder.title, reminder.dueAtMillis, reminder.message,
            reminder.soundPreset, reminder.vibrationPattern, reminder.customSoundUri, reminder.customSoundFileName
        )
    }
}

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(Locale("fa", "IR"))
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }

    override fun onStop() {
        super.onStop()
        ir.hamrahyar.app.widget.ReminderWidget.refresh(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val database = HamrahYarDatabase.getInstance(applicationContext)
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                runCatching {
                    ir.hamrahyar.app.documents.DocumentAttachmentStore.storageMutex.withLock {
                        val knownAttachmentNames = database.documentAttachmentDao().getAll()
                            .mapTo(mutableSetOf()) { it.storedFileName }
                        ir.hamrahyar.app.documents.DocumentAttachmentStore
                            .removeOrphanedPrivateFiles(applicationContext, knownAttachmentNames)
                    }
                }.onSuccess { removedOrphans ->
                    if (removedOrphans > 0) {
                        Log.i("DocumentAttachments", "تعداد فایل‌های موقت/یتیم پاک‌شده: $removedOrphans")
                    }
                }.onFailure { error ->
                    Log.w("DocumentAttachments", "پاک‌سازی فایل‌های اضافی انجام نشد؛ ادامهٔ بازیابی یادآورها حفظ می‌شود.", error)
                }
                database.taskDao().getAllForAudioMigration().forEach { task ->
                    if (!task.customSoundUri.isNullOrBlank() && task.customSoundFileName.isNullOrBlank()) {
                        runCatching {
                            ReminderAudioStore.copyFromUri(applicationContext, Uri.parse(task.customSoundUri))
                        }.onSuccess { audio ->
                            database.taskDao().update(task.copy(
                                customSoundUri = null,
                                customSoundFileName = audio.storedFileName,
                                customSoundMimeType = audio.mimeType,
                                customSoundSizeBytes = audio.sizeBytes,
                                customSoundSha256 = audio.sha256
                            ))
                        }.onFailure { error ->
                            Log.w("ReminderAudioMigration", "انتقال صدای قدیمی یک کار انجام نشد؛ دسترسی قبلی حفظ شد.", error)
                        }
                    }
                }
                database.lifeEntryDao().getAllForAudioMigration().forEach { entry ->
                    if (!entry.customSoundUri.isNullOrBlank() && entry.customSoundFileName.isNullOrBlank()) {
                        runCatching {
                            ReminderAudioStore.copyFromUri(applicationContext, Uri.parse(entry.customSoundUri))
                        }.onSuccess { audio ->
                            database.lifeEntryDao().update(entry.copy(
                                customSoundUri = null,
                                customSoundFileName = audio.storedFileName,
                                customSoundMimeType = audio.mimeType,
                                customSoundSizeBytes = audio.sizeBytes,
                                customSoundSha256 = audio.sha256
                            ))
                        }.onFailure { error ->
                            Log.w("ReminderAudioMigration", "انتقال صدای قدیمی یک مورد زندگی انجام نشد؛ دسترسی قبلی حفظ شد.", error)
                        }
                    }
                }
                val referencedAudioNames = database.taskDao().getAllForAudioMigration()
                    .mapNotNullTo(mutableSetOf()) { it.customSoundFileName } +
                    database.lifeEntryDao().getAllForAudioMigration()
                        .mapNotNull { it.customSoundFileName }
                runCatching {
                    ReminderAudioStore.removeOrphanedPrivateFiles(applicationContext, referencedAudioNames)
                }.onSuccess { removedAudioFiles ->
                    if (removedAudioFiles > 0) {
                        Log.i("ReminderAudioMigration", "تعداد فایل‌های صوتی بدون ارجاع پاک‌شده: $removedAudioFiles")
                    }
                }.onFailure { error ->
                    Log.w("ReminderAudioMigration", "پاک‌سازی فایل‌های صوتی اضافی انجام نشد؛ زمان‌بندی یادآورها ادامه پیدا می‌کند.", error)
                }
                database.taskDao().getPendingReminders().forEach { task ->
                    val due = task.dueAtMillis ?: return@forEach
                    if (due <= System.currentTimeMillis()) {
                        ReminderScheduler.cancel(applicationContext, task.id)
                        return@forEach
                    }
                    ReminderScheduler.schedule(
                        applicationContext, task.id, task.title, due,
                        soundPreset = task.reminderSound,
                        vibrationPattern = task.reminderVibration,
                        customSoundUri = task.customSoundUri,
                        customSoundFileName = task.customSoundFileName
                    )
                }
                database.lifeEntryDao().getPendingReminders().forEach { entry ->
                    val due = entry.dueAtMillis ?: return@forEach
                    val reminderId = LIFE_REMINDER_BASE + entry.id
                    val message = ReminderType.fromKey(entry.reminderType).notificationMessage
                    val interval = entry.repeatIntervalDays
                    if (interval != null && interval > 0) {
                        ReminderScheduler.scheduleRecurring(
                            applicationContext, reminderId, entry.title, due, interval, message,
                            entry.reminderSound, entry.reminderVibration,
                            entry.customSoundUri, entry.customSoundFileName
                        )
                    } else if (due > System.currentTimeMillis()) {
                        ReminderScheduler.schedule(
                            applicationContext, reminderId, entry.title, due, message,
                            entry.reminderSound, entry.reminderVibration,
                            entry.customSoundUri, entry.customSoundFileName
                        )
                    } else {
                        ReminderScheduler.cancel(applicationContext, reminderId)
                    }
                }
                database.documentDao().getActiveWithExpiration().forEach { document ->
                    runCatching { DocumentExpirationScheduler.schedule(applicationContext, document) }
                        .onFailure { error ->
                            Log.w("DocumentReminders", "زمان‌بندی سند ${document.id} انجام نشد.", error)
                        }
                }
            } catch (error: Exception) {
                Log.w("DocumentReminders", "بازیابی زمان‌بندی یا پاک‌سازی پیوست‌ها انجام نشد.", error)
            }
        }
        setContent {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                HamrahYarApp(database)
            }
        }
    }
}

@Composable
private fun HamrahYarApp(database: HamrahYarDatabase) {
    val context = LocalContext.current
    val profilePrefs = remember { context.getSharedPreferences("hamrahyar_profile", Context.MODE_PRIVATE) }
    var userName by remember { mutableStateOf(profilePrefs.getString("user_name", "") ?: "") }
    var selectedTheme by remember { mutableStateOf(profilePrefs.getString("theme", "teal") ?: "teal") }
    var showProfileSetup by remember { mutableStateOf(userName.isBlank()) }
    val tasks by database.taskDao().observeAll().collectAsState(initial = emptyList())
    val upcomingLifeEntries by database.lifeEntryDao().observePendingDue().collectAsState(initial = emptyList())
    val expiringDocuments by database.documentDao().observeExpiring(
        System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L
    ).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAddDialog by remember { mutableStateOf(false) }
    var showAdvancedReminderOptions by remember { mutableStateOf(false) }
    var showTaskDatePicker by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var newTitle by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("شخصی") }
    var selectedPriority by remember { mutableStateOf(2) }
    var dueAtMillis by remember { mutableStateOf<Long?>(null) }
    var selectedReminderSound by remember { mutableStateOf(ReminderAudioSettings.SOUND_NOTIFICATION) }
    var selectedReminderVibration by remember { mutableStateOf(ReminderAudioSettings.VIBRATION_DEFAULT) }
    var selectedCustomSoundUri by remember { mutableStateOf<String?>(null) }
    var selectedCustomAudio by remember { mutableStateOf<ReminderAudioStore.StoredAudio?>(null) }
    var soundMenuExpanded by remember { mutableStateOf(false) }
    var vibrationMenuExpanded by remember { mutableStateOf(false) }
    var pendingReminder by remember { mutableStateOf<PendingReminder?>(null) }
    var reminderPermissionDenied by remember { mutableStateOf(false) }
    var exactAlarmAllowed by remember { mutableStateOf(ir.hamrahyar.app.reminders.ExactAlarm.allowed(context)) }
    var selectedTab by remember { mutableStateOf(0) }
    fun chooseHomeQuote(): InspirationalQuote {
        val quotePrefs = context.getSharedPreferences("hamrahyar_home_content", Context.MODE_PRIVATE)
        val lastIndex = quotePrefs.getInt("last_quote_index", -1)
        val nextIndex = nextInspirationalQuoteIndex(
            lastIndex = lastIndex,
            quoteCount = inspirationalQuotes.size,
            randomIndex = kotlin.random.Random.nextInt(inspirationalQuotes.size)
        )
        quotePrefs.edit().putInt("last_quote_index", nextIndex).apply()
        return inspirationalQuotes[nextIndex]
    }
    var homeQuote by remember { mutableStateOf(chooseHomeQuote()) }
    var currentSeason by remember { mutableStateOf(currentPersianSeason(System.currentTimeMillis())) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                homeQuote = chooseHomeQuote()
                currentSeason = currentPersianSeason(System.currentTimeMillis())
                exactAlarmAllowed = ir.hamrahyar.app.reminders.ExactAlarm.allowed(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val taskAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ReminderAudioStore.copyFromUri(context, uri) }
                .onSuccess { audio ->
                    selectedCustomAudio = audio
                    selectedCustomSoundUri = null
                    selectedReminderSound = ReminderAudioSettings.SOUND_CUSTOM
                }
                .onFailure { error ->
                    Toast.makeText(context, error.message ?: "ذخیره فایل صوتی انجام نشد.", Toast.LENGTH_LONG).show()
                }
        }
    }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingReminder
        reminderPermissionDenied = !granted
        if (granted && pending != null) enqueueReminder(context, pending)
        pendingReminder = null
    }

    fun scheduleReminder(
        taskId: Long,
        title: String,
        due: Long,
        message: String = "زمان انجام این کار رسیده است.",
        repeatIntervalDays: Int? = null,
        soundPreset: String = ReminderAudioSettings.SOUND_NOTIFICATION,
        vibrationPattern: String = ReminderAudioSettings.VIBRATION_DEFAULT,
        customSoundUri: String? = null,
        customSoundFileName: String? = null
    ) {
        val reminder = PendingReminder(taskId, title, due, message, repeatIntervalDays, soundPreset, vibrationPattern, customSoundUri, customSoundFileName)
        // Persist the WorkManager schedule even if Android notification permission is denied.
        // Recurring work can then keep its calendar cadence and start notifying if permission
        // is granted later, instead of silently losing the schedule at creation time.
        enqueueReminder(context, reminder)
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingReminder = reminder
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    AppDark.value = androidx.compose.foundation.isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (AppDark.value) androidx.compose.material3.darkColorScheme(
            primary = Color(0xFF79D9C8),
            onPrimary = Color(0xFF07332D),
            primaryContainer = Color(0xFF174B43),
            onPrimaryContainer = Color(0xFFD0F5ED),
            secondary = Color(0xFFD0BDF8),
            onSecondary = Color(0xFF30234B),
            secondaryContainer = Color(0xFF45365F),
            onSecondaryContainer = Color(0xFFECE3FF),
            tertiary = Color(0xFFFFB978),
            onTertiary = Color(0xFF492A0B),
            background = Color(0xFF10191B),
            onBackground = Color(0xFFE8F0EF),
            surface = Color(0xFF172326),
            onSurface = Color(0xFFE8F0EF),
            surfaceVariant = Color(0xFF263638),
            onSurfaceVariant = Color(0xFFB6C5C4),
            outline = Color(0xFF718583)
        ) else lightColorScheme(
            primary = profilePrimaryColor(selectedTheme),
            onPrimary = Color.White,
            primaryContainer = profilePrimaryContainerColor(selectedTheme),
            onPrimaryContainer = profileOnPrimaryContainerColor(selectedTheme),
            secondary = adaptive(0xFF66558F),
            onSecondary = Color.White,
            secondaryContainer = adaptive(0xFFEDE7FA),
            tertiary = adaptive(0xFFE28B48),
            background = adaptive(0xFFF4F7F8),
            surface = adaptive(0xFFFFFEFC),
            surfaceVariant = adaptive(0xFFEAF0F1),
            onSurfaceVariant = adaptive(0xFF52636A)
        ),
        shapes = androidx.compose.material3.Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp)
        )
    ) {
        FirstRunGuide()
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(
                    containerColor = adaptive(0xFFFFFEFC),
                    tonalElevation = 8.dp
                ) {
                    val navigationColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = adaptive(0xFF064B43),
                        selectedTextColor = adaptive(0xFF064B43),
                        indicatorColor = adaptive(0xFFD8F3ED),
                        unselectedIconColor = adaptive(0xFF718087),
                        unselectedTextColor = adaptive(0xFF718087)
                    )
                    NavigationBarItem(selected = selectedTab == 0, onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                        label = { Text("امروز") }, colors = navigationColors)
                    NavigationBarItem(selected = selectedTab == 1, onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("تقویم") }, colors = navigationColors)
                    NavigationBarItem(selected = selectedTab == 2, onClick = { selectedTab = 2 },
                        icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                        label = { Text("مالی") }, colors = navigationColors)
                    NavigationBarItem(selected = selectedTab == 3, onClick = { selectedTab = 3 },
                        icon = { Icon(Icons.Default.Event, contentDescription = null) },
                        label = { Text("زندگی") }, colors = navigationColors)
                    NavigationBarItem(selected = selectedTab == 4 || selectedTab == 5 || selectedTab == 6 || selectedTab == 7,
                        onClick = { selectedTab = 4 },
                        icon = { Icon(Icons.Default.MoreVert, contentDescription = null) },
                        label = { Text("بیشتر") }, colors = navigationColors)
                }
            },
            floatingActionButton = {
                if (selectedTab == 0) FloatingActionButton(
                    onClick = {
                        editingTask = null
                        newTitle = ""
                        selectedCategory = "شخصی"
                        selectedPriority = 2
                        dueAtMillis = null
                        selectedCustomSoundUri = null
                        selectedCustomAudio = null
                        selectedReminderSound = ReminderAudioSettings.SOUND_NOTIFICATION
                        selectedReminderVibration = ReminderAudioSettings.VIBRATION_DEFAULT
                        showAdvancedReminderOptions = false
                        showAddDialog = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = adaptive(0xFF087F72),
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "ثبت کار جدید")
                }
            }
        ) { padding ->
            val dashboardPadding = Modifier.fillMaxSize().padding(padding)
                .padding(horizontal = 20.dp)
            if (selectedTab == 0) {
                LazyColumn(
                    modifier = dashboardPadding.testTag("dashboard-list"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmAllowed) {
                        item(key = "exact-alarm-permission") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("برای اجرای دقیق یادآورها، مجوز آلارم را فعال کن.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Button(onClick = {
                                        val settingsIntent = Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        runCatching { context.startActivity(settingsIntent) }
                                            .onFailure { Toast.makeText(context, "باز کردن تنظیمات آلارم ممکن نشد.", Toast.LENGTH_LONG).show() }
                                    }) {
                                        Text("فعال‌سازی آلارم دقیق")
                                    }
                                }
                            }
                        }
                    }
                    item(key = "brand-header") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = adaptive(0xFFE2F3F0))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = adaptive(0xFF087F72),
                                    modifier = Modifier.padding(1.dp)
                                ) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = "نشان همراه‌یار",
                                        tint = Color.White,
                                        modifier = Modifier.padding(11.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("همراه‌یار", style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold, color = adaptive(0xFF064B43))
                                    Text("همراه هوشمند زندگی روزمره", style = MaterialTheme.typography.bodySmall,
                                        color = adaptive(0xFF47736D))
                                    TextButton(onClick = { showProfileSetup = true }) {
                                        Text("ویرایش نام و رنگ‌بندی")
                                    }
                                }
                            }
                        }
                    }
                    item(key = "welcome-card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = profilePrimaryColor(selectedTheme))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (userName.isBlank()) "سلام، روزت بخیر 🌿" else "سلام $userName 👋",
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    SeasonCornerBadge(currentSeason)
                                }
                                Text("امروز را با آرامش و برنامه‌ریزی پیش ببر.",
                                    style = MaterialTheme.typography.bodyMedium, color = adaptive(0xFFE0F4EF))
                                SeasonalQuoteCard(homeQuote)
                                OccasionHighlightCard()
                            }
                        }
                    }
                    if (reminderPermissionDenied) {
                        item(key = "notification-permission-warning") {
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Text("مجوز اعلان داده نشد؛ کارها ذخیره می‌شوند اما یادآوری نمایش داده نمی‌شود.",
                                    modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    item(key = "task-summary") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SummaryCard("کارهای باقی‌مانده", tasks.count { !it.isDone }.toString(),
                                Modifier.weight(1f), adaptive(0xFFE5F3F1))
                            SummaryCard("انجام‌شده", tasks.count { it.isDone }.toString(),
                                Modifier.weight(1f), adaptive(0xFFF0EAF9))
                        }
                    }
                    item(key = "forgotten-reminders") {
                        ForgottenRemindersCard { title ->
                            editingTask = null
                            newTitle = title
                            dueAtMillis = null
                            showAdvancedReminderOptions = false
                            showAddDialog = true
                        }
                    }
                    if (expiringDocuments.isNotEmpty()) {
                        item(key = "expiring-documents") {
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text("اسناد نیازمند پیگیری", fontWeight = FontWeight.SemiBold)
                                        Text("${expiringDocuments.size} سند منقضی‌شده یا دارای موعد انقضا در ۳۰ روز آینده",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.secondary)
                                        Text(expiringDocuments.take(2).joinToString("، ") { it.title },
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(onClick = { selectedTab = 5 }) { Text("اسناد") }
                                }
                            }
                        }
                    }
                    if (upcomingLifeEntries.isNotEmpty()) {
                        item(key = "upcoming-life-heading") {
                            Text("موعدهای نزدیک زندگی", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold)
                        }
                        items(upcomingLifeEntries.take(4), key = { "life-${it.id}" }) { entry ->
                            Card(shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(entry.title, fontWeight = FontWeight.SemiBold)
                                        Text(entry.module, style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary)
                                        entry.dueAtMillis?.let { due ->
                                            Text(PersianDateFormatter.format(due, "EEEE، d MMMM"),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                    TextButton(onClick = { selectedTab = 3 }) { Text("مشاهده") }
                                }
                            }
                        }
                    }
                    item(key = "task-list-heading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Event, contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary)
                            Text("کارهای من", style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (tasks.isEmpty()) {
                        item(key = "empty-tasks") {
                            Card(shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.fillMaxWidth().padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("هنوز کاری ثبت نکرده‌ای.", fontWeight = FontWeight.SemiBold)
                                    Text("با دکمه افزودن، اولین کار را ثبت کن.")
                                }
                            }
                        }
                    } else {
                        items(tasks, key = { "task-${it.id}" }) { task ->
                            TaskRow(task = task, onEdit = {
                                editingTask = task
                                newTitle = task.title
                                selectedCategory = task.category
                                selectedPriority = task.priority
                                dueAtMillis = task.dueAtMillis
                                selectedReminderSound = ReminderAudioSettings.normalizeSound(task.reminderSound)
                                selectedReminderVibration = ReminderAudioSettings.normalizeVibration(task.reminderVibration)
                                selectedCustomSoundUri = task.customSoundUri
                                selectedCustomAudio = task.customSoundFileName?.let { name ->
                                    ReminderAudioStore.StoredAudio(name, task.customSoundMimeType ?: "",
                                        task.customSoundSizeBytes ?: 0L, task.customSoundSha256 ?: "", "صدای ذخیره‌شده")
                                }
                                showAdvancedReminderOptions = true
                                showAddDialog = true
                            }, onToggle = {
                                scope.launch(Dispatchers.IO) {
                                    database.taskDao().update(task.copy(isDone = !task.isDone))
                                }
                                if (!task.isDone) ReminderScheduler.cancel(context, task.id)
                                else task.dueAtMillis?.let {
                                    scheduleReminder(task.id, task.title, it,
                                        soundPreset = task.reminderSound,
                                        vibrationPattern = task.reminderVibration,
                                        customSoundUri = task.customSoundUri,
                                        customSoundFileName = task.customSoundFileName)
                                }
                            }, onDelete = {
                                scope.launch(Dispatchers.IO) {
                                    database.taskDao().delete(task.id)
                                }
                                ReminderScheduler.cancel(context, task.id)
                            })
                        }
                    }
                }
            } else {
                Column(
                    modifier = dashboardPadding.padding(vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = adaptive(0xFFE2F3F0))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(shape = RoundedCornerShape(16.dp), color = adaptive(0xFF087F72),
                                modifier = Modifier.padding(1.dp)) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = "نشان همراه‌یار",
                                    tint = Color.White, modifier = Modifier.padding(11.dp))
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("همراه‌یار", style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold, color = adaptive(0xFF064B43))
                                Text("همراه هوشمند زندگی روزمره", style = MaterialTheme.typography.bodySmall,
                                    color = adaptive(0xFF47736D))
                                TextButton(onClick = { showProfileSetup = true }) {
                                    Text("ویرایش نام و رنگ‌بندی")
                                }
                            }
                        }
                    }
                    when (selectedTab) {
                        2 -> FinanceScreen(database, Modifier.weight(1f))
                        3 -> LifeHubScreen(database, Modifier.weight(1f),
                            onScheduleReminder = { id, title, due, message, interval, sound, vibration, customUri, customFileName ->
                                scheduleReminder(id, title, due, message, interval, sound, vibration, customUri, customFileName)
                            })
                        4 -> MoreHubScreen(modifier = Modifier.weight(1f),
                            onCommunications = { selectedTab = 7 },
                            onDocuments = { selectedTab = 5 },
                            onAbout = { selectedTab = 6 })
                        7 -> ScheduledCommunicationsScreen(database, Modifier.weight(1f))
                        5 -> DocumentHubScreen(database, Modifier.weight(1f))
                        1 -> CalendarScreen(tasks, Modifier.weight(1f))
                        6 -> AboutContactScreen(Modifier.weight(1f))
                    }
                }
            }
        }

        if (showAddDialog && selectedTab != 2) {
            AlertDialog(
                onDismissRequest = {
                    editingTask = null
                    newTitle = ""
                    selectedCategory = "شخصی"
                    selectedPriority = 2
                    dueAtMillis = null
                    showAdvancedReminderOptions = false
                    showAddDialog = false
                },
                title = { Text(if (editingTask == null) "ثبت کار جدید" else "ویرایش کار") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = newTitle,
                            onValueChange = { newTitle = it },
                            label = { Text("عنوان کار") },
                            singleLine = true
                        )
                        VoiceInputButton { newTitle = it }
                        CategoryPicker(selectedCategory) { selectedCategory = it }
                        PriorityPicker(selectedPriority) { selectedPriority = it }
                        OutlinedButton(onClick = { showTaskDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(dueAtMillis?.let { "موعد: ${PersianDateFormatter.format(it)}" }
                                ?: "افزودن موعد و یادآوری")
                        }
                        OutlinedButton(enabled = dueAtMillis != null, onClick = {
                            val base = dueAtMillis ?: System.currentTimeMillis()
                            val calendar = java.util.Calendar.getInstance().apply { timeInMillis = base }
                            TimePickerDialog(context, { _, hour, minute ->
                                val updated = java.util.Calendar.getInstance().apply {
                                    timeInMillis = base
                                    set(java.util.Calendar.HOUR_OF_DAY, hour)
                                    set(java.util.Calendar.MINUTE, minute)
                                    set(java.util.Calendar.SECOND, 0)
                                    set(java.util.Calendar.MILLISECOND, 0)
                                }
                                dueAtMillis = updated.timeInMillis
                            }, calendar.get(java.util.Calendar.HOUR_OF_DAY),
                                calendar.get(java.util.Calendar.MINUTE), true).show()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(dueAtMillis?.let { "ساعت یادآوری: ${formatPersianTime(it)}" }
                                ?: "ابتدا تاریخ را انتخاب کن")
                        }
                        OutlinedButton(
                            onClick = { showAdvancedReminderOptions = !showAdvancedReminderOptions },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (showAdvancedReminderOptions) "بستن تنظیمات پیشرفته" else "تنظیمات پیشرفته هشدار")
                        }
                        if (showAdvancedReminderOptions) {
                            Text("تنظیمات هشدار", style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary)
                            Box {
                                OutlinedButton(onClick = { soundMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth()) {
                                    Text("صدای یادآور: ${ReminderAudioSettings.soundLabel(selectedReminderSound)}")
                                }
                                DropdownMenu(expanded = soundMenuExpanded,
                                    onDismissRequest = { soundMenuExpanded = false }) {
                                    ReminderAudioSettings.soundOptions.filterNot { it.first == ReminderAudioSettings.SOUND_CUSTOM }.forEach { option ->
                                        DropdownMenuItem(text = { Text(option.second) },
                                            onClick = { selectedReminderSound = option.first; soundMenuExpanded = false })
                                    }
                                }
                            }
                            Box {
                                OutlinedButton(onClick = { vibrationMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth()) {
                                    Text("لرزش: ${ReminderAudioSettings.vibrationLabel(selectedReminderVibration)}")
                                }
                                DropdownMenu(expanded = vibrationMenuExpanded,
                                    onDismissRequest = { vibrationMenuExpanded = false }) {
                                    ReminderAudioSettings.vibrationOptions.forEach { option ->
                                        DropdownMenuItem(text = { Text(option.second) },
                                            onClick = { selectedReminderVibration = option.first; vibrationMenuExpanded = false })
                                    }
                                }
                            }
                            OutlinedButton(onClick = { taskAudioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (selectedCustomAudio != null || selectedCustomSoundUri != null) "فایل صوتی انتخاب‌شده" else "انتخاب فایل صوتی از گوشی")
                            }
                            OutlinedButton(onClick = {
                                ReminderAudioSettings.preview(context, selectedReminderSound, selectedCustomSoundUri, selectedCustomAudio?.storedFileName)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text("پیش‌شنیدن صدا")
                            }
                            OutlinedButton(onClick = {
                                ReminderAudioSettings.previewVibration(context, selectedReminderVibration)
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text("پیش‌نمایش لرزش")
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = newTitle.isNotBlank(), onClick = {
                        val title = newTitle.trim()
                        val category = selectedCategory
                        val priority = selectedPriority
                        val due = dueAtMillis
                        val sound = selectedReminderSound
                        val vibration = selectedReminderVibration
                        val customUri = selectedCustomSoundUri
                        val customAudio = selectedCustomAudio
                        val existing = editingTask
                        scope.launch {
                            val id = withContext(Dispatchers.IO) {
                                if (existing == null) {
                                    database.taskDao().insert(
                                        TaskEntity(title = title, category = category,
                                            priority = priority, dueAtMillis = due,
                                            reminderSound = sound, reminderVibration = vibration, customSoundUri = customUri,
                                            customSoundFileName = customAudio?.storedFileName, customSoundMimeType = customAudio?.mimeType,
                                            customSoundSizeBytes = customAudio?.sizeBytes, customSoundSha256 = customAudio?.sha256)
                                    )
                                } else {
                                    database.taskDao().update(
                                        existing.copy(title = title, category = category,
                                            priority = priority, dueAtMillis = due,
                                            reminderSound = sound, reminderVibration = vibration,
                                            customSoundUri = customUri, customSoundFileName = customAudio?.storedFileName,
                                            customSoundMimeType = customAudio?.mimeType, customSoundSizeBytes = customAudio?.sizeBytes,
                                            customSoundSha256 = customAudio?.sha256)
                                    )
                                    existing.id
                                }
                            }
                            if (due != null) scheduleReminder(id, title, due,
                                soundPreset = sound, vibrationPattern = vibration, customSoundUri = customUri,
                                customSoundFileName = customAudio?.storedFileName)
                            else ReminderScheduler.cancel(context, id)
                        }
                        editingTask = null
                        newTitle = ""
                        selectedCategory = "شخصی"
                        selectedPriority = 2
                        dueAtMillis = null
                        selectedReminderSound = ReminderAudioSettings.SOUND_NOTIFICATION
                        selectedReminderVibration = ReminderAudioSettings.VIBRATION_DEFAULT
                        selectedCustomSoundUri = null
                        selectedCustomAudio = null
                        showAdvancedReminderOptions = false
                        showAddDialog = false
                    }) { Text(if (editingTask == null) "ثبت کار" else "ذخیره تغییرات") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        editingTask = null
                        newTitle = ""
                        selectedCategory = "شخصی"
                        selectedPriority = 2
                        dueAtMillis = null
                        showAdvancedReminderOptions = false
                        showAddDialog = false
                    }) { Text("انصراف") }
                }
            )
        }
        if (showTaskDatePicker) {
            PersianDatePickerDialog(
                initialMillis = dueAtMillis,
                minimumMillis = System.currentTimeMillis(),
                onDismiss = { showTaskDatePicker = false },
                onDateSelected = { selected -> dueAtMillis = mergeDateAndTime(selected, dueAtMillis); showTaskDatePicker = false }
            )
        }
    }
    if (showProfileSetup) {
        ProfileSetupDialog(
            initialName = userName,
            initialTheme = selectedTheme,
            onDismiss = { if (userName.isNotBlank()) showProfileSetup = false },
            onSave = { name, theme ->
                profilePrefs.edit().putString("user_name", name).putString("theme", theme).apply()
                userName = name
                selectedTheme = theme
                showProfileSetup = false
            }
        )
    }
}


@Composable
private fun CalendarScreen(tasks: List<TaskEntity>, modifier: Modifier = Modifier) {
    val upcoming = tasks.filter { !it.isDone && it.dueAtMillis != null }
        .sortedBy { it.dueAtMillis }
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("تقویم و برنامه‌ها", style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold)
        Text(PersianDateFormatter.format(System.currentTimeMillis(), "EEEE، d MMMM yyyy"),
            color = MaterialTheme.colorScheme.secondary)
        if (upcoming.isEmpty()) {
            Card(shape = RoundedCornerShape(18.dp)) {
                Text("برنامه زمان‌دار ثبت نشده است. از بخش کارها برای تعیین موعد استفاده کن.",
                    modifier = Modifier.padding(18.dp))
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(upcoming, key = { it.id }) { task ->
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(task.title, fontWeight = FontWeight.SemiBold)
                            Text(PersianDateFormatter.format(task.dueAtMillis!!, "EEEE، d MMMM yyyy"),
                                color = MaterialTheme.colorScheme.primary)
                            Text("${task.category} • اولویت ${when (task.priority) { 3 -> "زیاد"; 1 -> "کم"; else -> "معمولی" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceScreen(database: HamrahYarDatabase, modifier: Modifier = Modifier) {
    val transactions by database.expenseDao().observeAll().collectAsState(initial = emptyList())
    val expenses by database.expenseDao().observeTotalExpensesToman().collectAsState(initial = 0L)
    val income by database.expenseDao().observeTotalIncomeToman().collectAsState(initial = 0L)
    val budgets by database.budgetDao().observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var showShoppingHub by remember { mutableStateOf(false) }
    var showVehicleHub by remember { mutableStateOf(false) }
    var editingTransactionId by remember { mutableStateOf<Long?>(null) }
    var editingSpentAtMillis by remember { mutableStateOf<Long?>(null) }
    var title by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("خوراک") }
    var transactionType by remember { mutableStateOf("هزینه") }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showBudgetPlanner by remember { mutableStateOf(false) }
    var budgetCategory by remember { mutableStateOf("خوراک") }
    var budgetAmount by remember { mutableStateOf("") }
    var typeMenuExpanded by remember { mutableStateOf(false) }
    val balance = income - expenses

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("مدیریت مالی", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showBudgetPlanner = true }) { Text("برنامه‌ریزی حقوق") }
            TextButton(onClick = { showShoppingHub = true }) { Text("فهرست خرید") }
            TextButton(onClick = { showVehicleHub = true }) { Text("خودرو") }
        }
        Card(shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("مانده خالص ثبت‌شده", color = Color.White)
                Text("${balance.toPersianDigits().formatThousands()} تومان",
                    style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            MiniMoneyCard("درآمد", income, adaptive(0xFF16734A), Modifier.weight(1f))
            MiniMoneyCard("هزینه", expenses, adaptive(0xFFB54735), Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("بودجه‌های ماهانه", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { showBudgetDialog = true }) { Text("تنظیم بودجه") }
        }
        if (budgets.isNotEmpty()) {
            budgets.forEach { budget ->
                BudgetProgressCard(budget, database)
            }
        } else {
            Text("برای کنترل مخارج، می‌توانی سقف هزینه هر دسته را تعیین کنی.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
        ObligationsSection(database)
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("تراکنش‌ها", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Button(onClick = { showDialog = true }) { Text("ثبت تراکنش") }
        }
        if (transactions.isEmpty()) {
            Card(shape = RoundedCornerShape(18.dp)) {
                Text("هنوز درآمد یا هزینه‌ای ثبت نشده است.", modifier = Modifier.padding(18.dp))
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(transactions, key = { it.id }) { item ->
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold)
                                Text("${item.transactionType} • ${item.category}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary)
                            }
                            Text(
                                "${if (item.transactionType == "درآمد") "+" else "−"}${item.amountToman.toPersianDigits().formatThousands()}",
                                fontWeight = FontWeight.Bold,
                                color = if (item.transactionType == "درآمد") adaptive(0xFF16734A) else adaptive(0xFFB54735)
                            )
                            TextButton(onClick = {                                editingTransactionId = item.id
                                editingSpentAtMillis = item.spentAtMillis
                                title = item.title
                                amount = item.amountToman.toString()
                                category = item.category
                                transactionType = item.transactionType
                                showDialog = true
                            }) { Text("ویرایش") }
                            TextButton(onClick = {
                                scope.launch(Dispatchers.IO) { database.expenseDao().delete(item.id) }
                            }) { Text("حذف") }
                        }
                    }
                }
            }
        }
    }

    if (showBudgetDialog) {
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("تنظیم بودجه ماهانه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryPicker(budgetCategory) { budgetCategory = it }
                    OutlinedTextField(
                        value = budgetAmount,
                        onValueChange = { value -> budgetAmount = value.normalizeDigits().filter { ch -> ch in '0'..'9' } },
                        label = { Text("سقف ماهانه به تومان") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(enabled = (budgetAmount.toLongOrNull() ?: 0L) > 0L, onClick = {
                    val budget = BudgetEntity(budgetCategory, budgetAmount.toLong())
                    scope.launch(Dispatchers.IO) { database.budgetDao().save(budget) }
                    budgetAmount = ""
                    showBudgetDialog = false
                }) { Text("ذخیره بودجه") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) { Text("انصراف") }
            }
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = {
                editingTransactionId = null
                editingSpentAtMillis = null
                title = ""
                amount = ""
                category = "خوراک"
                transactionType = "هزینه"
                showDialog = false
            },
            title = { Text(if (editingTransactionId == null) "ثبت تراکنش" else "ویرایش تراکنش") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { typeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("نوع تراکنش: $transactionType")
                    }
                    DropdownMenu(expanded = typeMenuExpanded, onDismissRequest = { typeMenuExpanded = false }) {
                        listOf("درآمد", "هزینه").forEach { kind ->
                            DropdownMenuItem(text = { Text(kind) }, onClick = {
                                transactionType = kind
                                typeMenuExpanded = false
                            })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it },
                        label = { Text("عنوان تراکنش") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { value ->
                        amount = value.normalizeDigits().filter { ch -> ch in '0'..'9' }
                    }, label = { Text("مبلغ به تومان") }, singleLine = true)
                    CategoryPicker(category) { category = it }
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank() && (amount.toLongOrNull() ?: 0L) > 0L, onClick = {
                    val item = ExpenseEntity(
                        id = editingTransactionId ?: 0L,
                        title = title.trim(),
                        amountToman = amount.toLong(),
                        category = category,
                        spentAtMillis = editingSpentAtMillis ?: System.currentTimeMillis(),
                        transactionType = transactionType
                    )
                    scope.launch(Dispatchers.IO) {
                        if (editingTransactionId == null) database.expenseDao().insert(item)
                        else database.expenseDao().update(item)
                    }
                    editingTransactionId = null
                    editingSpentAtMillis = null
                    title = ""
                    amount = ""
                    category = "خوراک"
                    transactionType = "هزینه"
                    showDialog = false
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = {
                    editingTransactionId = null
                    editingSpentAtMillis = null
                    title = ""
                    amount = ""
                    category = "خوراک"
                    transactionType = "هزینه"
                    showDialog = false
                }) { Text("انصراف") }
            }
        )
    }
    if (showBudgetPlanner) {
        Dialog(
            onDismissRequest = { showBudgetPlanner = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                BudgetPlannerScreen(onBack = { showBudgetPlanner = false })
            }
        }
    }
    if (showVehicleHub) {
        Dialog(
            onDismissRequest = { showVehicleHub = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                VehicleHubScreen(database = database, onBack = { showVehicleHub = false })
            }
        }
    }
    if (showShoppingHub) {
        Dialog(
            onDismissRequest = { showShoppingHub = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                ShoppingHubScreen(
                    database = database,
                    onBack = { showShoppingHub = false }
                )
            }
        }
    }
}

@Composable
private fun ObligationsSection(database: HamrahYarDatabase) {
    val items by database.obligationDao().observeAll().collectAsState(initial = emptyList())
    val debt by database.obligationDao().observeOpenDebtTotal().collectAsState(initial = 0L)
    val receivable by database.obligationDao().observeOpenReceivableTotal().collectAsState(initial = 0L)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var counterparty by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("بدهی") }
    var kindExpanded by remember { mutableStateOf(false) }
    var paymentFor by remember { mutableStateOf<ObligationEntity?>(null) }
    var paymentAmount by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("بدهی و طلب", style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showForm = true }) { Text("ثبت مورد") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniMoneyCard("بدهی باز", debt, adaptive(0xFFB54735), Modifier.weight(1f))
            MiniMoneyCard("طلب باز", receivable, adaptive(0xFF16734A), Modifier.weight(1f))
        }
        items.forEach { item ->
            val paymentHistory by database.obligationPaymentDao()
                .observeForObligation(item.id).collectAsState(initial = emptyList())
            val paidAmount = paymentHistory.sumOf { it.amountToman }
            val outstanding = (item.amountToman - paidAmount).coerceAtLeast(0L)
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold)
                        Text(listOf(item.kind, item.counterparty, if (item.isSettled) "تسویه‌شده" else "باز")
                            .filter { it.isNotBlank() }.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary)
                        Text(item.amountToman.toPersianDigits().formatThousands() + " تومان",
                            fontWeight = FontWeight.Bold)
                        Text(
                            "پرداخت‌شده: ${paidAmount.toPersianDigits().formatThousands()} • مانده: ${outstanding.toPersianDigits().formatThousands()} تومان",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        paymentHistory.take(3).forEach { payment ->
                            Text(
                                "پرداخت ${PersianDateFormatter.format(payment.paidAtMillis)}: ${payment.amountToman.toPersianDigits().formatThousands()} تومان" +
                                    if (payment.note.isBlank()) "" else " • ${payment.note}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!item.isSettled) {
                        TextButton(onClick = { paymentFor = item; paymentAmount = "" }) { Text("ثبت پرداخت") }
                        TextButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                val settled = database.settleObligation(item.id)
                                if (!settled) withContext(Dispatchers.Main) {
                                    Toast.makeText(context, "این مورد قبلاً تسویه شده یا مانده‌ای ندارد.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }) { Text("تسویه کامل") }
                    }
                    TextButton(onClick = {
                        scope.launch(Dispatchers.IO) {
                            database.obligationPaymentDao().deleteForObligation(item.id)
                            database.obligationDao().delete(item.id)
                        }
                    }) { Text("حذف") }
                }
            }
        }
    }

    if (paymentFor != null) {
        val target = paymentFor!!
        AlertDialog(
            onDismissRequest = { paymentFor = null },
            title = { Text("ثبت پرداخت برای " + target.title) },
            text = {
                OutlinedTextField(value = paymentAmount, onValueChange = {
                    paymentAmount = it.normalizeDigits().filter { ch -> ch in '0'..'9' }
                }, label = { Text("مبلغ پرداخت‌شده به تومان") }, singleLine = true)
            },
            confirmButton = {
                Button(enabled = (paymentAmount.toLongOrNull() ?: 0L) > 0L, onClick = {
                    val entered = paymentAmount.toLong()
                    scope.launch(Dispatchers.IO) {
                        val recorded = database.recordPayment(target.id, entered)
                        if (!recorded) withContext(Dispatchers.Main) {
                            Toast.makeText(
                                context,
                                "مبلغ پرداخت از مانده بیشتر است یا مورد قبلاً تسویه شده.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    paymentFor = null
                }) { Text("ثبت پرداخت") }
            },
            dismissButton = { TextButton(onClick = { paymentFor = null }) { Text("انصراف") } }
        )
    }

    if (showForm) {
        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text("ثبت بدهی یا طلب") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { kindExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("نوع: $kind")
                    }
                    DropdownMenu(expanded = kindExpanded, onDismissRequest = { kindExpanded = false }) {
                        listOf("بدهی", "طلب").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = {
                                kind = option
                                kindExpanded = false
                            })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it },
                        label = { Text("عنوان") }, singleLine = true)
                    OutlinedTextField(value = counterparty, onValueChange = { counterparty = it },
                        label = { Text("طرف حساب (اختیاری)") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = {
                        amount = it.normalizeDigits().filter { ch -> ch in '0'..'9' }
                    }, label = { Text("مبلغ به تومان") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank() && (amount.toLongOrNull() ?: 0L) > 0L,
                    onClick = {
                        val record = ObligationEntity(title = title.trim(),
                            counterparty = counterparty.trim(), amountToman = amount.toLong(), kind = kind)
                        scope.launch(Dispatchers.IO) { database.obligationDao().insert(record) }
                        title = ""
                        counterparty = ""
                        amount = ""
                        kind = "بدهی"
                        showForm = false
                    }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("انصراف") } }
        )
    }
}

private const val LIFE_REMINDER_BASE = 1_000_000_000L

@Composable
private fun LifeHubScreen(
    database: HamrahYarDatabase,
    modifier: Modifier = Modifier,
    onScheduleReminder: (Long, String, Long, String, Int?, String, String, String?, String?) -> Unit
) {    val modules = listOf(
        "اسناد و مدارک", "خانه و خانواده", "خودرو", "سلامت و یادآوری",
        "سلامت بانوان", "اقساط و پرداخت‌های دوره‌ای", "یادداشت‌های دلخواه", "بازارهای جهانی",
        "کار و تحصیل", "سفر و برنامه‌ریزی"
    )
    var selectedModule by remember { mutableStateOf(modules.first()) }
    val entries by database.lifeEntryDao().observeModule(selectedModule).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var showRestoreWarning by remember { mutableStateOf(false) }
    var showExportPasswordDialog by remember { mutableStateOf(false) }
    var showRestorePasswordDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var exportPasswordConfirm by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var pendingExportPassword by remember { mutableStateOf("") }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var dueAt by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var repeatIntervalDays by remember { mutableStateOf<Int?>(null) }
    var repeatMenuExpanded by remember { mutableStateOf(false) }
    var reminderType by remember { mutableStateOf(ReminderType.GENERAL) }
    var reminderTypeMenuExpanded by remember { mutableStateOf(false) }
    var selectedReminderSound by remember { mutableStateOf(ReminderAudioSettings.SOUND_NOTIFICATION) }
    var selectedReminderVibration by remember { mutableStateOf(ReminderAudioSettings.VIBRATION_DEFAULT) }
    var selectedCustomSoundUri by remember { mutableStateOf<String?>(null) }
    var selectedCustomAudio by remember { mutableStateOf<ReminderAudioStore.StoredAudio?>(null) }
    var reminderSoundMenuExpanded by remember { mutableStateOf(false) }
    var reminderVibrationMenuExpanded by remember { mutableStateOf(false) }
    val lifeHubAudioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { ReminderAudioStore.copyFromUri(context, uri) }
                .onSuccess { audio ->
                    selectedCustomAudio = audio
                    selectedCustomSoundUri = null
                    selectedReminderSound = ReminderAudioSettings.SOUND_CUSTOM
                }
                .onFailure { error ->
                    Toast.makeText(context, error.message ?: "ذخیره فایل صوتی انجام نشد.", Toast.LENGTH_LONG).show()
                }
        }
    }
    val exportBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri == null) {
            pendingExportPassword = ""
        } else {
            val password = pendingExportPassword.toCharArray()
            pendingExportPassword = ""
            scope.launch {
                try {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            DatabaseBackup.export(context, database, uri, password)
                        }
                    }
                        .onSuccess { Toast.makeText(context, "نسخه پشتیبان رمزگذاری‌شده ذخیره شد.", Toast.LENGTH_LONG).show() }
                        .onFailure { Toast.makeText(context, "خطا در پشتیبان‌گیری: ${it.message}", Toast.LENGTH_LONG).show() }
                } finally {
                    password.fill('\u0000')
                }
            }
        }
    }
    val importBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingRestoreUri = uri
            restorePassword = ""
            showRestorePasswordDialog = true
        }
    }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("همه امور زندگی در یک جا", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("اطلاعات این بخش روی همین دستگاه نگهداری می‌شود.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Text(
            "نسخه‌های جدید پشتیبان با رمز عبور رمزگذاری می‌شوند؛ نسخه‌های قدیمی بدون رمز نیز قابل بازیابی‌اند.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { showExportPasswordDialog = true }) { Text("پشتیبان‌گیری رمزگذاری‌شده") }
            OutlinedButton(onClick = { showRestoreWarning = true }) {
                Text("بازیابی اطلاعات")
            }
        }
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(modules) { module ->
                androidx.compose.material3.FilterChip(selected = selectedModule == module,
                    onClick = { selectedModule = module; repeatIntervalDays = null }, label = { Text(module) })
            }
        }
        if (selectedModule == "بازارهای جهانی") {
            ir.hamrahyar.app.markets.MarketHubScreen(Modifier.weight(1f))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(selectedModule, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Button(onClick = { showForm = true }) { Text("افزودن") }
            }
            if (entries.isEmpty()) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Text("هنوز موردی ثبت نشده است. با افزودن، اولین مورد را وارد کن.", modifier = Modifier.padding(16.dp))
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(entries, key = { it.id }) { entry ->
                    Card(shape = RoundedCornerShape(15.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Checkbox(checked = entry.isDone, onCheckedChange = { checked ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            database.lifeEntryDao().update(entry.copy(isDone = checked))
                                        }
                                        val reminderId = LIFE_REMINDER_BASE + entry.id
                                        if (checked) {
                                            ReminderScheduler.cancel(context, reminderId)
                                        } else {
                                            entry.dueAtMillis?.let { due ->
                                                onScheduleReminder(
                                                    reminderId, entry.title, due,
                                                    ReminderType.fromKey(entry.reminderType).notificationMessage,
                                                    entry.repeatIntervalDays,
                                                    entry.reminderSound, entry.reminderVibration, entry.customSoundUri, entry.customSoundFileName
                                                )
                                            }
                                        }
                                    }
                                })
                            }
                            Text(ReminderType.fromKey(entry.reminderType).label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            if (entry.details.isNotBlank()) Text(entry.details, style = MaterialTheme.typography.bodySmall)
                            entry.amountToman?.let { Text(it.toPersianDigits().formatThousands() + " تومان") }
                            entry.dueAtMillis?.let { Text("سررسید: " + PersianDateFormatter.format(it),
                                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = {
                                    scope.launch(Dispatchers.IO) {
                            ReminderScheduler.cancel(context, LIFE_REMINDER_BASE + entry.id)
                            database.lifeEntryDao().delete(entry.id)
                        }
                                }) { Text("حذف") }
                            }
                        }
                    }
                }
            }
            }
        }
    }
    if (showRestoreWarning) {
        AlertDialog(
            onDismissRequest = { showRestoreWarning = false },
            title = { Text("جایگزینی اطلاعات فعلی؟") },
            text = { Text("بازیابی، اطلاعات فعلی همراه‌یار را با نسخه انتخابی جایگزین می‌کند. قبل از ادامه، از اطلاعات فعلی نسخه پشتیبان بگیر.") },
            confirmButton = {
                TextButton(onClick = {
                    showRestoreWarning = false
                    importBackup.launch(arrayOf("application/octet-stream", "application/zip", "application/vnd.sqlite3", "*/*"))
                }) { Text("انتخاب فایل پشتیبان") }
            },
            dismissButton = { TextButton(onClick = { showRestoreWarning = false }) { Text("انصراف") } }
        )
    }

    if (showExportPasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showExportPasswordDialog = false
                exportPassword = ""
                exportPasswordConfirm = ""
            },
            title = { Text("رمزگذاری نسخه پشتیبان") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("برای محافظت از اطلاعات، یک رمز عبور حداقل ۸ نویسه‌ای انتخاب کن. این رمز در برنامه ذخیره نمی‌شود.")
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text("رمز عبور") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = exportPasswordConfirm,
                        onValueChange = { exportPasswordConfirm = it },
                        label = { Text("تکرار رمز عبور") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = exportPassword.length >= 8 && exportPassword == exportPasswordConfirm,
                    onClick = {
                        pendingExportPassword = exportPassword
                        exportPassword = ""
                        exportPasswordConfirm = ""
                        showExportPasswordDialog = false
                        exportBackup.launch("hamrahyar-backup.hyenc")
                    }
                ) { Text("ادامه و انتخاب محل ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportPasswordDialog = false
                    exportPassword = ""
                    exportPasswordConfirm = ""
                }) { Text("انصراف") }
            }
        )
    }

    if (showRestorePasswordDialog) {
        AlertDialog(
            onDismissRequest = {
                showRestorePasswordDialog = false
                pendingRestoreUri = null
                restorePassword = ""
            },
            title = { Text("رمز نسخه پشتیبان") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اگر فایل با همراه‌یار جدید رمزگذاری شده است، رمز آن را وارد کن. برای نسخه‌های قدیمیِ بدون رمز، این قسمت را خالی بگذار.")
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        label = { Text("رمز عبور (برای نسخه قدیمی خالی بماند)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = pendingRestoreUri
                    val password = restorePassword.takeIf { it.isNotEmpty() }?.toCharArray()
                    pendingRestoreUri = null
                    restorePassword = ""
                    showRestorePasswordDialog = false
                    if (uri != null) scope.launch {
                        try {
                            runCatching {
                                withContext(Dispatchers.IO) {
                                    DatabaseBackup.restore(context, database, uri, password)
                                }
                            }
                                .onSuccess {
                                    Toast.makeText(context, "بازیابی انجام شد؛ برنامه دوباره باز می‌شود.", Toast.LENGTH_LONG).show()
                                    (context as? Activity)?.recreate()
                                }
                                .onFailure { Toast.makeText(context, "بازیابی انجام نشد: ${it.message}", Toast.LENGTH_LONG).show() }
                        } finally {
                            password?.fill('\u0000')
                        }
                    }
                }) { Text("بررسی و بازیابی") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showRestorePasswordDialog = false
                    pendingRestoreUri = null
                    restorePassword = ""
                }) { Text("انصراف") }
            }
        )
    }

    if (showForm) {
        AlertDialog(onDismissRequest = { showForm = false }, title = { Text("افزودن به " + selectedModule) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("عنوان") }, singleLine = true)
                    OutlinedTextField(value = details, onValueChange = { details = it },
                        label = {
                            Text(when (reminderType) {
                                ReminderType.PERIOD -> "یادداشت خصوصی (اختیاری)"
                                ReminderType.INSTALLMENT -> "جزئیات قسط، شناسه یا توضیح پرداخت"
                                ReminderType.CUSTOM_NOTE -> "متن یادداشت دلخواه"
                                else -> "توضیحات، نشانی یا جزئیات"
                            })
                        }, minLines = 2)
                    OutlinedButton(onClick = { reminderTypeMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("نوع یادآوری: ${reminderType.label}")
                    }
                    DropdownMenu(expanded = reminderTypeMenuExpanded, onDismissRequest = { reminderTypeMenuExpanded = false }) {
                        ReminderType.all.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, onClick = {
                                reminderType = option
                                if (option == ReminderType.PERIOD) repeatIntervalDays = null
                                reminderTypeMenuExpanded = false
                            })
                        }
                    }
                    OutlinedTextField(value = amount, onValueChange = {
                        amount = it.normalizeDigits().filter { ch -> ch in '0'..'9' }
                    }, label = { Text("مبلغ به تومان (اختیاری)") }, singleLine = true)
                    OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(dueAt?.let { "تاریخ: " + PersianDateFormatter.format(it) } ?: "تعیین تاریخ اختیاری")
                    }
                    OutlinedButton(enabled = dueAt != null, onClick = {
                        val base = dueAt ?: System.currentTimeMillis()
                        val calendar = java.util.Calendar.getInstance().apply { timeInMillis = base }
                        TimePickerDialog(context, { _, hour, minute ->
                            val updated = java.util.Calendar.getInstance().apply {
                                timeInMillis = base
                                set(java.util.Calendar.HOUR_OF_DAY, hour)
                                set(java.util.Calendar.MINUTE, minute)
                                set(java.util.Calendar.SECOND, 0)
                                set(java.util.Calendar.MILLISECOND, 0)
                            }
                            dueAt = updated.timeInMillis
                        }, calendar.get(java.util.Calendar.HOUR_OF_DAY),
                            calendar.get(java.util.Calendar.MINUTE), true).show()
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(dueAt?.let { "ساعت یادآوری: " + formatPersianTime(it) } ?: "ابتدا تاریخ را انتخاب کن")
                    }
                    OutlinedButton(
                        enabled = dueAt != null && reminderType != ReminderType.PERIOD,
                        onClick = { repeatMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (reminderType == ReminderType.PERIOD) {
                            "چرخه بعدی را با ثبت تاریخ جدید تنظیم کن"
                        } else "تکرار یادآوری: " + when (repeatIntervalDays) {
                            1 -> "روزانه"; 7 -> "هفتگی"; 30 -> "ماهانه شمسی"
                            365 -> "سالانه شمسی"; else -> "بدون تکرار"
                        })
                    }
                    if (reminderType == ReminderType.PERIOD) {
                        Text(
                            "برای حفظ دقت و حریم خصوصی، تاریخ دورهٔ بعد را خودت ثبت کن؛ همراه‌یار چرخه یا تاریخ پریود را حدس نمی‌زند. عنوان اعلان را می‌توانی محرمانه انتخاب کنی.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else if (reminderType == ReminderType.INSTALLMENT) {
                        Text(
                            "نام قسط، مبلغ، تاریخ و ساعت پرداخت را ثبت کن؛ یادداشت و هشدار صوتی هم قابل تنظیم است.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    } else if (reminderType == ReminderType.CUSTOM_NOTE) {
                        Text(
                            "هر یادداشت دلخواه، متن، نشانی یا کاری را بنویس و برایش زمان هشدار تعیین کن.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    DropdownMenu(expanded = repeatMenuExpanded, onDismissRequest = { repeatMenuExpanded = false }) {
                        listOf(null to "بدون تکرار", 1 to "روزانه", 7 to "هفتگی",
                            30 to "ماهانه شمسی", 365 to "سالانه شمسی")
                            .forEach { (days, label) ->
                                DropdownMenuItem(text = { Text(label) }, onClick = {
                                    repeatIntervalDays = days
                                    repeatMenuExpanded = false
                                })
                            }
                    }
                    OutlinedButton(onClick = { reminderSoundMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("صدای یادآور: ${ReminderAudioSettings.soundLabel(selectedReminderSound)}")
                    }
                    DropdownMenu(expanded = reminderSoundMenuExpanded, onDismissRequest = { reminderSoundMenuExpanded = false }) {
                        ReminderAudioSettings.soundOptions.forEach { option ->
                            DropdownMenuItem(text = { Text(option.second) }, onClick = {
                                selectedReminderSound = option.first
                                reminderSoundMenuExpanded = false
                            })
                        }
                    }
                    OutlinedButton(onClick = { reminderVibrationMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("لرزش: ${ReminderAudioSettings.vibrationLabel(selectedReminderVibration)}")
                    }
                    DropdownMenu(expanded = reminderVibrationMenuExpanded, onDismissRequest = { reminderVibrationMenuExpanded = false }) {
                        ReminderAudioSettings.vibrationOptions.forEach { option ->
                            DropdownMenuItem(text = { Text(option.second) }, onClick = {
                                selectedReminderVibration = option.first
                                reminderVibrationMenuExpanded = false
                            })
                        }
                    }
                    OutlinedButton(onClick = { lifeHubAudioPicker.launch(arrayOf("audio/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (selectedCustomAudio != null || selectedCustomSoundUri != null) "فایل صوتی دلخواه انتخاب شده" else "انتخاب فایل صوتی از گوشی")
                    }
                    OutlinedButton(onClick = { ReminderAudioSettings.preview(context, selectedReminderSound, selectedCustomSoundUri, selectedCustomAudio?.storedFileName) }, modifier = Modifier.fillMaxWidth()) { Text("پیش‌شنیدن صدای یادآور") }
                    OutlinedButton(onClick = { ReminderAudioSettings.previewVibration(context, selectedReminderVibration) }, modifier = Modifier.fillMaxWidth()) { Text("پیش‌نمایش لرزش") }
                }
            },
            confirmButton = {
                Button(enabled = title.isNotBlank() && (repeatIntervalDays == null || dueAt != null), onClick = {
                    val selectedReminderType = reminderType
                    val sound = selectedReminderSound
                    val vibration = selectedReminderVibration
                    val entry = LifeEntryEntity(module = selectedModule, title = title.trim(),
                        details = details.trim(), amountToman = amount.toLongOrNull(), dueAtMillis = dueAt,
                        repeatIntervalDays = repeatIntervalDays,
                        reminderType = selectedReminderType.key,
                        reminderSound = sound, reminderVibration = vibration,
                        customSoundUri = selectedCustomSoundUri,
                        customSoundFileName = selectedCustomAudio?.storedFileName,
                        customSoundMimeType = selectedCustomAudio?.mimeType,
                        customSoundSizeBytes = selectedCustomAudio?.sizeBytes,
                        customSoundSha256 = selectedCustomAudio?.sha256)
                    scope.launch {
                        val id = withContext(Dispatchers.IO) {
                            database.lifeEntryDao().insert(entry)
                        }
                        entry.dueAtMillis?.let { due ->
                            onScheduleReminder(
                                LIFE_REMINDER_BASE + id, entry.title, due,
                                selectedReminderType.notificationMessage, entry.repeatIntervalDays,
                                entry.reminderSound, entry.reminderVibration, entry.customSoundUri, entry.customSoundFileName
                            )
                        }
                    }
                    title = ""; details = ""; amount = ""; dueAt = null; repeatIntervalDays = null
                    reminderType = ReminderType.GENERAL
                    selectedReminderSound = ReminderAudioSettings.SOUND_NOTIFICATION
                    selectedReminderVibration = ReminderAudioSettings.VIBRATION_DEFAULT
                    selectedCustomSoundUri = null
                    selectedCustomAudio = null
                    showForm = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showForm = false }) { Text("انصراف") } })
    }
    if (showDatePicker) {
        PersianDatePickerDialog(
            initialMillis = dueAt,
            onDismiss = { showDatePicker = false },
            onDateSelected = { selected -> dueAt = mergeDateAndTime(selected, dueAt); showDatePicker = false }
        )
    }
}

@Composable
private fun BudgetProgressCard(budget: BudgetEntity, database: HamrahYarDatabase) {
    val monthRange = persianMonthRangeMillis()
    val spent by database.expenseDao()
        .observeCategoryExpensesBetween(budget.category, monthRange.first, monthRange.second)
        .collectAsState(initial = 0L)
    val safeLimit = budget.monthlyLimitToman.coerceAtLeast(1L)
    val safeSpent = spent.coerceAtLeast(0L)
    val ratio = (safeSpent.toDouble() / safeLimit.toDouble()).coerceIn(0.0, 1.0).toFloat()
    val percentage = (safeSpent.toDouble() * 100.0 / safeLimit.toDouble()).roundToInt()
    Card(shape = RoundedCornerShape(15.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(budget.category, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("${percentage.toLong().toPersianDigits()}٪",
                    style = MaterialTheme.typography.labelMedium)
            }
            LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
            Text(
                "${spent.toPersianDigits().formatThousands()} از ${budget.monthlyLimitToman.toPersianDigits().formatThousands()} تومان",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

private fun persianMonthRangeMillis(): Pair<Long, Long> {
    val calendar = android.icu.util.Calendar.getInstance(
        android.icu.util.TimeZone.getDefault(),
        android.icu.util.ULocale("fa_IR@calendar=persian")
    )
    calendar.set(android.icu.util.Calendar.DAY_OF_MONTH, 1)
    calendar.set(android.icu.util.Calendar.HOUR_OF_DAY, 0)
    calendar.set(android.icu.util.Calendar.MINUTE, 0)
    calendar.set(android.icu.util.Calendar.SECOND, 0)
    calendar.set(android.icu.util.Calendar.MILLISECOND, 0)
    val start = calendar.timeInMillis
    calendar.add(android.icu.util.Calendar.MONTH, 1)
    return start to calendar.timeInMillis
}

@Composable
private fun MiniMoneyCard(title: String, amount: Long, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = tint, style = MaterialTheme.typography.bodySmall)
            Text("${amount.toPersianDigits().formatThousands()}",
                fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("تومان", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary)
        }
    }
}

private fun String.normalizeDigits(): String = map { ch ->
    when (ch) {
        in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
        in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
        else -> ch
    }
}.joinToString("")

private fun String.toPersianDigits(): String {
    val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
    return map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}
private fun String.formatThousands(): String = reversed().chunked(3).joinToString("٬").reversed()
private fun Long.toPersianDigits(): String = toString().toPersianDigits()

@Composable
private fun CategoryPicker(value: String, onSelected: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("دسته‌بندی: $value")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf("خوراک", "حمل‌ونقل", "مسکن", "قبوض", "درمان", "آموزش", "تفریح", "خرید", "شخصی", "خانه", "کار", "تحصیل", "سلامت", "مالی", "خانواده", "متفرقه").forEach {
                DropdownMenuItem(text = { Text(it) }, onClick = {
                    onSelected(it)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun PriorityPicker(value: Int, onSelected: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (value) { 3 -> "زیاد"; 1 -> "کم"; else -> "معمولی" }
    Column {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text("اولویت: $label")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf(3 to "زیاد", 2 to "معمولی", 1 to "کم").forEach { (level, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = {
                    onSelected(level)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun SummaryCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onEdit: () -> Unit, onToggle: () -> Unit, onDelete: () -> Unit) {
    Card(shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = task.isDone, onCheckedChange = { onToggle() })
                Text(task.title, modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (task.isDone) MaterialTheme.colorScheme.secondary
                    else MaterialTheme.colorScheme.onSurface)
                Icon(if (task.isDone) Icons.Default.CheckCircle else Icons.Default.Notifications,
                    contentDescription = if (task.isDone) "انجام‌شده" else "در انتظار",
                    tint = MaterialTheme.colorScheme.primary)
                TextButton(onClick = onEdit) { Text("ویرایش") }
                TextButton(onClick = onDelete) { Text("حذف") }
            }
            Text(
                "${task.category} • اولویت ${when (task.priority) { 3 -> "زیاد"; 1 -> "کم"; else -> "معمولی" }}${task.dueAtMillis?.let { " • ${PersianDateFormatter.format(it)}" } ?: ""}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(start = 52.dp, bottom = 4.dp)
            )
        }
    }
}

private fun mergeDateAndTime(selectedDateMillis: Long, previousMillis: Long?): Long {
    val selected = java.util.Calendar.getInstance().apply { timeInMillis = selectedDateMillis }
    if (previousMillis != null) {
        val previous = java.util.Calendar.getInstance().apply { timeInMillis = previousMillis }
        selected.set(java.util.Calendar.HOUR_OF_DAY, previous.get(java.util.Calendar.HOUR_OF_DAY))
        selected.set(java.util.Calendar.MINUTE, previous.get(java.util.Calendar.MINUTE))
    }
    selected.set(java.util.Calendar.SECOND, 0)
    selected.set(java.util.Calendar.MILLISECOND, 0)
    return selected.timeInMillis
}

private fun formatPersianTime(millis: Long): String =
    java.text.SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date(millis)).toPersianDigits()

@Composable
private fun MoreHubScreen(
    modifier: Modifier = Modifier,
    onCommunications: () -> Unit,
    onDocuments: () -> Unit,
    onAbout: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "بخش‌های بیشتر",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "برای دسترسی به ابزارهای تکمیلی همراه‌یار یکی از بخش‌های زیر را انتخاب کن.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = adaptive(0xFFE2F3F0)) {
                    Icon(Icons.Default.Notifications, contentDescription = null,
                        tint = adaptive(0xFF087F72), modifier = Modifier.padding(12.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ارتباطات زمان‌بندی‌شده", fontWeight = FontWeight.SemiBold)
                    Text("مدیریت پیام‌ها و یادآوری‌های ارتباطی", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onCommunications) { Text("ورود") }
            }
        }
        Card(shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = adaptive(0xFFF0EAF9)) {
                    Icon(Icons.Default.Description, contentDescription = null,
                        tint = adaptive(0xFF65518A), modifier = Modifier.padding(12.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("اسناد و مدارک", fontWeight = FontWeight.SemiBold)
                    Text("نگهداری و پیگیری تاریخ اسناد", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onDocuments) { Text("ورود") }
            }
        }
        Card(shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = adaptive(0xFFFFEEE4)) {
                    Icon(Icons.Default.Info, contentDescription = null,
                        tint = adaptive(0xFF9A542D), modifier = Modifier.padding(12.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("درباره همراه‌یار", fontWeight = FontWeight.SemiBold)
                    Text("اطلاعات برنامه و راه‌های ارتباطی", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onAbout) { Text("ورود") }
            }
        }
    }
}

@Composable
private fun AboutContactScreen(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = adaptive(0xFFE2F3F0))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(14.dp), color = adaptive(0xFF087F72)) {
                        Icon(Icons.Default.Info, contentDescription = null,
                            tint = Color.White, modifier = Modifier.padding(10.dp))
                    }
                    Text("درباره همراه‌یار", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold, color = adaptive(0xFF064B43))
                }
                Text(
                    "همراه‌یار، همراه هوشمند زندگی روزمره؛ برای نظم‌دادن به کارها، برنامه‌ها، اسناد و امور شخصی شما.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = adaptive(0xFF315D57)
                )
                Text(
                    "این برنامه با رویکرد حریم خصوصی، ذخیره‌سازی محلی و استفاده آفلاین توسعه داده می‌شود.",
                    style = MaterialTheme.typography.bodySmall,
                    color = adaptive(0xFF47736D)
                )
            }
        }

        Text("ارتباط با ما", style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("تلگرام", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("@moh3nko", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = adaptive(0xFF087F72))
                Button(onClick = { uriHandler.openUri("https://t.me/moh3nko") },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("ارتباط در تلگرام")
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ایمیل", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("mkoolivand14@gmail.com", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = adaptive(0xFF087F72))
                Button(onClick = { uriHandler.openUri("mailto:mkoolivand14@gmail.com") },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("ارسال ایمیل")
                }
            }
        }

        Card(shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ایمیل دوم", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("fatemengh79@gmail.com", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = adaptive(0xFF087F72))
                Button(onClick = { uriHandler.openUri("mailto:fatemengh79@gmail.com") },
                    modifier = Modifier.fillMaxWidth()) {
                    Text("ارسال ایمیل")
                }
            }
        }

        Text(
            "از همراهی و پیشنهادهای شما سپاسگزاریم 💚",
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}