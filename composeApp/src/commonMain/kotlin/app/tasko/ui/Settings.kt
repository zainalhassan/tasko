package app.tasko.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import app.tasko.UpdateSetting
import app.tasko.ReminderSetting
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tasko.core.ACTS
import app.tasko.core.Buzz
import app.tasko.core.Store

@Composable
private fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp).fillMaxWidth().card(), content = content)

@Composable
private fun Chevron() = Ic(P.NEXT, 20.dp, C.Muted, stroke = 2.2f)

@Composable
private fun OutlineButton(text: String, icon: @Composable (() -> Unit)?, height: Int = 48, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(height.dp).press { onClick() }.clip(RoundedCornerShape(14.dp)).background(C.White)
            .border(1.5.dp, C.Border, RoundedCornerShape(14.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        icon?.invoke()
        T(text, ts(15f, 750))
    }
}

@Composable
fun SettingsScreen(store: Store, accent: Color) {
    val d = store.data
    val name = d.name.trim()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 96.dp)) {
        Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBox(P.BACK, label = "Back to Today") { store.setNav("today", "pop") }
            T("Settings", ts(24f, 800, lineHeight = 30f, letterSpacing = -0.02f))
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 12.dp).fillMaxWidth().card().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PhotoAvatar(store, 56.dp, 23f, accent)
            Column(Modifier.weight(1f)) {
                T(name.ifEmpty { "You" }, ts(19f, 800, lineHeight = 24f, letterSpacing = -0.01f))
                T("@" + d.uname.ifEmpty { "username" }, ts(14f, 650, C.Muted))
                if (store.avatar != null) Box(Modifier.padding(top = 2.dp).offset(x = (-6).dp).height(32.dp).press { store.removePhoto() }.padding(horizontal = 6.dp), contentAlignment = Alignment.CenterStart) {
                    T("Remove photo", ts(13f, 750, C.RedText))
                }
            }
        }
        AccountCard(store, accent)
        Group {
            Row(Modifier.fillMaxWidth().tap { store.setNav("cats", "push") }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.a(0x1F)), contentAlignment = Alignment.Center) { Ic(P.TAG, 20.dp, accent, stroke = 2.2f) }
                Column(Modifier.weight(1f)) {
                    T("Categories", ts(15f, 750))
                    T(catCount(store), ts(13f, 600, C.Muted, lineHeight = 18f))
                }
                Row(Modifier.padding(end = 2.dp), horizontalArrangement = Arrangement.spacedBy((-3).dp)) {
                    d.cats.filter { it.parent == null }.take(5).forEach { c ->
                        Box(Modifier.size(16.dp).clip(CircleShape).background(C.White).padding(2.dp).clip(CircleShape).background(hex(c.color)))
                    }
                }
                Chevron()
            }
        }
        Group {
            Row(Modifier.fillMaxWidth().tap { store.openSheet("swipe") }.padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    T("Swipe actions", ts(15f, 750))
                    T("Right: " + d.swipe.right.joinToString(", ") { ACTS.getValue(it).task } + " · Left: " + d.swipe.left.joinToString(", ") { ACTS.getValue(it).task }, ts(13f, 600, C.Muted, lineHeight = 18f))
                }
                Chevron()
            }
        }
        Group {
            Column(Modifier.padding(16.dp, 14.dp)) {
                T("Appearance", ts(15f, 750))
                T("System follows your phone's dark mode", ts(13f, 600, C.Muted, lineHeight = 18f))
                Row(Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (k, label) ->
                        ChoiceChip(label, d.theme == k, Modifier.weight(1f)) {
                            if (d.theme != k) { store.buzz(Buzz.Tick); store.update { it.copy(theme = k) } }
                        }
                    }
                }
            }
        }
        Group {
            listOf(
                Triple("Week strip", "Show the calendar strip on Today", d.showStrip) to { store.update { it.copy(showStrip = !it.showStrip) } },
                Triple("Start week on Monday", "Turn off to start on Sunday", d.weekStart == 1) to { store.update { it.copy(weekStart = if (it.weekStart == 1) 0 else 1) } },
            ).forEachIndexed { i, (s, toggle) ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                Row(Modifier.fillMaxWidth().tap(role = Role.Switch) { toggle() }.padding(16.dp, 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        T(s.first, ts(15f, 750))
                        T(s.second, ts(13f, 600, C.Muted, lineHeight = 18f))
                    }
                    Toggle(s.third, accent)
                }
            }
        }
        Group {
            ReminderSetting()
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            UpdateSetting()
            Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
            Row(Modifier.fillMaxWidth().tap { store.step = 0 }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                T("Replay onboarding", ts(15f, 750), Modifier.weight(1f))
                Chevron()
            }
        }
    }
}

