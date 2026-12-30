package com.hindianimestuff.app

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Lets any TopBar open the login dialog without every screen passing a callback down. */
val LocalOpenLogin = staticCompositionLocalOf<() -> Unit> { {} }

data class UserInfo(
    val uid: String, val email: String, val name: String,
    val idToken: String, val refreshToken: String, val expiresAt: Long
)

/** One "Recently watched" entry. k = "a" (anime) or "h" (HD movie / series); ep / s are the episode / season last watched. */
data class Hist(val k: String, val id: String, val ep: String, val s: String, val ts: Long)

/**
 * App-wide state: light/dark theme, logged-in user (Firebase Auth REST), watchlist (local + synced to
 * the account via Firestore REST) and recent searches.  Everything is persisted in SharedPreferences.
 */
object Store {
    private var prefs: SharedPreferences? = null
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val dark = mutableStateOf(true)
    val user = mutableStateOf<UserInfo?>(null)
    val watchlist = mutableStateOf<List<String>>(emptyList())
    val recent = mutableStateOf<List<String>>(emptyList())
    /** Recently watched (replaces the old Watchlist screen). Synced to users/{uid}.recent like the website. */
    val history = mutableStateOf<List<Hist>>(emptyList())

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("app", Context.MODE_PRIVATE)
        prefs = p
        dark.value = p.getBoolean("dark", true)
        watchlist.value = (p.getString("watchlist", "") ?: "").split(",").filter { it.isNotBlank() }
        recent.value = (p.getString("recent", "") ?: "").split("\n").filter { it.isNotBlank() }
        history.value = parseHistory(p.getString("history", "") ?: "")
        p.getString("user", null)?.let { s ->
            runCatching {
                val o = JSONObject(s)
                user.value = UserInfo(o.getString("uid"), o.optString("email"), o.optString("name"),
                    o.optString("idToken"), o.optString("refreshToken"), o.optLong("expiresAt"))
            }
            if (user.value != null) io.launch { runCatching { pullWatchlist() }; runCatching { pullHistory() } }
        }
    }

    /* ---------------- theme ---------------- */
    fun toggleDark() { dark.value = !dark.value; prefs?.edit()?.putBoolean("dark", dark.value)?.apply() }

    /* ---------------- recent searches ---------------- */
    fun addRecent(q: String) {
        val t = q.trim(); if (t.length < 2) return
        recent.value = (listOf(t) + recent.value.filter { !it.equals(t, true) }).take(8)
        prefs?.edit()?.putString("recent", recent.value.joinToString("\n"))?.apply()
    }
    fun clearRecent() { recent.value = emptyList(); prefs?.edit()?.remove("recent")?.apply() }

    /* ---------------- recently watched ---------------- */
    private fun parseHistory(s: String): List<Hist> = runCatching {
        val a = JSONArray(s.ifBlank { "[]" })
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val k = o.optString("k"); val id = o.optString("id")
            if (id.isBlank() || (k != "a" && k != "h")) null else Hist(k, id, o.optString("ep"), o.optString("s"), o.optLong("ts"))
        }
    }.getOrDefault(emptyList())

    private fun saveHistory(l: List<Hist>) {
        history.value = l
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("k", it.k).put("id", it.id).put("ep", it.ep).put("s", it.s).put("ts", it.ts)) }
        prefs?.edit()?.putString("history", a.toString())?.apply()
    }

    fun addHistory(k: String, id: String, ep: String = "", s: String = "") {
        val h = Hist(k, id, ep, s, System.currentTimeMillis())
        saveHistory((listOf(h) + history.value.filter { !(it.k == k && it.id == id) }).take(30))
        io.launch { runCatching { pushHistory() } }
    }
    fun removeHistory(k: String, id: String) {
        saveHistory(history.value.filter { !(it.k == k && it.id == id) })
        io.launch { runCatching { pushHistory() } }
    }
    fun clearHistory() { saveHistory(emptyList()); io.launch { runCatching { pushHistory() } } }

    /** "YYYY-MM-DD" today, and true only the first time it is asked on a given day (unique-visitor count). */
    fun today(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
    fun firstOpenToday(): Boolean {
        val p = prefs ?: return false
        val d = today()
        if (p.getString("ha_day", "") == d) return false
        p.edit().putString("ha_day", d).apply()
        return true
    }

    /* ---------------- watchlist ---------------- */
    fun inWatchlist(id: String) = id in watchlist.value
    fun toggleWatchlist(id: String): Boolean {
        val cur = watchlist.value.toMutableList()
        val added = if (cur.remove(id)) false else { cur.add(0, id); true }
        saveWatchlist(cur); io.launch { runCatching { pushWatchlist() } }
        return added
    }
    private fun saveWatchlist(l: List<String>) {
        watchlist.value = l
        prefs?.edit()?.putString("watchlist", l.joinToString(","))?.apply()
    }

    /* ---------------- Firebase Auth (REST) ---------------- */
    private fun http(method: String, url: String, body: String?, bearer: String? = null): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.requestMethod = if (method == "PATCH") "POST" else method          // PATCH via override header (older Android)
        if (method == "PATCH") c.setRequestProperty("X-HTTP-Method-Override", "PATCH")
        c.setRequestProperty("Content-Type", "application/json")
        if (bearer != null) c.setRequestProperty("Authorization", "Bearer $bearer")
        if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
        val code = c.responseCode
        val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        return code to text
    }

    private fun friendly(msg: String?): String = when {
        msg == null -> "Something went wrong. Check your internet."
        msg.startsWith("EMAIL_NOT_FOUND") -> "No account with this email. Tap Sign up."
        msg.startsWith("INVALID_PASSWORD") || msg.startsWith("INVALID_LOGIN_CREDENTIALS") -> "Email or password is wrong."
        msg.startsWith("EMAIL_EXISTS") -> "This email already has an account. Try logging in."
        msg.startsWith("WEAK_PASSWORD") -> "Password must be at least 6 characters."
        msg.startsWith("INVALID_EMAIL") -> "That email address isn't valid."
        msg.startsWith("TOO_MANY_ATTEMPTS") -> "Too many tries. Please wait a bit."
        msg.startsWith("OPERATION_NOT_ALLOWED") -> "Email/Password login isn't enabled in Firebase Console yet."
        msg.contains("API_KEY") || msg.contains("referer", true) -> "Firebase blocked this app (API key restriction): $msg"
        else -> msg
    }

    /** @return null on success, otherwise a message for the user */
    suspend fun signIn(email: String, password: String, create: Boolean): String? = withContext(Dispatchers.IO) {
        try {
            val ep = if (create) "signUp" else "signInWithPassword"
            val (code, text) = http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:$ep?key=${Config.FIREBASE_KEY}",
                JSONObject().put("email", email).put("password", password).put("returnSecureToken", true).toString())
            val j = JSONObject(text)
            if (code !in 200..299) return@withContext friendly(j.optJSONObject("error")?.optString("message"))
            val u = UserInfo(j.getString("localId"), j.optString("email", email), j.optString("displayName"),
                j.getString("idToken"), j.optString("refreshToken"),
                System.currentTimeMillis() + j.optString("expiresIn", "3600").toLong() * 1000)
            setUser(u)
            runCatching { pullWatchlist() }
            runCatching { pullHistory() }
            null
        } catch (e: Exception) { friendly(e.message) }
    }

    suspend fun sendReset(email: String): String? = withContext(Dispatchers.IO) {
        try {
            val (code, text) = http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:sendOobCode?key=${Config.FIREBASE_KEY}",
                JSONObject().put("requestType", "PASSWORD_RESET").put("email", email).toString())
            if (code in 200..299) null else friendly(JSONObject(text).optJSONObject("error")?.optString("message"))
        } catch (e: Exception) { friendly(e.message) }
    }

    fun signOut() { user.value = null; prefs?.edit()?.remove("user")?.apply() }

    private fun setUser(u: UserInfo) {
        user.value = u
        prefs?.edit()?.putString("user", JSONObject().put("uid", u.uid).put("email", u.email).put("name", u.name)
            .put("idToken", u.idToken).put("refreshToken", u.refreshToken).put("expiresAt", u.expiresAt).toString())?.apply()
    }

    private fun validToken(): String? {
        val u = user.value ?: return null
        if (System.currentTimeMillis() < u.expiresAt - 60_000) return u.idToken
        return try {
            val (code, text) = http("POST", "https://securetoken.googleapis.com/v1/token?key=${Config.FIREBASE_KEY}",
                JSONObject().put("grant_type", "refresh_token").put("refresh_token", u.refreshToken).toString())
            if (code !in 200..299) return null
            val j = JSONObject(text)
            val nu = u.copy(idToken = j.getString("id_token"), refreshToken = j.optString("refresh_token", u.refreshToken),
                expiresAt = System.currentTimeMillis() + j.optString("expires_in", "3600").toLong() * 1000)
            setUser(nu); nu.idToken
        } catch (e: Exception) { null }
    }

    /* ---------------- Firestore (REST): users/{uid}.watchlist ---------------- */
    private fun docUrl(uid: String) =
        "https://firestore.googleapis.com/v1/projects/${Config.FIREBASE_PROJECT}/databases/(default)/documents/users/$uid"

    private fun pullWatchlist() {
        val u = user.value ?: return
        val tok = validToken() ?: return
        val (code, text) = http("GET", docUrl(u.uid), null, tok)
        val cloud = ArrayList<String>()
        if (code in 200..299) {
            val vals = JSONObject(text).optJSONObject("fields")?.optJSONObject("watchlist")
                ?.optJSONObject("arrayValue")?.optJSONArray("values")
            if (vals != null) for (i in 0 until vals.length()) vals.getJSONObject(i).optString("stringValue").takeIf { it.isNotBlank() }?.let { cloud.add(it) }
        }
        val merged = (watchlist.value + cloud).distinct()
        saveWatchlist(merged)
        if (merged.size != cloud.size) pushWatchlist()
    }

    /** users/{uid}.recent  (array of {k,id,ep,s,ts}) - the same shape the website writes; newest per title wins. */
    private fun pullHistory() {
        val u = user.value ?: return
        val tok = validToken() ?: return
        val (code, text) = http("GET", docUrl(u.uid), null, tok)
        if (code !in 200..299) return
        val vals = JSONObject(text).optJSONObject("fields")?.optJSONObject("recent")?.optJSONObject("arrayValue")?.optJSONArray("values")
        val cloud = ArrayList<Hist>()
        if (vals != null) for (i in 0 until vals.length()) {
            val f = vals.getJSONObject(i).optJSONObject("mapValue")?.optJSONObject("fields") ?: continue
            fun str(n: String): String = f.optJSONObject(n)?.optString("stringValue") ?: ""
            val tsO = f.optJSONObject("ts")
            val ts = tsO?.optString("integerValue")?.toLongOrNull() ?: tsO?.optDouble("doubleValue", 0.0)?.toLong() ?: 0L
            val k = str("k"); val id = str("id")
            if (id.isNotBlank() && (k == "a" || k == "h")) cloud.add(Hist(k, id, str("ep"), str("s"), ts))
        }
        val best = HashMap<String, Hist>()
        (history.value + cloud).forEach { h -> val key = h.k + ":" + h.id; val o = best[key]; if (o == null || h.ts > o.ts) best[key] = h }
        val merged = best.values.sortedByDescending { it.ts }.take(30)
        saveHistory(merged)
        pushHistory()
    }

    private fun pushHistory() {
        val u = user.value ?: return
        val tok = validToken() ?: return
        val arr = JSONArray()
        history.value.forEach { h ->
            val f = JSONObject().put("k", JSONObject().put("stringValue", h.k)).put("id", JSONObject().put("stringValue", h.id))
                .put("ts", JSONObject().put("integerValue", h.ts.toString()))
            if (h.ep.isNotBlank()) f.put("ep", JSONObject().put("stringValue", h.ep))
            if (h.s.isNotBlank()) f.put("s", JSONObject().put("stringValue", h.s))
            arr.put(JSONObject().put("mapValue", JSONObject().put("fields", f)))
        }
        val body = JSONObject().put("fields", JSONObject().put("recent", JSONObject().put("arrayValue", JSONObject().put("values", arr)))).toString()
        http("PATCH", docUrl(u.uid) + "?updateMask.fieldPaths=recent", body, tok)
    }

    private fun pushWatchlist() {
        val u = user.value ?: return
        val tok = validToken() ?: return
        val arr = JSONArray(); watchlist.value.forEach { arr.put(JSONObject().put("stringValue", it)) }
        val body = JSONObject().put("fields", JSONObject().put("watchlist", JSONObject().put("arrayValue", JSONObject().put("values", arr)))).toString()
        http("PATCH", docUrl(u.uid) + "?updateMask.fieldPaths=watchlist", body, tok)   // needs Firestore rule for users/{uid}
    }
}

