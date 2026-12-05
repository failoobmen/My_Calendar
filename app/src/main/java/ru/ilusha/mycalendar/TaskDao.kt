package ru.ilusha.mycalendar

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    @Query("SELECT * FROM tasks ORDER BY date ASC, time ASC")
    fun getAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): Task?

    @Query(
        "SELECT * FROM tasks " +
                "WHERE date = :date AND title LIKE '%' || :query || '%' " +
                "ORDER BY time ASC"
    )
    fun getByDateSortedByTime(date: String, query: String): Flow<List<Task>>

    @Query(
        "SELECT * FROM tasks " +
                "WHERE date = :date AND title LIKE '%' || :query || '%' " +
                "ORDER BY title COLLATE NOCASE ASC"
    )
    fun getByDateSortedByTitle(date: String, query: String): Flow<List<Task>>

    @Query(
        "SELECT * FROM tasks " +
                "WHERE date = :date AND title LIKE '%' || :query || '%' " +
                "ORDER BY isDone ASC, time ASC"
    )
    fun getByDateSortedUndoneFirst(date: String, query: String): Flow<List<Task>>

    @Query("SELECT DISTINCT date FROM tasks WHERE date LIKE :monthPrefix || '%'")
    fun getDatesWithTasks(monthPrefix: String): Flow<List<String>>
}