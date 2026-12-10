package com.example.cncreport

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private const val BRIGADIER_PIN = "0145"
private const val BRIGADIER_EMAIL = "zoger282@gmail.com"
private const val BRIGADIER_PASSWORD = "412590"
private const val REPAIR_ITEM_NAME = "Ремонт оборудования"
private const val DOWNTIME_ITEM_NAME = "Простой оборудования"
private const val DEFAULT_SHIFT_HOURS_STR = "11.25"

private fun sanitizeDecimalInput(raw: String): String {
    val builder = StringBuilder()
    var hasSeparator = false
    for (ch in raw) {
        when {
            ch.isDigit() -> builder.append(ch)
            (ch == '.' || ch == ',') && !hasSeparator -> {
                builder.append(ch)
                hasSeparator = true
            }
        }
    }
    return builder.toString()
}

private fun parseDecimalInput(raw: String): Double =
    raw.replace(',', '.').trim().toDoubleOrNull() ?: 0.0

private fun formatNumberSmart(value: Double): String {
    val rounded = value.roundToInt().toDouble()
    return if (abs(value - rounded) < 1e-6) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

private fun formatHoursMinutes(totalMinutes: Double): String {
    val safeMin = totalMinutes.coerceAtLeast(0.0).roundToInt()
    val h = safeMin / 60
    val m = safeMin % 60
    return when {
        h > 0 && m > 0 -> "$h ч $m мин"
        h > 0 -> "$h ч"
        else -> "$m мин"
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialTheme = AppThemePreset.load(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            var currentTheme by remember { mutableStateOf(initialTheme) }
            var showThemeDialog by remember { mutableStateOf(false) }

            MaterialTheme(colorScheme = currentTheme.toColorScheme()) {
                CncReportApp(
                    currentTheme = currentTheme,
                    onSelectTheme = { chosen ->
                        currentTheme = chosen
                        AppThemePreset.save(applicationContext, chosen)
                    },
                    onOpenThemePicker = { showThemeDialog = true }
                )

                if (showThemeDialog) {
                    ThemePickerDialog(
                        currentTheme = currentTheme,
                        onDismiss = { showThemeDialog = false },
                        onSelectTheme = { chosen ->
                            currentTheme = chosen
                            AppThemePreset.save(applicationContext, chosen)
                            showThemeDialog = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CncReportApp(
    currentTheme: AppThemePreset = AppThemePreset.MINT_DARK,
    onSelectTheme: (AppThemePreset) -> Unit = {},
    onOpenThemePicker: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { CloudPartsRepository() }
    val appUpdater = remember { AppUpdater() }

    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var latestConfigInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showPublishUpdateDialog by remember { mutableStateOf(false) }

    var authEpoch by remember { mutableIntStateOf(1) }
    var isBrigadierSignedIn by remember {
        mutableStateOf(FirebaseAuth.getInstance().currentUser != null)
    }

    LaunchedEffect(Unit) {
        if (FirebaseAuth.getInstance().currentUser == null) {
            val signInRes = repository.ensureAnonymousSignIn()
            if (signInRes.isSuccess) {
                authEpoch++
            }
        }
        val info = appUpdater.fetchUpdateInfo()
        latestConfigInfo = info
        if (info != null && info.latestVersionCode > BuildConfig.VERSION_CODE && info.apkUrl.isNotBlank()) {
            availableUpdate = info
        }
    }

    val currentMonthKey = remember {
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }
    val currentMonthTitle = remember {
        SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date())
            .replaceFirstChar { it.uppercase() }
    }
    val defaultDateLabel = remember {
        SimpleDateFormat("dd.MM", Locale.US).format(Date())
    }
    val headerDateFullLabel = remember {
        SimpleDateFormat("d MMMM, EE", Locale("ru")).format(Date())
    }

    val appTitle by remember(authEpoch) {
        repository.observeAppTitle("DS300")
    }.collectAsState(initial = "DS300")

    val savedParts by remember(authEpoch) {
        repository.observeAllParts()
    }.collectAsState(initial = emptyList())

    val monthEntries by remember(authEpoch, currentMonthKey) {
        repository.observeShiftEntriesForMonth(currentMonthKey)
    }.collectAsState(initial = emptyList())

    val monthlyPlanHours by remember(authEpoch, currentMonthKey) {
        repository.observeMonthlyPlanHours(currentMonthKey, 675.0)
    }.collectAsState(initial = 675.0)

    val brigadeComments by remember(authEpoch, currentMonthKey) {
        repository.observeBrigadeComments(currentMonthKey)
    }.collectAsState(initial = emptyList())

    val openCommentsCount = remember(brigadeComments) {
        brigadeComments.count { it.parentId.isBlank() && !it.resolved }
    }

    val dashboard = remember(monthEntries, monthlyPlanHours) {
        calculateBrigadeDashboard(monthEntries, monthlyPlanHours)
    }

    val totalResetupHoursMonth = remember(monthEntries) {
        monthEntries.sumOf { it.totalSetupMin } / 60.0
    }

    var showWelcomeOrb by rememberSaveable { mutableStateOf(true) }
    var selectedBottomTab by rememberSaveable { mutableIntStateOf(0) }
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showFullShiftsScreen by rememberSaveable { mutableStateOf(false) }

    var isBrigadierMode by rememberSaveable { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }

    var showEditTitleDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }

    var isQuickEntryOpen by rememberSaveable { mutableStateOf(false) }
    var linkFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    var dateFilter by rememberSaveable { mutableStateOf("") }
    var showFilterBar by rememberSaveable { mutableStateOf(false) }
    var sortDescending by rememberSaveable { mutableStateOf(true) }
    var inspectedShiftEntry by remember { mutableStateOf<ShiftEntry?>(null) }
    var showCatalogViewerDialog by remember { mutableStateOf(false) }
    var showBonusCalcDialog by remember { mutableStateOf(false) }
    var showOvertimeDialog by remember { mutableStateOf(false) }
    var returnToBonusOnOvertimeClose by remember { mutableStateOf(false) }
    var showBrigadeChatDialog by remember { mutableStateOf(false) }
    var showBrigadierMonthlyReportDialog by remember { mutableStateOf(false) }

    var selectedLink by rememberSaveable { mutableIntStateOf(1) }
    var entryDateInput by rememberSaveable { mutableStateOf(defaultDateLabel) }
    val linkHoursInputs = remember {
        mutableStateMapOf(
            1 to DEFAULT_SHIFT_HOURS_STR,
            2 to DEFAULT_SHIFT_HOURS_STR,
            3 to DEFAULT_SHIFT_HOURS_STR,
            4 to DEFAULT_SHIFT_HOURS_STR
        )
    }
    val currentLinkHoursText = linkHoursInputs[selectedLink] ?: DEFAULT_SHIFT_HOURS_STR
    var currentShiftRows by remember { mutableStateOf(listOf<ReportRow>()) }

    var showRepairDialog by remember { mutableStateOf(false) }
    var showDowntimeDialog by remember { mutableStateOf(false) }

    var draftRowBeingEdited by remember { mutableStateOf<Pair<Int, ReportRow>?>(null) }
    var draftStoppageBeingEdited by remember { mutableStateOf<Pair<Int, ReportRow>?>(null) }
    var shiftBeingEdited by remember { mutableStateOf<ShiftEntry?>(null) }

    var showPlanDialog by remember { mutableStateOf(false) }
    var planHoursDraft by remember { mutableStateOf("") }

    var showNewPartDialog by remember { mutableStateOf(false) }
    var showPickPartDialog by remember { mutableStateOf(false) }
    var partBeingEdited by remember { mutableStateOf<PartEntity?>(null) }
    var partPendingDelete by remember { mutableStateOf<PartEntity?>(null) }
    var shiftPendingDelete by remember { mutableStateOf<ShiftEntry?>(null) }
    var showClearMonthConfirm by remember { mutableStateOf(false) }

    fun addRowToDraft(row: ReportRow) {
        currentShiftRows = currentShiftRows.toMutableList().apply { add(row) }
    }

    fun openPlanDialog() {
        planHoursDraft = String.format(Locale.US, "%.1f", monthlyPlanHours)
        showPlanDialog = true
    }

    val corvetteScreenBg = remember {
        Brush.verticalGradient(
            listOf(
                CorvettePalette.DeepBgTop,
                CorvettePalette.DeepBgBottom
            )
        )
    }

    AnimatedContent(
        targetState = showWelcomeOrb,
        transitionSpec = {
            (fadeIn(animationSpec = tween(420)) + scaleIn(initialScale = 0.95f, animationSpec = tween(420)))
                .togetherWith(fadeOut(animationSpec = tween(320)) + scaleOut(targetScale = 1.04f, animationSpec = tween(320)))
        },
        label = "welcome_transition"
    ) { isOrbScreen ->
        if (isOrbScreen) {
            CorvetteGlowingPlanOrbScreen(
                appTitle = if (appTitle.isBlank()) "DS300" else appTitle,
                monthTitle = currentMonthTitle,
                planPercent = dashboard.monthPlanPercent,
                normHours = dashboard.totalNormHours,
                planHours = dashboard.monthlyPlanHours,
                onOrbClick = {
                    linkFilter = null
                    showSettingsScreen = false
                    showFullShiftsScreen = false
                    selectedBottomTab = 0
                    showWelcomeOrb = false
                }
            )
        } else {
            val headerTitle = if (appTitle.isBlank()) "DS300" else appTitle

            Scaffold(
                containerColor = CorvettePalette.DeepBgBottom,
                topBar = {
                    CorvetteTopHeader(
                        title = headerTitle,
                        subtitle = "Цех ЧПУ",
                        partsCount = savedParts.size,
                        isBrigadierUnlocked = isBrigadierMode,
                        onSettingsClick = {
                            showSettingsScreen = !showSettingsScreen
                            showFullShiftsScreen = false
                            isQuickEntryOpen = false
                        },
                        onPartsCatalogClick = {
                            showCatalogViewerDialog = true
                        },
                        onTitleLongOrClick = {
                            if (isBrigadierMode) {
                                titleDraft = headerTitle
                                showEditTitleDialog = true
                            } else {
                                showWelcomeOrb = true
                            }
                        },
                        onBrigadierClick = {
                            if (isBrigadierMode) {
                                repository.signOut()
                                scope.launch {
                                    repository.ensureAnonymousSignIn()
                                    authEpoch++
                                }
                                isBrigadierSignedIn = false
                                isBrigadierMode = false
                                isQuickEntryOpen = false
                                currentShiftRows = emptyList()
                                Toast.makeText(context, "Выход из режима бригадира", Toast.LENGTH_SHORT).show()
                            } else {
                                pinInput = ""
                                pinError = false
                                showPinDialog = true
                            }
                        }
                    )
                },
                bottomBar = {
                    CorvetteBottomNavigationBar(
                        selectedTab = selectedBottomTab,
                        unreadChatCount = openCommentsCount,
                        onSelectTab = { index ->
                            selectedBottomTab = index
                            showSettingsScreen = false
                            when (index) {
                                0 -> {
                                    showFullShiftsScreen = false
                                    isQuickEntryOpen = false
                                }
                                1 -> {
                                    showBonusCalcDialog = true
                                }
                                2 -> {
                                    showBrigadeChatDialog = true
                                }
                                3 -> {
                                    if (isBrigadierMode) {
                                        showBrigadierMonthlyReportDialog = true
                                    } else {
                                        showFullShiftsScreen = true
                                    }
                                }
                            }
                        }
                    )
                }
            ) { padding ->
                val mainScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(corvetteScreenBg)
                        .padding(padding)
                        .verticalScroll(mainScrollState)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showSettingsScreen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Настройки и база деталей",
                                color = CorvettePalette.TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { showSettingsScreen = false }) {
                                Text("Назад", color = CorvettePalette.ElectricBlueBright)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showCatalogViewerDialog = true },
                                border = BorderStroke(1.dp, CorvettePalette.ElectricBlueBright),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CorvettePalette.CardBg,
                                    contentColor = CorvettePalette.ElectricBlueBright
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("База деталей (${savedParts.size})", fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    returnToBonusOnOvertimeClose = false
                                    showOvertimeDialog = true
                                },
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CorvettePalette.CardBg,
                                    contentColor = CorvettePalette.TextPrimary
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Подработки", fontSize = 13.sp)
                            }
                        }

                        if (availableUpdate != null) {
                            OutlinedButton(
                                onClick = { latestConfigInfo?.let { availableUpdate = it } },
                                border = BorderStroke(1.dp, CorvettePalette.AmberGold),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CorvettePalette.AmberCardBg,
                                    contentColor = CorvettePalette.AmberGoldLight
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Установить обновление ${availableUpdate?.latestVersionName.orEmpty()}")
                            }
                        }

                        SettingsSectionCard(
                            theme = currentTheme,
                            appTitle = headerTitle,
                            monthTitle = currentMonthTitle,
                            monthlyPlanHours = monthlyPlanHours,
                            isBrigadierMode = isBrigadierMode,
                            onSelectTheme = onSelectTheme,
                            onOpenThemePicker = onOpenThemePicker,
                            onOpenOrb = { showWelcomeOrb = true },
                            onEditPlan = { openPlanDialog() },
                            onPublishUpdate = { showPublishUpdateDialog = true }
                        )
                    } else if (isQuickEntryOpen && isBrigadierMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Быстрый ввод смены",
                                color = CorvettePalette.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = { isQuickEntryOpen = false }) {
                                Text("Закрыть", color = CorvettePalette.ElectricBlueBright)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StyledOutlineButton(
                                text = "База деталей (${savedParts.size})",
                                icon = Icons.Default.Add,
                                accentColor = CorvettePalette.ElectricBlueBright,
                                borderColor = CorvettePalette.BorderSubtle,
                                containerColor = CorvettePalette.CardBg,
                                onClick = { showPickPartDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            StyledOutlineButton(
                                text = "Новая деталь",
                                icon = Icons.Default.Add,
                                accentColor = CorvettePalette.AmberGoldLight,
                                borderColor = CorvettePalette.BorderSubtle,
                                containerColor = CorvettePalette.CardBg,
                                onClick = { showNewPartDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StyledOutlineButton(
                                text = "+ Ремонт (ч/м)",
                                icon = Icons.Default.Build,
                                accentColor = CorvettePalette.AmberGold,
                                borderColor = CorvettePalette.BorderSubtle,
                                containerColor = CorvettePalette.CardBg,
                                onClick = {
                                    if (entryDateInput.isBlank()) entryDateInput = defaultDateLabel
                                    showRepairDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                            StyledOutlineButton(
                                text = "+ Простой (ч/м)",
                                icon = Icons.Default.Build,
                                accentColor = CorvettePalette.AmberGold,
                                borderColor = CorvettePalette.BorderSubtle,
                                containerColor = CorvettePalette.CardBg,
                                onClick = {
                                    if (entryDateInput.isBlank()) entryDateInput = defaultDateLabel
                                    showDowntimeDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = CorvettePalette.CardBg,
                            border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Звено и часы смены ($selectedLink звено):",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CorvettePalette.TextSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    (1..4).forEach { link ->
                                        FilterChip(
                                            selected = selectedLink == link,
                                            onClick = {
                                                selectedLink = link
                                                if (linkHoursInputs[link].isNullOrBlank()) {
                                                    linkHoursInputs[link] = DEFAULT_SHIFT_HOURS_STR
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            label = {
                                                Text(
                                                    text = "$link зв",
                                                    maxLines = 1,
                                                    fontSize = 12.sp,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = entryDateInput,
                                        onValueChange = { entryDateInput = it },
                                        label = { Text("Дата (дд.мм)") },
                                        placeholder = { Text(defaultDateLabel) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = currentLinkHoursText,
                                        onValueChange = { linkHoursInputs[selectedLink] = it },
                                        label = { Text("Часы ($selectedLink зв)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (currentShiftRows.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 84.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Добавьте детали, переналадку или событие, затем нажмите «Записать смену»",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CorvettePalette.TextSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                currentShiftRows.forEachIndexed { index, row ->
                                    val isStoppageRow = isStoppagePartName(row.part.name)
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp),
                                        color = CorvettePalette.CardBg,
                                        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isStoppageRow) CorvettePalette.AmberGold else CorvettePalette.EmeraldGreen
                                                    )
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = row.part.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CorvettePalette.TextPrimary
                                                )
                                                if (isStoppageRow) {
                                                    val mins = row.part.pieceTimeMin * row.pieceCount.coerceAtLeast(1.0)
                                                    val prefix = if (isRepairPartName(row.part.name)) "Ремонт" else "Простой"
                                                    Text(
                                                        text = "$prefix: ${formatHoursMinutes(mins)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = CorvettePalette.AmberGoldLight
                                                    )
                                                } else {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                        Text(
                                                            text = "Шт: ${formatNumberSmart(row.pieceCount)} (${String.format(Locale.US, "%.1f", row.totalPieceMin)} м)",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = CorvettePalette.ElectricBlueBright
                                                        )
                                                        Text(
                                                            text = "Нал: ${formatNumberSmart(row.setupCount)} (${String.format(Locale.US, "%.1f", row.totalSetupMin)} м)",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = CorvettePalette.AmberGold
                                                        )
                                                    }
                                                }
                                            }
                                            IconButton(onClick = {
                                                if (isStoppageRow) {
                                                    draftStoppageBeingEdited = index to row
                                                } else {
                                                    draftRowBeingEdited = index to row
                                                }
                                            }) {
                                                Icon(
                                                    Icons.Default.Edit,
                                                    contentDescription = "Изменить",
                                                    tint = CorvettePalette.AmberGold
                                                )
                                            }
                                            IconButton(onClick = {
                                                currentShiftRows = currentShiftRows.toMutableList().apply { removeAt(index) }
                                            }) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = "Убрать",
                                                    tint = CorvettePalette.BadgeRed
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val parsedHours = currentLinkHoursText.replace(',', '.').toDoubleOrNull() ?: 11.25
                        val shiftSummary = calculateReport(currentShiftRows, parsedHours)
                        val linkLabel = "$selectedLink звено"
                        val effectiveDate = entryDateInput.trim().ifEmpty { defaultDateLabel }

                        Button(
                            onClick = {
                                val itemRecords = currentShiftRows.map { r ->
                                    ShiftItemRecord(
                                        partName = r.part.name,
                                        pieceTimeMin = r.part.pieceTimeMin,
                                        setupTimeMin = r.part.setupTimeMin,
                                        pieceCount = r.pieceCount,
                                        setupCount = r.setupCount
                                    )
                                }
                                val entry = ShiftEntry(
                                    monthKey = currentMonthKey,
                                    dateLabel = effectiveDate,
                                    linkNumber = selectedLink,
                                    shiftHours = parsedHours,
                                    itemsSummary = buildShiftSummaryText(itemRecords),
                                    items = itemRecords,
                                    totalPieceMin = currentShiftRows.sumOf { it.totalPieceMin },
                                    totalSetupMin = currentShiftRows.sumOf { it.totalSetupMin }
                                )
                                scope.launch {
                                    val result = repository.addShiftEntry(entry)
                                    if (result.isSuccess) {
                                        currentShiftRows = emptyList()
                                        linkHoursInputs[selectedLink] = DEFAULT_SHIFT_HOURS_STR
                                        isQuickEntryOpen = false
                                        Toast.makeText(
                                            context,
                                            "Смена ($linkLabel, $effectiveDate) записана!",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Ошибка записи смены: ${result.exceptionOrNull()?.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            },
                            enabled = parsedHours > 0.0 && currentShiftRows.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CorvettePalette.ElectricBlueBright,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = if (currentShiftRows.isEmpty()) {
                                    "Записать смену ($linkLabel • $effectiveDate)"
                                } else {
                                    "Записать смену ($linkLabel • ${String.format(Locale.US, "%.1f", shiftSummary.totalNormHours)} н/ч)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (showFullShiftsScreen) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (linkFilter == null) "Все события (${monthEntries.size})" else "$linkFilter звено",
                                color = CorvettePalette.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { showFilterBar = !showFilterBar }) {
                                        Text(
                                            text = "Фильтр",
                                            color = CorvettePalette.ElectricBlueBright,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    TextButton(onClick = { sortDescending = !sortDescending }) {
                                        Text(
                                            text = if (sortDescending) "Дата ↓" else "Дата ↑",
                                            color = CorvettePalette.TextSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    if (isBrigadierMode && monthEntries.isNotEmpty()) {
                                        TextButton(onClick = { showClearMonthConfirm = true }) {
                                            Text(
                                                text = "Очистить",
                                                color = CorvettePalette.BadgeRed,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        showFullShiftsScreen = false
                                        isQuickEntryOpen = false
                                        selectedBottomTab = 0
                                    }
                                ) {
                                    Text(
                                        text = "Назад",
                                        color = CorvettePalette.AmberGoldLight,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (showFilterBar) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        FilterChip(
                                            selected = linkFilter == null,
                                            onClick = { linkFilter = null },
                                            modifier = Modifier.weight(1f),
                                            label = { Text("Все", fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                                        )
                                        (1..4).forEach { link ->
                                            FilterChip(
                                                selected = linkFilter == link,
                                                onClick = { linkFilter = if (linkFilter == link) null else link },
                                                modifier = Modifier.weight(1f),
                                                label = { Text("$link зв", fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = dateFilter,
                                        onValueChange = { dateFilter = it },
                                        label = { Text("Фильтр по дате (например 08.12)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        val filteredEntries = remember(monthEntries, linkFilter, dateFilter, sortDescending) {
                            val filtered = monthEntries.filter { entry ->
                                val matchesLink = linkFilter == null || entry.linkNumber == linkFilter
                                val matchesDate = dateFilter.isBlank() || entry.dateLabel.contains(dateFilter.trim(), ignoreCase = true)
                                matchesLink && matchesDate
                            }
                            if (sortDescending) filtered else filtered.reversed()
                        }

                        filteredEntries.forEach { entry ->
                            Surface(
                                onClick = { inspectedShiftEntry = entry },
                                shape = RoundedCornerShape(14.dp),
                                color = CorvettePalette.CardBg,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${entry.dateLabel.ifBlank { defaultDateLabel }} • ${entry.linkNumber} звено",
                                            color = CorvettePalette.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", entry.totalNormHours)} н/ч (${entry.shiftPercent}%)",
                                            color = CorvettePalette.ElectricBlueBright,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = entry.itemsSummary,
                                        color = CorvettePalette.TextPrimary,
                                        fontSize = 13.sp
                                    )
                                    if (isBrigadierMode) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(onClick = { shiftBeingEdited = entry }) {
                                                Text("Изменить", color = CorvettePalette.AmberGoldLight, fontSize = 12.sp)
                                            }
                                            TextButton(onClick = { shiftPendingDelete = entry }) {
                                                Text("Удалить", color = CorvettePalette.BadgeRed, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        CorvetteShiftStatusStrip(
                            statusTitle = if (monthEntries.isNotEmpty()) "Смена активна" else "Ожидание смены",
                            shiftScheduleText = "19:00 – 07:00",
                            dateText = headerDateFullLabel,
                            onClick = {
                                if (isBrigadierMode) {
                                    isQuickEntryOpen = true
                                } else {
                                    showFullShiftsScreen = true
                                }
                            }
                        )

                        CorvetteMonthlyProductionCard(
                            title = "Производство за месяц",
                            progressPercent = dashboard.monthPlanPercent,
                            planSubtitle = "План: ${String.format(Locale.US, "%.0f", dashboard.monthlyPlanHours)} н/ч",
                            doneValueText = String.format(Locale.US, "%.1f", dashboard.totalNormHours),
                            doneLabel = "Сделано (н/ч)",
                            remainingValueText = String.format(Locale.US, "%.1f", dashboard.remainingPlanHours),
                            remainingLabel = "До плана",
                            onClick = {
                                if (isBrigadierMode) {
                                    openPlanDialog()
                                }
                            }
                        )

                        val overPlanPercent = (dashboard.monthPlanPercent - 100).coerceAtLeast(0)
                        CorvetteResetupsAndBonusRow(
                            resetupsHours = totalResetupHoursMonth,
                            resetupsNormHours = 15.0,
                            bonusHeadlineText = "${dashboard.currentPacePercent}% темп",
                            bonusDeltaText = if (overPlanPercent > 0) {
                                "(+$overPlanPercent% к плану)"
                            } else {
                                "(План: ${dashboard.monthPlanPercent}%)"
                            },
                            onResetupsClick = { showFullShiftsScreen = true },
                            onBonusClick = {}
                        )

                        val recentEntries = remember(monthEntries) { monthEntries.take(4) }
                        val journalUiItems = remember(recentEntries, defaultDateLabel) {
                            recentEntries.map { entry ->
                                val isStoppage = isStoppagePartName(entry.itemsSummary)
                                val hasSetup = entry.totalSetupMin > 0.0 && entry.totalPieceMin <= 0.0
                                val accent = when {
                                    isStoppage || hasSetup -> CorvettePalette.AmberGold
                                    else -> CorvettePalette.ElectricBlueBright
                                }
                                val valueStr = if (hasSetup && !isStoppage) {
                                    "${String.format(Locale.US, "%.1f", entry.totalSetupMin / 60.0)} ч"
                                } else {
                                    "${String.format(Locale.US, "%.1f", entry.totalNormHours)} н/ч"
                                }
                                CorvetteJournalItemUi(
                                    timeOrDate = entry.dateLabel.ifBlank { defaultDateLabel },
                                    title = "${entry.linkNumber} зв • ${entry.itemsSummary}",
                                    valueText = valueStr,
                                    accentColor = accent,
                                    isCompletedCheck = entry.shiftPercent >= 100 && !isStoppage
                                )
                            }
                        }

                        CorvetteShiftJournalCard(
                            items = journalUiItems,
                            emptyText = if (!isBrigadierSignedIn) {
                                "Нажмите «Бригадир» справа вверху и введите PIN $BRIGADIER_PIN."
                            } else {
                                "Сменных записей за этот месяц пока нет."
                            },
                            onAllEventsClick = { showFullShiftsScreen = true },
                            onItemClick = { idx ->
                                recentEntries.getOrNull(idx)?.let { inspectedShiftEntry = it }
                            }
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    if (showBrigadierMonthlyReportDialog) {
        BrigadierMonthlyReportDialog(
            appTitle = if (appTitle.isBlank()) "DS300" else appTitle,
            monthTitle = currentMonthTitle,
            monthEntries = monthEntries,
            onDismiss = {
                showBrigadierMonthlyReportDialog = false
                selectedBottomTab = 0
            }
        )
    }

    if (showBrigadeChatDialog) {
        BrigadeChatDialog(
            theme = currentTheme,
            monthTitle = currentMonthTitle,
            comments = brigadeComments,
            isBrigadierMode = isBrigadierMode,
            defaultAuthor = if (isBrigadierMode) "Бригадир" else "Участник",
            onDismiss = {
                showBrigadeChatDialog = false
                selectedBottomTab = 0
            },
            onSendComment = { author, linkNum, text, parentId ->
                scope.launch {
                    if (FirebaseAuth.getInstance().currentUser == null) {
                        repository.ensureAnonymousSignIn()
                        authEpoch++
                    }
                    val res = repository.addBrigadeComment(
                        BrigadeComment(
                            monthKey = currentMonthKey,
                            parentId = parentId,
                            author = author,
                            linkNumber = linkNum,
                            text = text
                        )
                    )
                    if (res.isFailure) {
                        Toast.makeText(
                            context,
                            "Не удалось отправить: ${res.exceptionOrNull()?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(context, "Отправлено", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onToggleResolved = { comment ->
                scope.launch {
                    repository.toggleBrigadeCommentResolved(comment.id, !comment.resolved)
                }
            },
            onDeleteComment = { comment ->
                scope.launch {
                    repository.deleteBrigadeComment(comment.id)
                }
            }
        )
    }

    if (showOvertimeDialog) {
        OvertimeDialog(
            theme = currentTheme,
            currentMonthKey = currentMonthKey,
            currentMonthTitle = currentMonthTitle,
            defaultDateLabel = defaultDateLabel,
            showBackToBonus = returnToBonusOnOvertimeClose,
            onBackToBonus = {
                showOvertimeDialog = false
                returnToBonusOnOvertimeClose = false
                showBonusCalcDialog = true
            },
            onDismiss = {
                val shouldReopenBonus = returnToBonusOnOvertimeClose
                showOvertimeDialog = false
                returnToBonusOnOvertimeClose = false
                if (shouldReopenBonus) {
                    showBonusCalcDialog = true
                }
            }
        )
    }

    if (showBonusCalcDialog) {
        val overPlanPercent = (dashboard.monthPlanPercent - 100).coerceAtLeast(0)
        BonusCalculatorDialog(
            theme = currentTheme,
            currentMonthKey = currentMonthKey,
            currentMonthTitle = currentMonthTitle,
            monthPlanPercent = dashboard.monthPlanPercent,
            overPlanPercent = overPlanPercent,
            onOpenOvertime = {
                returnToBonusOnOvertimeClose = true
                showOvertimeDialog = true
            },
            onDismiss = {
                returnToBonusOnOvertimeClose = false
                showBonusCalcDialog = false
                selectedBottomTab = 0
            }
        )
    }

    if (showCatalogViewerDialog) {
        PartsCatalogDialog(
            theme = currentTheme,
            parts = savedParts,
            canEdit = isBrigadierMode,
            onDismiss = { showCatalogViewerDialog = false },
            onAddPart = { showNewPartDialog = true },
            onEditPart = { part -> partBeingEdited = part },
            onDeletePart = { part -> partPendingDelete = part }
        )
    }

    inspectedShiftEntry?.let { entry ->
        val repairMin = extractRepairMinutesFromEntry(entry)
        val downtimeMin = extractDowntimeMinutesFromEntry(entry)
        AlertDialog(
            onDismissRequest = { inspectedShiftEntry = null },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text(
                    text = "${entry.linkNumber} звено • ${entry.dateLabel.ifBlank { defaultDateLabel }}",
                    color = CorvettePalette.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Продолжительность смены: ${formatNumberSmart(entry.shiftHours)} ч",
                        color = CorvettePalette.TextSecondary
                    )
                    Text(
                        text = "Выработка: ${String.format(Locale.US, "%.1f", entry.totalNormHours)} н/ч (${entry.shiftPercent}%)",
                        color = CorvettePalette.EmeraldGreen,
                        fontWeight = FontWeight.Bold
                    )
                    if (repairMin > 0.0) {
                        Text(
                            text = "Ремонт: ${formatHoursMinutes(repairMin)}",
                            color = CorvettePalette.AmberGold
                        )
                    }
                    if (downtimeMin > 0.0) {
                        Text(
                            text = "Простой: ${formatHoursMinutes(downtimeMin)}",
                            color = CorvettePalette.AmberGold
                        )
                    }
                    HorizontalDivider(color = CorvettePalette.BorderSubtle)
                    Text(
                        text = entry.itemsSummary,
                        color = CorvettePalette.TextPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedShiftEntry = null }) {
                    Text("Закрыть", color = CorvettePalette.ElectricBlueBright, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    availableUpdate?.let { info ->
        UpdateAvailableDialog(
            updateInfo = info,
            onDismiss = { availableUpdate = null },
            onDownload = {
                availableUpdate = null
                appUpdater.startApkDownloadAndInstall(context, info)
            }
        )
    }

    if (showPublishUpdateDialog && isBrigadierMode) {
        BrigadierPublishUpdateDialog(
            currentInfo = latestConfigInfo,
            onDismiss = { showPublishUpdateDialog = false },
            onSave = { newInfo ->
                scope.launch {
                    val res = appUpdater.publishUpdateInfo(newInfo)
                    if (res.isSuccess) {
                        latestConfigInfo = newInfo
                        showPublishUpdateDialog = false
                        Toast.makeText(context, "Обновление ${newInfo.latestVersionName} опубликовано", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Ошибка: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showDowntimeDialog && isBrigadierMode) {
        StoppageTimeDialog(
            theme = currentTheme,
            title = "Простой оборудования",
            initialLink = selectedLink,
            initialDate = entryDateInput.ifBlank { defaultDateLabel },
            onDismiss = { showDowntimeDialog = false },
            onAddToCurrentShift = { linkNum, dateStr, hrs, mins, note ->
                selectedLink = linkNum
                entryDateInput = dateStr.ifBlank { defaultDateLabel }
                val totalMin = (hrs * 60 + mins).toDouble()
                val durLabel = formatHoursMinutes(totalMin)
                val baseLabel = if (note.isBlank()) DOWNTIME_ITEM_NAME else "$DOWNTIME_ITEM_NAME ($note)"
                val pseudoPart = PartEntity(
                    id = "downtime_${System.currentTimeMillis()}",
                    name = baseLabel,
                    pieceTimeMin = totalMin,
                    setupTimeMin = 0.0
                )
                addRowToDraft(ReportRow(part = pseudoPart, pieceCount = 1.0, setupCount = 0.0))
                showDowntimeDialog = false
                Toast.makeText(context, "Простой ($durLabel) добавлен в смену", Toast.LENGTH_SHORT).show()
            },
            onSaveImmediately = null
        )
    }

    if (showRepairDialog && isBrigadierMode) {
        StoppageTimeDialog(
            theme = currentTheme,
            title = "Ремонт оборудования",
            initialLink = selectedLink,
            initialDate = entryDateInput.ifBlank { defaultDateLabel },
            onDismiss = { showRepairDialog = false },
            onAddToCurrentShift = { linkNum, dateStr, hrs, mins, note ->
                selectedLink = linkNum
                entryDateInput = dateStr.ifBlank { defaultDateLabel }
                val totalMin = (hrs * 60 + mins).toDouble()
                val durLabel = formatHoursMinutes(totalMin)
                val baseLabel = if (note.isBlank()) REPAIR_ITEM_NAME else "$REPAIR_ITEM_NAME ($note)"
                val pseudoPart = PartEntity(
                    id = "repair_${System.currentTimeMillis()}",
                    name = baseLabel,
                    pieceTimeMin = totalMin,
                    setupTimeMin = 0.0
                )
                addRowToDraft(ReportRow(part = pseudoPart, pieceCount = 1.0, setupCount = 0.0))
                showRepairDialog = false
                Toast.makeText(context, "Ремонт ($durLabel) добавлен в смену", Toast.LENGTH_SHORT).show()
            },
            onSaveImmediately = { linkNum, dateStr, hrs, mins, note ->
                val cleanDate = dateStr.ifBlank { defaultDateLabel }
                entryDateInput = cleanDate
                val totalMin = (hrs * 60 + mins).toDouble()
                val durLabel = formatHoursMinutes(totalMin)
                val baseLabel = if (note.isBlank()) REPAIR_ITEM_NAME else "$REPAIR_ITEM_NAME ($note)"
                val shiftHrs = (linkHoursInputs[linkNum] ?: DEFAULT_SHIFT_HOURS_STR)
                    .replace(',', '.').toDoubleOrNull() ?: 11.25
                val record = ShiftItemRecord(
                    partName = baseLabel,
                    pieceTimeMin = totalMin,
                    setupTimeMin = 0.0,
                    pieceCount = 1.0,
                    setupCount = 0.0
                )
                val entry = ShiftEntry(
                    monthKey = currentMonthKey,
                    dateLabel = cleanDate,
                    linkNumber = linkNum,
                    shiftHours = shiftHrs,
                    itemsSummary = buildShiftSummaryText(listOf(record)),
                    items = listOf(record),
                    totalPieceMin = totalMin,
                    totalSetupMin = 0.0
                )
                scope.launch {
                    val result = repository.addShiftEntry(entry)
                    if (result.isSuccess) {
                        showRepairDialog = false
                        isQuickEntryOpen = false
                        Toast.makeText(context, "Ремонт ($linkNum звено, $cleanDate • $durLabel) записан!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Ошибка записи ремонта: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showEditTitleDialog && isBrigadierMode) {
        AlertDialog(
            onDismissRequest = { showEditTitleDialog = false },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Название экрана", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Заголовок") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                    onClick = {
                        scope.launch {
                            val result = repository.setAppTitle(titleDraft)
                            if (result.isSuccess) {
                                showEditTitleDialog = false
                                Toast.makeText(context, "Заголовок обновлён!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditTitleDialog = false }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    draftRowBeingEdited?.let { (rowIndex, row) ->
        var piecesText by remember(row) { mutableStateOf("") }
        var setupsText by remember(row) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { draftRowBeingEdited = null },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Изменить количество", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = row.part.name,
                        color = CorvettePalette.ElectricBlueBright,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = piecesText,
                        onValueChange = { piecesText = sanitizeDecimalInput(it) },
                        label = { Text("Количество деталей (шт)") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = setupsText,
                        onValueChange = { setupsText = sanitizeDecimalInput(it) },
                        label = { Text("Количество наладок") },
                        placeholder = { Text("0") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val p = parseDecimalInput(piecesText)
                val s = parseDecimalInput(setupsText)
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                    enabled = p > 0.0 || s > 0.0,
                    onClick = {
                        currentShiftRows = currentShiftRows.toMutableList().apply {
                            set(rowIndex, row.copy(pieceCount = p, setupCount = s))
                        }
                        draftRowBeingEdited = null
                    }
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { draftRowBeingEdited = null }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    draftStoppageBeingEdited?.let { (rowIndex, row) ->
        val initialTotalMin = (row.part.pieceTimeMin * row.pieceCount.coerceAtLeast(1.0)).roundToInt()
        val isRepair = isRepairPartName(row.part.name)
        val basePrefix = if (isRepair) REPAIR_ITEM_NAME else DOWNTIME_ITEM_NAME
        val initialNote = row.part.name
            .removePrefix(basePrefix)
            .trim()
            .removePrefix("(")
            .removeSuffix(")")
            .trim()

        var hoursText by remember(row) { mutableStateOf((initialTotalMin / 60).toString()) }
        var minutesText by remember(row) { mutableStateOf((initialTotalMin % 60).toString()) }
        var noteText by remember(row) { mutableStateOf(initialNote) }

        val hVal = hoursText.filter { it.isDigit() }.toIntOrNull() ?: 0
        val mVal = minutesText.filter { it.isDigit() }.toIntOrNull() ?: 0
        val newTotalMin = (hVal * 60 + mVal).toDouble()

        AlertDialog(
            onDismissRequest = { draftStoppageBeingEdited = null },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text(
                    text = if (isRepair) "Изменить ремонт" else "Изменить простой",
                    color = CorvettePalette.AmberGoldLight,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { hoursText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Часы") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minutesText,
                            onValueChange = { minutesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Минуты") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Причина / комментарий") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                    enabled = newTotalMin > 0.0,
                    onClick = {
                        val cleanNote = noteText.trim()
                        val newName = if (cleanNote.isEmpty()) basePrefix else "$basePrefix ($cleanNote)"
                        currentShiftRows = currentShiftRows.toMutableList().apply {
                            set(
                                rowIndex,
                                row.copy(
                                    part = row.part.copy(name = newName, pieceTimeMin = newTotalMin),
                                    pieceCount = 1.0,
                                    setupCount = 0.0
                                )
                            )
                        }
                        draftStoppageBeingEdited = null
                    }
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { draftStoppageBeingEdited = null }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    shiftBeingEdited?.let { entry ->
        EditShiftEntryDialog(
            theme = currentTheme,
            entry = entry,
            savedParts = savedParts,
            onDismiss = { shiftBeingEdited = null },
            onSave = { updatedEntry ->
                scope.launch {
                    val result = repository.updateShiftEntry(updatedEntry)
                    if (result.isSuccess) {
                        shiftBeingEdited = null
                        Toast.makeText(context, "Смена обновлена!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showPlanDialog && isBrigadierMode) {
        AlertDialog(
            onDismissRequest = { showPlanDialog = false },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("План бригады на месяц", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Укажите плановый фонд нормо-часов на $currentMonthTitle:",
                        color = CorvettePalette.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = planHoursDraft,
                        onValueChange = { planHoursDraft = it },
                        label = { Text("План в нормо-часах") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { planHoursDraft = "675.0" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("60 см (675 ч)", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { planHoursDraft = "720.0" },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("64 см (720 ч)", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                    onClick = {
                        val valHours = planHoursDraft.replace(',', '.').toDoubleOrNull()
                        if (valHours != null && valHours > 0.0) {
                            scope.launch {
                                val result = repository.setMonthlyPlanHours(currentMonthKey, valHours)
                                if (result.isSuccess) {
                                    showPlanDialog = false
                                    Toast.makeText(context, "План месяца обновлён: $valHours н/ч", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                ) {
                    Text("Сохранить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlanDialog = false }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSigningIn) showPinDialog = false },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Вход для бригадира", color = CorvettePalette.AmberGoldLight, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Введите PIN-код бригадира:",
                        color = CorvettePalette.TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            pinInput = it
                            pinError = false
                        },
                        enabled = !isSigningIn,
                        label = { Text("PIN-код") },
                        isError = pinError,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinError) {
                        Text("Неверный PIN-код или ошибка входа", color = CorvettePalette.BadgeRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.AmberGold),
                    enabled = !isSigningIn,
                    onClick = {
                        if (pinInput == BRIGADIER_PIN) {
                            isSigningIn = true
                            scope.launch {
                                val result = repository.signInBrigadier(BRIGADIER_EMAIL, BRIGADIER_PASSWORD)
                                isSigningIn = false
                                if (result.isSuccess) {
                                    authEpoch++
                                    isBrigadierSignedIn = true
                                    isBrigadierMode = true
                                    showPinDialog = false
                                    Toast.makeText(context, "Режим бригадира активен", Toast.LENGTH_SHORT).show()
                                } else {
                                    pinError = true
                                    Toast.makeText(
                                        context,
                                        "Ошибка входа Firebase: ${result.exceptionOrNull()?.localizedMessage}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        } else {
                            pinError = true
                        }
                    }
                ) {
                    Text(if (isSigningIn) "Вход..." else "Войти", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSigningIn,
                    onClick = { showPinDialog = false }
                ) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    shiftPendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { shiftPendingDelete = null },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Удалить смену?", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Удалить запись (${entry.linkNumber} звено) за ${entry.dateLabel} (${entry.itemsSummary})?",
                    color = CorvettePalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.BadgeRed),
                    onClick = {
                        scope.launch {
                            val result = repository.deleteShiftEntry(entry.id)
                            if (result.isSuccess) {
                                shiftPendingDelete = null
                            } else {
                                Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text("Удалить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { shiftPendingDelete = null }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    if (showClearMonthConfirm && isBrigadierMode) {
        AlertDialog(
            onDismissRequest = { showClearMonthConfirm = false },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Закрыть и очистить месяц?", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Все ${monthEntries.size} записей смен за $currentMonthTitle будут удалены. База деталей сохранится.",
                    color = CorvettePalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.BadgeRed),
                    onClick = {
                        scope.launch {
                            val result = repository.clearMonthEntries(monthEntries)
                            if (result.isSuccess) {
                                showClearMonthConfirm = false
                            } else {
                                Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text("Очистить месяц", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMonthConfirm = false }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    partPendingDelete?.let { partToDelete ->
        AlertDialog(
            onDismissRequest = { partPendingDelete = null },
            containerColor = CorvettePalette.CardBg,
            title = {
                Text("Удалить деталь из базы?", color = CorvettePalette.TextPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Деталь «${partToDelete.name}» будет удалена из общей базы.",
                    color = CorvettePalette.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.BadgeRed),
                    onClick = {
                        scope.launch {
                            val result = repository.deletePart(partToDelete.id)
                            if (result.isSuccess) {
                                partPendingDelete = null
                            } else {
                                Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                ) {
                    Text("Удалить", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { partPendingDelete = null }) {
                    Text("Отмена", color = CorvettePalette.TextSecondary)
                }
            }
        )
    }

    if (showNewPartDialog && isBrigadierMode) {
        PartEditorDialog(
            initialPart = null,
            onDismiss = { showNewPartDialog = false },
            onConfirm = { name, pieceMin, setupMin ->
                scope.launch {
                    val result = repository.addPart(name, pieceMin, setupMin)
                    if (result.isSuccess) {
                        showNewPartDialog = false
                    } else {
                        Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    partBeingEdited?.let { editingPart ->
        PartEditorDialog(
            initialPart = editingPart,
            onDismiss = { partBeingEdited = null },
            onConfirm = { name, pieceMin, setupMin ->
                val updatedPart = editingPart.copy(
                    name = name,
                    pieceTimeMin = pieceMin,
                    setupTimeMin = setupMin
                )
                scope.launch {
                    val result = repository.updatePart(updatedPart)
                    if (result.isSuccess) {
                        currentShiftRows = currentShiftRows.map { row ->
                            if (row.part.id == updatedPart.id) row.copy(part = updatedPart) else row
                        }
                        partBeingEdited = null
                    } else {
                        Toast.makeText(context, "Ошибка: ${result.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    if (showPickPartDialog && isBrigadierMode) {
        PickPartForReportDialog(
            parts = savedParts,
            canManageBase = isBrigadierMode,
            onDismiss = { showPickPartDialog = false },
            onEditInBase = { part -> partBeingEdited = part },
            onDeleteFromBase = { part -> partPendingDelete = part },
            onAddRow = { part, pieces, setups ->
                addRowToDraft(
                    ReportRow(
                        part = part,
                        pieceCount = pieces,
                        setupCount = setups
                    )
                )
                showPickPartDialog = false
                Toast.makeText(
                    context,
                    "Добавлено в смену: ${part.name} (шт: ${formatNumberSmart(pieces)}, нал: ${formatNumberSmart(setups)})",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

private data class BrigadierPartBreakdown(
    val partName: String,
    val pieces: Double,
    val setups: Double,
    val total: Double
)

private data class BrigadierMonthlyReportStats(
    val totalPieces: Double,
    val totalSetups: Double,
    val totalCombined: Double,
    val totalNormHours: Double,
    val repairMinutes: Double,
    val downtimeMinutes: Double,
    val perPartList: List<BrigadierPartBreakdown>
)

private fun calculateBrigadierMonthlyReportStats(entries: List<ShiftEntry>): BrigadierMonthlyReportStats {
    var totalPieces = 0.0
    var totalSetups = 0.0
    var repairMinutes = 0.0
    var downtimeMinutes = 0.0

    val piecesByPart = linkedMapOf<String, Double>()
    val setupsByPart = linkedMapOf<String, Double>()

    for (entry in entries) {
        repairMinutes += extractRepairMinutesFromEntry(entry)
        downtimeMinutes += extractDowntimeMinutesFromEntry(entry)

        if (entry.items.isNotEmpty()) {
            for (item in entry.items) {
                if (isStoppagePartName(item.partName)) continue
                val cleanName = item.partName.trim().ifEmpty { "Без названия" }
                if (item.pieceCount > 0.0) {
                    totalPieces += item.pieceCount
                    piecesByPart[cleanName] = (piecesByPart[cleanName] ?: 0.0) + item.pieceCount
                }
                if (item.setupCount > 0.0) {
                    totalSetups += item.setupCount
                    setupsByPart[cleanName] = (setupsByPart[cleanName] ?: 0.0) + item.setupCount
                }
            }
        } else if (entry.itemsSummary.isNotBlank()) {
            for (chunk in entry.itemsSummary.split(";")) {
                val trimmed = chunk.trim()
                if (trimmed.isEmpty() || isStoppagePartName(trimmed)) continue
                val openIdx = trimmed.lastIndexOf('(')
                val name = if (openIdx > 0) trimmed.substring(0, openIdx).trim() else trimmed
                val inside = if (openIdx > 0 && trimmed.endsWith(")")) {
                    trimmed.substring(openIdx + 1, trimmed.length - 1)
                } else ""
                val pVal = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*шт""").find(inside)
                    ?.groupValues?.get(1)?.let { parseDecimalInput(it) } ?: 0.0
                val sVal = Regex("""([0-9]+(?:[.,][0-9]+)?)\s*нал""").find(inside)
                    ?.groupValues?.get(1)?.let { parseDecimalInput(it) } ?: 0.0
                if (pVal > 0.0) {
                    totalPieces += pVal
                    piecesByPart[name] = (piecesByPart[name] ?: 0.0) + pVal
                }
                if (sVal > 0.0) {
                    totalSetups += sVal
                    setupsByPart[name] = (setupsByPart[name] ?: 0.0) + sVal
                }
            }
        }
    }

    val allNames = (piecesByPart.keys + setupsByPart.keys).distinct()
    val perPartList = allNames.map { partName ->
        val p = piecesByPart[partName] ?: 0.0
        val s = setupsByPart[partName] ?: 0.0
        BrigadierPartBreakdown(
            partName = partName,
            pieces = p,
            setups = s,
            total = p + s
        )
    }.sortedByDescending { it.total }

    return BrigadierMonthlyReportStats(
        totalPieces = totalPieces,
        totalSetups = totalSetups,
        totalCombined = totalPieces + totalSetups,
        totalNormHours = entries.sumOf { it.totalNormHours },
        repairMinutes = repairMinutes,
        downtimeMinutes = downtimeMinutes,
        perPartList = perPartList
    )
}

private fun buildBrigadierMonthlyReportText(
    appTitle: String,
    monthTitle: String,
    shiftsCount: Int,
    stats: BrigadierMonthlyReportStats
): String {
    return buildString {
        appendLine("$appTitle — $monthTitle")
        appendLine("Смен: $shiftsCount | Выработка: ${String.format(Locale.US, "%.1f", stats.totalNormHours)} н/ч")
        appendLine("────────────────────────────")
        appendLine("Детали:   ${formatNumberSmart(stats.totalPieces)} шт")
        appendLine("Наладки:  ${formatNumberSmart(stats.totalSetups)}")
        appendLine("ИТОГО:    ${formatNumberSmart(stats.totalCombined)}")
        appendLine("Ремонт:   ${formatHoursMinutes(stats.repairMinutes)}")
        if (stats.downtimeMinutes > 0.0) {
            appendLine("Простой:  ${formatHoursMinutes(stats.downtimeMinutes)}")
        }
        if (stats.perPartList.isNotEmpty()) {
            appendLine("────────────────────────────")
            appendLine("По позициям (шт / нал / всего):")
            stats.perPartList.forEachIndexed { idx, row ->
                appendLine(
                    "${idx + 1}. ${row.partName} — ${formatNumberSmart(row.pieces)} / ${formatNumberSmart(row.setups)} = ${formatNumberSmart(row.total)}"
                )
            }
        }
    }.trimEnd()
}

@Composable
private fun BrigadierMonthlyReportDialog(
    appTitle: String,
    monthTitle: String,
    monthEntries: List<ShiftEntry>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val stats = remember(monthEntries) { calculateBrigadierMonthlyReportStats(monthEntries) }
    val reportText = remember(appTitle, monthTitle, monthEntries.size, stats) {
        buildBrigadierMonthlyReportText(appTitle, monthTitle, monthEntries.size, stats)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CorvettePalette.CardBg,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Отчёт за месяц",
                    color = CorvettePalette.TextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp
                )
                Text(
                    text = "$monthTitle • ${monthEntries.size} смен • ${String.format(Locale.US, "%.1f", stats.totalNormHours)} н/ч",
                    color = CorvettePalette.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportMetricTile(
                        title = "Детали",
                        value = "${formatNumberSmart(stats.totalPieces)} шт",
                        valueColor = CorvettePalette.ElectricBlueBright,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricTile(
                        title = "Наладки",
                        value = formatNumberSmart(stats.totalSetups),
                        valueColor = CorvettePalette.AmberGoldLight,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportMetricTile(
                        title = "Всего (шт + нал)",
                        value = formatNumberSmart(stats.totalCombined),
                        valueColor = CorvettePalette.AmberGold,
                        highlightBorder = true,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricTile(
                        title = "Время ремонта",
                        value = formatHoursMinutes(stats.repairMinutes),
                        valueColor = CorvettePalette.AmberGoldLight,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (stats.perPartList.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "По деталям (${stats.perPartList.size})",
                            color = CorvettePalette.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "шт  ·  нал  ·  итого",
                            color = CorvettePalette.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stats.perPartList.forEachIndexed { index, partRow ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = CorvettePalette.DeepBgBottom,
                                border = BorderStroke(1.dp, CorvettePalette.BorderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}. ${partRow.partName}",
                                        color = CorvettePalette.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${formatNumberSmart(partRow.pieces)} шт",
                                            color = CorvettePalette.ElectricBlueBright,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            text = "${formatNumberSmart(partRow.setups)} нал",
                                            color = CorvettePalette.AmberGoldLight,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = CorvettePalette.AmberCardBg
                                        ) {
                                            Text(
                                                text = "= ${formatNumberSmart(partRow.total)}",
                                                color = CorvettePalette.AmberGold,
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = CorvettePalette.ElectricBlueBright),
                onClick = {
                    clipboardManager.setText(AnnotatedString(reportText))
                    Toast.makeText(context, "Отчёт скопирован", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("Копировать", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = CorvettePalette.TextSecondary)
            }
        }
    )
}

@Composable
private fun ReportMetricTile(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlightBorder) CorvettePalette.AmberCardBg else CorvettePalette.DeepBgBottom,
        border = BorderStroke(
            width = if (highlightBorder) 1.5.dp else 1.dp,
            color = if (highlightBorder) CorvettePalette.AmberGold else CorvettePalette.BorderSubtle
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = CorvettePalette.TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = valueColor,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}