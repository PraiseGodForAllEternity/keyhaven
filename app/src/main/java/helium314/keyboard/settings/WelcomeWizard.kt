// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.keyhaven.settings.KeyhavenCard
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.UncachedInputMethodManagerUtils
import helium314.keyboard.latin.utils.previewDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keyhaven welcome: the logo, one line on privacy, and the two steps to turn the keyboard on,
 * with one gold button that always does the next thing.
 * Steps: 0 welcome, 1 enable, 2 switch to it, 3 done.
 */
@Composable
fun WelcomeWizard(
    close: () -> Unit,
    finish: () -> Unit
) {
    val ctx = LocalContext.current
    val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    fun determineStep(): Int = when {
        !UncachedInputMethodManagerUtils.isThisImeEnabled(ctx, imm) -> 0
        !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm) -> 2
        else -> 3
    }
    var step by rememberSaveable { mutableIntStateOf(determineStep()) }
    val scope = rememberCoroutineScope { Dispatchers.IO }
    LaunchedEffect(step) {
        if (step == 2)
            scope.launch {
                while (step == 2 && !UncachedInputMethodManagerUtils.isThisImeCurrent(ctx, imm)) {
                    delay(50)
                }
                step = 3
            }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step = determineStep()
    }
    val colors = MaterialTheme.colorScheme
    val appName = stringResource(ctx.applicationInfo.labelRes)

    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 480.dp).verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // the app icon, drawn like the launcher shows it
                Box(Modifier.size(96.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF121110)), contentAlignment = Alignment.Center) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(144.dp))
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    if (step == 3) stringResource(R.string.setup_step3_title) else stringResource(R.string.setup_welcome_title, appName),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    if (step == 3) stringResource(R.string.setup_step3_instruction, appName) else stringResource(R.string.welcome_privacy),
                    style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(28.dp))

                KeyhavenCard {
                    StepRow(1, stringResource(R.string.setup_step1_title, appName), stringResource(R.string.welcome_step_enable_detail),
                        done = step >= 2, current = step <= 1)
                    StepRow(2, stringResource(R.string.setup_step2_title, appName), stringResource(R.string.welcome_step_switch_detail),
                        done = step >= 3, current = step == 2)
                }
                Spacer(Modifier.height(24.dp))

                val label = when (step) {
                    0, 1 -> stringResource(R.string.setup_step1_action)
                    2 -> stringResource(R.string.setup_step2_action)
                    else -> stringResource(R.string.setup_step3_action)
                }
                Button(
                    onClick = {
                        when (step) {
                            0, 1 -> {
                                step = 1
                                launcher.launch(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addCategory(Intent.CATEGORY_DEFAULT))
                            }
                            2 -> imm.showInputMethodPicker()
                            else -> close()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(54.dp),
                ) { Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
                if (step == 2)
                    TextButton(onClick = close, modifier = Modifier.padding(top = 4.dp)) { Text(stringResource(R.string.setup_step3_action)) }
                if (step == 3)
                    TextButton(onClick = finish, modifier = Modifier.padding(top = 4.dp)) { Text(stringResource(R.string.setup_finish_action)) }
            }
        }
    }
}

@Composable
private fun StepRow(number: Int, title: String, detail: String, done: Boolean, current: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val circle = Modifier.size(34.dp)
        when {
            done -> Box(circle.background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_setup_check), null, Modifier.size(20.dp), tint = colors.onPrimary)
            }
            current -> Box(circle.border(2.dp, colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                Text(number.toString(), color = colors.primary, fontWeight = FontWeight.Bold)
            }
            else -> Box(circle.border(1.dp, colors.outline, CircleShape), contentAlignment = Alignment.Center) {
                Text(number.toString(), color = colors.onSurfaceVariant)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                color = if (done || current) colors.onSurface else colors.onSurfaceVariant)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Preview
@Composable
private fun Preview() {
    Theme(previewDark) {
        WelcomeWizard({}) { }
    }
}