@Composable
private fun AccountCard(store: Store, accent: Color) {
    val acc = store.account
    var note by remember { mutableStateOf("") }
    Group {
        Column(Modifier.padding(16.dp)) {
            if (acc != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(C.Chip), contentAlignment = Alignment.Center) {
                        if (acc.provider == "google") GoogleG(20.dp) else Ic(P.MAIL, 20.dp, C.Ink, stroke = 2.2f)
                    }
                    Column(Modifier.weight(1f)) {
                        T(if (acc.provider == "google") "Signed in with Google" else "Signed in with email", ts(15f, 750))
                        val status = when (store.syncState) {
                            "syncing" -> "Syncing\u2026"
                            "offline" -> "Offline. Changes will sync when you\u2019re back online"
                            "ok" -> "Backed up and synced"
                            else -> "Connecting\u2026"
                        }
                        T(acc.email.ifEmpty { "Your account" } + " \u00b7 " + status, ts(13f, 600, C.Muted, lineHeight = 18f))
                    }
                    Box(Modifier.height(40.dp).press { store.signOut() }.clip(RoundedCornerShape(12.dp)).background(C.Chip).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        T("Sign out", ts(13.5f, 750))
                    }
                }
            } else {
                T("Your data stays on this phone", ts(15f, 750))
                T(
                    if (store.cloud != null) "Sign in to back up and sync across your devices." else "Accounts aren\u2019t set up in this build.",
                    ts(13f, 600, C.Muted, lineHeight = 19f), Modifier.padding(top = 2.dp, bottom = 14.dp),
                )
                if (store.cloud != null) {
                    OutlineButton("Sign in with Google", { GoogleG(18.dp) }) { note = ""; store.googleSignIn { msg -> if (msg != null) note = msg } }
                    Box(Modifier.height(8.dp))
                    OutlineButton("Sign in with email", { Ic(P.MAIL, 18.dp, C.Ink, stroke = 2.2f) }) {
                        store.emReturn = true; store.emMode = "signin"; store.emNote = ""; store.emError = ""; store.step = 1
                    }
                    if (note.isNotEmpty()) T(note, ts(13f, 650, C.Muted, lineHeight = 18f), Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

private fun catCount(store: Store): String {
    val cats = store.data.cats
    val top = cats.count { it.parent == null }
    val sub = cats.count { it.parent != null }
    return "$top " + (if (top == 1) "category" else "categories") + " · $sub " + (if (sub == 1) "subcategory" else "subcategories")
}

@Composable
fun CategoriesScreen(store: Store, accent: Color) {
    val d = store.data
    val open = d.tasks.filter { !it.done && !it.wont }
    fun meta(ids: List<String>): String {
        val nt = open.count { it.cat in ids }
        val nh = d.habits.count { it.cat in ids }
        return "$nt" + (if (nt == 1) " task" else " tasks") + " · $nh" + (if (nh == 1) " habit" else " habits")
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(Modifier.padding(start = 12.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconBox(P.BACK, label = "Back to Settings") { store.setNav("me", "pop") }
            Column(Modifier.weight(1f)) {
                T("Categories", ts(24f, 800, lineHeight = 30f, letterSpacing = -0.02f))
                T(catCount(store), ts(12.5f, 650, C.Muted, lineHeight = 17f))
            }
            Row(
                Modifier.height(40.dp).press { store.openSheet("cat") }.clip(RoundedCornerShape(12.dp)).background(accent.a(0x1F)).padding(start = 10.dp, end = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Ic(P.PLUS, 18.dp, accent, stroke = 2.6f)
                T("New", ts(14f, 800, C.AccentText))
            }
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (d.cats.isEmpty()) Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                T("No categories yet", ts(16f, 750))
                T("Group your tasks and habits with a colour and icon. Tap New to make one.", ts(13.5f, 550, C.Muted, lineHeight = 20f).copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center), Modifier.padding(top = 4.dp))
            }
            d.cats.filter { it.parent == null }.forEach { c ->
                val subs = d.cats.filter { it.parent == c.id }
                val isOpen = store.openCats[c.id] == true && subs.isNotEmpty()
                val color = hex(c.color)
                val inAnim = remember { Animatable(1f) }
                LaunchedEffect(store.newCat == c.id) { if (store.newCat == c.id) { inAnim.snapTo(0f); inAnim.animateTo(1f, M.smooth()) } }
                Column(
                    Modifier.fillMaxWidth().graphicsLayer {
                        alpha = inAnim.value; translationY = (1 - inAnim.value) * 10f * density
                        val s = 0.97f + 0.03f * inAnim.value; scaleX = s; scaleY = s
                    }.card(),
                ) {
                    Row(
                        Modifier.fillMaxWidth().tap(enabled = subs.isNotEmpty()) {
                            store.buzz(Buzz.Tick)
                            store.openCats[c.id] = !isOpen
                            store.newCat = null
                        }.padding(14.dp, 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(color.a(0x1F)), contentAlignment = Alignment.Center) { Ic(P.cat(c.icon), 22.dp, color) }
                        Column(Modifier.weight(1f)) {
                            T(c.name, ts(16f, 750, lineHeight = 21f))
                            T(meta(listOf(c.id) + subs.map { it.id }), ts(12.5f, 600, C.Muted, lineHeight = 17f))
                        }
                        if (subs.isNotEmpty()) {
                            val rot by animateFloatAsState(if (isOpen) 180f else 0f, M.bouncy(), label = "catchev")
                            Ic(P.CHEV_DOWN, 20.dp, C.Muted, Modifier.rotate(rot), stroke = 2.4f)
                        }
                    }
                    val h by animateDpAsState(if (isOpen) (subs.size * 46).dp else 0.dp, M.smooth(), label = "subH")
                    Column(Modifier.fillMaxWidth().height(h).clipToBounds()) {
                        subs.forEachIndexed { i, s ->
                            val op by animateFloatAsState(if (isOpen) 1f else 0f, tween(280, delayMillis = if (isOpen) 80 + i * 45 else 0), label = "so")
                            val y by animateFloatAsState(if (isOpen) 0f else -10f, androidx.compose.animation.core.spring(1f, 200f), label = "sy")
                            val dens = LocalDensity.current.density
                            Column(Modifier.graphicsLayer { alpha = op; translationY = y * dens }) {
                                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                                Row(Modifier.fillMaxWidth().height(45.dp).padding(start = 68.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Ic(P.cat(s.icon), 18.dp, hex(s.color))
                                    T(s.name, ts(14.5f, 650), Modifier.weight(1f))
                                    T(meta(listOf(s.id)), ts(12.5f, 600, C.Muted))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
