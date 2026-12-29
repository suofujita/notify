package vn.nhacnho

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Lưu nhắc nhở/sự kiện/báo thức và bản ghi âm dạng JSON trong SharedPreferences. */
class Repo private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = context.getSharedPreferences("nhacnho_data", Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(loadList("items") { Item.fromJson(it) })
    val items: StateFlow<List<Item>> = _items

    private val _recordings = MutableStateFlow(loadList("recordings") { Recording.fromJson(it) })
    val recordings: StateFlow<List<Recording>> = _recordings

    private val _tasks = MutableStateFlow(loadList("tasks") { Task.fromJson(it) })
    val tasks: StateFlow<List<Task>> = _tasks

    private val _notes = MutableStateFlow(loadList("notes") { Note.fromJson(it) })
    val notes: StateFlow<List<Note>> = _notes

    private val _expenses = MutableStateFlow(loadList("expenses") { Expense.fromJson(it) })
    val expenses: StateFlow<List<Expense>> = _expenses

    /** Lần đầu mở: tạo sẵn kỳ 2026.1 theo bảng điểm iCTSV. */
    private val _drl = MutableStateFlow(
        if (prefs.contains("drl")) loadList("drl") { DrlTerm.fromJson(it) }
        else listOf(DrlTerm.seed2026_1(newId())).also { l -> saveList("drl", l.map { it.toJson() }) },
    )
    val drlTerms: StateFlow<List<DrlTerm>> = _drl

    private val _courses = MutableStateFlow(loadList("courses") { Course.fromJson(it) })
    val courses: StateFlow<List<Course>> = _courses

    /** Tín chỉ tích lũy theo chương trình đào tạo. */
    private val _program = MutableStateFlow(ProgramState.fromJson(prefs.getString("program", null)))
    val program: StateFlow<ProgramState> = _program

    @Synchronized
    fun saveProgram(p: ProgramState) {
        _program.value = p
        prefs.edit().putString("program", p.toJson().toString()).apply()
    }

    private val _wishes = MutableStateFlow(loadList("wishes") { Wish.fromJson(it) })
    val wishes: StateFlow<List<Wish>> = _wishes

    fun upsertWish(w: Wish) {
        val list = _wishes.value
        val idx = list.indexOfFirst { it.id == w.id }
        val next = if (idx >= 0) list.toMutableList().also { it[idx] = w } else list + w
        _wishes.value = next
        saveList("wishes", next.map { it.toJson() })
    }

    fun deleteWish(id: Int) {
        val next = _wishes.value.filter { it.id != id }
        _wishes.value = next
        saveList("wishes", next.map { it.toJson() })
    }

    private val _drlEvents = MutableStateFlow(loadList("drl_events") { DrlEvent.fromJson(it) })
    val drlEvents: StateFlow<List<DrlEvent>> = _drlEvents

    // ---- Thời khoá biểu + điểm danh ----
    /** Lần đầu: nạp sẵn thời khoá biểu kỳ 20261. */
    private val _timetable = MutableStateFlow(
        if (prefs.contains("tkb_raw")) {
            TimetableState(
                prefs.getString("tkb_term", "").orEmpty(),
                prefs.getString("tkb_week1", "").orEmpty(),
                prefs.getString("tkb_raw", "").orEmpty(),
                ManualChange.listFromJson(prefs.getString("tkb_manual", null)),
                prefs.getStringSet("tkb_hidden", emptySet()).orEmpty().toSet(),
            )
        } else {
            TimetableState(SEED_TERM, SEED_WEEK1, SEED_TIMETABLE.trim()).also { saveTimetablePrefs(it) }
        },
    )
    val timetable: StateFlow<TimetableState> = _timetable

    fun saveTimetable(t: TimetableState) {
        _timetable.value = t
        saveTimetablePrefs(t)
        ScheduleNotifier.reschedule(app)
    }

    private fun saveTimetablePrefs(t: TimetableState) {
        prefs.edit().putString("tkb_term", t.term).putString("tkb_week1", t.week1).putString("tkb_raw", t.raw)
            .putString("tkb_manual", ManualChange.listToJson(t.manual))
            .putStringSet("tkb_hidden", t.hidden)
            .apply()
    }

    // ---- Lịch thi ----
    /** Lần đầu: nạp sẵn lịch thi cuối kỳ 20261 (đã lọc theo thời khoá biểu). */
    private val _exams = MutableStateFlow(
        if (prefs.contains("exam_raw")) {
            ExamState(prefs.getString("exam_term", "").orEmpty(), prefs.getString("exam_raw", "").orEmpty())
        } else {
            ExamState(SEED_EXAM_TERM, SEED_EXAMS.trim()).also { saveExamPrefs(it) }
        },
    )
    val exams: StateFlow<ExamState> = _exams

    fun saveExams(e: ExamState) {
        _exams.value = e
        saveExamPrefs(e)
        ScheduleNotifier.reschedule(app)
    }

    private fun saveExamPrefs(e: ExamState) {
        prefs.edit().putString("exam_term", e.term).putString("exam_raw", e.raw).apply()
    }

    // ---- Cài đặt nhắc lịch học / lịch thi ----
    private val _schedPrefs = MutableStateFlow(
        SchedulePrefs(
            classBeforeMins = prefs.getString("class_remind_mins", null)
                ?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.filter { it >= 0 }?.toSet()
                // bản cũ chỉ lưu 1 mốc
                ?: prefs.getInt("class_remind_min", 15).let { if (it >= 0) setOf(it) else emptySet() },
            examBeforeMin = prefs.getInt("exam_remind_min", SchedulePrefs().examBeforeMin),
            examEvening = prefs.getBoolean("exam_remind_evening", true),
            examDaysBefore = prefs.getInt("exam_remind_days", SchedulePrefs().examDaysBefore),
            dailyDigest = prefs.getBoolean("class_daily_digest", true),
        ),
    )
    val schedPrefs: StateFlow<SchedulePrefs> = _schedPrefs

    fun saveSchedPrefs(p: SchedulePrefs) {
        _schedPrefs.value = p
        prefs.edit()
            .putString("class_remind_mins", p.classBeforeMins.sorted().joinToString(","))
            .putInt("exam_remind_min", p.examBeforeMin)
            .putBoolean("exam_remind_evening", p.examEvening)
            .putInt("exam_remind_days", p.examDaysBefore)
            .putBoolean("class_daily_digest", p.dailyDigest)
            .apply()
        ScheduleNotifier.reschedule(app)
    }

    /** Lần cuối đã hẹn lại / nhắc các mục Nhắc nhở & Sự kiện (để nhắc bù khi máy tắt lúc tới giờ). */
    var itemsCheckedAt: Long
        get() = prefs.getLong("items_checked_at", 0L)
        set(v) = prefs.edit().putLong("items_checked_at", v).apply()

    /** Mốc đã nhắc tới đâu (để không nhắc trùng, và nhắc bù khi máy tắt lúc tới giờ). */
    var schedLastFired: Long
        get() = prefs.getLong("sched_last_fired", 0L)
        set(v) = prefs.edit().putLong("sched_last_fired", v).apply()

    private val _attendance = MutableStateFlow(loadList("attendance") { Attend.fromJson(it) }.associateBy { it.key })
    val attendance: StateFlow<Map<String, Attend>> = _attendance

    @Synchronized
    fun saveAttend(a: Attend) {
        val m = _attendance.value.toMutableMap()
        if (a.isEmpty) m.remove(a.key) else m[a.key] = a
        _attendance.value = m
        saveList("attendance", m.values.map { it.toJson() })
    }

    @Synchronized
    fun newId(): Int {
        val next = prefs.getInt("next_id", 1)
        prefs.edit().putInt("next_id", next + 1).apply()
        return next
    }

    // ---- Nhắc nhở / sự kiện / báo thức ----
    fun find(id: Int): Item? = _items.value.firstOrNull { it.id == id }

    @Synchronized
    fun upsert(item: Item) = saveItems(_items.value.filter { it.id != item.id } + item)

    @Synchronized
    fun delete(id: Int) = saveItems(_items.value.filter { it.id != id })

    private fun saveItems(list: List<Item>) {
        _items.value = list
        saveList("items", list.map { it.toJson() })
    }

    // ---- Bản ghi âm ----
    fun findRecording(id: Int): Recording? = _recordings.value.firstOrNull { it.id == id }

    @Synchronized
    fun upsertRecording(r: Recording) = saveRecs(_recordings.value.filter { it.id != r.id } + r)

    @Synchronized
    fun deleteRecording(id: Int) = saveRecs(_recordings.value.filter { it.id != id })

    private fun saveRecs(list: List<Recording>) {
        _recordings.value = list
        saveList("recordings", list.map { it.toJson() })
    }

    // ---- Việc cần làm ----
    @Synchronized
    fun upsertTask(t: Task) {
        val list = _tasks.value
        val idx = list.indexOfFirst { it.id == t.id }
        saveTasks(if (idx >= 0) list.toMutableList().also { it[idx] = t } else list + t)
    }

    @Synchronized
    fun deleteTask(id: Int) = saveTasks(_tasks.value.filter { it.id != id })

    private fun saveTasks(list: List<Task>) {
        _tasks.value = list
        saveList("tasks", list.map { it.toJson() })
    }

    // ---- Ghi chú theo ngày ----
    @Synchronized
    fun upsertNote(n: Note) {
        val list = _notes.value
        val idx = list.indexOfFirst { it.id == n.id }
        saveNotes(if (idx >= 0) list.toMutableList().also { it[idx] = n } else list + n)
    }

    @Synchronized
    fun deleteNote(id: Int) = saveNotes(_notes.value.filter { it.id != id })

    private fun saveNotes(list: List<Note>) {
        _notes.value = list
        saveList("notes", list.map { it.toJson() })
    }

    // ---- Chi tiêu ----
    @Synchronized
    fun upsertExpense(e: Expense) {
        val list = _expenses.value
        val idx = list.indexOfFirst { it.id == e.id }
        saveExpenses(if (idx >= 0) list.toMutableList().also { it[idx] = e } else list + e)
    }

    @Synchronized
    fun deleteExpense(id: Int) = saveExpenses(_expenses.value.filter { it.id != id })

    private fun saveExpenses(list: List<Expense>) {
        _expenses.value = list
        saveList("expenses", list.map { it.toJson() })
    }

    // ---- Điểm rèn luyện ----
    @Synchronized
    fun upsertDrl(t: DrlTerm) {
        val list = _drl.value
        val idx = list.indexOfFirst { it.id == t.id }
        saveDrl(if (idx >= 0) list.toMutableList().also { it[idx] = t } else list + t)
    }

    @Synchronized
    fun deleteDrl(id: Int) = saveDrl(_drl.value.filter { it.id != id })

    private fun saveDrl(list: List<DrlTerm>) {
        _drl.value = list
        saveList("drl", list.map { it.toJson() })
    }

    // ---- Kết quả học tập ----
    @Synchronized
    fun upsertCourse(c: Course) {
        val list = _courses.value
        val idx = list.indexOfFirst { it.id == c.id }
        saveCourses(if (idx >= 0) list.toMutableList().also { it[idx] = c } else list + c)
    }

    @Synchronized
    fun deleteCourse(id: Int) = saveCourses(_courses.value.filter { it.id != id })

    private fun saveCourses(list: List<Course>) {
        _courses.value = list
        saveList("courses", list.map { it.toJson() })
    }

    // ---- Sự kiện ĐRL ----
    @Synchronized
    fun upsertDrlEvent(e: DrlEvent) {
        val list = _drlEvents.value
        val idx = list.indexOfFirst { it.id == e.id }
        saveDrlEvents(if (idx >= 0) list.toMutableList().also { it[idx] = e } else list + e)
    }

    @Synchronized
    fun deleteDrlEvent(id: Int) = saveDrlEvents(_drlEvents.value.filter { it.id != id })

    private fun saveDrlEvents(list: List<DrlEvent>) {
        _drlEvents.value = list
        saveList("drl_events", list.map { it.toJson() })
    }

    // ---- JSON ----
    private fun saveList(key: String, list: List<JSONObject>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun <T> loadList(key: String, parse: (JSONObject) -> T): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull {
                try { parse(arr.getJSONObject(it)) } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    companion object {
        @Volatile
        private var instance: Repo? = null

        fun get(context: Context): Repo = instance ?: synchronized(this) {
            instance ?: Repo(context.applicationContext).also {
                Lang.init(context)
                instance = it
            }
        }
    }
}
