package com.alfleyla.zeituna.data.models

import kotlinx.serialization.Serializable

/** How far a student is in one kind of Arabic. Only the teacher can change it. */
@Serializable
data class StudentProgress(
    val kind: String,
    val level: String,
    val book_done: Boolean = false
)

/** A student as their teacher sees them. */
@Serializable
data class TeacherStudent(
    val user_id: String,
    val name: String,
    val courses: List<String> = emptyList(),
    val progress: List<StudentProgress> = emptyList()
)
