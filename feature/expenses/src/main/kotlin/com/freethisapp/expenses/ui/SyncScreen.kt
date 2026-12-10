package com.freethisapp.expenses.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.freethisapp.core.designsystem.FreeCard
import com.freethisapp.core.designsystem.FreeThemeExtras
import com.freethisapp.core.designsystem.IconBadge
import com.freethisapp.core.designsystem.Motion
import com.freethisapp.core.designsystem.SectionHeader
import com.freethisapp.core.designsystem.TabularNumbers
import com.freethisapp.core.designsystem.TopBar
import com.freethisapp.expenses.ExpensesGraph
import com.freethisapp.expenses.sync.LanSync
import com.freethisapp.expenses.sync.SyncStatus

@Composable
fun SyncScreen(vm: ExpensesViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val sync = remember { LanSync(context, ExpensesGraph.identity(), ExpensesGraph.repository) }
    DisposableEffect(sync) {
        sync.start()
        onDispose { sync.stop() }
    }
    val peers by sync.peers.collectAsState()
    val status by sync.status.collectAsState()

    Column(Modifier.fillMaxSize()) {
        TopBar("Sync with family", onBack = onBack)
        AnimatedContent(status, contentKey = { it::class }, transitionSpec = { Motion.tabSwitch() }, label = "sync") { s ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                when (s) {
                    SyncStatus.Idle -> {
                        MutedText("Open this screen on both phones, on the same Wi-Fi. Then tap the other phone below. Only the entries you're both on are shared.")
                        Spacer(Modifier.height(24.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Pulse()
                            Spacer(Modifier.width(12.dp))
                            Text(if (peers.isEmpty()) "Looking for family phones…" else "Found on this Wi-Fi")
                        }
                        SectionHeader("Phones nearby", Modifier.padding(top = 16.dp))
                        if (peers.isEmpty()) MutedText("Nobody yet. Check the other phone has this screen open.")
                        peers.forEach { p ->
                            FreeCard(Modifier.fillMaxWidth().padding(vertical = 6.dp), onClick = { sync.connect(p) }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(Icons.Rounded.PhoneAndroid, MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(p.userName, style = MaterialTheme.typography.titleMedium)
                                        MutedText("Tap to sync")
                                    }
                                }
                            }
                        }
                    }
                    is SyncStatus.Connecting -> Busy("Connecting to ${s.userName}…")
                    is SyncStatus.Syncing -> Busy("Syncing…")
                    is SyncStatus.Pairing -> {
                        Spacer(Modifier.height(24.dp))
                        Text("First time with ${s.request.peer.userName}", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        MutedText("Check that both phones show the same code. You only do this once.")
                        Spacer(Modifier.height(32.dp))
                        Text(
                            s.request.code.chunked(3).joinToString(" "),
                            style = MaterialTheme.typography.displaySmall.merge(TabularNumbers).copy(fontSize = 48.sp, letterSpacing = 4.sp),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(32.dp))
                        Button(onClick = { s.answer.complete(true) }, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
                            Text("Codes match")
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { s.answer.complete(false) }, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
                            Text("They don't match")
                        }
                    }
                    is SyncStatus.Done -> {
                        Outcome(
                            ok = true,
                            title = "Synced with ${s.result.peer.userName}",
                            body = "Sent ${s.result.sent} and got ${s.result.received} updated ${if (s.result.received == 1) "entry" else "entries"}.",
                        )
                        Button(onClick = onBack, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) { Text("Done") }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = sync::reset, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) {
                            Text("Sync with someone else")
                        }
                    }
                    is SyncStatus.Failed -> {
                        Outcome(ok = false, title = "Sync didn't finish", body = s.message)
                        Button(onClick = sync::reset, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.small) { Text("Try again") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Busy(text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(strokeWidth = 3.dp)
        Spacer(Modifier.height(16.dp))
        Text(text)
    }
}

@Composable
private fun Outcome(ok: Boolean, title: String, body: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBadge(
            if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            if (ok) FreeThemeExtras.colors.positive else FreeThemeExtras.colors.negative,
            size = 64.dp,
        )
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        MutedText(body)
    }
}

/** Soft breathing dot while searching. */
@Composable
private fun Pulse() {
    val t = rememberInfiniteTransition(label = "pulse")
    val scale by t.animateFloat(0.7f, 1.15f, infiniteRepeatable(tween(900, easing = Motion.Easing), RepeatMode.Reverse), label = "s")
    Box(Modifier.size(14.dp).scale(scale).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
}
