package com.example.app.domain.model

/**
 * A unit of work the user wants to track.
 *
 * Pure domain model: no framework, persistence or serialization annotations.
 */
data class Task(
    val id: String,
    val title: String,
    val isCompleted: Boolean,
)
