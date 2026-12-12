package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.Formatters
import com.example.domain.ReleaseChannel
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AddRepositoryDialog(
    visibleApps: List<Pair<String, String>>,
    initialName: String = "",
    initialPackageName: String = "",
    initialOwner: String = "",
    initialRepo: String = "",
    initialChannel: ReleaseChannel = ReleaseChannel.STABLE,
    initialSha256: String = "",
    isEditing: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        packageName: String,
        owner: String,
        repo: String,
        channel: ReleaseChannel,
        expectedSha256: String?
    ) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var packageName by remember { mutableStateOf(initialPackageName) }
    var repoInput by remember {
        mutableStateOf(
            if (initialOwner.isNotBlank() && initialRepo.isNotBlank()) "$initialOwner/$initialRepo" else ""
        )
    }
    var channel by remember { mutableStateOf(initialChannel) }
    var expectedSha256 by remember { mutableStateOf(initialSha256) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }

    if (showAppPicker) {
        AlertDialog(
            onDismissRequest = { showAppPicker = false },
            title = { Text("Select Installed App") },
            text = {
                if (visibleApps.isEmpty()) {
                    Text(
                        "No launchable apps are visible under Android package visibility settings.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(visibleApps) { (pkg, label) ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        name = label
                                        packageName = pkg
                                        showAppPicker = false
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    pkg,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppPicker = false }) { Text("Close") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text(if (isEditing) "Edit Repository" else "Add GitHub Repository") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Track any public GitHub repository distributing signed Android APKs in Releases.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!isEditing && visibleApps.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { showAppPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pick from Installed Apps")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("App Name") },
                    placeholder = { Text("e.g., LUMA") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("repo_name_input")
                )

                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Android Package ID") },
                    placeholder = { Text("com.example.app") },
                    singleLine = true,
                    enabled = !isEditing,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("repo_package_input")
                )

                OutlinedTextField(
                    value = repoInput,
                    onValueChange = { repoInput = it },
                    label = { Text("GitHub Repo or URL") },
                    placeholder = { Text("owner/repository") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("repo_slug_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReleaseChannel.entries.forEach { option ->
                        FilterChip(
                            selected = channel == option,
                            onClick = { channel = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = expectedSha256,
                    onValueChange = { expectedSha256 = it },
                    label = { Text("Expected Cert SHA-256 (optional)") },
                    placeholder = { Text("64-char hex fingerprint") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("repo_sha_input")
                )

                if (errorText != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        confirmButton = {
            Button(
                modifier = Modifier.testTag("repo_save_button"),
                onClick = {
                    val parsedRepo = Formatters.parseRepoInput(repoInput)
                    when {
                        !Formatters.isValidPackageName(packageName) -> {
                            errorText = "Enter a valid Android package ID (e.g., com.glowlabs.luma)."
                        }
                        parsedRepo == null -> {
                            errorText = "Enter GitHub repository as owner/repo or https://github.com/owner/repo."
                        }
                        else -> {
                            errorText = null
                            onSubmit(
                                name.trim().ifBlank { parsedRepo.second },
                                packageName.trim(),
                                parsedRepo.first,
                                parsedRepo.second,
                                channel,
                                expectedSha256.trim().ifBlank { null }
                            )
                        }
                    }
                }
            ) {
                Text(if (isEditing) "Save" else "Add App")
            }
        }
    )
}
