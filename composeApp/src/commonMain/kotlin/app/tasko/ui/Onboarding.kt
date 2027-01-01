package app.tasko.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tasko.core.Store
import app.tasko.core.addDays

private val HeroShadow = Color(0x401E1E3C)

@Composable
private fun Floating(rot: Float, periodMs: Int, delayMs: Int, modifier: Modifier, content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "float")
    val y by t.animateFloat(0f, -9f, infiniteRepeatable(tween(periodMs / 2, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(delayMs)), label = "fy")
    Box(modifier.graphicsLayer { translationY = y * density; rotationZ = rot }) { content() }
}

@Composable
private fun Hero(store: Store, accent: Color) {
    Box(Modifier.fillMaxWidth().height(300.dp)) {
        // These mirror the real Today cards (same check, category icon, chips and badge).
        Floating(-6f, 6000, 0, Modifier.offset(8.dp, 36.dp)) {
            HeroCard(300.dp) {
                val green = hex("#2F9E67")
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { CheckCircle(true, green, 22.dp, 2.dp, 14.dp, null, animate = false) }
                T("Dentist", ts(15f, 650, C.Muted2, lineHeight = 20f, decoration = TextDecoration.LineThrough), Modifier.weight(1f), maxLines = 1)
                CategoryIcon("heart", "Health", green)
                TimeChip("14:00", P.CLOCK, done = true, overdue = false)
            }
        }
        Floating(5f, 7000, 2000, Modifier.align(Alignment.TopEnd).offset(0.dp, 128.dp)) {
            HeroCard(296.dp) {
                val purple = hex("#7C5CDB")
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    StepRing(4, purple, 34.dp, 3.dp, animate = false) { it < 3 }
                    CheckCircle(false, purple, 22.dp, 2.dp, 14.dp, null, animate = false)
                }
                Column(Modifier.weight(1f)) {
                    T("Read 20 pages", ts(15f, 650, lineHeight = 20f), maxLines = 1)
                    Row(Modifier.padding(top = 2.dp)) {
                        T("3", ts(12f, 800, lineHeight = 16f))
                        T("/4 today", ts(12f, 600, C.Muted, lineHeight = 16f), maxLines = 1)
                    }
                }
                StreakBadge(5, record = true)
                CategoryIcon("book", "Reading", purple)
            }
        }
        Floating(-2f, 8000, 4000, Modifier.offset(22.dp, 232.dp)) {
            Row(
                Modifier.shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = HeroShadow, spotColor = HeroShadow).background(C.White, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(0.9f, 1f, 0.6f, 1f, 0.75f, 0.3f, 0f).forEachIndexed { i, v ->
                    val mid = i == 3
                    Box(Modifier.size(32.dp).clip(CircleShape).background(if (mid) C.Ink else Color.Transparent), contentAlignment = Alignment.Center) {
                        Ring(v, if (mid) C.White else if (v >= 1f) C.Green2 else accent, if (mid) C.White.copy(alpha = 0.22f) else C.RingTrack, 32.dp, 2.5.dp, animate = false)
                        T("${store.today.addDays(i - 3).dayOfMonth}", ts(12.5f, 700, if (mid) C.White else C.Ink))
                    }
                }
            }
        }
    }
}

/** A card shaped like the ones on Today: 60dp tall, 16dp corners, a soft shadow. */
@Composable
private fun HeroCard(width: Dp, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.width(width).height(60.dp).shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = HeroShadow, spotColor = HeroShadow)
            .background(C.White, RoundedCornerShape(16.dp)).padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun OutlineBig(text: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).press { onClick() }.clip(RoundedCornerShape(16.dp)).background(C.White).border(1.5.dp, C.Border, RoundedCornerShape(16.dp)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) { icon(); T(text, ts(16f, 750)) }
}

