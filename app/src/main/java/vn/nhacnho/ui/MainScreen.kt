package vn.nhacnho.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.rememberDrawerState
import vn.nhacnho.tr
import vn.nhacnho.vnd
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import vn.nhacnho.AlarmScheduler
import vn.nhacnho.Lang
import vn.nhacnho.Item
import vn.nhacnho.ItemManager
import vn.nhacnho.ItemType
import vn.nhacnho.Repo
import vn.nhacnho.repeatText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val VI = Locale.forLanguageTag("vi")
fun fmtDate(ms: Long): String = SimpleDateFormat("EEE, dd/MM/yyyy", Lang.locale).format(Date(ms))
fun fmtTime(ms: Long): String = SimpleDateFormat("HH:mm", VI).format(Date(ms))

/** "còn 2 giờ 5 phút", "còn 3 ngày" ... */
fun relative(target: Long, now: Long): String {
    val min = ((target - now) / 60_000L).coerceAtLeast(0)
    return when {
        min < 1 -> tr("dưới 1 phút nữa", "in under a minute")
        min < 60 -> tr("còn $min phút", "in $min min")
        min < 24 * 60 -> tr("còn ${min / 60} giờ ${min % 60} phút", "in ${min / 60} h ${min % 60} min")
        else -> tr("còn ${min / (24 * 60)} ngày", "in ${min / (24 * 60)} days")
    }
}

/** Các mục trong menu ☰. */
enum class Section(val icon: String, private val vi: String, private val en: String) {
    HOME("🏠", "Trang chủ", "Home"),
    CHAT("🤖", "Chat với AI", "AI chat"),
    FB("📨", "Thông báo Facebook", "Facebook alerts"),
    CALENDAR("🗓", "Lịch", "Calendar"),
    CLASSES("📚", "Lịch học", "Classes"),
    EXAMS("📝", "Lịch thi", "Exams"),
    REMINDER("🔔", "Nhắc nhở", "Reminders"),
    EVENT("📅", "Sự kiện", "Events"),
    ALARM("⏰", "Báo thức", "Alarms"),
    TASKS("✅", "Việc cần làm", "To-do"),
    SHOPPING("🛒", "Cần mua", "Shopping list"),
    NOTES("📒", "Ghi chú ngày", "Daily notes"),
    EXPENSES("💸", "Chi tiêu", "Expenses"),
    STUDY("🎓", "Kết quả học tập", "Grades"),
    DRL("🏅", "Điểm rèn luyện", "Conduct score"),
    QR("🔳", "Mã QR", "QR codes"),
    WISHES("🪷", "Điều ước", "Wishes"),
    RECORDER("🎙", "Ghi âm", "Recorder"),
    PDF("📄", "Đọc PDF", "PDF reader"),
    SCAN("📷", "Scan tài liệu", "Scan documents"),
    CALC("🧮", "Máy tính", "Calculator"),
    BACKUP("☁️", "Tài khoản Google & sao lưu", "Google account & backup"),
    TRASH("🗑", "Thùng rác", "Trash");

    val label: String get() = tr(vi, en)

    /** Ảnh icon (nếu có), không có thì dùng emoji [icon]. */
    val img: Int?
        get() = when (this) {
            HOME -> vn.nhacnho.R.drawable.ic_sec_home
            CALENDAR -> vn.nhacnho.R.drawable.ic_sec_calendar
            EXAMS -> vn.nhacnho.R.drawable.ic_sec_exams
            ALARM -> vn.nhacnho.R.drawable.ic_sec_alarm
            TASKS -> vn.nhacnho.R.drawable.ic_sec_tasks
            STUDY -> vn.nhacnho.R.drawable.ic_sec_study
            RECORDER -> vn.nhacnho.R.drawable.ic_sec_recorder
            EXPENSES -> vn.nhacnho.R.drawable.ic_sec_expenses
            DRL -> vn.nhacnho.R.drawable.ic_sec_drl
            WISHES -> vn.nhacnho.R.drawable.ic_sec_wishes
            CHAT -> vn.nhacnho.R.drawable.ic_sec_chat
            FB -> vn.nhacnho.R.drawable.ic_sec_fb
            EVENT -> vn.nhacnho.R.drawable.ic_sec_event
            NOTES -> vn.nhacnho.R.drawable.ic_sec_notes
            SHOPPING -> vn.nhacnho.R.drawable.ic_sec_shopping
            PDF -> vn.nhacnho.R.drawable.ic_sec_pdf
            CALC -> vn.nhacnho.R.drawable.ic_sec_calc
            TRASH -> vn.nhacnho.R.drawable.ic_sec_trash
            QR -> vn.nhacnho.R.drawable.ic_sec_qr
            else -> null
        }

