package com.prismtechbd.leveluptodo.pc

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Notification
import androidx.compose.ui.window.Tray
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberTrayState
import androidx.compose.ui.window.rememberWindowState
import com.prismtechbd.leveluptodo.data.Rules

fun main(args: Array<String>) {
    if (!Instance.claim()) return
    val startHidden = "--tray" in args
    application {
        val s by PcStore.state.collectAsState()
        var mainVisible by remember { mutableStateOf(!startHidden) }
        var miniVisible by remember { mutableStateOf(false) }
        var addRequest by remember { mutableIntStateOf(0) }
        var focusRequest by remember { mutableIntStateOf(0) }
        var front by remember { mutableIntStateOf(0) }
        var toldTray by remember { mutableStateOf(false) }
        val tray = rememberTrayState()
        val icon = painterResource("icon.png")
        val show by Instance.showRequests.collectAsState()

        LaunchedEffect(Unit) { Engine.run { t, m -> tray.sendNotification(Notification(t, m, Notification.Type.Info)) } }
        LaunchedEffect(show) { if (show > 0) { mainVisible = true; front++ } }

        val today = Rules.today()
        val planned = Rules.plannedToday(s, today)
        val done = Rules.doneDueToday(s, today)
        val streak = Rules.streak(s, today)
        fun open() { mainVisible = true; front++ }

        Tray(
            icon = icon,
            state = tray,
            tooltip = "Level Up To-Do · " + (if (planned > 0) "Goal $done/$planned" else "No goal today") + " · $streak-day streak",
            onAction = { open() },
            menu = {
                Item(if (planned > 0) "Today's goal: $done/$planned · 🔥 $streak" else "No goal today · 🔥 $streak", enabled = false, onClick = {})
                Separator()
                Item("Open Level Up To-Do", onClick = { open() })
                Item("Add task", onClick = { open(); addRequest++ })
                Item(if (s.session != null) "Open focus timer" else "Start focus", onClick = { open(); focusRequest++ })
                Item(if (miniVisible) "Hide mini window" else "Show mini window", onClick = { miniVisible = !miniVisible })
                Separator()
                Item("Exit", onClick = { exitApplication() })
            },
        )

        val mainState = rememberWindowState(size = DpSize(1120.dp, 780.dp), position = WindowPosition(Alignment.Center))
        Window(
            onCloseRequest = {
                mainVisible = false
                if (!toldTray) { toldTray = true; tray.sendNotification(Notification("Still running", "Level Up To-Do keeps your reminders going from the tray. Right-click its icon to exit.")) }
            },
            visible = mainVisible,
            state = mainState,
            title = "Level Up To-Do",
            icon = icon,
        ) {
            LaunchedEffect(front) { if (front > 0) { window.isMinimized = false; window.toFront(); window.requestFocus() } }
            window.minimumSize = java.awt.Dimension(820, 600)
            PcTheme(s.theme) {
                App(s, addRequest, focusRequest, miniVisible, onToggleMini = { miniVisible = !miniVisible })
            }
        }

        val miniState = rememberWindowState(size = DpSize(320.dp, 420.dp), position = WindowPosition(Alignment.BottomEnd))
        Window(
            onCloseRequest = { miniVisible = false },
            visible = miniVisible,
            state = miniState,
            title = "Level Up mini",
            icon = icon,
            undecorated = true,
            transparent = true,
            resizable = false,
            alwaysOnTop = true,
        ) {
            PcTheme(s.theme) {
                Mini(s, onClose = { miniVisible = false }, onOpen = { open() }, onAdd = { open(); addRequest++ }, onFocus = { open(); focusRequest++ })
            }
        }
    }
}
