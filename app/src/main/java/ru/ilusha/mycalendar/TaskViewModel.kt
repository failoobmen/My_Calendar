package ru.ilusha.mycalendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalCoroutinesApi::class)
class TaskViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TaskRepository(application.applicationContext)
    private val alarmScheduler = AlarmScheduler(application.applicationContext)

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _currentMonth = MutableStateFlow(YearMonth.now())
    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortMode = MutableStateFlow(SortMode.BY_TIME)
    val sortMode: StateFlow<SortMode> = _sortMode.asStateFlow()

    val tasks: StateFlow<List<Task>> = repository.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasksForSelectedDate: StateFlow<List<Task>> = combine(
        _selectedDate,
        _searchQuery,
        _sortMode
    ) { date, query, sort ->
        Triple(date, query, sort)
    }.flatMapLatest { (date, query, sort) ->
        repository.getTasksForDate(date.format(dateFormatter), query.trim(), sort)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val datesWithTasks: StateFlow<Set<String>> = _currentMonth
        .flatMapLatest { month ->
            repository.getDatesWithTasks(month.format(monthFormatter))
        }
        .map { it.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun selectDate(date: LocalDate) {
        _selectedDate.value = date
        val monthOfDate = YearMonth.from(date)
        if (_currentMonth.value != monthOfDate) {
            _currentMonth.value = monthOfDate
        }
    }

    fun previousMonth() {
        _currentMonth.value = _currentMonth.value.minusMonths(1)
    }

    fun nextMonth() {
        _currentMonth.value = _currentMonth.value.plusMonths(1)
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSortMode(mode: SortMode) {
        _sortMode.value = mode
    }

    fun addTask(
        title: String,
        description: String,
        date: String,
        time: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val newTask = Task(title = title, description = description, date = date, time = time)
            val generatedId = repository.insert(newTask).toInt()
            alarmScheduler.schedule(newTask.copy(id = generatedId))
            onComplete()
        }
    }

    fun updateTask(task: Task, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            repository.update(task)
            alarmScheduler.cancel(task.id)
            if (!task.isDone) {
                alarmScheduler.schedule(task)
            }
            onComplete()
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            alarmScheduler.cancel(task.id)
            repository.delete(task)
        }
    }

    fun getTaskById(id: Int, onResult: (Task?) -> Unit) {
        viewModelScope.launch {
            val task = repository.getById(id)
            onResult(task)
        }
    }
}