package app.tasko.ui.mochy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.tasko.ui.DayHome
import app.tasko.ui.TaskoColors
import app.tasko.ui.TaskoModel

@Composable
internal fun MochyDayHome(
    model: TaskoModel,
    colors: TaskoColors,
    displayName: String,
    themeMode: String,
    onTheme: (String) -> Unit,
    onNamed: (String) -> Unit,
    onLayout: (Boolean) -> Unit,
) {
    CompositionLocalProvider(LocalMochyLayout provides true) {
        DayHome(
            model = model,
            colors = colors,
            displayName = displayName,
            themeMode = themeMode,
            onTheme = onTheme,
            onNamed = onNamed,
            mochyLayout = true,
            onLayout = onLayout,
        )
    }
}
