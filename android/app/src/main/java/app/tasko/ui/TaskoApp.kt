package app.tasko.ui

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import app.tasko.data.Category
import app.tasko.data.HabitItem
import app.tasko.data.Prefs
import app.tasko.data.Project
import app.tasko.data.TaskItem
import app.tasko.data.categoryColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskoApp() {
    val context = LocalContext.current
    val model: TaskoModel = viewModel(
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(context.applicationContext as Application),
    )
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, model) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) model.load()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, surface = colors.surface)
    } else {
        lightColorScheme(primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, surface = colors.surface)
    }
    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = colors.bg) {
            if (model.state.needsServer) ServerScreen(model, colors) else Home(model, colors)
        }
    }
}

@Composable
private fun ServerScreen(model: TaskoModel, colors: TaskoColors) {
    var value by remember { mutableStateOf(Prefs.baseUrl(LocalContext.current)) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Tasko", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 28.sp)
        Spacer(Modifier.height(12.dp))
        Text("Enter the server address on your network.", color = colors.ink, fontFamily = Plex, fontSize = 18.sp)
        Spacer(Modifier.height(20.dp))
        Field(value, { value = it }, "http://192.168.1.10:8787", colors, KeyboardType.Uri)
        if (message.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(message, color = colors.danger, fontFamily = Plex)
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Continue", colors) {
            scope.launch { message = model.saveServer(value).orEmpty() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Home(model: TaskoModel, colors: TaskoColors) {
    val state = model.state
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Tasko", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Text(
                "Manage",
                color = colors.accent,
                fontFamily = Plex,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { model.openManage() }.padding(vertical = 12.dp),
            )
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val projectLabel = when (state.projectId) {
                null -> "All projects"
                "none" -> "No project"
                else -> state.projects.find { it.id == state.projectId }?.name ?: "All projects"
            }
            val category = state.categories.find { it.id == state.categoryId }
            Chip(projectLabel, state.menu == "project", colors) { model.toggleMenu("project") }
            Chip(category?.name ?: "All categories", state.menu == "category", colors, category?.color) { model.toggleMenu("category") }
            Chip(if (state.status == "open") "Open" else "Done", state.status == "done", colors) { model.toggleStatus() }
            val whenLabel = if (state.tab == "habits") "Today" else when (state.whenFilter) {
                "today" -> "Today"
                "overdue" -> "Overdue"
                else -> "Any time"
            }
            Chip(whenLabel, state.tab == "habits" || state.whenFilter != "any", colors) { model.cycleWhen() }
        }
        if (state.menu == "project") {
            Column(Modifier.padding(horizontal = 12.dp)) {
                Choice("All projects", state.projectId == null, colors) { model.setProject(null) }
                if (state.tab == "habits") Choice("No project", state.projectId == "none", colors) { model.setProject("none") }
                state.projects.forEach { project ->
                    Choice(project.name, state.projectId == project.id, colors) { model.setProject(project.id) }
                }
            }
        }
        if (state.menu == "category") {
            Column(Modifier.padding(horizontal = 12.dp)) {
                Choice("All categories", state.categoryId == null, colors) { model.setCategory(null) }
                state.categories.forEach { category ->
                    Choice(category.name, state.categoryId == category.id, colors, category.color) { model.setCategory(category.id) }
                }
            }
        }
        val itemsEmpty = if (state.tab == "tasks") state.tasks.isEmpty() else state.habits.isEmpty()
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.error != null && itemsEmpty -> Empty(state.error, "Retry", colors) { model.load() }
                state.loading && itemsEmpty -> Unit
                itemsEmpty -> {
                    val extra = state.projectId != null || state.categoryId != null || (state.tab == "tasks" && state.whenFilter != "any")
                    when {
                        extra -> Empty("Nothing matches.", "Clear filters", colors) { model.clearFilters() }
                        state.status == "done" -> Empty("Nothing finished.", "Show open", colors) { model.toggleStatus() }
                        state.tab == "habits" -> Empty("No habits yet.", "Add a habit", colors) { model.openNew() }
                        else -> Empty("Nothing open.", "Add a task", colors) { model.openNew() }
                    }
                }
                state.tab == "tasks" -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(state.tasks, key = { it.id }) { task ->
                        TaskRow(task, colors, onToggle = { scope.launch { model.toggleTask(task.id) } }, onOpen = { model.openTask(task.id) })
                    }
                }
                else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                    items(state.habits, key = { it.id }) { habit ->
                        HabitRow(habit, colors, onToggle = { scope.launch { model.toggleHabit(habit.id) } }, onOpen = { model.openHabit(habit.id) })
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TabButton("Tasks", state.tab == "tasks", colors) { model.setTab("tasks") }
            TabButton("Habits", state.tab == "habits", colors) { model.setTab("habits") }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier.size(56.dp).clip(CircleShape).background(colors.accent).clickable { model.openNew() },
                contentAlignment = Alignment.Center,
            ) {
                Text("+", color = colors.onAccent, fontSize = 28.sp, fontFamily = Plex)
            }
        }
    }
    if (state.sheet != null) {
        ModalBottomSheet(
            onDismissRequest = { model.closeSheet() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface,
        ) {
            when (state.sheet) {
                "task" -> TaskEditor(model, state.tasks.find { it.id == state.editingTaskId }, state.projects, state.categories, colors)
                "habit" -> HabitEditor(model, state.habits.find { it.id == state.editingHabitId }, state.projects, state.categories, colors)
                "manage" -> ManageEditor(model, state.projects, state.categories, colors)
            }
        }
    }
}

