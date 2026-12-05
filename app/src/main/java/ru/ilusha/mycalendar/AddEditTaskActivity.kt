package ru.ilusha.mycalendar

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar
import java.util.Locale

class AddEditTaskActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TASK_ID = "EXTRA_TASK_ID"
        const val EXTRA_INITIAL_DATE = "EXTRA_INITIAL_DATE"
    }

    private val viewModel: TaskViewModel by viewModels()

    private lateinit var tilTitle: TextInputLayout
    private lateinit var tilDate: TextInputLayout
    private lateinit var tilTime: TextInputLayout
    private lateinit var titleInput: TextInputEditText
    private lateinit var descInput: TextInputEditText
    private lateinit var dateInput: TextInputEditText
    private lateinit var timeInput: TextInputEditText
    private lateinit var saveBtn: Button

    private var taskId: Int = -1
    private var currentIsDone: Boolean = false
    private val calendar = Calendar.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_edit_task)

        tilTitle = findViewById(R.id.til_title)
        tilDate = findViewById(R.id.til_date)
        tilTime = findViewById(R.id.til_time)
        titleInput = findViewById(R.id.edit_title)
        descInput = findViewById(R.id.edit_description)
        dateInput = findViewById(R.id.edit_date)
        timeInput = findViewById(R.id.edit_time)
        saveBtn = findViewById(R.id.button_save)

        taskId = intent.getIntExtra(EXTRA_TASK_ID, -1)

        if (taskId != -1) {
            title = "Редактировать задачу"
            saveBtn.text = "Сохранить изменения"
            loadTask(taskId)
        } else {
            title = "Новая задача"
            val initialDate = intent.getStringExtra(EXTRA_INITIAL_DATE)
            if (!initialDate.isNullOrBlank()) {
                dateInput.setText(initialDate)
                applyDateToCalendar(initialDate)
            } else {
                dateInput.setText(
                    formatDate(
                        calendar.get(Calendar.YEAR),
                        calendar.get(Calendar.MONTH),
                        calendar.get(Calendar.DAY_OF_MONTH)
                    )
                )
            }
        }

        titleInput.doAfterTextChanged { tilTitle.error = null }
        dateInput.doAfterTextChanged { tilDate.error = null }
        timeInput.doAfterTextChanged { tilTime.error = null }

        dateInput.setOnClickListener { showDatePicker() }
        timeInput.setOnClickListener { showTimePicker() }
        saveBtn.setOnClickListener { saveTask() }
    }

    private fun loadTask(id: Int) {
        viewModel.getTaskById(id) { task ->
            if (task != null) {
                currentIsDone = task.isDone
                titleInput.setText(task.title)
                descInput.setText(task.description)
                dateInput.setText(task.date)
                timeInput.setText(task.time)
                applyDateToCalendar(task.date)
                applyTimeToCalendar(task.time)
            }
        }
    }

    private fun applyDateToCalendar(dateStr: String) {
        val parts = dateStr.split("-")
        if (parts.size == 3) {
            val year = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            val day = parts[2].toIntOrNull()
            if (year != null && month != null && day != null) {
                calendar.set(year, month - 1, day)
            }
        }
    }

    private fun applyTimeToCalendar(timeStr: String) {
        val parts = timeStr.split(":")
        if (parts.size == 2) {
            val hour = parts[0].toIntOrNull()
            val minute = parts[1].toIntOrNull()
            if (hour != null && minute != null) {
                calendar.set(Calendar.HOUR_OF_DAY, hour)
                calendar.set(Calendar.MINUTE, minute)
            }
        }
    }

    private fun showDatePicker() {
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                calendar.set(year, month, dayOfMonth)
                dateInput.setText(formatDate(year, month, dayOfMonth))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    private fun showTimePicker() {
        TimePickerDialog(
            this,
            { _, hourOfDay, minute ->
                calendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                calendar.set(Calendar.MINUTE, minute)
                timeInput.setText(String.format(Locale.getDefault(), "%02d:%02d", hourOfDay, minute))
            },
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            true
        ).show()
    }

    private fun saveTask() {
        val title = titleInput.text?.toString()?.trim().orEmpty()
        val description = descInput.text?.toString()?.trim().orEmpty()
        val date = dateInput.text?.toString()?.trim().orEmpty()
        val time = timeInput.text?.toString()?.trim().orEmpty()

        var isValid = true
        if (title.isEmpty()) {
            tilTitle.error = "Введите название задачи"
            isValid = false
        }
        if (date.isEmpty()) {
            tilDate.error = "Выберите дату"
            isValid = false
        }
        if (time.isEmpty()) {
            tilTime.error = "Выберите время"
            isValid = false
        }
        if (!isValid) return

        saveBtn.isEnabled = false

        if (taskId == -1) {
            viewModel.addTask(title, description, date, time) {
                Toast.makeText(this, "Задача добавлена", Toast.LENGTH_SHORT).show()
                finish()
            }
        } else {
            viewModel.updateTask(
                Task(
                    id = taskId,
                    title = title,
                    description = description,
                    date = date,
                    time = time,
                    isDone = currentIsDone
                )
            ) {
                Toast.makeText(this, "Задача обновлена", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    private fun formatDate(year: Int, month: Int, day: Int): String {
        return String.format(Locale.getDefault(), "%04d-%02d-%02d", year, month + 1, day)
    }
}