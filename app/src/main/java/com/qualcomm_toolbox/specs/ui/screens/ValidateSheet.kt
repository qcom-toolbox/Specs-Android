package com.qualcomm_toolbox.specs.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qualcomm_toolbox.specs.MainViewModel
import com.qualcomm_toolbox.specs.UploadState

/** Android version of the desktop "Validate" dialogs: owner → friendly name → destination. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ValidateSheet(viewModel: MainViewModel, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uploadState by viewModel.uploadState.collectAsState()

    var owner by rememberSaveable { mutableStateOf(viewModel.savedOwner) }
    var denomination by rememberSaveable { mutableStateOf(viewModel.savedDenomination) }
    var url by rememberSaveable { mutableStateOf(viewModel.savedUrl) }
    var destination by rememberSaveable { mutableIntStateOf(0) } // 0 = URL, 1 = JSON file
    var showPreview by remember { mutableStateOf(false) }
    var ownerTouched by remember { mutableStateOf(false) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.saveToFile(owner, denomination, uri)
    }

    val ownerError = ownerTouched && owner.isBlank()
    val urlValid = url.trim().let { it.startsWith("http://", true) || it.startsWith("https://", true) }
    val working = uploadState is UploadState.Working
    val canSubmit = owner.isNotBlank() && (destination == 1 || urlValid) && !working

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Validate", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Share this device's specs with the same format as Specs for desktop.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = owner,
                onValueChange = { owner = it; ownerTouched = true },
                label = { Text("Owner's name") },
                leadingIcon = { Icon(Icons.Rounded.Person, null) },
                isError = ownerError,
                supportingText = if (ownerError) ({ Text("Owner name is required!") }) else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = denomination,
                onValueChange = { denomination = it },
                label = { Text("Friendly name") },
                placeholder = { Text("ex: Daily Phone, Work Tablet…") },
                supportingText = { Text("Left empty, it will be \"Unnamed\".") },
                leadingIcon = { Icon(Icons.Rounded.Badge, null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("Send to a URL", "Save to a JSON file").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = destination == i,
                        onClick = { destination = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                    ) { Text(label, maxLines = 1) }
                }
            }

            AnimatedVisibility(destination == 0) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Destination URL") },
                    placeholder = { Text("http://localhost/receiver.php") },
                    leadingIcon = { Icon(Icons.Rounded.Link, null) },
                    isError = url.isNotBlank() && !urlValid,
                    supportingText = if (url.isNotBlank() && !urlValid) ({ Text("Must start with http:// or https://") }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            TextButton(onClick = { showPreview = !showPreview }) {
                Icon(Icons.Rounded.Code, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (showPreview) "Hide JSON" else "Preview JSON")
            }
            AnimatedVisibility(showPreview) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Text(
                        viewModel.previewJson(owner, denomination).replace(", \"", ",\n \"").replace("{\"", "{\n \"").replace("\"}", "\"\n}"),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    )
                }
            }

            when (val s = uploadState) {
                is UploadState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                is UploadState.Success -> Text(s.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                else -> {}
            }

            Button(
                onClick = {
                    ownerTouched = true
                    if (owner.isBlank()) return@Button
                    if (destination == 0) viewModel.sendToUrl(owner, denomination, url)
                    else saveLauncher.launch(viewModel.suggestedFileName(denomination))
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (working) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Icon(if (destination == 0) Icons.Rounded.CloudUpload else Icons.Rounded.Save, null, Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(if (destination == 0) "Send" else "Save")
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