    val itemType: ItemType?
        get() = when (this) {
            REMINDER -> ItemType.REMINDER
            EVENT -> ItemType.EVENT
            ALARM -> ItemType.ALARM
            else -> null
        }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(resumeTick: Int, openId: Int, onOpenHandled: () -> Unit) {
    val ctx = LocalContext.current
    val repo = remember { Repo.get(ctx) }
    val allItems by repo.items.collectAsState()
    val allRecs by repo.recordings.collectAsState()
    val allTasks by repo.tasks.collectAsState()
    val allNotes by repo.notes.collectAsState()
    val allExpenses by repo.expenses.collectAsState()
    val allDrl by repo.drlTerms.collectAsState()
    val allCourses by repo.courses.collectAsState()
    var section by rememberSaveable { mutableStateOf(Section.HOME) }
    var classesTab by rememberSaveable { mutableIntStateOf(0) }
    var calDay by rememberSaveable { mutableStateOf(vn.nhacnho.dayKey(System.currentTimeMillis())) }
    var editing by remember { mutableStateOf<Item?>(null) }
    var viewingId by remember { mutableIntStateOf(-1) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val trashCount = allItems.count { it.inTrash } + allRecs.count { it.inTrash } +
        allTasks.count { it.inTrash } + allNotes.count { it.inTrash } + allExpenses.count { it.inTrash } +
        allDrl.count { it.inTrash } + allCourses.count { it.inTrash }
    val todoCount = allTasks.count { !it.inTrash && !it.done }
    LaunchedEffect(Unit) { vn.nhacnho.FbStore.load(ctx) }
    val fbList by vn.nhacnho.FbStore.list.collectAsState()
    val fbUnread = fbList.count { !it.read }

    /** Xoá → vào thùng rác, kèm nút Hoàn tác. */
    fun undoable(label: String, restore: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(
                tr("Đã chuyển \"$label\" vào thùng rác", "Moved \"$label\" to trash"),
                actionLabel = tr("Hoàn tác", "Undo"),
                duration = SnackbarDuration.Short,
            )
            if (r == SnackbarResult.ActionPerformed) restore()
        }
    }

    // Chạm vào thông báo → mở đúng mục
    LaunchedEffect(openId) {
        if (openId == -2) {
            section = Section.RECORDER
            onOpenHandled()
        } else if (openId == -3) {
            classesTab = 0
            section = Section.CLASSES
            onOpenHandled()
        } else if (openId == -4) {
            section = Section.EXAMS
            onOpenHandled()
        } else if (openId == -5) {
            section = Section.PDF
            onOpenHandled()
        } else if (openId == -6) {
            section = Section.QR
            onOpenHandled()
        } else if (openId > 0) {
            repo.find(openId)?.takeIf { !it.inTrash }?.let {
                section = Section.entries.first { s -> s.itemType == it.type }
                if (it.type != ItemType.ALARM) viewingId = it.id
            }
            onOpenHandled()
        }
    }
    val now = remember(resumeTick, allItems) { System.currentTimeMillis() }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Nút Back: đóng menu → về Trang chủ → thoát
    BackHandler(enabled = drawer.isOpen || section != Section.HOME) {
        if (drawer.isOpen) scope.launch { drawer.close() } else section = Section.HOME
    }

    // Đổi ngôn ngữ → dựng lại giao diện (giữ mục đang mở)
    key(Lang.code) {
    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    tr("Nhắc nhở của mình", "My reminders"),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 4.dp),
                )
                val account = remember(drawer.isOpen) { vn.nhacnho.Backup.account(ctx) }
                Text(
                    if (account.isNotEmpty()) "👤 $account" else tr("👤 Chưa chọn tài khoản Google", "👤 No Google account chosen"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, bottom = 12.dp)
                        .clickable { section = Section.BACKUP; scope.launch { drawer.close() } },
                )
                Section.entries.forEach { s ->
                    if (s == Section.TRASH) HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    NavigationDrawerItem(
                        icon = { SectionIcon(s) },
                        label = { Text(s.label) },
                        badge = {
                            when {
                                s == Section.TASKS && todoCount > 0 -> Text("$todoCount")
                                s == Section.TRASH && trashCount > 0 -> Text("$trashCount")
                                s == Section.FB && fbUnread > 0 -> Text("$fbUnread")
                            }
                        },
                        selected = section == s,
                        onClick = {
                            if (s == Section.SCAN) {
                                // Scan xong lưu thành PDF trong mục Đọc PDF
                                vn.nhacnho.IncomingShare.startScan.value = true
                                section = Section.PDF
                            } else {
                                section = s
                            }
                            scope.launch { drawer.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                LanguagePicker(Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                Spacer(Modifier.height(16.dp))
            }
        },
    ) {
        Box(Modifier.fillMaxSize()) {
        CatBackground()
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (section == Section.HOME) tr("Nhắc nhở của mình", "My reminders") else section.label)
                            CatFace(Modifier.padding(start = 6.dp).size(30.dp), patch = Color(0xFFF2B26B))
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    actions = {
                        if (section != Section.TRASH) {
                            IconButton(onClick = { section = Section.TRASH }) {
                                BadgedBox(badge = { if (trashCount > 0) Badge { Text("$trashCount") } }) {
                                    SectionIcon(Section.TRASH, 26.dp)
                                }
                            }
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
            floatingActionButton = {
                section.itemType?.let { type ->
                    CatFab(onClick = { editing = Item.blank(type) }, icon = {
                        Icon(Icons.Default.Add, contentDescription = tr("Thêm", "Add"))
                    })
                }
                if (section == Section.CALENDAR) {
                    CatFab(onClick = { editing = blankEventOn(calDay) }, icon = {
                        Icon(Icons.Default.Add, contentDescription = tr("Thêm sự kiện", "Add event"))
                    })
                }
            },
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                if (section != Section.CALC && section != Section.PDF && section != Section.QR && section != Section.BACKUP) PermissionBanners(resumeTick)
                when (section) {
                    Section.HOME -> HomeScreen(onOpen = { section = it })
                    Section.CALC -> CalculatorScreen()
                    Section.PDF, Section.SCAN -> PdfScreen()
                    Section.BACKUP -> BackupScreen()
                    Section.QR -> QrScreen()
                    Section.CLASSES -> ClassesScreen(classesTab) { classesTab = it }
                    Section.EXAMS -> ExamsScreen()
                    Section.WISHES -> WishesScreen()
                    Section.CALENDAR -> CalendarScreen(
                        day = calDay,
                        onDayChange = { calDay = it },
                        onOpenItem = { item ->
                            if (item.type == ItemType.ALARM) editing = item else viewingId = item.id
                        },
                        onOpen = { section = it },
                    )
                    Section.TRASH -> TrashScreen()
                    Section.CHAT -> ChatScreen()
                    Section.FB -> FbScreen(resumeTick)
                    Section.SHOPPING -> ShoppingScreen()
                    Section.RECORDER -> RecorderScreen(onDelete = { rec ->
                        ItemManager.trash(ctx, rec)
                        undoable(rec.name) { ItemManager.restore(ctx, rec) }
                    })
                    Section.TASKS -> TasksScreen(
                        onDelete = { t ->
                            ItemManager.trash(ctx, t)
                            undoable(t.title) { ItemManager.restore(ctx, t) }
                        },
                        onDeleteDone = { list ->
                            list.forEach { ItemManager.trash(ctx, it) }
                            undoable(tr("${list.size} việc đã xong", "${list.size} done tasks")) { list.forEach { ItemManager.restore(ctx, it) } }
                        },
                    )
                    Section.NOTES -> NotesScreen(onDelete = { n ->
                        ItemManager.trash(ctx, n)
                        undoable(n.text.take(30).ifBlank { tr("ghi chú", "note") }) { ItemManager.restore(ctx, n) }
                    })
                    Section.STUDY -> StudyScreen(onDelete = { c ->
                        ItemManager.trash(ctx, c)
                        undoable(c.name) { ItemManager.restore(ctx, c) }
                    })
                    Section.DRL -> DrlScreen(
                        onDelete = { t ->
                            ItemManager.trash(ctx, t)
                            undoable(tr("ĐRL kỳ ${t.name}", "Conduct term ${t.name}")) { ItemManager.restore(ctx, t) }
                        },
                        onDeleteEvent = { e ->
                            ItemManager.trash(ctx, e)
                            undoable(e.title) { ItemManager.restore(ctx, Repo.get(ctx).drlEvents.value.firstOrNull { it.id == e.id } ?: e) }
                        },
                    )
                    Section.EXPENSES -> ExpensesScreen(onDelete = { e ->
                        ItemManager.trash(ctx, e)
                        undoable("${e.category} ${vnd(e.amount)}") { ItemManager.restore(ctx, e) }
                    })
                    Section.REMINDER, Section.EVENT, Section.ALARM -> {
                        val type = section.itemType!!
                        val list = sortItems(allItems.filter { it.type == type && !it.inTrash }, now)
                        if (list.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    tr("Chưa có ${type.label.lowercase()} nào.\nBấm + để thêm.", "No ${type.label.lowercase()}s yet.\nTap + to add one."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 96.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(list, key = { it.id }) { item ->
                                    ItemCard(
                                        item = item,
                                        now = now,
                                        onClick = {
                                            if (item.type == ItemType.ALARM) editing = item else viewingId = item.id
                                        },
                                        onToggle = { on -> ItemManager.save(ctx, item.copy(enabled = on)) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
    }

    allItems.firstOrNull { it.id == viewingId && !it.inTrash }?.let { item ->
        DetailDialog(
            item = item,
            onDismiss = { viewingId = -1 },
            onEdit = { viewingId = -1; editing = item },
        )
    }

    editing?.let { current ->
        EditDialog(
            initial = current,
            onDismiss = { editing = null },
            onSave = { ItemManager.save(ctx, it); editing = null },
            onDelete = { item ->
                editing = null
                ItemManager.trash(ctx, item)
                undoable(item.title) { ItemManager.restore(ctx, Repo.get(ctx).find(item.id) ?: item) }
            },
        )
    }
}

/** Sự kiện mới vào ngày [day] (giữ giờ mặc định của [Item.blank]). */
private fun blankEventOn(day: String): Item {
    val base = Item.blank(ItemType.EVENT)
    val c = java.util.Calendar.getInstance().apply { timeInMillis = base.timeMillis }
    val d = java.util.Calendar.getInstance().apply { timeInMillis = vn.nhacnho.dayToMillis(day) }
    c.set(d.get(java.util.Calendar.YEAR), d.get(java.util.Calendar.MONTH), d.get(java.util.Calendar.DAY_OF_MONTH))
    return base.copy(timeMillis = c.timeInMillis)
}

private fun sortItems(list: List<Item>, now: Long): List<Item> {
    if (list.isEmpty()) return list
    return when (list.first().type) {
        ItemType.ALARM -> list.sortedBy { it.hour * 60 + it.minute }
        ItemType.REMINDER -> {
            val (pending, done) = list.partition { it.enabled && it.timeMillis > now }
            pending.sortedBy { it.timeMillis } + done.sortedByDescending { it.timeMillis }
        }
        ItemType.EVENT -> {
            val (upcoming, past) = list.partition { it.timeMillis >= now }
            upcoming.sortedBy { it.timeMillis } + past.sortedByDescending { it.timeMillis }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ItemCard(item: Item, now: Long, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val inactive = when (item.type) {
        ItemType.ALARM -> !item.enabled
        ItemType.REMINDER -> !item.enabled || item.timeMillis <= now
        ItemType.EVENT -> item.timeMillis < now
    }
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().alpha(if (inactive) 0.5f else 1f),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                when (item.type) {
                    ItemType.ALARM -> {
                        Text(
                            "%02d:%02d".format(item.hour, item.minute),
                            fontSize = 40.sp, fontWeight = FontWeight.Light,
                        )
                        Text("${item.title} · ${repeatText(item.repeatDays)}")
                        if (item.enabled) {
                            val next = AlarmScheduler.nextAlarmTime(item.hour, item.minute, item.repeatDays, now)
                            Sub(tr("Kêu sau ${relative(next, now).removePrefix("còn ")}", "Rings ${relative(next, now)}"))
                        }
                    }
                    ItemType.REMINDER -> {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Sub("${fmtTime(item.timeMillis)} · ${fmtDate(item.timeMillis)}")
                        if (item.note.isNotBlank()) Sub(item.note)
                        Sub(if (inactive) tr("✓ Đã nhắc", "✓ Done") else relative(item.timeMillis, now))
                    }
                    ItemType.EVENT -> {
                        Text(item.title, style = MaterialTheme.typography.titleMedium)
                        Sub("${fmtDate(item.timeMillis)} · ${fmtTime(item.timeMillis)}")
                        if (item.location.isNotBlank()) Sub("📍 ${item.location}")
                        Sub(
                            if (inactive) tr("Đã diễn ra", "Already happened")
                            else "${relative(item.timeMillis, now)} · " + tr("báo trước ", "remind ") + beforeLabel(item.remindBeforeMin),
                        )
                    }
                }
            }
            if (item.type == ItemType.ALARM) {
                Switch(checked = item.enabled, onCheckedChange = onToggle)
            } else {
                Column(horizontalAlignment = Alignment.End) {
                    item.images.firstOrNull()?.let {
                        LocalImage(it, 256, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
                    }
                    val tags = buildList {
                        if (item.audioPath.isNotEmpty()) add("🎙")
                        if (item.images.size > 1) add("🖼${item.images.size}")
                    }
                    if (tags.isNotEmpty()) Sub(tags.joinToString(" "))
                }
            }
        }
    }
}

@Composable
private fun Sub(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Cảnh báo khi thiếu quyền khiến app không nhắc được đúng giờ. */
@Composable
private fun PermissionBanners(resumeTick: Int) {
    val ctx = LocalContext.current
    val needNotif = remember(resumeTick) {
        !NotificationManagerCompat.from(ctx).areNotificationsEnabled()
    }
    val needExact = remember(resumeTick) { !AlarmScheduler.canExact(ctx) }
    val needFullScreen = remember(resumeTick) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }
    if (needNotif) {
        Banner(tr("Thông báo đang bị tắt – app sẽ không nhắc được.", "Notifications are off – the app can't remind you.")) {
            ctx.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName),
            )
        }
    }
    if (needExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Banner(tr("Cần quyền \"Báo thức & lời nhắc\" để kêu đúng giờ.", "Allow \"Alarms & reminders\" so it rings on time.")) {
            openSettings(ctx, Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        }
    }
    // Máy đang tối ưu pin cho app → Doze / chế độ tiết kiệm pin có thể hoãn thông báo lịch học, lịch thi
    val needBattery = remember(resumeTick) {
        !ctx.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }
    if (needBattery) {
        Banner(tr("Tắt tối ưu pin cho app để thông báo lịch học, lịch thi không bị trễ.", "Turn off battery optimization so class/exam alerts aren't late.")) {
            openSettings(ctx, Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
        }
    }
    if (needFullScreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Banner(tr("Cho phép hiện toàn màn hình để báo thức bật lên khi khoá máy.", "Allow full-screen alerts so alarms show on the lock screen.")) {
            openSettings(ctx, Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
        }
    }
}

private fun openSettings(ctx: Context, action: String) {
    try {
        ctx.startActivity(Intent(action, Uri.parse("package:${ctx.packageName}")))
    } catch (e: Exception) {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")),
        )
    }
}

@Composable
private fun Banner(text: String, onFix: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                Modifier.weight(1f).padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.onErrorContainer,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onFix) { Text(tr("Cấp quyền", "Allow")) }
        }
    }
}

/** 🌐 Tiếng Việt | English — ở cuối menu ☰. */
@Composable
fun LanguagePicker(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(tr("🌐 Ngôn ngữ", "🌐 Language"), style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Lang.VI to "Tiếng Việt", Lang.EN to "English").forEach { (code, name) ->
                FilterChip(
                    selected = Lang.code == code,
                    onClick = {
                        Lang.set(ctx, code)
                        // Thông báo đã hẹn sẽ dùng ngôn ngữ mới khi hiện
                        vn.nhacnho.ScheduleNotifier.reschedule(ctx)
                    },
                    label = { Text(name) },
                )
            }
        }
    }
}

/** Icon của một mục: ảnh nếu có, không thì emoji. */
@Composable
fun SectionIcon(s: Section, size: androidx.compose.ui.unit.Dp = 28.dp) {
    val img = s.img
    if (img != null) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(img), contentDescription = null,
            modifier = Modifier.size(size),
        )
    } else {
        Text(s.icon, fontSize = (size.value * 0.72f).sp)
    }
}
