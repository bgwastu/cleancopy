package net.wastu.cleancopy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.net.URI

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CleanLinkSheet(onDismiss: () -> Unit, onCleanUrl: (String) -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val valid = runCatching {
        val link = LinkSanitizer.firstLink(input.trim()) ?: return@runCatching false
        URI(link).let { it.scheme in setOf("http", "https") && !it.host.isNullOrBlank() }
    }.getOrDefault(false)
    val showError = submitted && !valid
    fun submit() {
        submitted = true
        if (valid) {
            onDismiss()
            onCleanUrl(input.trim())
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Clean a link", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.headlineSmallEmphasized)
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    submitted = false
                },
                label = { Text("Web address") },
                supportingText = if (showError) {
                    { Text("Enter an HTTP or HTTPS link") }
                } else null,
                isError = showError,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            ActionButton("Clean link", ::submit, Modifier.fillMaxWidth(), primary = true, enabled = input.isNotBlank())
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}