/**
 * Tiny view counter (same Firestore documents as the website's views.js): stats/total, stats/d-<day>, stats/p-<kind>-<id>.
 * Counted once per screen per app run. Only the admin can READ the numbers (firestore.rules) - see the hidden admin page.
 */
object Analytics {
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seen = HashSet<String>()

    fun hit(kind: String, id: String, title: String) {
        val key = "$kind:$id"
        synchronized(seen) { if (!seen.add(key)) return }
        val newToday = Store.firstOpenToday()
        io.launch { runCatching { send(kind, id.replace(Regex("[^A-Za-z0-9_\\-.]"), "_").take(100), title.take(100), newToday) } }
    }

    private fun write(base: String, doc: String, fields: JSONObject, unique: Boolean): JSONObject {
        val tr = org.json.JSONArray().put(JSONObject().put("fieldPath", "views").put("increment", JSONObject().put("integerValue", "1")))
        if (unique) tr.put(JSONObject().put("fieldPath", "uniques").put("increment", JSONObject().put("integerValue", "1")))
        val mask = org.json.JSONArray()
        fields.keys().forEach { mask.put(it) }
        return JSONObject().put("update", JSONObject().put("name", base + "stats/" + doc).put("fields", fields))
            .put("updateMask", JSONObject().put("fieldPaths", mask)).put("updateTransforms", tr)
    }