@Composable
private fun TaskRow(task: TaskItem, colors: TaskoColors, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Check(task.done, colors, onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                task.title,
                color = if (task.done) colors.muted else colors.ink,
                fontFamily = Plex,
                fontWeight = if (task.done) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
            )
            Meta(task.category?.color, task.category?.name, task.project.name, task.dueOn?.let { dueLabel(it) }, colors)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

@Composable
private fun HabitRow(habit: HabitItem, colors: TaskoColors, onToggle: () -> Unit, onOpen: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Check(habit.doneToday, colors, onToggle)
        Column(Modifier.weight(1f).clickable(onClick = onOpen).padding(vertical = 10.dp)) {
            Text(
                habit.title,
                color = if (habit.doneToday) colors.muted else colors.ink,
                fontFamily = Plex,
                fontWeight = if (habit.doneToday) FontWeight.Normal else FontWeight.SemiBold,
                textDecoration = if (habit.doneToday) TextDecoration.LineThrough else null,
            )
            Meta(habit.category?.color, habit.category?.name, habit.project?.name ?: "No project", null, colors)
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
}

@Composable
private fun Meta(color: String?, category: String?, project: String, due: String?, colors: TaskoColors) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 2.dp)) {
        if (color != null && category != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dot(color)
                Spacer(Modifier.width(6.dp))
                Text(category, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
            }
        }
        Text(project, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
        if (due != null) Text(due, color = colors.muted, fontFamily = Plex, fontSize = 14.sp)
    }
}

@Composable
private fun Check(done: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (done) colors.accent else Color.Transparent)
                .border(2.dp, if (done) colors.accent else colors.ink, RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Text("✓", color = colors.onAccent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, colors: TaskoColors, dot: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else Color.Transparent)
            .border(1.dp, if (selected) colors.accent else colors.line, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Dot(if (selected) "#F4FFFA" else dot)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = Plex)
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, colors: TaskoColors, dot: String? = null, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(if (selected) colors.accent else Color.Transparent).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (dot != null) {
            Dot(if (selected) "#F4FFFA" else dot)
            Spacer(Modifier.width(8.dp))
        }
        Text(label, color = if (selected) colors.onAccent else colors.ink, fontFamily = Plex, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun Dot(hex: String) {
    val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.Gray)
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}

@Composable
private fun Empty(sentence: String, action: String, colors: TaskoColors, onClick: () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 48.dp)) {
        Text(sentence, color = colors.ink, fontFamily = Plex, fontSize = 20.sp)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(action, colors, onClick)
    }
}

@Composable
private fun PrimaryButton(text: String, colors: TaskoColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().height(56.dp).clip(CircleShape).background(colors.accent).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, placeholder: String, colors: TaskoColors, keyboard: KeyboardType = KeyboardType.Text) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.ink, fontFamily = Plex, fontSize = 18.sp),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(colors.bg).border(1.dp, colors.line, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = colors.muted, fontFamily = Plex, fontSize = 18.sp)
                inner()
            }
        },
    )
}

