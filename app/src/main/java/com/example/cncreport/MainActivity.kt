package com.example.cncreport

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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

private enum class DashboardNavTab(val index: Int, val label: String) {
    HOME(0, "Главная"),
    BASE(1, "База"),
    SHIFTS(2, "Смены"),
    BONUS(3, "Премия"),
    OVERTIME(4, "Подраб."),
    SETTINGS(5, "Настройки")
}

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

private fun formatMonthTitleFromKey(monthKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey)
        if (parsed != null) {
            SimpleDateFormat("LLLL yyyy", Locale("ru")).format(parsed)
                .replaceFirstChar { it.uppercase() }
        } else {
            monthKey
        }
    } catch (_: Exception) {
        monthKey
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialTheme = AppThemePreset.load(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = if (initialTheme.isLight) {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            },
            navigationBarStyle = if (initialTheme.isLight) {
                SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            }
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

    val appTitle by remember(authEpoch) {
        repository.observeAppTitle("DS 300")
    }.collectAsState(initial = "DS 300")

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

    val totalRepairMinutesMonth = remember(monthEntries) {
        monthEntries.sumOf { extractRepairMinutesFromEntry(it) }
    }
    val totalDowntimeMinutesMonth = remember(monthEntries) {
        monthEntries.sumOf { extractDowntimeMinutesFromEntry(it) }
    }
    val totalStoppageMinutesMonth = remember(monthEntries) {
        monthEntries.sumOf { extractStoppageMinutesFromEntry(it) }
    }

    var showWelcomeOrb by rememberSaveable { mutableStateOf(true) }
    var selectedNavTab by rememberSaveable { mutableIntStateOf(DashboardNavTab.HOME.index) }

    var isBrigadierMode by rememberSaveable { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }

    var showEditTitleDialog by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }

    var brigadierTab by rememberSaveable { mutableIntStateOf(0) }
    var linkFilter by rememberSaveable { mutableStateOf<Int?>(null) }
    var dateFilter by rememberSaveable { mutableStateOf("") }
    var showFilterBar by rememberSaveable { mutableStateOf(false) }
    var sortDescending by rememberSaveable { mutableStateOf(true) }
    var showAllHistory by rememberSaveable { mutableStateOf(false) }
    var showStoppageBreakdown by rememberSaveable { mutableStateOf(false) }
    var inspectedLinkStats by remember { mutableStateOf<Int?>(null) }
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

    AnimatedContent(
        targetState = showWelcomeOrb,
        transitionSpec = {
            (fadeIn(animationSpec = tween(550)) + scaleIn(initialScale = 0.94f, animationSpec = tween(550)))
                .togetherWith(fadeOut(animationSpec = tween(400)) + scaleOut(targetScale = 1.06f, animationSpec = tween(400)))
        },
        label = "welcome_transition"
    ) { isOrbScreen ->
        if (isOrbScreen) {
            GlowingPlanOrbScreen(
                theme = currentTheme,
                appTitle = appTitle,
                monthTitle = currentMonthTitle,
                planPercent = dashboard.monthPlanPercent,
                normHours = dashboard.totalNormHours,
                planHours = dashboard.monthlyPlanHours,
                onOrbClick = {
                    linkFilter = null
                    selectedNavTab = DashboardNavTab.HOME.index
                    showWelcomeOrb = false
                }
            )
        } else {
            val activeTab = DashboardNavTab.entries.firstOrNull { it.index == selectedNavTab } ?: DashboardNavTab.HOME
            val headerTitle = appTitle.ifBlank { "DS 300" }
            val bottomNavTabs = listOf(
                DashboardNavTab.HOME,
                DashboardNavTab.BASE,
                DashboardNavTab.SHIFTS,
                DashboardNavTab.BONUS,
                DashboardNavTab.OVERTIME
            )

            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    TopAppBar(
                        modifier = Modifier.fillMaxWidth(),
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = headerTitle,
                                    color = currentTheme.mintAccent,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { showWelcomeOrb = true }
                                )
                                if (isBrigadierMode) {
                                    Spacer(Modifier.width(6.dp))
                                    IconButton(
                                        onClick = {
                                            titleDraft = headerTitle
                                            showEditTitleDialog = true
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Изменить название",
                                            tint = currentTheme.peachAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = currentTheme.topBarBg
                        ),
                        actions = {
                            Box(
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    onClick = { showBrigadeChatDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (showBrigadeChatDialog) {
                                        currentTheme.mintTintBg
                                    } else {
                                        currentTheme.cardSurface
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (showBrigadeChatDialog || openCommentsCount > 0) {
                                            currentTheme.peachAccent
                                        } else {
                                            currentTheme.dividerColor
                                        }
                                    ),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .width(48.dp)
                                        .height(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Chat,
                                            contentDescription = "Комментарии бригады",
                                            tint = when {
                                                showBrigadeChatDialog -> currentTheme.mintAccent
                                                openCommentsCount > 0 -> currentTheme.peachAccent
                                                else -> currentTheme.textSecondary
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }
                                if (openCommentsCount > 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = currentTheme.peachAccent,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 1.dp, end = 4.dp)
                                    ) {
                                        Text(
                                            text = if (openCommentsCount > 9) "9+" else openCommentsCount.toString(),
                                            color = currentTheme.topBarBg,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { selectedNavTab = DashboardNavTab.SETTINGS.index },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Настройки",
                                    tint = if (activeTab == DashboardNavTab.SETTINGS) {
                                        currentTheme.mintAccent
                                    } else {
                                        currentTheme.textSecondary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Surface(
                                onClick = {
                                    if (isBrigadierMode) {
                                        repository.signOut()
                                        scope.launch {
                                            repository.ensureAnonymousSignIn()
                                            authEpoch++
                                        }
                                        isBrigadierSignedIn = false
                                        isBrigadierMode = false
                                        brigadierTab = 0
                                        currentShiftRows = emptyList()
                                        Toast.makeText(context, "Выход из режима бригадира", Toast.LENGTH_SHORT).show()
                                    } else {
                                        pinInput = ""
                                        pinError = false
                                        showPinDialog = true
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isBrigadierMode) currentTheme.mintTintBg else currentTheme.cardSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isBrigadierMode) currentTheme.mintAccent else currentTheme.mintBorder
                                ),
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isBrigadierMode) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = "Доступ",
                                        tint = if (isBrigadierMode) currentTheme.mintAccent else currentTheme.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = currentTheme.topBarBg,
                        tonalElevation = 0.dp
                    ) {
                        bottomNavTabs.forEach { tab ->
                            val selected = activeTab == tab ||
                                    (tab == DashboardNavTab.BONUS && showBonusCalcDialog) ||
                                    (tab == DashboardNavTab.OVERTIME && showOvertimeDialog)
                            val icon = when (tab) {
                                DashboardNavTab.HOME -> Icons.Default.Home
                                DashboardNavTab.BASE -> Icons.Default.Inventory2
                                DashboardNavTab.SHIFTS -> Icons.Default.ListAlt
                                DashboardNavTab.BONUS -> Icons.Default.Calculate
                                DashboardNavTab.OVERTIME -> Icons.Default.MoreTime
                                DashboardNavTab.SETTINGS -> Icons.Default.Settings
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    when (tab) {
                                        DashboardNavTab.HOME -> {
                                            selectedNavTab = DashboardNavTab.HOME.index
                                            brigadierTab = 0
                                        }
                                        DashboardNavTab.BASE -> {
                                            selectedNavTab = DashboardNavTab.BASE.index
                                            showCatalogViewerDialog = true
                                        }
                                        DashboardNavTab.SHIFTS -> {
                                            selectedNavTab = DashboardNavTab.SHIFTS.index
                                            if (isBrigadierMode) {
                                                brigadierTab = 0
                                            }
                                        }
                                        DashboardNavTab.BONUS -> {
                                            showBonusCalcDialog = true
                                        }
                                        DashboardNavTab.OVERTIME -> {
                                            returnToBonusOnOvertimeClose = false
                                            showOvertimeDialog = true
                                        }
                                        DashboardNavTab.SETTINGS -> {
                                            selectedNavTab = DashboardNavTab.SETTINGS.index
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = currentTheme.mintAccent,
                                    selectedTextColor = currentTheme.mintAccent,
                                    unselectedIconColor = currentTheme.textSecondary,
                                    unselectedTextColor = currentTheme.textSecondary,
                                    indicatorColor = currentTheme.mintTintBg
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                val mainScrollState = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(currentTheme.backgroundGradient)
                        .padding(padding)
                        .verticalScroll(mainScrollState)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeTab == DashboardNavTab.SETTINGS) {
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
                    } else {
                        if (activeTab == DashboardNavTab.HOME) {
                            MonthlyPlanDashboardCard(
                                theme = currentTheme,
                                monthTitle = currentMonthTitle,
                                monthPlanPercent = dashboard.monthPlanPercent,
                                currentPacePercent = dashboard.currentPacePercent,
                                totalShifts = dashboard.totalShifts,
                                repairMinutes = totalRepairMinutesMonth,
                                downtimeMinutes = totalDowntimeMinutesMonth,
                                totalNormHours = dashboard.totalNormHours,
                                monthlyPlanHours = dashboard.monthlyPlanHours,
                                remainingPlanHours = dashboard.remainingPlanHours,
                                isBrigadierMode = isBrigadierMode,
                                onEditPlan = { openPlanDialog() }
                            )

                            LinksMonthlySummaryRow(
                                theme = currentTheme,
                                monthEntries = monthEntries,
                                selectedLink = linkFilter,
                                onLinkClick = { linkNum ->
                                    linkFilter = if (linkFilter == linkNum) null else linkNum
                                    inspectedLinkStats = linkNum
                                }
                            )

                            StoppageSummaryRow(
                                theme = currentTheme,
                                repairMinutes = totalRepairMinutesMonth,
                                downtimeMinutes = totalDowntimeMinutesMonth,
                                totalMinutes = totalStoppageMinutesMonth,
                                monthEntries = monthEntries,
                                expanded = showStoppageBreakdown,
                                onToggleExpand = { showStoppageBreakdown = !showStoppageBreakdown }
                            )
                        }

                        if (isBrigadierMode) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    onClick = { brigadierTab = 0 },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (brigadierTab == 0) currentTheme.mintAccent else currentTheme.cardSurface,
                                    border = BorderStroke(1.dp, currentTheme.dividerColor)
                                ) {
                                    Text(
                                        text = "Смены (${monthEntries.size})",
                                        color = if (brigadierTab == 0) currentTheme.topBarBg else currentTheme.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        if (entryDateInput.isBlank()) entryDateInput = defaultDateLabel
                                        brigadierTab = 1
                                    },
                                    modifier = Modifier.weight(1.15f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (brigadierTab == 1) currentTheme.mintAccent else currentTheme.cardSurface,
                                    border = BorderStroke(1.dp, currentTheme.dividerColor)
                                ) {
                                    Text(
                                        text = "+ Смена (${currentShiftRows.size})",
                                        color = if (brigadierTab == 1) currentTheme.topBarBg else currentTheme.textPrimary,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    )
                                }
                                Surface(
                                    onClick = { showBrigadierMonthlyReportDialog = true },
                                    modifier = Modifier.weight(0.95f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = currentTheme.peachTintBg,
                                    border = BorderStroke(1.dp, currentTheme.peachAccent)
                                ) {
                                    Text(
                                        text = "Отчёт",
                                        color = currentTheme.peachAccent,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                    )
                                }
                            }
                        }

                        if (isBrigadierMode && brigadierTab == 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StyledOutlineButton(
                                    text = "База деталей (${savedParts.size})",
                                    icon = Icons.Default.Add,
                                    accentColor = currentTheme.mintAccent,
                                    borderColor = currentTheme.dividerColor,
                                    containerColor = currentTheme.mintTintBg,
                                    onClick = { showPickPartDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                                StyledOutlineButton(
                                    text = "Новая деталь",
                                    icon = Icons.Default.Add,
                                    accentColor = currentTheme.peachAccent,
                                    borderColor = currentTheme.dividerColor,
                                    containerColor = currentTheme.peachTintBg,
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
                                    accentColor = currentTheme.peachAccent,
                                    borderColor = currentTheme.dividerColor,
                                    containerColor = currentTheme.cardSurface,
                                    onClick = {
                                        if (entryDateInput.isBlank()) entryDateInput = defaultDateLabel
                                        showRepairDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                StyledOutlineButton(
                                    text = "+ Простой (ч/м)",
                                    icon = Icons.Default.Build,
                                    accentColor = currentTheme.peachAccent,
                                    borderColor = currentTheme.dividerColor,
                                    containerColor = currentTheme.cardSurface,
                                    onClick = {
                                        if (entryDateInput.isBlank()) entryDateInput = defaultDateLabel
                                        showDowntimeDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = currentTheme.cardSurface,
                                border = BorderStroke(1.dp, currentTheme.dividerColor)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Звено и часы смены ($selectedLink звено):",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = currentTheme.textSecondary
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
                                    shape = RoundedCornerShape(14.dp),
                                    color = currentTheme.cardSurface,
                                    border = BorderStroke(1.dp, currentTheme.dividerColor)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Добавьте детали, ремонт или простой, затем нажмите «Записать смену»",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = currentTheme.textSecondary,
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
                                            color = currentTheme.cardSurface,
                                            border = BorderStroke(1.dp, currentTheme.dividerColor)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(12.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isStoppageRow) currentTheme.peachAccent else currentTheme.mintAccent
                                                        )
                                                )
                                                Spacer(Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = row.part.name,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = currentTheme.textPrimary
                                                    )
                                                    if (isStoppageRow) {
                                                        val mins = row.part.pieceTimeMin * row.pieceCount.coerceAtLeast(1.0)
                                                        val prefix = if (isRepairPartName(row.part.name)) "Ремонт" else "Простой"
                                                        Text(
                                                            text = "$prefix: ${formatHoursMinutes(mins)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = currentTheme.peachAccent
                                                        )
                                                    } else {
                                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                            Text(
                                                                text = "Шт: ${formatNumberSmart(row.pieceCount)} (${String.format(Locale.US, "%.1f", row.totalPieceMin)} м)",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = currentTheme.mintAccent
                                                            )
                                                            Text(
                                                                text = "Нал: ${formatNumberSmart(row.setupCount)} (${String.format(Locale.US, "%.1f", row.totalSetupMin)} м)",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = currentTheme.peachAccent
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
                                                        tint = if (isStoppageRow) currentTheme.peachAccent else currentTheme.mintAccent
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    currentShiftRows = currentShiftRows.toMutableList().apply { removeAt(index) }
                                                }) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Убрать",
                                                        tint = CncColors.ErrorRed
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

                            StyledPrimaryMintButton(
                                text = if (currentShiftRows.isEmpty()) {
                                    "Записать смену ($linkLabel • $effectiveDate)"
                                } else {
                                    "Записать смену ($linkLabel • ${String.format(Locale.US, "%.1f", shiftSummary.totalNormHours)} н/ч)"
                                },
                                enabled = parsedHours > 0.0 && currentShiftRows.isNotEmpty(),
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
                                            brigadierTab = 0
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
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (linkFilter == null) "Смены" else "$linkFilter звено",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = currentTheme.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (linkFilter != null) {
                                        Surface(
                                            onClick = { linkFilter = null },
                                            shape = RoundedCornerShape(8.dp),
                                            color = currentTheme.mintTintBg,
                                            border = BorderStroke(1.dp, currentTheme.mintBorder),
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Сбросить фильтр звена",
                                                    tint = currentTheme.mintAccent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    TextButton(
                                        onClick = { showFilterBar = !showFilterBar },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 32.dp)
                                    ) {
                                        Text(
                                            text = "Фильтр",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = if (showFilterBar || dateFilter.isNotBlank() || linkFilter != null) {
                                                currentTheme.mintAccent
                                            } else {
                                                currentTheme.textSecondary
                                            }
                                        )
                                    }
                                    TextButton(
                                        onClick = { sortDescending = !sortDescending },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.heightIn(min = 32.dp)
                                    ) {
                                        Text(
                                            text = if (sortDescending) "Дата ↓" else "Дата ↑",
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            softWrap = false,
                                            color = currentTheme.textSecondary
                                        )
                                    }
                                    if (monthEntries.size > 3) {
                                        TextButton(
                                            onClick = { showAllHistory = !showAllHistory },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier.heightIn(min = 32.dp)
                                        ) {
                                            Text(
                                                text = if (showAllHistory) "Свернуть" else "Все",
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = currentTheme.mintAccent
                                            )
                                        }
                                    }
                                    if (isBrigadierMode && monthEntries.isNotEmpty()) {
                                        TextButton(
                                            onClick = { showClearMonthConfirm = true },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            modifier = Modifier.heightIn(min = 32.dp)
                                        ) {
                                            Text(
                                                text = "Месяц",
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = CncColors.ErrorRed
                                            )
                                        }
                                    }
                                }
                            }

                            if (showFilterBar) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = currentTheme.cardSurface,
                                    border = BorderStroke(1.dp, currentTheme.dividerColor)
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
                                            label = { Text("Фильтр по дате (например 27.11)") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            val displayedEntries = remember(monthEntries, linkFilter, dateFilter, sortDescending, showAllHistory) {
                                val filtered = monthEntries.filter { entry ->
                                    val matchesLink = linkFilter == null || entry.linkNumber == linkFilter
                                    val matchesDate = dateFilter.isBlank() || entry.dateLabel.contains(dateFilter.trim(), ignoreCase = true)
                                    matchesLink && matchesDate
                                }
                                val ordered = if (sortDescending) filtered else filtered.reversed()
                                if (showAllHistory || linkFilter != null || dateFilter.isNotBlank()) ordered else ordered.take(3)
                            }

                            if (displayedEntries.isEmpty()) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 120.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = currentTheme.cardSurface,
                                    border = BorderStroke(1.dp, currentTheme.dividerColor)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (!isBrigadierSignedIn) {
                                                "Нажмите значок замка и введите PIN $BRIGADIER_PIN для доступа к облаку."
                                            } else {
                                                "Сменных записей за этот период пока нет."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = currentTheme.textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    displayedEntries.forEach { entry ->
                                        CompactShiftHistoryCard(
                                            theme = currentTheme,
                                            entry = entry,
                                            defaultDateLabel = defaultDateLabel,
                                            isBrigadierMode = isBrigadierMode,
                                            onCardClick = { inspectedShiftEntry = entry },
                                            onLinkClick = {
                                                linkFilter = if (linkFilter == entry.linkNumber) null else entry.linkNumber
                                            },
                                            onEditClick = { shiftBeingEdited = entry },
                                            onDeleteClick = { shiftPendingDelete = entry }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }

    if (showBrigadierMonthlyReportDialog && isBrigadierMode) {
        BrigadierMonthlyReportDialog(
            theme = currentTheme,
            appTitle = appTitle.ifBlank { "DS 300" },
            monthTitle = currentMonthTitle,
            monthEntries = monthEntries,
            onDismiss = { showBrigadierMonthlyReportDialog = false }
        )
    }

    if (showBrigadeChatDialog) {
        BrigadeChatDialog(
            theme = currentTheme,
            monthTitle = currentMonthTitle,
            comments = brigadeComments,
            isBrigadierMode = isBrigadierMode,
            defaultAuthor = if (isBrigadierMode) "Бригадир" else "Участник",
            onDismiss = { showBrigadeChatDialog = false },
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
                    val res = repository.toggleBrigadeCommentResolved(comment.id, !comment.resolved)
                    if (res.isFailure) {
                        Toast.makeText(
                            context,
                            "Ошибка: ${res.exceptionOrNull()?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onDeleteComment = { comment ->
                scope.launch {
                    val res = repository.deleteBrigadeComment(comment.id)
                    if (res.isFailure) {
                        Toast.makeText(
                            context,
                            "Ошибка: ${res.exceptionOrNull()?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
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
            }
        )
    }

    if (showCatalogViewerDialog) {
        PartsCatalogDialog(
            theme = currentTheme,
            parts = savedParts,
            canEdit = isBrigadierMode,
            onDismiss = {
                showCatalogViewerDialog = false
                if (selectedNavTab == DashboardNavTab.BASE.index) {
                    selectedNavTab = DashboardNavTab.HOME.index
                }
            },
            onAddPart = { showNewPartDialog = true },
            onEditPart = { part -> partBeingEdited = part },
            onDeletePart = { part -> partPendingDelete = part }
        )
    }

    inspectedLinkStats?.let { linkNum ->
        val linkEntries = monthEntries.filter { it.linkNumber == linkNum }
        val normHours = linkEntries.sumOf { it.totalNormHours }
        val totalShiftHours = linkEntries.sumOf { effectiveShiftHours(it) }
        val taskPercent = if (totalShiftHours > 0.0) {
            ((normHours / totalShiftHours) * 100.0).roundToInt()
        } else 0
        val repairMin = linkEntries.sumOf { extractRepairMinutesFromEntry(it) }
        val downtimeMin = linkEntries.sumOf { extractDowntimeMinutesFromEntry(it) }

        AlertDialog(
            onDismissRequest = { inspectedLinkStats = null },
            containerColor = currentTheme.cardSurface,
            title = {
                Text(
                    text = "$linkNum звено • $currentMonthTitle",
                    color = currentTheme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Выполнение задания: $taskPercent%",
                        color = currentTheme.mintAccent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Выработано: ${String.format(Locale.US, "%.1f", normHours)} н/ч",
                        color = currentTheme.textPrimary
                    )
                    Text(
                        text = "Количество смен: ${linkEntries.size}",
                        color = currentTheme.textSecondary
                    )
                    Text(
                        text = "Ремонт: ${formatHoursMinutes(repairMin)}",
                        color = currentTheme.peachAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Простой: ${formatHoursMinutes(downtimeMin)}",
                        color = currentTheme.peachAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedLinkStats = null }) {
                    Text("Закрыть", color = currentTheme.mintAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    inspectedShiftEntry?.let { entry ->
        val repairMin = extractRepairMinutesFromEntry(entry)
        val downtimeMin = extractDowntimeMinutesFromEntry(entry)
        AlertDialog(
            onDismissRequest = { inspectedShiftEntry = null },
            containerColor = currentTheme.cardSurface,
            title = {
                Text(
                    text = "${entry.linkNumber} звено • ${entry.dateLabel.ifBlank { defaultDateLabel }}",
                    color = currentTheme.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Продолжительность смены: ${formatNumberSmart(entry.shiftHours)} ч",
                        color = currentTheme.textSecondary
                    )
                    Text(
                        text = "Выработка: ${String.format(Locale.US, "%.1f", entry.totalNormHours)} н/ч (${entry.shiftPercent}%)",
                        color = currentTheme.mintAccent,
                        fontWeight = FontWeight.Bold
                    )
                    if (repairMin > 0.0) {
                        Text(
                            text = "Ремонт: ${formatHoursMinutes(repairMin)}",
                            color = currentTheme.peachAccent
                        )
                    }
                    if (downtimeMin > 0.0) {
                        Text(
                            text = "Простой: ${formatHoursMinutes(downtimeMin)}",
                            color = currentTheme.peachAccent
                        )
                    }
                    HorizontalDivider(color = currentTheme.dividerColor)
                    Text(
                        text = entry.itemsSummary,
                        color = currentTheme.textPrimary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedShiftEntry = null }) {
                    Text("Закрыть", color = currentTheme.mintAccent, fontWeight = FontWeight.Bold)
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
                Toast.makeText(
                    context,
                    "Простой ($durLabel) добавлен в смену",
                    Toast.LENGTH_SHORT
                ).show()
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
                Toast.makeText(
                    context,
                    "Ремонт ($durLabel) добавлен в смену",
                    Toast.LENGTH_SHORT
                ).show()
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
                        brigadierTab = 0
                        Toast.makeText(
                            context,
                            "Ремонт ($linkNum звено, $cleanDate • $durLabel) записан!",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            context,
                            "Ошибка записи ремонта: ${result.exceptionOrNull()?.localizedMessage}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    if (showEditTitleDialog && isBrigadierMode) {
        AlertDialog(
            onDismissRequest = { showEditTitleDialog = false },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Название экрана", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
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
                    colors = ButtonDefaults.buttonColors(containerColor = currentTheme.mintAccent),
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
                    Text("Сохранить", color = currentTheme.topBarBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditTitleDialog = false }) {
                    Text("Отмена", color = currentTheme.textSecondary)
                }
            }
        )
    }

    draftRowBeingEdited?.let { (rowIndex, row) ->
        var piecesText by remember(row) { mutableStateOf("") }
        var setupsText by remember(row) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { draftRowBeingEdited = null },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Изменить количество", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = row.part.name,
                        color = currentTheme.mintAccent,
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
                    colors = ButtonDefaults.buttonColors(containerColor = currentTheme.mintAccent),
                    enabled = p > 0.0 || s > 0.0,
                    onClick = {
                        currentShiftRows = currentShiftRows.toMutableList().apply {
                            set(rowIndex, row.copy(pieceCount = p, setupCount = s))
                        }
                        draftRowBeingEdited = null
                    }
                ) {
                    Text("Сохранить", color = currentTheme.topBarBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { draftRowBeingEdited = null }) {
                    Text("Отмена", color = currentTheme.textSecondary)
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
            containerColor = currentTheme.cardSurface,
            title = {
                Text(
                    text = if (isRepair) "Изменить ремонт" else "Изменить простой",
                    color = currentTheme.peachAccent,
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
                    colors = ButtonDefaults.buttonColors(containerColor = currentTheme.mintAccent),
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
                    Text("Сохранить", color = currentTheme.topBarBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { draftStoppageBeingEdited = null }) {
                    Text("Отмена", color = currentTheme.textSecondary)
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
            containerColor = currentTheme.cardSurface,
            title = {
                Text("План бригады на месяц", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Укажите плановый фонд нормо-часов на $currentMonthTitle:",
                        color = currentTheme.textSecondary,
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
                    colors = ButtonDefaults.buttonColors(containerColor = currentTheme.mintAccent),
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
                    Text("Сохранить", color = currentTheme.topBarBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPlanDialog = false }) {
                    Text("Отмена", color = currentTheme.textSecondary)
                }
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSigningIn) showPinDialog = false },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Вход для бригадира", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Введите PIN-код бригадира:",
                        color = currentTheme.textSecondary,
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
                        Text("Неверный PIN-код или ошибка входа", color = CncColors.ErrorRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = currentTheme.mintAccent),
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
                    Text(if (isSigningIn) "Вход..." else "Войти", color = currentTheme.topBarBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSigningIn,
                    onClick = { showPinDialog = false }
                ) {
                    Text("Отмена", color = currentTheme.textSecondary)
                }
            }
        )
    }

    shiftPendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { shiftPendingDelete = null },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Удалить смену?", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Удалить запись (${entry.linkNumber} звено) за ${entry.dateLabel} (${entry.itemsSummary})?",
                    color = currentTheme.textSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CncColors.ErrorRed),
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
                    Text("Отмена", color = currentTheme.textSecondary)
                }
            }
        )
    }

    if (showClearMonthConfirm && isBrigadierMode) {
        AlertDialog(
            onDismissRequest = { showClearMonthConfirm = false },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Закрыть и очистить месяц?", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Все ${monthEntries.size} записей смен за $currentMonthTitle будут удалены. База деталей сохранится.",
                    color = currentTheme.textSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CncColors.ErrorRed),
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
                    Text("Отмена", color = currentTheme.textSecondary)
                }
            }
        )
    }

    partPendingDelete?.let { partToDelete ->
        AlertDialog(
            onDismissRequest = { partPendingDelete = null },
            containerColor = currentTheme.cardSurface,
            title = {
                Text("Удалить деталь из базы?", color = currentTheme.textPrimary, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Деталь «${partToDelete.name}» будет удалена из общей базы.",
                    color = currentTheme.textSecondary
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = CncColors.ErrorRed),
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
                    Text("Отмена", color = currentTheme.textSecondary)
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
    theme: AppThemePreset,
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
        containerColor = theme.cardSurface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Отчёт за месяц",
                    color = theme.textPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp
                )
                Text(
                    text = "$monthTitle • ${monthEntries.size} смен • ${String.format(Locale.US, "%.1f", stats.totalNormHours)} н/ч",
                    color = theme.textSecondary,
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
                        theme = theme,
                        title = "Детали",
                        value = "${formatNumberSmart(stats.totalPieces)} шт",
                        valueColor = theme.mintAccent,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricTile(
                        theme = theme,
                        title = "Наладки",
                        value = formatNumberSmart(stats.totalSetups),
                        valueColor = theme.peachAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportMetricTile(
                        theme = theme,
                        title = "Всего (шт + нал)",
                        value = formatNumberSmart(stats.totalCombined),
                        valueColor = theme.mintAccent,
                        highlightBorder = true,
                        modifier = Modifier.weight(1f)
                    )
                    ReportMetricTile(
                        theme = theme,
                        title = "Время ремонта",
                        value = formatHoursMinutes(stats.repairMinutes),
                        valueColor = theme.peachAccent,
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
                            color = theme.textPrimary,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "шт  ·  нал  ·  итого",
                            color = theme.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        stats.perPartList.forEachIndexed { index, partRow ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = theme.topBarBg.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, theme.dividerColor)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = "${index + 1}. ${partRow.partName}",
                                        color = theme.textPrimary,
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
                                            color = theme.mintAccent,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Text(
                                            text = "${formatNumberSmart(partRow.setups)} нал",
                                            color = theme.peachAccent,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = theme.mintTintBg
                                        ) {
                                            Text(
                                                text = "= ${formatNumberSmart(partRow.total)}",
                                                color = theme.mintAccent,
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
                colors = ButtonDefaults.buttonColors(containerColor = theme.mintAccent),
                onClick = {
                    clipboardManager.setText(AnnotatedString(reportText))
                    Toast.makeText(context, "Отчёт скопирован", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("Копировать", color = theme.topBarBg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = theme.textSecondary)
            }
        }
    )
}

@Composable
private fun ReportMetricTile(
    theme: AppThemePreset,
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlightBorder) theme.mintTintBg else theme.topBarBg.copy(alpha = 0.75f),
        border = BorderStroke(
            width = if (highlightBorder) 1.5.dp else 1.dp,
            color = if (highlightBorder) theme.mintAccent else theme.dividerColor
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                color = theme.textSecondary,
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