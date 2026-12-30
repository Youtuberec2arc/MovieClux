package com.hindianimestuff.app

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/* Native versions of the website's help pages - no browser involved. */

@Composable
private fun StepCard(n: Int, title: String, body: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(16.dp)).background(C.Surface).padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(999.dp)).background(C.Accent), contentAlignment = Alignment.Center) {
            Text(n.toString(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(body, color = C.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
fun HowToScreen(onBack: () -> Unit, onReport: () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow("How to Download", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Three quick steps and you're watching.", color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 8.dp))
            StepCard(1, "Find your title", "Search or browse to the anime, movie or series you want and open its page. Tap Download (or Watch Now for direct streaming).")
            StepCard(2, "Pick a quality", "Choose 480p / 720p / 1080p. A quality marked “Not Available” isn't ready for that title yet.")
            StepCard(3, "Download starts", "Direct files start downloading right away and appear in your notifications (saved in Downloads/HindiAnimestuff). Other links open a page inside the app — tap its download button there.")
            Spacer(Modifier.height(10.dp))
            Text("Tip: if one server is slow or busy, switch to another server on the page — it's one tap.", color = C.TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
            BigButton("Link not working? Report it", R.drawable.ic_send, C.Accent, Color.White, Modifier.fillMaxWidth(), onClick = onReport)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun DmcaScreen(onBack: () -> Unit, onReport: () -> Unit) {
    val paras = listOf(
        "HindiAnimestuff does not store any copyrighted content on its own servers. Every post exists purely for informational / educational purposes, and any linked material is hosted entirely on third-party websites that we have no control over.",
        "This is an indexing and promotional app only — we do not host, upload or control any of the files a link may lead to, and we take no responsibility for the content of any external site we link to.",
        "We strongly encourage you to support the creators: buy the original releases or stream from an official, licensed source whenever one is available.",
        "All logos, trademarks and brand assets remain the property of their respective owners. If you download anything linked here, we recommend removing it within 24 hours and purchasing the original release instead.",
        "If you are the rightful copyright owner of something indexed here (or represent one) and want a link removed, use the Report a Problem form — mention the exact title/page and the content in question, and we'll act on it promptly."
    )
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow("DMCA", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Digital Millennium Copyright Act Policy", color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, modifier = Modifier.padding(bottom = 10.dp))
            paras.forEach { Text(it, color = C.TextSecondary, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(bottom = 12.dp)) }
            BigButton("Report a Problem", R.drawable.ic_send, C.Accent, Color.White, Modifier.fillMaxWidth(), onClick = onReport)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ReportScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var name by remember { mutableStateOf(Store.user.value?.name ?: "") }
    var email by remember { mutableStateOf(Store.user.value?.email ?: "") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    var ok by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = C.Text, unfocusedTextColor = C.Text, focusedBorderColor = C.Accent, unfocusedBorderColor = C.Border,
        cursorColor = C.Accent, focusedPlaceholderColor = C.Muted, unfocusedPlaceholderColor = C.Muted
    )
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow("Report a Problem", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Link not working, wrong episode or a copyright request? Tell us and we'll fix it.", color = C.Muted, fontSize = 14.sp)
            OutlinedTextField(title, { title = it.take(120) }, singleLine = true, placeholder = { Text("Anime / movie title *") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
            OutlinedTextField(message, { message = it.take(800) }, placeholder = { Text("What's wrong? (episode, quality, link…) *") },
                minLines = 4, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
            OutlinedTextField(name, { name = it.take(40) }, singleLine = true, placeholder = { Text("Your name") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
            OutlinedTextField(email, { email = it.trim().take(80) }, singleLine = true, placeholder = { Text("Your email (optional, for a reply)") },
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = colors)
            if (result.isNotBlank()) Text(result, color = if (ok) C.Success else Color(0xFFEF4444), fontSize = 13.sp)
            BigButton(if (busy) "Sending…" else "Send report", R.drawable.ic_send, C.Accent, Color.White, Modifier.fillMaxWidth()) {
                if (busy) return@BigButton
                if (title.isBlank() || message.isBlank()) { Toast.makeText(ctx, "Please fill the title and the problem", Toast.LENGTH_SHORT).show(); return@BigButton }
                busy = true; result = ""
                scope.launch {
                    val err = Mailer.send(Config.EMAILJS_TEMPLATE, mapOf(
                        "page_title" to "Report: $title", "page_url" to Config.SITE,
                        "from_name" to name.ifBlank { "App user" }, "reply_to" to email,
                        "message" to message + (if (email.isNotBlank()) "\n\nReply to: $email" else "") + "\n\n(sent from the Android app)"
                    ))
                    busy = false
                    ok = err == null
                    result = err ?: "Thanks! Your report was sent."
                    if (ok) { title = ""; message = "" }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