@Composable
private fun TaskEditor(model: TaskoModel, task: TaskItem?, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    var title by remember(task?.id) { mutableStateOf(task?.title ?: "") }
    var projectId by remember(task?.id) { mutableStateOf(task?.project?.id ?: projects.firstOrNull()?.id) }
    var newProject by remember(task?.id) { mutableStateOf(projects.isEmpty()) }
    var projectName by remember(task?.id) { mutableStateOf("") }
    var categoryId by remember(task?.id) { mutableStateOf(task?.category?.id) }
    var newCategory by remember(task?.id) { mutableStateOf(false) }
    var categoryName by remember(task?.id) { mutableStateOf("") }
    var color by remember(task?.id) { mutableStateOf(categoryColors.first()) }
    var dueOn by remember(task?.id) { mutableStateOf(task?.dueOn) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(if (task == null) "New task" else "Edit task", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Field(title, { title = it }, "What do you want to do?", colors)
        SectionLabel("Project", colors)
        projects.forEach { project ->
            Choice(project.name, !newProject && projectId == project.id, colors) { newProject = false; projectId = project.id }
        }
        Choice("New project", newProject, colors) { newProject = true; projectId = null }
        if (newProject) {
            Spacer(Modifier.height(8.dp))
            Field(projectName, { projectName = it }, "Project name", colors)
        }
        CategoryPicker(categories, categoryId, newCategory, categoryName, color, colors, { newCategory = false; categoryId = it }, { newCategory = true }, { categoryName = it }, { color = it })
        SectionLabel("Due", colors)
        DueField(dueOn, colors) { dueOn = it }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (task == null) "Add" else "Save", colors) {
            scope.launch {
                message = model.saveTask(
                    title,
                    if (newProject) null else projectId,
                    if (newProject) projectName else null,
                    if (newCategory) null else categoryId,
                    if (newCategory) categoryName else null,
                    color,
                    dueOn,
                ).orEmpty()
            }
        }
        if (task != null) {
            TextButton(onClick = { scope.launch { if (model.deleteTask(task.id) == null) model.closeSheet() } }) {
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun HabitEditor(model: TaskoModel, habit: HabitItem?, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    var title by remember(habit?.id) { mutableStateOf(habit?.title ?: "") }
    var projectId by remember(habit?.id) { mutableStateOf(habit?.project?.id) }
    var newProject by remember(habit?.id) { mutableStateOf(false) }
    var projectName by remember(habit?.id) { mutableStateOf("") }
    var categoryId by remember(habit?.id) { mutableStateOf(habit?.category?.id) }
    var newCategory by remember(habit?.id) { mutableStateOf(false) }
    var categoryName by remember(habit?.id) { mutableStateOf("") }
    var color by remember(habit?.id) { mutableStateOf(categoryColors.first()) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(if (habit == null) "New habit" else "Edit habit", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        Field(title, { title = it }, "What do you want to do?", colors)
        SectionLabel("Project", colors)
        Choice("No project", !newProject && projectId == null, colors) { newProject = false; projectId = null }
        projects.forEach { project ->
            Choice(project.name, !newProject && projectId == project.id, colors) { newProject = false; projectId = project.id }
        }
        Choice("New project", newProject, colors) { newProject = true; projectId = null }
        if (newProject) {
            Spacer(Modifier.height(8.dp))
            Field(projectName, { projectName = it }, "Project name", colors)
        }
        CategoryPicker(categories, categoryId, newCategory, categoryName, color, colors, { newCategory = false; categoryId = it }, { newCategory = true }, { categoryName = it }, { color = it })
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(vertical = 8.dp))
        Spacer(Modifier.height(12.dp))
        PrimaryButton(if (habit == null) "Add" else "Save", colors) {
            scope.launch {
                message = model.saveHabit(
                    title,
                    if (newProject) null else projectId,
                    if (newProject) projectName else null,
                    if (newCategory) null else categoryId,
                    if (newCategory) categoryName else null,
                    color,
                ).orEmpty()
            }
        }
        if (habit != null) {
            TextButton(onClick = { scope.launch { if (model.deleteHabit(habit.id) == null) model.closeSheet() } }) {
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CategoryPicker(
    categories: List<Category>,
    categoryId: String?,
    creating: Boolean,
    name: String,
    color: String,
    colors: TaskoColors,
    onSelect: (String?) -> Unit,
    onCreate: () -> Unit,
    onName: (String) -> Unit,
    onColor: (String) -> Unit,
) {
    SectionLabel("Category", colors)
    Choice("None", !creating && categoryId == null, colors) { onSelect(null) }
    categories.forEach { category ->
        Choice(category.name, !creating && categoryId == category.id, colors, category.color) { onSelect(category.id) }
    }
    Choice("New category", creating, colors) { onCreate() }
    if (creating) {
        Spacer(Modifier.height(8.dp))
        Field(name, onName, "Category name", colors)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryColors.forEach { swatch ->
                Box(
                    Modifier.size(44.dp).clip(CircleShape).border(2.dp, if (color == swatch) colors.ink else Color.Transparent, CircleShape).clickable { onColor(swatch) },
                    contentAlignment = Alignment.Center,
                ) {
                    Dot(swatch)
                }
            }
        }
    }
}

@Composable
private fun ManageEditor(model: TaskoModel, projects: List<Project>, categories: List<Category>, colors: TaskoColors) {
    var server by remember { mutableStateOf(Prefs.baseUrl(LocalContext.current)) }
    var projectName by remember { mutableStateOf("") }
    var categoryName by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(categoryColors.first()) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.heightIn(max = 640.dp).verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Manage", color = colors.ink, fontFamily = Plex, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
        Spacer(Modifier.height(8.dp))
        Text("Deleting a project deletes its tasks. Habits stay, without a project.", color = colors.muted, fontFamily = Plex)
        SectionLabel("Server", colors)
        Field(server, { server = it }, "http://192.168.1.10:8787", colors, KeyboardType.Uri)
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Save server", colors) { scope.launch { message = model.saveServer(server).orEmpty() } }
        SectionLabel("Projects", colors)
        projects.forEach { project ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(project.name, color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f))
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { scope.launch { message = model.deleteProject(project.id).orEmpty() } }.padding(8.dp))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(projectName, { projectName = it }, "New project", colors) }
            Spacer(Modifier.width(8.dp))
            Text("Add", color = colors.onAccent, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(CircleShape).background(colors.accent).clickable {
                scope.launch {
                    message = model.addProject(projectName).orEmpty()
                    if (message.isBlank()) projectName = ""
                }
            }.padding(horizontal = 16.dp, vertical = 14.dp))
        }
        SectionLabel("Categories", colors)
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(category.color)
                Spacer(Modifier.width(8.dp))
                Text(category.name, color = colors.ink, fontFamily = Plex, modifier = Modifier.weight(1f))
                Text("Delete", color = colors.danger, fontFamily = Plex, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { scope.launch { message = model.deleteCategory(category.id).orEmpty() } }.padding(8.dp))
            }
        }
        Field(categoryName, { categoryName = it }, "New category", colors)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryColors.forEach { swatch ->
                Box(
                    Modifier.size(44.dp).clip(CircleShape).border(2.dp, if (color == swatch) colors.ink else Color.Transparent, CircleShape).clickable { color = swatch },
                    contentAlignment = Alignment.Center,
                ) { Dot(swatch) }
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton("Add category", colors) {
            scope.launch {
                message = model.addCategory(categoryName, color).orEmpty()
                if (message.isBlank()) categoryName = ""
            }
        }
        if (message.isNotBlank()) Text(message, color = colors.danger, fontFamily = Plex, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueField(dueOn: String?, colors: TaskoColors, onChange: (String?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Text(
        if (dueOn == null) "Add a date" else dueLabel(dueOn),
        color = colors.accent,
        fontFamily = Plex,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable { open = true }.padding(vertical = 12.dp),
    )
    if (open) {
        val picker = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = {
                    onChange(picker.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() })
                    open = false
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { onChange(null); open = false }) { Text("Clear") } },
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun SectionLabel(text: String, colors: TaskoColors) {
    Text(text, color = colors.muted, fontFamily = Plex, fontSize = 14.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
}

@Composable
private fun TabButton(label: String, selected: Boolean, colors: TaskoColors, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) colors.ink else colors.muted,
        fontFamily = Plex,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 16.dp),
    )
}

private fun dueLabel(dueOn: String): String {
    val today = LocalDate.now()
    val date = runCatching { LocalDate.parse(dueOn) }.getOrNull() ?: return dueOn
    if (date == today) return "Today"
    return date.format(DateTimeFormatter.ofPattern("d MMM"))
}
