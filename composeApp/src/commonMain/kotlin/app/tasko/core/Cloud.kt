package app.tasko.core

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.postgrest.query.filter.FilterOperator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Where the app's Supabase project lives. Both values are public. */
class CloudConfig(val url: String, val publishableKey: String) {
    val ok get() = url.startsWith("https://") && publishableKey.isNotBlank()
}

/** Who is signed in. */
data class Account(val id: String, val email: String, val provider: String)

// ---------- rows, as stored in Postgres ----------

@Serializable
data class CatRow(
    @SerialName("user_id") val userId: String,
    val id: String,
    val name: String = "",
    val color: String = "#2E7CF6",
    val icon: String = "star",
    val parent: String? = null,
    val position: Int = 0,
    val deleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class TaskRow(
    @SerialName("user_id") val userId: String,
    val id: String,
    val title: String = "",
    val cat: String = "",
    /** Null for a task with no date. */
    val date: String? = null,
    val time: String? = null,
    val prio: String? = null,
    val loc: String? = null,
    val notes: String? = null,
    val done: Boolean = false,
    val wont: Boolean = false,
    @SerialName("done_on") val doneOn: String? = null,
    @SerialName("done_at") val doneAt: Long? = null,
    val subs: List<Sub> = emptyList(),
    val deleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault
    @SerialName("reminder_minutes") val reminderMinutes: List<Int> = listOf(0),
)

@Serializable
data class HabitRow(
    @SerialName("user_id") val userId: String,
    val id: String,
    val title: String = "",
    val cat: String = "",
    val target: Int = 1,
    val period: String = "day",
    val time: String? = null,
    val reminders: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val since: String = "",
    val deleted: Boolean = false,
    @SerialName("updated_at") val updatedAt: String? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault
    @SerialName("reminder_minutes") val reminderMinutes: List<Int> = listOf(0),
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault
    @SerialName("day_times") val dayTimes: Map<String, String> = emptyMap(),
)

@Serializable
data class MarkRow(
    @SerialName("user_id") val userId: String,
    val key: String,
    val count: Int = 0,
    val skipped: Boolean = false,
    val steps: List<Int> = emptyList(),
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class ProfileRow(
    val id: String,
    val name: String = "",
    val username: String? = null,
    val settings: JsonObject = JsonObject(emptyMap()),
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class AvatarRow(@SerialName("avatar_version") val version: Long? = null)

/** A friendly message for a failed sign-in or sync call. */
fun authMessage(e: Throwable, email: String = ""): String {
    val m = (e.message ?: "").lowercase()
    return when {
        "invalid login credentials" in m || "invalid_credentials" in m -> "That email and password don\u2019t match."
        "email not confirmed" in m -> "Confirm your email first: open the link we sent to $email."
        "already registered" in m || "user_already_exists" in m -> "There\u2019s already an account for this email. Sign in instead."
        "weak" in m && "password" in m -> "Choose a stronger password: at least 8 characters."
        "rate limit" in m || "too many" in m -> "Too many tries. Wait a minute and try again."
        "unable to resolve host" in m || "failed to connect" in m || "timeout" in m || "network" in m || "connect" in m ->
            "Can\u2019t reach Tasko\u2019s server. Check your connection."
        else -> "Something went wrong. Try again."
    }
}

/** Thin wrapper over the Supabase client: auth, tables and realtime. */
class Cloud(config: CloudConfig) {
    val client: SupabaseClient = createSupabaseClient(config.url, config.publishableKey) {
        install(Auth) {
            scheme = "app.tasko"
            host = "auth-callback"
        }
        install(Postgrest)
        install(Realtime)
        install(io.github.jan.supabase.storage.Storage)
    }

    val status: StateFlow<SessionStatus> get() = client.auth.sessionStatus

    fun account(): Account? {
        val u = client.auth.currentUserOrNull() ?: return null
        val provider = (u.appMetadata?.get("provider")?.toString()?.trim('"')) ?: "email"
        return Account(u.id, u.email ?: "", if (provider == "google") "google" else "email")
    }

    /** Returns true when the account is ready now, false when the email needs confirming first. */
    suspend fun signUp(email: String, password: String): Boolean {
        client.auth.signUpWith(Email, redirectUrl = REDIRECT) {
            this.email = email
            this.password = password
        }
        return client.auth.currentSessionOrNull() != null
    }

    suspend fun signIn(email: String, password: String) {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    suspend fun signInWithGoogle(idToken: String, rawNonce: String) {
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
            nonce = rawNonce
        }
    }

    suspend fun resetPassword(email: String) = client.auth.resetPasswordForEmail(email, redirectUrl = REDIRECT)

    suspend fun signOut() = client.auth.signOut()

    suspend fun usernameAvailable(name: String): Boolean =
        client.postgrest.rpc("username_available", buildJsonObject { put("name", name) }).decodeAs<Boolean>()

    suspend fun profile(uid: String): ProfileRow? =
        client.from("profiles").select { filter { eq("id", uid) } }.decodeSingleOrNull<ProfileRow>()

    // ---------- sync ----------

    suspend fun upsertCats(rows: List<CatRow>) { if (rows.isNotEmpty()) client.from("categories").upsert(rows) { onConflict = "user_id,id" } }
    suspend fun upsertTasks(rows: List<TaskRow>) { if (rows.isNotEmpty()) client.from("tasks").upsert(rows) { onConflict = "user_id,id" } }
    suspend fun upsertHabits(rows: List<HabitRow>) { if (rows.isNotEmpty()) client.from("habits").upsert(rows) { onConflict = "user_id,id" } }
    suspend fun upsertMarks(rows: List<MarkRow>) { if (rows.isNotEmpty()) client.from("habit_marks").upsert(rows) { onConflict = "user_id,key" } }
    suspend fun upsertProfile(row: ProfileRow) { client.from("profiles").upsert(row) { onConflict = "id" } }

    // ---------- profile photo ----------

    private fun avatarPath(uid: String) = "$uid/avatar.jpg"
    private val avatars get() = client.storage.from("avatars")

    /** The account's photo version, or null if it has no photo. */
    suspend fun avatarVersion(uid: String): Long? =
        client.from("profiles").select(io.github.jan.supabase.postgrest.query.Columns.list("avatar_version")) { filter { eq("id", uid) } }
            .decodeSingleOrNull<AvatarRow>()?.version

    /** Uploads the photo, then records its version so other devices fetch it. */
    suspend fun uploadAvatar(uid: String, bytes: ByteArray, version: Long) {
        avatars.upload(avatarPath(uid), bytes) { upsert = true; contentType = io.ktor.http.ContentType.Image.JPEG }
        setAvatarVersion(uid, version)
    }

    /** Deletes the photo and clears its version. */
    suspend fun deleteAvatar(uid: String) {
        runCatching { avatars.delete(avatarPath(uid)) }
        setAvatarVersion(uid, null)
    }

    suspend fun downloadAvatar(uid: String): ByteArray = avatars.downloadAuthenticated(avatarPath(uid))

    private suspend fun setAvatarVersion(uid: String, version: Long?) {
        // Upsert only these two columns, so the name and settings are left alone.
        client.from("profiles").upsert(buildJsonObject { put("id", uid); put("avatar_version", version) }) { onConflict = "id" }
    }

    /** Marks rows as deleted, so other devices remove them too. */
    suspend fun markDeleted(table: String, uid: String, ids: List<String>) {
        if (ids.isEmpty()) return
        client.from(table).update({ set("deleted", true) }) {
            filter {
                eq("user_id", uid)
                isIn("id", ids)
            }
        }
    }

    private suspend inline fun <reified T : Any> changed(table: String, since: String?): List<T> =
        client.from(table).select {
            if (since != null) filter { gt("updated_at", since) }
            order("updated_at", Order.ASCENDING)
        }.decodeList<T>()

    suspend fun cats(since: String?) = changed<CatRow>("categories", since)
    suspend fun tasks(since: String?) = changed<TaskRow>("tasks", since)
    suspend fun habits(since: String?) = changed<HabitRow>("habits", since)
    suspend fun marks(since: String?) = changed<MarkRow>("habit_marks", since)

    /** Listens for this user's changes from other devices. */
    suspend fun listen(uid: String, scope: CoroutineScope, onChange: () -> Unit): RealtimeChannel {
        val ch = client.channel("tasko-$uid")
        listOf("categories", "tasks", "habits", "habit_marks").forEach { t ->
            ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                table = t
                filter("user_id", FilterOperator.EQ, uid)
            }.onEach { onChange() }.launchIn(scope)
        }
        ch.postgresChangeFlow<PostgresAction>(schema = "public") {
            table = "profiles"
            filter("id", FilterOperator.EQ, uid)
        }.onEach { onChange() }.launchIn(scope)
        ch.subscribe()
        return ch
    }

    suspend fun stopListening(ch: RealtimeChannel) = client.realtime.removeChannel(ch)

    companion object {
        const val REDIRECT = "app.tasko://auth-callback"
    }
}
