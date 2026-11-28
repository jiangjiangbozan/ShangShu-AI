package com.example.aiagent.ui.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.aiagent.ui.components.EmptyState

/** 尚未实现的模块占位页：与全局空态同一套版式，避免出现第二种"没内容"的写法。 */
@Composable
fun PlaceholderScreen(title: String, description: String) {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            title = title,
            subtitle = description,
        )
    }
}
