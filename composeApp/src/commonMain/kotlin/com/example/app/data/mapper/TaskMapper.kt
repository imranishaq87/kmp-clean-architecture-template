package com.example.app.data.mapper

import com.example.app.data.source.TaskDto
import com.example.app.domain.model.Task

internal fun TaskDto.toDomain(): Task = Task(id = id, title = title, isCompleted = completed)
