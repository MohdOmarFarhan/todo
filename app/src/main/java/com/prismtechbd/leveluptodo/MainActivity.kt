package com.prismtechbd.leveluptodo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.ui.AppScreen
import com.prismtechbd.leveluptodo.ui.LevelUpTheme

class MainActivity : ComponentActivity() {
    private val addRequests = mutableIntStateOf(0)
    private val focusRequests = mutableIntStateOf(0)
    private val openTask = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handle(intent)
        setContent {
            val state by androidx.compose.runtime.remember { Store.flow(this) }.collectAsState(initial = null)
            LevelUpTheme(state?.theme) {
                AppScreen(addRequest = addRequests.intValue, focusRequest = focusRequests.intValue, openTask = openTask.value)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_ADD, false) || intent.action == ACTION_ADD) addRequests.intValue++
        if (intent.getBooleanExtra(EXTRA_FOCUS, false) || intent.action == ACTION_FOCUS) focusRequests.intValue++
        val id = intent.getLongExtra(EXTRA_OPEN_TASK, -1)
        if (id >= 0) openTask.value = id
    }

    companion object {
        const val EXTRA_ADD = "add"
        const val EXTRA_FOCUS = "focus"
        const val EXTRA_OPEN_TASK = "openTask"
        const val ACTION_ADD = "com.prismtechbd.leveluptodo.ADD"
        const val ACTION_FOCUS = "com.prismtechbd.leveluptodo.FOCUS"
    }
}