    private fun str(v: String) = JSONObject().put("stringValue", v)

    private fun send(kind: String, id: String, title: String, newToday: Boolean) {
        val base = "projects/${Config.FIREBASE_PROJECT}/databases/(default)/documents/"
        val day = Store.today()
        val writes = org.json.JSONArray()
            .put(write(base, "total", JSONObject().put("kind", str("total")), newToday))
            .put(write(base, "d-$day", JSONObject().put("kind", str("day")).put("date", str(day)), newToday))
            .put(write(base, "p-$kind-$id", JSONObject().put("kind", str(kind)).put("title", str(title)), false))
        val c = URL("https://firestore.googleapis.com/v1/projects/${Config.FIREBASE_PROJECT}/databases/(default)/documents:commit?key=${Config.FIREBASE_KEY}")
            .openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 10000
        c.requestMethod = "POST"
        c.setRequestProperty("Content-Type", "application/json")
        c.doOutput = true
        c.outputStream.use { it.write(JSONObject().put("writes", writes).toString().toByteArray()) }
        c.responseCode
        c.disconnect()
    }
}

/** EmailJS over plain REST (same call the website uses). Returns null when the mail was sent. */
object Mailer {
    suspend fun send(templateId: String, params: Map<String, String>): String? = withContext(Dispatchers.IO) {
        try {
            val name = params["from_name"] ?: "Visitor"; val msg = params["message"] ?: ""
            val p = JSONObject()
            params.forEach { (k, v) -> p.put(k, v) }
            // different templates use different variable names - send the common aliases too
            for (k in listOf("name", "user_name", "sender_name")) p.put(k, name)
            for (k in listOf("text", "comment", "body")) p.put(k, msg)
            p.put("title", params["page_title"] ?: ""); p.put("url", params["page_url"] ?: ""); p.put("link", params["page_url"] ?: "")
            p.put("subject", "HindiAnimestuff App: " + (params["page_title"] ?: "message"))
            val payload = JSONObject().put("service_id", Config.EMAILJS_SERVICE).put("template_id", templateId)
                .put("user_id", Config.EMAILJS_KEY).put("template_params", p)
            if (Config.EMAILJS_PRIVATE_KEY.isNotBlank()) payload.put("accessToken", Config.EMAILJS_PRIVATE_KEY)
            val c = URL("https://api.emailjs.com/api/v1.0/email/send").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.connectTimeout = 15000; c.readTimeout = 20000; c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(payload.toString().toByteArray()) }
            val code = c.responseCode
            if (code in 200..299) return@withContext null
            val t = (c.errorStream?.bufferedReader()?.use { it.readText() } ?: "").take(160)
            val low = t.lowercase()
            val hint = when {
                "non-browser" in low -> " - EmailJS Dashboard > Account > Security: turn ON 'Allow EmailJS API for non-browser applications'."
                "gmail" in low || "invalid grant" in low || "authentication" in low -> " - EmailJS > Email Services: reconnect the Gmail service."
                "address is empty" in low || "to email" in low -> " - EmailJS > Email Templates: fill 'To Email'."
                "public key" in low || "user_id" in low -> " - the EmailJS public key is wrong."
                else -> ""
            }
            "Email failed ($code): $t$hint"
        } catch (e: Exception) { "Email failed: ${e.message}" }
    }
}