@Composable
fun Welcome(store: Store, accent: Color) {
    var note by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 28.dp)) {
        Box(Modifier.weight(1f)) { Hero(store, accent) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(accent), contentAlignment = Alignment.Center) {
                Ic(P.LOGO_RING, 30.dp, C.OnColor.copy(alpha = 0.45f), stroke = 2.4f)
                Ic(P.LOGO_TICK, 30.dp, C.OnColor, stroke = 2.8f)
            }
            T("Tasko", ts(36f, 800, lineHeight = 40f, letterSpacing = -0.03f))
        }
        T("Your day in one calm list. Tasks to tick off, habits to keep going.", ts(17f, 550, C.Body3, lineHeight = 25f), Modifier.padding(top = 14.dp, bottom = 24.dp))
        OutlineBig("Continue with Google", { GoogleG(20.dp) }) { note = ""; store.googleSignIn { msg -> if (msg != null) note = msg } }
        Box(Modifier.height(10.dp))
        OutlineBig("Continue with email", { Ic(P.MAIL, 20.dp, C.Ink, stroke = 2.2f) }) { note = ""; store.emMode = "create"; store.emReturn = false; store.emNote = ""; store.emError = ""; store.step = 1 }
        AnimatedVisibility(note.isNotEmpty(), enter = expandVertically(M.smooth()) + fadeIn()) {
            T(note, ts(13.5f, 650, C.Muted, lineHeight = 19f), Modifier.padding(top = 10.dp))
        }
        Box(
            Modifier.padding(top = 6.dp).fillMaxWidth().height(50.dp).press { store.step = 2 },
            contentAlignment = Alignment.Center,
        ) { T("Continue without an account", ts(15f, 700, C.Body3)) }
    }
}

@Composable
private fun StepPage(store: Store, accent: Color, dots: Int?, onBack: () -> Unit = { obBack(store) }, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(C.Bg).statusBarsPadding().navigationBarsPadding().imePadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.offset(x = (-10).dp)) { IconBox(P.BACK, 44.dp, Color.Transparent, label = "Back") { onBack() } }
            Box(Modifier.weight(1f))
            if (dots != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.semantics { contentDescription = "Step $dots of 2" }) {
                (1..2).forEach { i -> Box(Modifier.size(if (i == dots) 22.dp else 6.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == dots) accent else C.Handle)) }
            }
        }
        content()
    }
}

/** Focuses a field once its page has slid in. */
@Composable
private fun autoFocus(active: Boolean): FocusRequester {
    val fr = remember { FocusRequester() }
    LaunchedEffect(active) { if (active) { delay(420); runCatching { fr.requestFocus() } } }
    return fr
}

fun obBack(store: Store) {
    store.step = when (store.step) {
        1 -> if (store.emReturn) { store.emReturn = false; 4 } else 0
        2 -> 0
        else -> maxOf(0, store.step - 1)
    }
}

@Composable
private fun Heading(title: String, intro: String) {
    T(title, ts(30f, 800, lineHeight = 36f, letterSpacing = -0.02f), Modifier.padding(top = 28.dp, bottom = 8.dp))
    T(intro, ts(15f, 550, C.Muted, lineHeight = 22f), Modifier.padding(bottom = 26.dp))
}

@Composable
private fun Field(
    label: String, value: String, placeholder: String, line: Color, size: Float, onChange: (String) -> Unit,
    prefix: String? = null, keyboard: KeyboardOptions = KeyboardOptions.Default, onDone: () -> Unit = {},
    password: Boolean = false, trailing: (@Composable () -> Unit)? = null, top: Dp = 0.dp, focus: FocusRequester? = null,
) {
    T(label.uppercase(), Label, Modifier.padding(top = top))
    val lc by animateColorAsState(line, tween(200), label = "line")
    Row(Modifier.padding(top = 6.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (prefix != null) T(prefix, ts(size, 700, C.Faint), Modifier.padding(start = 2.dp))
        Box(Modifier.weight(1f).padding(vertical = 10.dp, horizontal = 2.dp)) {
            if (value.isEmpty()) T(placeholder, ts(size, 700, C.Faint))
            BasicTextField(
                value, onChange, Modifier.fillMaxWidth().let { if (focus != null) it.focusRequester(focus) else it }.semantics { contentDescription = label }, textStyle = ts(size, 700), singleLine = true,
                cursorBrush = SolidColor(C.Accent), keyboardOptions = keyboard, keyboardActions = KeyboardActions(onDone = { onDone() }, onNext = { onDone() }),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            )
        }
        trailing?.invoke()
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(lc))
}

@Composable
fun EmailStep(store: Store, accent: Color) {
    val create = store.emMode == "create"
    val em = store.email.trim()
    val emailOk = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(em)
    val passOk = if (create) store.pass.length >= 8 else store.pass.isNotEmpty()
    StepPage(store, accent, null) {
        Heading(if (create) "Create your account" else "Welcome back", if (create) "Back up your tasks and habits, and use Tasko on your other devices." else "Sign in with the email you used before.")
        Field("Email", store.email, "you@example.com", if (em.isNotEmpty() && !emailOk) C.Red else if (em.isNotEmpty()) accent else C.Border, 20f,
            { store.email = it; store.emNote = ""; store.emError = "" }, keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next))
        Field("Password", store.pass, if (create) "At least 8 characters" else "Your password",
            if (store.pass.isNotEmpty()) (if (passOk) accent else C.Red) else C.Border, 20f, { store.pass = it; store.emNote = ""; store.emError = "" },
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done), password = !store.showPass, top = 22.dp,
            trailing = { IconBox(if (store.showPass) P.EYE_OFF else P.EYE, 44.dp, Color.Transparent, C.Muted, 20.dp, 2.2f, 12.dp, if (store.showPass) "Hide password" else "Show password") { store.showPass = !store.showPass } })
        val msg = when {
            store.emError.isNotEmpty() -> store.emError
            store.emNote.isNotEmpty() -> store.emNote
            em.isNotEmpty() && !emailOk -> "Enter a full email address, like name@example.com"
            create && store.pass.isNotEmpty() && !passOk -> "${8 - store.pass.length} more characters needed"
            else -> ""
        }
        T(msg, ts(13.5f, 650, if (store.emNote.isNotEmpty() && store.emError.isEmpty()) C.Green else C.RedText, lineHeight = 19f), Modifier.padding(top = 10.dp).heightIn(min = 20.dp))
        if (!create) Box(Modifier.offset(x = (-8).dp).height(40.dp).press { store.forgotPassword() }.padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
            T("Forgot password?", ts(14f, 750, C.AccentText))
        }
        Box(Modifier.weight(1f))
        PrimaryButton(
            if (store.emBusy) (if (create) "Creating account\u2026" else "Signing in\u2026") else if (create) "Create account" else "Sign in",
            accent, enabled = emailOk && passOk && !store.emBusy,
        ) { store.emailSubmit() }
        Row(
            Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp).press { store.emMode = if (create) "signin" else "create"; store.emNote = ""; store.emError = "" },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
        ) {
            T(if (create) "Already have an account? " else "New to Tasko? ", ts(14.5f, 650, C.Body3))
            T(if (create) "Sign in" else "Create an account", ts(14.5f, 800, C.AccentText))
        }
    }
}

