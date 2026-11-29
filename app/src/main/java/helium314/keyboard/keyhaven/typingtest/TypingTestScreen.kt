// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.keyhaven.typingtest

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import helium314.keyboard.latin.R
import helium314.keyboard.settings.dialogs.ConfirmationDialog

private const val PHRASES_PER_ROUND = 10

/**
 * Keyhaven typing test (milestone M1). Shows a phrase, you type it with whatever keyboard is
 * active, and it records speed, errors and corrections, grouped by keyboard. All stored on the phone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypingTestScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    var keyboardName by remember { mutableStateOf(TypingTestStore.currentKeyboardName(ctx)) }
    var results by remember { mutableStateOf(TypingTestStore.load(ctx)) }
    // round, position and finished state survive rotation and dark mode switches (the activity is recreated)
    var round by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    var text by remember { mutableStateOf("") }
    var recorder by remember { mutableStateOf<TrialRecorder?>(null) }
    var lastResult by remember { mutableStateOf<TrialResult?>(null) }
    var roundFinished by rememberSaveable { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }

    // the keyboard may be switched while the app is in the background (or via the switcher), so refresh
    LifecycleResumeEffect(Unit) {
        keyboardName = TypingTestStore.currentKeyboardName(ctx)
        onPauseOrDispose { }
    }

    fun startPhrase(i: Int) {
        index = i
        text = ""
        recorder = TrialRecorder(round[i])
    }

    // after recreation the round is restored but the phrase timer isn't: restart the current phrase
    LaunchedEffect(Unit) { if (round.isNotEmpty() && recorder == null) startPhrase(index.coerceIn(0, round.size - 1)) }

    fun startRound() {
        round = ArrayList(TYPING_TEST_PHRASES.shuffled().take(PHRASES_PER_ROUND))
        roundFinished = false
        lastResult = null
        startPhrase(0)
    }

    fun advance() {
        if (index + 1 < round.size) startPhrase(index + 1)
        else { round = ArrayList(); recorder = null; roundFinished = true }
    }

    fun finishPhrase() {
        val rec = recorder ?: return
        if (!rec.started) return // nothing typed yet
        keyboardName = TypingTestStore.currentKeyboardName(ctx)
        val result = rec.finish(keyboardName, System.currentTimeMillis())
        TypingTestStore.add(ctx, result)
        results = results + result
        lastResult = result
        advance()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.typing_test_title)) },
                navigationIcon = {
                    IconButton(onClick = onClickBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.spoken_description_action_previous))
                    }
                },
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .padding(innerPadding)
                // innerPadding (safeDrawing) already includes the keyboard; without consuming it here,
                // imePadding would leave room for the keyboard twice and squeeze the phrase out of view
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.typing_test_active_keyboard, keyboardName),
                style = MaterialTheme.typography.titleMedium
            )
            Text(stringResource(R.string.typing_test_switch_hint), style = MaterialTheme.typography.bodySmall)

            if (round.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(R.string.typing_test_phrase_counter, index + 1, round.size),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(round[index], style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        recorder?.onTextChanged(it, System.currentTimeMillis())
                    },
                    label = { Text(stringResource(R.string.typing_test_input_label)) },
                    singleLine = true,
                    // set up like a chat app's message box, so keyboards autocorrect as they normally would
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { finishPhrase() }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                LaunchedEffect(index, round) { runCatching { focusRequester.requestFocus() } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = ::finishPhrase, enabled = text.isNotBlank()) { Text(stringResource(R.string.typing_test_next)) }
                    TextButton(onClick = ::advance) { Text(stringResource(R.string.typing_test_skip)) }
                }
                lastResult?.let { LastResultLine(it) }
            } else {
                if (roundFinished) Text(stringResource(R.string.typing_test_round_done), style = MaterialTheme.typography.titleMedium)
                lastResult?.let { LastResultLine(it) }
                Button(onClick = ::startRound, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.typing_test_start, PHRASES_PER_ROUND))
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text(stringResource(R.string.typing_test_results), style = MaterialTheme.typography.titleMedium)
            val summaries = summarize(results)
            if (summaries.isEmpty()) {
                Text(stringResource(R.string.typing_test_no_results), style = MaterialTheme.typography.bodyMedium)
            } else {
                summaries.forEach { s ->
                    Column {
                        Text(s.keyboard, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(stringResource(
                            R.string.typing_test_summary_row,
                            s.trials, s.avgWpm, s.avgErrorRate * 100, s.exactPhrases * 100
                        ), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(
                            R.string.typing_test_summary_row_fixes, s.avgDeletedChars, s.avgReplacements
                        ), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(stringResource(R.string.typing_test_explain), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "Keyhaven typing test results")
                            putExtra(Intent.EXTRA_TEXT, toCsv(results))
                        }
                        ctx.startActivity(Intent.createChooser(send, null))
                    }) { Text(stringResource(R.string.typing_test_share)) }
                    TextButton(onClick = { showClearDialog = true }) { Text(stringResource(R.string.typing_test_clear)) }
                }
            }
            Text(stringResource(R.string.typing_test_privacy), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showClearDialog) {
        ConfirmationDialog(
            onDismissRequest = { showClearDialog = false },
            onConfirmed = {
                TypingTestStore.clear(ctx)
                results = emptyList()
                lastResult = null
            },
            content = { Text(stringResource(R.string.typing_test_clear_confirm)) },
        )
    }
}

@Composable
private fun LastResultLine(result: TrialResult) {
    Text(
        stringResource(R.string.typing_test_last_result, result.wpm, result.errorRate * 100),
        style = MaterialTheme.typography.bodyMedium
    )
}