/* ------------------------------------------------------------------------- */
/* Login dialog                                                              */
/* ------------------------------------------------------------------------- */
@Composable
fun LoginDialog(onDismiss: () -> Unit) {
    val user by Store.user
    val scope = rememberCoroutineScope()
    var signup by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val u = user
            if (u != null) {
                Box(Modifier.size(64.dp).clip(RoundedCornerShape(999.dp)).background(C.Accent), contentAlignment = Alignment.Center) {
                    Text((u.name.ifBlank { u.email }.firstOrNull() ?: '?').uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp)
                }
                Text(u.name.ifBlank { "Welcome back" }, color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(u.email, color = C.Muted, fontSize = 13.sp)
                Text("Recently watched: ${Store.history.value.size} titles · synced to your account", color = C.TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center)
                BigButton("Log out", R.drawable.ic_close, C.Surface3, C.Text, Modifier.fillMaxWidth()) { Store.signOut(); onDismiss() }
            } else {
                Text(if (signup) "Create account" else "Welcome back", color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text("Log in to sync your Watchlist on every device.", color = C.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                val colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = C.Text, unfocusedTextColor = C.Text, focusedBorderColor = C.Accent,
                    unfocusedBorderColor = C.Border, cursorColor = C.Accent,
                    focusedPlaceholderColor = C.Muted, unfocusedPlaceholderColor = C.Muted
                )
                OutlinedTextField(email, { email = it.trim() }, singleLine = true, placeholder = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
                OutlinedTextField(pass, { pass = it }, singleLine = true, placeholder = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
                if (msg.isNotBlank()) Text(msg, color = if (ok) C.Success else Color(0xFFEF4444), fontSize = 12.sp, textAlign = TextAlign.Center)
                BigButton(if (busy) "Please wait…" else if (signup) "Sign up" else "Log in", R.drawable.ic_send, C.Accent, Color.White, Modifier.fillMaxWidth()) {
                    if (busy) return@BigButton
                    if (email.isBlank() || pass.isBlank()) { msg = "Enter your email and password."; ok = false; return@BigButton }
                    busy = true; msg = ""
                    scope.launch { val r = Store.signIn(email, pass, signup); busy = false; if (r != null) { msg = r; ok = false } }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (!signup) Text("Forgot password?", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            if (email.isBlank()) { msg = "Type your email first."; ok = false } else scope.launch {
                                val r = Store.sendReset(email); msg = r ?: "Password reset email sent."; ok = r == null
                            }
                        }) else Spacer(Modifier.height(1.dp))
                    Text(if (signup) "Have an account? Log in" else "New here? Sign up", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { signup = !signup; msg = "" })
                }
                Text("Sign in with your email and password.", color = C.Muted, fontSize = 11.sp)
            }
        }
        }
    }
}
