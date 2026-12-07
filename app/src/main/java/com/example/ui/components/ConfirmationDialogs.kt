package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppDesignMode
import com.example.model.BatchActionType
import com.example.model.ConfirmDialogState
import com.example.ui.glass.GlasmioMotionDialog
import com.example.ui.glass.LiquidButton
import com.example.ui.theme.LocalAppDesignMode
import com.example.ui.theme.LocalGlassAmbientBackdrop
import com.example.ui.theme.LocalReduceMotion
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
    val designMode = LocalAppDesignMode.current
    val reduceMotion = LocalReduceMotion.current

    when (dialogState) {
        null -> Unit

        is ConfirmDialogState.SingleForceStop -> {
            GlasmioActionDialog(
                designMode = designMode,
                reduceMotion = reduceMotion,
                icon = Icons.Rounded.PowerSettingsNew,
                iconTint = MaterialTheme.colorScheme.error,
                title = "Force Stop ${dialogState.app.appName}?",
                confirmLabel = "Force Stop",
                confirmColor = MaterialTheme.colorScheme.error,
                confirmTestTag = "confirm_force_stop_button",
                onDismiss = onDismiss,
                onConfirm = onConfirmExecute,
            ) {
                Text(
                    text = if (isRootAvailable) {
                        "Immediately terminate ${dialogState.app.packageName} via root (am force-stop). Unsaved app state will be lost."
                    } else {
                        "Standard mode opens Android App Info so you can Force Stop ${dialogState.app.appName}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is ConfirmDialogState.SingleKill -> {
            GlasmioActionDialog(
                designMode = designMode,
                reduceMotion = reduceMotion,
                icon = Icons.Rounded.Memory,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Kill Background Process?",
                confirmLabel = "Kill Process",
                confirmColor = MaterialTheme.colorScheme.primary,
                confirmTestTag = "confirm_kill_button",
                onDismiss = onDismiss,
                onConfirm = onConfirmExecute,
            ) {
                Text(
                    text = "Release RAM held by inactive background processes of ${dialogState.app.appName} (${dialogState.app.packageName}).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        is ConfirmDialogState.QuickRamBoost -> {
            GlasmioActionDialog(
                designMode = designMode,
                reduceMotion = reduceMotion,
                icon = Icons.Rounded.Bolt,
                iconTint = MaterialTheme.colorScheme.primary,
                title = "Quick RAM Boost?",
                confirmLabel = "Boost Now",
                confirmColor = MaterialTheme.colorScheme.primary,
                confirmTestTag = "confirm_ram_boost_button",
                onDismiss = onDismiss,
                onConfirm = onConfirmExecute,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reclaim memory from ${dialogState.killableCount} inactive background process(es) (~${Formatters.formatBytes(dialogState.reclaimableBytes)}). Pinned/protected apps will be skipped.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (isRootAvailable) {
                        Text(
                            text = "Root boost active: also runs am kill-all & drops kernel page caches.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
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

            GlasmioActionDialog(
                designMode = designMode,
                reduceMotion = reduceMotion,
                icon = icon,
                iconTint = if (dialogState.action == BatchActionType.FORCE_STOP) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
                title = "${dialogState.action.title} (${dialogState.apps.size} apps)",
                confirmLabel = "Confirm ${dialogState.action.title}",
                confirmColor = MaterialTheme.colorScheme.primary,
                confirmTestTag = "confirm_batch_action_button",
                onDismiss = onDismiss,
                onConfirm = onConfirmExecute,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = when (dialogState.action) {
                            BatchActionType.CLEAR_CACHE -> "Clear temporary cache files for the selected apps?"
                            BatchActionType.CLEAR_RAM -> "Kill background processes and free RAM for the selected apps?"
                            BatchActionType.FORCE_STOP -> "Force stop all processes for the selected apps?"
                            BatchActionType.UNINSTALL -> "Uninstall selected apps?"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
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
            }
        }

        is ConfirmDialogState.TripleUninstall -> {
            TripleUninstallDialog(
                state = dialogState,
                isRootAvailable = isRootAvailable,
                designMode = designMode,
                reduceMotion = reduceMotion,
                onDismiss = onDismiss,
                onNextStep = onAdvanceUninstallStep,
                onToggleAck = onToggleUninstallAck,
                onFinalConfirm = onConfirmExecute,
            )
        }
    }
}

@Composable
private fun GlasmioActionDialog(
    designMode: AppDesignMode,
    reduceMotion: Boolean,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    confirmLabel: String,
    confirmColor: Color,
    confirmTestTag: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    body: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalGlassAmbientBackdrop.current

    GlasmioMotionDialog(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            body()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cancel_dialog_button"),
                ) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                    LiquidButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        },
                        backdrop = backdrop,
                        surfaceColor = confirmColor,
                        modifier = Modifier.testTag(confirmTestTag),
                    ) {
                        Text(confirmLabel, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = confirmColor),
                        modifier = Modifier.testTag(confirmTestTag),
                    ) {
                        Text(confirmLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun TripleUninstallDialog(
    state: ConfirmDialogState.TripleUninstall,
    isRootAvailable: Boolean,
    designMode: AppDesignMode,
    reduceMotion: Boolean,
    onDismiss: () -> Unit,
    onNextStep: () -> Unit,
    onToggleAck: (Boolean) -> Unit,
    onFinalConfirm: () -> Unit,
) {
    val systemAppCount = state.apps.count { it.isSystemApp }
    val haptic = LocalHapticFeedback.current
    val backdrop = LocalGlassAmbientBackdrop.current

    GlasmioMotionDialog(
        onDismissRequest = onDismiss,
        designMode = designMode,
        reduceMotion = reduceMotion,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = if (state.step == 3) Icons.Rounded.DeleteForever else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = when (state.step) {
                        1 -> "Uninstall Confirmation (1 of 3)"
                        2 -> "Verify App Data Removal (2 of 3)"
                        else -> "Final Security Check (3 of 3)"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            LinearProgressIndicator(
                progress = { state.step / 3f },
                color = MaterialTheme.colorScheme.error,
                trackColor = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp),
            )

            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (state.step) {
                    1 -> {
                        Text(
                            text = "You selected ${state.apps.size} app(s) for uninstallation. Review the list carefully before continuing:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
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
                            text = "Uninstalling removes both the application binaries and all local app data/caches for these ${state.apps.size} package(s).",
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
                            text = "This is the final confirmation step. Confirm below to proceed with uninstalling ${state.apps.size} app(s).",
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cancel_dialog_button"),
                ) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(8.dp))
                if (state.step < 3) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNextStep()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("uninstall_next_step_button"),
                    ) {
                        Text("Continue (${state.step}/3)")
                    }
                } else {
                    if (designMode == AppDesignMode.LIQUID_GLASS && backdrop != null) {
                        LiquidButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onFinalConfirm()
                            },
                            enabled = state.acknowledgedFinalWarning,
                            backdrop = backdrop,
                            surfaceColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("uninstall_final_confirm_button"),
                        ) {
                            Text("Uninstall Permanently", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onFinalConfirm()
                            },
                            enabled = state.acknowledgedFinalWarning,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("uninstall_final_confirm_button"),
                        ) {
                            Text("Uninstall Permanently")
                        }
                    }
                }
            }
        }
    }
}
