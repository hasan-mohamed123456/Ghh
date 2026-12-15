package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY createdAt DESC")
    fun observeBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun getBookById(id: Long): BookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: BookEntity): Long

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun deleteBookById(id: Long)
}

@Dao
interface ExamDao {
    @Query("SELECT * FROM exams ORDER BY createdAt DESC")
    fun observeExams(): Flow<List<ExamEntity>>

    @Query("SELECT * FROM exams WHERE id = :id")
    suspend fun getExamById(id: Long): ExamEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExam(exam: ExamEntity): Long

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun deleteExamById(id: Long)
}

@Dao
interface AnalyticsDao {
    @Query("SELECT * FROM exam_attempts ORDER BY completedAt DESC")
    fun observeAttempts(): Flow<List<ExamAttemptEntity>>

    @Query("SELECT * FROM question_results ORDER BY answeredAt DESC")
    fun observeAllQuestionResults(): Flow<List<QuestionResultEntity>>

    @Query("SELECT * FROM exam_attempts WHERE id = :attemptId")
    suspend fun getAttemptById(attemptId: Long): ExamAttemptEntity?

    @Query("SELECT * FROM question_results WHERE attemptId = :attemptId ORDER BY questionIndex ASC")
    suspend fun getResultsForAttempt(attemptId: Long): List<QuestionResultEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: ExamAttemptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuestionResults(results: List<QuestionResultEntity>)

    @Query("DELETE FROM exam_attempts WHERE id = :attemptId")
    suspend fun deleteAttemptById(attemptId: Long)
}
