package com.biobeat.run.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biobeat.run.domain.stretchEmbedUrl
import com.biobeat.run.platform.StretchWebView
import com.biobeat.run.platform.openUrl

@Composable
fun StretchNowCard(onClick: () -> Unit) {
    val colors = biobeatColors()
    val strings = appStrings()
    IceCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(RunCyanSoft, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Text("🧘", fontSize = 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(strings.stretchNow, fontWeight = FontWeight.Bold, color = colors.onBackground, fontSize = 18.sp)
                Text(strings.stretchNowSubtitle, color = TextMuted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(strings.stretchNow, onClick = onClick)
    }
}

@Composable
fun StretchScreen(onDone: () -> Unit) {
    val colors = biobeatColors()
    val strings = appStrings()
    val url = stretchEmbedUrl(darkTheme = colors.isDark, hebrew = strings.isHebrew)
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    var reloadToken by remember(url) { mutableIntStateOf(0) }

    AthleticScreen {
        Column(Modifier.fillMaxSize().background(Ice)) {
            StretchHeader(
                title = strings.stretchNow,
                doneLabel = strings.stretchDone,
                openInBrowserLabel = strings.stretchOpenInBrowser,
                onDone = onDone,
                onOpenInBrowser = { openUrl(url) },
            )
            Box(Modifier.weight(1f).fillMaxWidth().background(colors.background)) {
                if (!failed) {
                    StretchWebView(
                        url = url,
                        reloadToken = reloadToken,
                        backgroundColorArgb = colors.background.toArgb(),
                        modifier = Modifier.fillMaxSize(),
                        onLoadingChange = { isLoading ->
                            loading = isLoading
                            if (isLoading) failed = false
                        },
                        onError = {
                            loading = false
                            failed = true
                        },
                    )
                }
                if (loading && !failed) {
                    Column(
                        Modifier.fillMaxSize().background(colors.background),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = Cyan, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(strings.stretchLoading, color = colors.onBackground, fontWeight = FontWeight.Bold)
                    }
                }
                if (failed) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        IceCard {
                            Text(
                                strings.stretchOffline,
                                color = colors.onBackground,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(12.dp))
                            PrimaryButton(strings.stretchRetry) {
                                failed = false
                                loading = true
                                reloadToken += 1
                            }
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton(strings.stretchOpenInBrowser) { openUrl(url) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StretchHeader(
    title: String,
    doneLabel: String,
    openInBrowserLabel: String,
    onDone: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    val colors = biobeatColors()
    Column(Modifier.fillMaxWidth().background(colors.header).statusBarsPadding()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.headerChip)
                    .clickable(onClick = onDone)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(doneLabel, color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            Text(
                title,
                color = colors.onHeader,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.headerChip)
                    .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                    .semantics { contentDescription = openInBrowserLabel }
                    .clickable(onClick = onOpenInBrowser),
                contentAlignment = Alignment.Center,
            ) {
                Text("↗", color = colors.onHeader, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.headerBorder))
    }
}
