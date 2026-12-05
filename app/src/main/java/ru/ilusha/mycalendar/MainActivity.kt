package ru.ilusha.mycalendar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SearchView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private val viewModel: TaskViewModel by viewModels()
    private lateinit var taskAdapter: TaskAdapter
    private lateinit var calendarAdapter: CalendarAdapter

    private val isoFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val displayDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))
    private val monthYearFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru"))

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(
                this,
                "Без разрешения уведомления о задачах не будут приходить",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreferences.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        AlarmScheduler.createNotificationChannel(this)
        requestNotificationPermissionIfNeeded()

        val searchView: SearchView = findViewById(R.id.search_view_tasks)
        val btnSort: Button = findViewById(R.id.btn_sort)
        val btnSettings: Button = findViewById(R.id.btn_settings)
        val textMonthYear: TextView = findViewById(R.id.text_month_year)
        val btnPrevMonth: Button = findViewById(R.id.btn_prev_month)
        val btnNextMonth: Button = findViewById(R.id.btn_next_month)
        val textSelectedDate: TextView = findViewById(R.id.text_selected_date)
        val calendarRecycler: RecyclerView = findViewById(R.id.recycler_view_calendar)
        val tasksRecycler: RecyclerView = findViewById(R.id.recycler_view_tasks)
        val textEmptyState: TextView = findViewById(R.id.text_empty_state)
        val fab: FloatingActionButton = findViewById(R.id.fab_add_task)

        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                viewModel.setSearchQuery(query.orEmpty())
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                viewModel.setSearchQuery(newText.orEmpty())
                return true
            }
        })

        btnSort.setOnClickListener { showSortDialog() }
        btnSettings.setOnClickListener { showThemeDialog() }

        calendarAdapter = CalendarAdapter { clickedDate ->
            viewModel.selectDate(clickedDate)
        }
        calendarRecycler.layoutManager = GridLayoutManager(this, 7)
        calendarRecycler.adapter = calendarAdapter

        btnPrevMonth.setOnClickListener { viewModel.previousMonth() }
        btnNextMonth.setOnClickListener { viewModel.nextMonth() }

        taskAdapter = TaskAdapter(
            onTaskClick = { clickedTask ->
                val intent = Intent(this, AddEditTaskActivity::class.java).apply {
                    putExtra(AddEditTaskActivity.EXTRA_TASK_ID, clickedTask.id)
                }
                startActivity(intent)
            },
            onTaskCheckedChange = { task, isChecked ->
                viewModel.updateTask(task.copy(isDone = isChecked))
            }
        )
        tasksRecycler.layoutManager = LinearLayoutManager(this)
        tasksRecycler.adapter = taskAdapter
        setupSwipeToDelete(tasksRecycler)

        fab.setOnClickListener {
            val selectedDateStr = viewModel.selectedDate.value.format(isoFormatter)
            val intent = Intent(this, AddEditTaskActivity::class.java).apply {
                putExtra(AddEditTaskActivity.EXTRA_INITIAL_DATE, selectedDateStr)
            }
            startActivity(intent)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    combine(
                        viewModel.currentMonth,
                        viewModel.selectedDate,
                        viewModel.datesWithTasks
                    ) { month, selected, taskDates ->
                        Triple(month, selected, taskDates)
                    }.collect { (month, selected, taskDates) ->
                        val monthTitle = month.format(monthYearFormatter)
                            .replaceFirstChar { it.uppercase() }
                        textMonthYear.text = monthTitle
                        textSelectedDate.text = "Задачи на ${selected.format(displayDateFormatter)}"
                        calendarAdapter.updateCalendar(month, selected, taskDates)
                    }
                }

                launch {
                    combine(
                        viewModel.tasksForSelectedDate,
                        viewModel.searchQuery
                    ) { tasks, query ->
                        Pair(tasks, query)
                    }.collect { (tasks, query) ->
                        taskAdapter.submitList(tasks)
                        if (tasks.isEmpty()) {
                            tasksRecycler.visibility = View.GONE
                            textEmptyState.visibility = View.VISIBLE
                            textEmptyState.text = if (query.isBlank()) {
                                "На этот день задач пока нет.\nНажмите +, чтобы добавить задачу."
                            } else {
                                "По запросу «$query» задач не найдено."
                            }
                        } else {
                            tasksRecycler.visibility = View.VISIBLE
                            textEmptyState.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    private fun showSortDialog() {
        val options = arrayOf(
            "По времени",
            "По алфавиту (А–Я)",
            "Сначала невыполненные"
        )
        val currentIndex = when (viewModel.sortMode.value) {
            SortMode.BY_TIME -> 0
            SortMode.BY_TITLE -> 1
            SortMode.UNDONE_FIRST -> 2
        }

        AlertDialog.Builder(this)
            .setTitle("Сортировка задач")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                val selectedMode = when (which) {
                    1 -> SortMode.BY_TITLE
                    2 -> SortMode.UNDONE_FIRST
                    else -> SortMode.BY_TIME
                }
                viewModel.setSortMode(selectedMode)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun showThemeDialog() {
        val options = arrayOf(
            "Светлая тема",
            "Тёмная тема",
            "Как в системе"
        )
        val currentMode = ThemePreferences.getThemeMode(this)
        val currentIndex = when (currentMode) {
            AppCompatDelegate.MODE_NIGHT_NO -> 0
            AppCompatDelegate.MODE_NIGHT_YES -> 1
            else -> 2
        }

        AlertDialog.Builder(this)
            .setTitle("Оформление приложения")
            .setSingleChoiceItems(options, currentIndex) { dialog, which ->
                val newMode = when (which) {
                    0 -> AppCompatDelegate.MODE_NIGHT_NO
                    1 -> AppCompatDelegate.MODE_NIGHT_YES
                    else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
                ThemePreferences.saveThemeMode(this, newMode)
                dialog.dismiss()
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupSwipeToDelete(recyclerView: RecyclerView) {
        val swipeCallback = object : ItemTouchHelper.SimpleCallback(
            0,
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
        ) {
            override fun onMove(
                rv: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder
            ): Boolean = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.bindingAdapterPosition
                if (position == RecyclerView.NO_POSITION) return

                val taskToDelete = taskAdapter.currentList[position]

                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Удаление задачи")
                    .setMessage("Удалить задачу «${taskToDelete.title}»?")
                    .setPositiveButton("Удалить") { _, _ ->
                        viewModel.deleteTask(taskToDelete)
                    }
                    .setNegativeButton("Отмена") { _, _ ->
                        taskAdapter.notifyItemChanged(position)
                    }
                    .setOnCancelListener {
                        taskAdapter.notifyItemChanged(position)
                    }
                    .show()
            }
        }

        ItemTouchHelper(swipeCallback).attachToRecyclerView(recyclerView)
    }
}