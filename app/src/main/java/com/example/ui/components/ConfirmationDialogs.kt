package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.BatchActionType
import com.example.model.ConfirmDialogState
import com.example.util.Formatters

@Composable
fun DiagnosticConfirmationDialogs(
    dialogState: ConfirmDialogState?,
    isRootAvailable: Boolean,
    onDismiss: () -> Unit,
    onConfirmExecute: () -> Unit,
    onAdvanceUninstallStep: () -> Unit,
    onToggleUninstallAck: (Boolean) -> Unit,
) {
    when (dialogState) {
        null -> Unit

        is ConfirmDialogState.SingleForceStop -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                title = { Text("Force Stop ${dialogState.app.appName}?") },
                text = {
                    Text(
                        if (isRootAvailable) {
                            "This will immediately terminate ${dialogState.app.packageName} using root (am force-stop). Any unsaved state in that app will be lost."
                        } else {
                            "Non-root mode will open Android App Info so you can tap Force Stop directly for ${dialogState.app.appName}."
                        },
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmExecute,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("confirm_force_stop_button"),
                    ) {
                        Text("Force Stop")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_dialog_button")) {
                        Text("Cancel")
                    }
                },
            )
        }

        is ConfirmDialogState.SingleKill -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                title = { Text("Kill Background Process?") },
                text = {
                    Text("Release RAM held by inactive background processes of ${dialogState.app.appName} (${dialogState.app.packageName}).")
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmExecute,
                        modifier = Modifier.testTag("confirm_kill_button"),
                    ) {
                        Text("Kill Process")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_dialog_button")) {
                        Text("Cancel")
                    }
                },
            )
        }

        is ConfirmDialogState.QuickRamBoost -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
                title = { Text("Quick RAM Boost?") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Reclaim memory from ${dialogState.killableCount} inactive background process(es) (~${Formatters.formatBytes(dialogState.reclaimableBytes)}). Pinned/protected apps will be skipped.",
                        )
                        if (isRootAvailable) {
                            Text(
                                text = "Root boost enabled: also runs am kill-all & drops kernel page caches.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmExecute,
                        modifier = Modifier.testTag("confirm_ram_boost_button"),
                    ) {
                        Text("Boost Now")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_dialog_button")) {
                        Text("Cancel")
                    }
                },
            )
        }

        is ConfirmDialogState.BatchConfirm -> {
            val icon = when (dialogState.action) {
                BatchActionType.CLEAR_CACHE -> Icons.Rounded.CleaningServices
                BatchActionType.CLEAR_RAM -> Icons.Rounded.Memory
                BatchActionType.FORCE_STOP -> Icons.Rounded.PowerSettingsNew
                BatchActionType.UNINSTALL -> Icons.Rounded.DeleteForever
            }
            val namesPreview = dialogState.apps.take(6).joinToString("\n") { "• ${it.appName}" } +
                if (dialogState.apps.size > 6) "\n• ...and ${dialogState.apps.size - 6} more" else ""

            AlertDialog(
                onDismissRequest = onDismiss,
                icon = { Icon(imageVector = icon, contentDescription = null) },
                title = { Text("${dialogState.action.title} (${dialogState.apps.size} apps)") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            when (dialogState.action) {
                                BatchActionType.CLEAR_CACHE -> "Clear temporary cache files for the selected apps?"
                                BatchActionType.CLEAR_RAM -> "Kill background processes and free RAM for the selected apps?"
                                BatchActionType.FORCE_STOP -> "Force stop all processes for the selected apps?"
                                BatchActionType.UNINSTALL -> "Uninstall selected apps?"
                            },
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = namesPreview,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmExecute,
                        modifier = Modifier.testTag("confirm_batch_action_button"),
                    ) {
                        Text("Confirm ${dialogState.action.title}")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_dialog_button")) {
                        Text("Cancel")
                    }
                },
            )
        }

        is ConfirmDialogState.TripleUninstall -> {
            TripleUninstallDialog(
                state = dialogState,
                isRootAvailable = isRootAvailable,
                onDismiss = onDismiss,
                onNextStep = onAdvanceUninstallStep,
                onToggleAck = onToggleUninstallAck,
                onFinalConfirm = onConfirmExecute,
            )
        }
    }
}

@Composable
private fun TripleUninstallDialog(
    state: ConfirmDialogState.TripleUninstall,
    isRootAvailable: Boolean,
    onDismiss: () -> Unit,
    onNextStep: () -> Unit,
    onToggleAck: (Boolean) -> Unit,
    onFinalConfirm: () -> Unit,
) {
    val systemAppCount = state.apps.count { it.isSystemApp }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = if (state.step == 3) Icons.Rounded.DeleteForever else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = when (state.step) {
                        1 -> "Uninstall Confirmation (1 of 3)"
                        2 -> "Verify App Data Removal (2 of 3)"
                        else -> "Final Security Check (3 of 3)"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                LinearProgressIndicator(
                    progress = { state.step / 3f },
                    color = MaterialTheme.colorScheme.error,
                    trackColor = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.step) {
                    1 -> {
                        Text(
                            "You selected ${state.apps.size} app(s) for uninstallation. Review the list carefully before continuing:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                state.apps.forEach { app ->
                                    Text(
                                        text = "• ${app.appName} (${app.packageName})",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        Text(
                            "Uninstalling removes both the application binaries and all local app data/caches for these ${state.apps.size} package(s).",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (systemAppCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Warning: $systemAppCount selected item(s) are system apps. Removing system packages with root can affect OS stability.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        Text(
                            text = if (isRootAvailable) {
                                "Execution mode: Root silent uninstall (pm uninstall)."
                            } else {
                                "Execution mode: Android system uninstall prompt per app."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    else -> {
                        Text(
                            "This is the final confirmation step. Confirm below to proceed with uninstalling ${state.apps.size} app(s).",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Checkbox(
                                checked = state.acknowledgedFinalWarning,
                                onCheckedChange = onToggleAck,
                                modifier = Modifier.testTag("uninstall_final_ack_checkbox"),
                            )
                            Text(
                                text = "I understand this action cannot be undone",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (state.step < 3) {
                Button(
                    onClick = onNextStep,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("uninstall_next_step_button"),
                ) {
                    Text("Continue (${state.step}/3)")
                }
            } else {
                Button(
                    onClick = onFinalConfirm,
                    enabled = state.acknowledgedFinalWarning,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("uninstall_final_confirm_button"),
                ) {
                    Text("Uninstall Permanently")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("cancel_dialog_button")) {
                Text("Cancel")
            }
        },
    )
}
