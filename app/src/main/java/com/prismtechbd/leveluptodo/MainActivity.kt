package com.prismtechbd.leveluptodo

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import com.prismtechbd.leveluptodo.data.Store
import com.prismtechbd.leveluptodo.ui.LevelUpTheme
import com.prismtechbd.leveluptodo.ui.TodoScreen

class MainActivity : ComponentActivity() {
    private val addRequests = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(EXTRA_ADD, false) == true) addRequests.intValue++
        setContent {
            val state by Store.flow(this).collectAsState(initial = null)
            LevelUpTheme(state?.theme) {
                val n = addRequests.intValue
                key(n) { TodoScreen(focusAdd = n > 0) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_ADD, false)) addRequests.intValue++
    }

    companion object {
        const val EXTRA_ADD = "add"
    }
}
