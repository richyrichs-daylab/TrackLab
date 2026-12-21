package com.example.audiomix.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.example.audiomix.data.ProjectImage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class Taps {
    var count = 0
    var job: Job? = null
}

/** 1x tippen öffnet (nach kurzer Wartezeit), 3x tippen speichert das Projektbild. */
@Composable
fun rememberTripleTap(projectId: String, onOpen: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val open by rememberUpdatedState(onOpen)
    val taps = remember(projectId) { Taps() }
    return {
        taps.job?.cancel()
        if (++taps.count == 3) {
            taps.count = 0
            ProjectImage.export(context, projectId)
        } else {
            taps.job = scope.launch {
                delay(300)
                taps.count = 0
                open()
            }
        }
    }
}
