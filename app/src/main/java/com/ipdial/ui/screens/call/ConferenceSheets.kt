package com.ipdial.ui.screens.call

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ipdial.data.model.CallConferencePolicy
import com.ipdial.data.model.CallState
import com.ipdial.data.model.ConferenceParticipant
import com.ipdial.data.model.Contact
import com.ipdial.data.model.MultiCallState
import com.ipdial.ui.components.ContactAvatar
import com.ipdial.ui.theme.EndRed
import com.ipdial.ui.theme.GlassMode
import com.ipdial.ui.theme.LocalGlassMode

@Composable
fun MultiCallConferenceStrip(
    multiCallState: MultiCallState,
    photoMode: Boolean,
    onMerge: () -> Unit,
    onSwap: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = CallConferencePolicy.buildMultiCallSummary(multiCallState)
    if (summary.isBlank() && multiCallState.participants.size < 2 && !multiCallState.isConference) return

    val isGlass = LocalGlassMode.current != GlassMode.None
    val containerColor = when {
        photoMode -> Color.Black.copy(alpha = 0.52f)
        isGlass -> MaterialTheme.colorScheme.surface.copy(alpha = 0.62f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
    val textColor = if (photoMode) Color.White else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (multiCallState.isConference) {
                Color(0xFF35B978).copy(alpha = 0.55f)
            } else {
                Color.White.copy(alpha = 0.18f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("conference_status_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (multiCallState.isConference) Color(0xFF21D07A) else Color(0xFFF59E0B))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.ifBlank { "Conference (${multiCallState.participants.size})" },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val previewNames = multiCallState.participants.joinToString(", ") {
                    it.displayName.ifBlank { it.number }
                }
                if (previewNames.isNotBlank()) {
                    Text(
                        text = previewNames,
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.74f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (multiCallState.canMergeConference) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF35B978),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onMerge() }
                        .testTag("conference_strip_merge_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CallMerge,
                            contentDescription = "Merge calls",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Merge",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else if (multiCallState.canSwapCalls) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF3B82F6),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSwap() }
                        .testTag("conference_strip_swap_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapCalls,
                            contentDescription = "Swap calls",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Swap",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onManage() }
                    .testTag("conference_strip_manage_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = "Manage conference participants",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCallBottomSheet(
    contacts: List<Contact>,
    isConferenceActive: Boolean,
    onDismiss: () -> Unit,
    onPlaceAddCall: (number: String, displayName: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputNumber by remember { mutableStateOf("") }

    val matchingContacts = remember(inputNumber, contacts) {
        val q = inputNumber.trim().lowercase()
        val withNumbers = contacts.filter { it.numbers.isNotEmpty() }
        if (q.isBlank()) {
            withNumbers.take(12)
        } else {
            withNumbers.filter { c ->
                c.name.lowercase().contains(q) || c.numbers.any { it.contains(q) }
            }.take(15)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isConferenceActive) "Add caller to conference" else "Add Call",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Your active call stays safely on hold while dialing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close add call sheet")
                }
            }

            OutlinedTextField(
                value = inputNumber,
                onValueChange = { inputNumber = it },
                singleLine = true,
                label = { Text("Enter number or search contact") },
                trailingIcon = {
                    if (inputNumber.isNotEmpty()) {
                        IconButton(
                            onClick = { inputNumber = inputNumber.dropLast(1) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_call_number_input")
            )

            if (matchingContacts.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(matchingContacts, key = { it.id }) { contact ->
                        val primaryNumber = contact.numbers.firstOrNull().orEmpty()
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (primaryNumber.isNotBlank()) {
                                        onPlaceAddCall(primaryNumber, contact.name)
                                    }
                                }
                                .testTag("add_call_contact_chip_${contact.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ContactAvatar(
                                    name = contact.name,
                                    photoUri = contact.photoUri,
                                    size = 32.dp
                                )
                                Column {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = primaryNumber,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact in-sheet keypad for quick dialing
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("*", "0", "#")
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { key ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { inputNumber += key }
                                    .testTag("add_call_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { inputNumber += "+" },
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("add_call_plus_button")
                ) {
                    Text("+")
                }
                Button(
                    onClick = {
                        val clean = inputNumber.trim()
                        if (clean.isNotBlank()) {
                            onPlaceAddCall(clean, "")
                        }
                    },
                    enabled = inputNumber.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF21B573)),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("add_call_dial_button")
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Dial Caller",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConferenceParticipantsBottomSheet(
    multiCallState: MultiCallState,
    onDismiss: () -> Unit,
    onAddCall: () -> Unit,
    onMergeConference: () -> Unit,
    onSwapCalls: () -> Unit,
    onFocusParticipant: (ConferenceParticipant) -> Unit,
    onSeparateParticipant: (ConferenceParticipant) -> Unit,
    onDisconnectParticipant: (ConferenceParticipant) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (multiCallState.isConference) {
                            "Conference (${multiCallState.participants.size})"
                        } else {
                            "Active Callers (${multiCallState.participants.size})"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (multiCallState.isConference) {
                            "All callers can speak together. Split or drop any caller anytime."
                        } else {
                            "Tap Merge to bridge all active callers into a conference."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close conference participants")
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(multiCallState.participants, key = { it.id }) { participant ->
                    ParticipantRowCard(
                        participant = participant,
                        isConference = multiCallState.isConference,
                        onFocus = { onFocusParticipant(participant) },
                        onSeparate = { onSeparateParticipant(participant) },
                        onDisconnect = { onDisconnectParticipant(participant) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (multiCallState.canAddCall) {
                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onAddCall()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_add_call_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Caller")
                    }
                }
                if (multiCallState.canMergeConference) {
                    Button(
                        onClick = onMergeConference,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF21B573)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_merge_calls_button")
                    ) {
                        Icon(Icons.Default.CallMerge, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Merge Calls", fontWeight = FontWeight.Bold)
                    }
                } else if (multiCallState.canSwapCalls) {
                    OutlinedButton(
                        onClick = onSwapCalls,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sheet_swap_calls_button")
                    ) {
                        Icon(Icons.Default.SwapCalls, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Swap")
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticipantRowCard(
    participant: ConferenceParticipant,
    isConference: Boolean,
    onFocus: () -> Unit,
    onSeparate: () -> Unit,
    onDisconnect: () -> Unit
) {
    val statusText = when {
        participant.state != CallState.CONFIRMED -> when (participant.state) {
            CallState.CALLING, CallState.EARLY, CallState.CONNECTING -> "Dialing..."
            CallState.INCOMING -> "Incoming..."
            else -> "Connecting..."
        }
        participant.isOnHold -> "On Hold"
        isConference -> "In Conference"
        participant.isPrimary -> "Active"
        else -> "Connected"
    }
    val statusColor = when {
        participant.state != CallState.CONFIRMED -> Color(0xFF3B82F6)
        participant.isOnHold -> Color(0xFFF59E0B)
        else -> Color(0xFF21B573)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = 1.dp,
            color = if (!participant.isOnHold && (isConference || participant.isPrimary)) {
                Color(0xFF21B573).copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("conference_participant_${participant.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ContactAvatar(
                name = participant.displayName.ifBlank { participant.number },
                size = 42.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = participant.displayName.ifBlank { participant.number },
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (participant.number.isNotBlank() && participant.number != participant.displayName) {
                        Text(
                            text = participant.number,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (!isConference && participant.isOnHold && participant.state == CallState.CONFIRMED) {
                IconButton(
                    onClick = onFocus,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("participant_focus_${participant.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Switch to ${participant.displayName}",
                        tint = Color(0xFF21B573)
                    )
                }
            }

            if (participant.canSeparate) {
                IconButton(
                    onClick = onSeparate,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("participant_split_${participant.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.CallSplit,
                        contentDescription = "Split ${participant.displayName} from conference",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (participant.canDisconnect) {
                IconButton(
                    onClick = onDisconnect,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("participant_drop_${participant.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "Drop ${participant.displayName}",
                        tint = EndRed
                    )
                }
            }
        }
    }
}
