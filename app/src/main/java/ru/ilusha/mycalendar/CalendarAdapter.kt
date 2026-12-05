package ru.ilusha.mycalendar

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class CalendarAdapter(
    private val onDayClick: (LocalDate) -> Unit
) : RecyclerView.Adapter<CalendarAdapter.DayViewHolder>() {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private var days: List<LocalDate?> = emptyList()
    private var selectedDate: LocalDate = LocalDate.now()
    private var datesWithTasks: Set<String> = emptySet()

    fun updateCalendar(
        month: YearMonth,
        selected: LocalDate,
        taskDates: Set<String>
    ) {
        selectedDate = selected
        datesWithTasks = taskDates

        val firstOfMonth = month.atDay(1)
        val leadingEmptyCells = firstOfMonth.dayOfWeek.value - 1
        val daysInMonth = month.lengthOfMonth()

        val list = mutableListOf<LocalDate?>()
        repeat(leadingEmptyCells) { list.add(null) }
        for (day in 1..daysInMonth) {
            list.add(month.atDay(day))
        }

        days = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_calendar_day, parent, false)
        return DayViewHolder(view)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val date = days[position]
        val context = holder.itemView.context

        if (date == null) {
            holder.dayNumber.text = ""
            holder.dayNumber.background = null
            holder.taskDot.visibility = View.INVISIBLE
            holder.itemView.setOnClickListener(null)
            return
        }

        holder.dayNumber.text = date.dayOfMonth.toString()

        val today = LocalDate.now()
        when (date) {
            selectedDate -> {
                holder.dayNumber.setBackgroundResource(R.drawable.bg_calendar_selected)
                holder.dayNumber.setTextColor(
                    ContextCompat.getColor(context, R.color.calendar_selected_text)
                )
            }
            today -> {
                holder.dayNumber.setBackgroundResource(R.drawable.bg_calendar_today)
                holder.dayNumber.setTextColor(
                    ContextCompat.getColor(context, R.color.text_primary)
                )
            }
            else -> {
                holder.dayNumber.background = null
                holder.dayNumber.setTextColor(
                    ContextCompat.getColor(context, R.color.text_primary)
                )
            }
        }

        val hasTasks = datesWithTasks.contains(date.format(dateFormatter))
        holder.taskDot.visibility = if (hasTasks) View.VISIBLE else View.INVISIBLE

        holder.itemView.setOnClickListener {
            onDayClick(date)
        }
    }

    override fun getItemCount(): Int = days.size

    class DayViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val dayNumber: TextView = itemView.findViewById(R.id.text_day_number)
        val taskDot: View = itemView.findViewById(R.id.view_task_dot)
    }
}