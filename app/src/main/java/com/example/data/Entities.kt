package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val subjectTag: String,
    val sourceType: String,
    val localFilePath: String,
    val mimeType: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
    val previewText: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("bookId")]
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bookId: Long?,
    val bookTitle: String,
    val title: String,
    val styleCode: String,
    val difficultyCode: String,
    val customInstruction: String,
    val modeCode: String,
    val questionCount: Int,
    val questionTypesCsv: String,
    val questionsJson: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "exam_attempts",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["examId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("examId"), Index("bookId")]
)
data class ExamAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val examId: Long,
    val bookId: Long?,
    val bookTitle: String,
    val examTitle: String,
    val styleCode: String,
    val totalQuestions: Int,
    val earnedPoints: Double,
    val percentage: Int,
    val correctCount: Int,
    val partialCount: Int,
    val wrongCount: Int,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "question_results",
    foreignKeys = [
        ForeignKey(
            entity = ExamAttemptEntity::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("attemptId"), Index("topic"), Index("questionTypeCode")]
)
data class QuestionResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val attemptId: Long,
    val examId: Long,
    val bookId: Long?,
    val bookTitle: String,
    val questionId: String,
    val questionIndex: Int,
    val questionTypeCode: String,
    val styleCode: String,
    val topic: String,
    val prompt: String,
    val userAnswer: String,
    val modelAnswer: String,
    val explanation: String,
    val scorePercent: Int,
    val verdictCode: String,
    val feedback: String,
    val conceptA: String?,
    val conceptB: String?,
    val comparisonJson: String,
    val keyPointsJson: String,
    val answeredAt: Long = System.currentTimeMillis()
)