@Composable
fun NameStep(store: Store, accent: Color) {
    val name = store.nameInput.trim()
    val fr = autoFocus(store.step == 2)
    StepPage(store, accent, 1) {
        store.account?.let { acc ->
            Row(
                Modifier.padding(top = 24.dp).height(32.dp).clip(RoundedCornerShape(10.dp)).background(C.White).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (acc.provider == "google") GoogleG(16.dp) else Ic(P.MAIL, 16.dp, C.Body3, stroke = 2.2f)
                T(if (acc.provider == "google") "Signed in with Google" else "Signed in as ${acc.email}", ts(13f, 650, C.Body3), maxLines = 1)
            }
        }
        Heading("What should we call you?", "This is how Tasko greets you each day. Tap the circle to add a photo.")
        Box(Modifier.padding(top = 20.dp)) { PhotoAvatar(store, 72.dp, 28f, accent, name = store.nameInput) }
        Field("Name", store.nameInput, "Your first name", if (name.isNotEmpty()) accent else C.Border, 24f, { store.nameInput = it },
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next), onDone = { if (name.isNotEmpty()) store.step = 3 }, focus = fr)
        Box(Modifier.weight(1f))
        PrimaryButton("Continue", accent, enabled = name.isNotEmpty()) { store.step = 3 }
    }
}

@Composable
fun UsernameStep(store: Store, accent: Color) {
    val un = store.unameInput
    val us = store.unameState
    val fr = autoFocus(store.step == 3)
    StepPage(store, accent, 2) {
        Heading("Pick a username", "People will use it to invite you to shared categories.")
        Field("Username", un, "username",
            when (us) { "ok", "free" -> C.Green2; "taken" -> C.Red; else -> if (un.isNotEmpty()) accent else C.Border }, 24f,
            { store.checkUsername(it.lowercase().filterNot { c -> c.isWhitespace() }) }, prefix = "@",
            keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
            onDone = { if (us == "ok" || us == "free") store.finishOnboarding() }, focus = fr)
        val msg = when (us) {
            "checking" -> "Checking\u2026"; "free" -> "\u2713 @$un is available"; "ok" -> "\u2713 @$un looks good"; "taken" -> "@$un is taken"
            "invalid" -> "Use 3\u201320 letters, numbers, dots or underscores"; else -> ""
        }
        T(msg, ts(13.5f, 650, when (us) { "ok", "free" -> C.Green; "taken" -> C.Red; else -> C.Muted }), Modifier.padding(top = 10.dp).heightIn(min = 20.dp))
        Box(Modifier.weight(1f))
        PrimaryButton("Start using Tasko", accent, enabled = us == "ok" || us == "free") { store.finishOnboarding() }
    }
}
