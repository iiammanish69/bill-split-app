package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.ApprovalStatus
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.ExchangeRateSource
import com.example.domain.ExpenseCategory
import com.example.domain.ExpenseRecord
import com.example.domain.SettlementMethod
import com.example.domain.SettlementStatus
import com.example.domain.SettlementSuggestion
import com.example.domain.SplitMethod
import com.example.ui.components.QrCodeView
import com.example.ui.components.StatusChip
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ExpenseDetailDialog(
    expense: ExpenseRecord,
    masked: Boolean,
    onDismiss: () -> Unit,
    onApprove: () -> Unit,
    onDispute: (String) -> Unit,
    onDelete: () -> Unit
) {
    val ext = SplitUpColors.current
    val curr = CurrencyCode.safeValueOf(expense.currency)
    val status = ApprovalStatus.safeValueOf(expense.approvalStatus)
    val dateStr = SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()).format(Date(expense.expenseEpochMillis))
    var showDisputeInput by remember { mutableStateOf(false) }
    var disputeNote by remember { mutableStateOf(expense.disputeNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(
                        text = ExpenseCategory.safeValueOf(expense.category).label.uppercase(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusChip(
                        text = status.label.uppercase(),
                        containerColor = when (status) {
                            ApprovalStatus.APPROVED -> ext.positiveContainer
                            ApprovalStatus.DISPUTED -> ext.negativeContainer
                            ApprovalStatus.PENDING -> ext.warningContainer
                        },
                        contentColor = when (status) {
                            ApprovalStatus.APPROVED -> ext.positive
                            ApprovalStatus.DISPUTED -> ext.negative
                            ApprovalStatus.PENDING -> ext.warning
                        }
                    )
                }
                Text(expense.title, style = MaterialTheme.typography.headlineSmall)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = CurrencyFormatter.formatMinor(expense.amountMinor, curr, masked),
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = LedgerMonoFont)
                )
                Text(
                    text = "$dateStr · ${expense.groupName} · ${SplitMethod.safeValueOf(expense.splitMethod).label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (expense.exchangeRateMillis != 1000L) {
                    val rateStr = String.format(Locale.US, "%.3f", expense.exchangeRateMillis / 1000.0)
                    Text(
                        text = "Exchange rate locked at $rateStr (${ExchangeRateSource.safeValueOf(expense.exchangeRateSource).label})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!expense.merchantName.isNullOrBlank()) {
                    Text("Merchant: ${expense.merchantName}", style = MaterialTheme.typography.bodySmall)
                }
                if (!expense.locationLabel.isNullOrBlank()) {
                    Text("Location: ${expense.locationLabel}", style = MaterialTheme.typography.bodySmall)
                }
                if (expense.notes.isNotBlank()) {
                    Text("Notes: ${expense.notes}", style = MaterialTheme.typography.bodySmall)
                }
                if (!expense.disputeNote.isNullOrBlank() && status == ApprovalStatus.DISPUTED) {
                    Text(
                        text = "Dispute note: ${expense.disputeNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.negative
                    )
                }

                HorizontalDivider(color = ext.hairline)
                Text("PAID BY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                expense.payersMap.forEach { (member, amt) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(member, style = MaterialTheme.typography.bodyMedium)
                        Text(CurrencyFormatter.formatMinor(amt, curr, masked), style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont))
                    }
                }

                HorizontalDivider(color = ext.hairline)
                Text("SPLIT BREAKDOWN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                expense.sharesMap.forEach { (member, amt) ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(member, style = MaterialTheme.typography.bodyMedium)
                        Text(CurrencyFormatter.formatMinor(amt, curr, masked), style = MaterialTheme.typography.labelLarge.copy(fontFamily = LedgerMonoFont))
                    }
                }

                if (showDisputeInput) {
                    OutlinedTextField(
                        value = disputeNote,
                        onValueChange = { disputeNote = it },
                        label = { Text("What needs correction?") },
                        placeholder = { Text("e.g. Drinks were shared by two people only") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onDispute(disputeNote.trim().ifBlank { "Correction requested" })
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.negative),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Submit Dispute") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (status != ApprovalStatus.APPROVED) {
                            OutlinedButton(
                                onClick = {
                                    onApprove()
                                    onDismiss()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = "Approve", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approve")
                            }
                        }
                        OutlinedButton(
                            onClick = { showDisputeInput = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Dispute", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Question")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onDelete()
                    onDismiss()
                }
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = ext.negative, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Delete", color = ext.negative)
            }
        }
    )
}

/**
 * Full UPI & Manual Settlement dialog with partial settlement support, scannable UPI QR Code,
 * external UPI app handoff (never assumes completion!), nudge reminder share, and celebration state.
 */
@Composable
fun SettlementUpiDialog(
    suggestion: SettlementSuggestion,
    savedUpiId: String?,
    buildUpiUri: (payeeUpiId: String, payeeName: String, amountMinor: Long, note: String) -> Uri,
    onRecordSettlement: (
        amountMinor: Long,
        method: SettlementMethod,
        upiId: String?,
        status: SettlementStatus,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = SplitUpColors.current
    var amountText by remember(suggestion) {
        mutableStateOf(CurrencyFormatter.minorToEditableMajor(suggestion.amountMinor, suggestion.currency))
    }
    var method by remember { mutableStateOf(if (suggestion.currency == CurrencyCode.INR) SettlementMethod.UPI else SettlementMethod.BANK) }
    var upiId by remember(savedUpiId) { mutableStateOf(savedUpiId.orEmpty()) }
    var note by remember(suggestion) {
        mutableStateOf("SplitUp: ${suggestion.groupName.ifBlank { "Settlement" }}")
    }
    var upiLaunchError by remember { mutableStateOf<String?>(null) }
    var celebrated by remember { mutableStateOf(false) }

    val enteredMinor = CurrencyFormatter.parseMajorToMinor(amountText, suggestion.currency)
    val upiUri = remember(upiId, suggestion.toMember, enteredMinor, note) {
        if (upiId.isNotBlank() && enteredMinor > 0L) {
            buildUpiUri(upiId, suggestion.toMember, enteredMinor, note)
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (celebrated) "Settlement Recorded" else "Settle Up",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            if (celebrated) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.CheckCircle,
                        contentDescription = "Settled",
                        tint = ext.positive,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "${suggestion.fromMember} → ${suggestion.toMember}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = CurrencyFormatter.formatMinor(enteredMinor, suggestion.currency),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = LedgerMonoFont),
                        color = ext.positive
                    )
                    Text(
                        text = "Balances updated cleanly. You can review or confirm pending transfers from Home or Activity.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "${suggestion.fromMember} pays ${suggestion.toMember} (${suggestion.groupName.ifBlank { "Direct" }})",
                        style = MaterialTheme.typography.titleSmall
                    )

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Amount (${suggestion.currency.symbol}) — supports partial") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("settlement_amount_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SettlementMethod.UPI, SettlementMethod.CASH, SettlementMethod.BANK).forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label) }
                            )
                        }
                    }

                    if (method == SettlementMethod.UPI) {
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it },
                            label = { Text("Recipient UPI ID (VPA)") },
                            placeholder = { Text("name@okaxis, phone@ybl") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("settlement_upi_input")
                        )

                        if (upiUri != null) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                QrCodeView(payload = upiUri.toString(), size = 168.dp)
                                Text(
                                    text = "Scan with GPay, PhonePe, Paytm or BHIM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Button(
                                onClick = {
                                    upiLaunchError = null
                                    val payIntent = Intent(Intent.ACTION_VIEW, upiUri)
                                    try {
                                        context.startActivity(Intent.createChooser(payIntent, "Pay with UPI App"))
                                        // IMPORTANT: Never assume payment succeeded just by opening UPI app -> record INITIATED!
                                        onRecordSettlement(
                                            enteredMinor,
                                            SettlementMethod.UPI,
                                            upiId.trim(),
                                            SettlementStatus.INITIATED,
                                            "$note (UPI app opened — awaiting confirmation)"
                                        )
                                        celebrated = true
                                    } catch (_: Exception) {
                                        upiLaunchError = "No compatible UPI app found on this device. Use the QR code or mark as paid manually."
                                    }
                                },
                                enabled = enteredMinor > 0L,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_upi_app_button"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.OpenInNew, contentDescription = "Open UPI app", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open UPI App (Initiated)")
                            }
                        }

                        if (upiLaunchError != null) {
                            Text(upiLaunchError!!, style = MaterialTheme.typography.bodySmall, color = ext.warning)
                        }

                        Text(
                            text = "SplitUp never holds funds or asks for UPI PINs. Opening a UPI app marks the transfer as Initiated until confirmed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val msg = "Hi ${suggestion.fromMember}, quick friendly reminder via SplitUp: " +
                                    "${CurrencyFormatter.formatMinor(enteredMinor, suggestion.currency)} for ${suggestion.groupName.ifBlank { "our shared expenses" }}." +
                                    if (upiId.isNotBlank()) " UPI ID: $upiId" else ""
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg)
                                }
                                context.startActivity(Intent.createChooser(intent, "Send Nudge Reminder"))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = "Nudge", modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nudge")
                        }
                        Button(
                            onClick = {
                                onRecordSettlement(
                                    enteredMinor,
                                    method,
                                    upiId.trim().ifEmpty { null },
                                    SettlementStatus.CONFIRMED,
                                    note.trim()
                                )
                                celebrated = true
                            },
                            enabled = enteredMinor > 0L,
                            modifier = Modifier.weight(1f).testTag("record_confirmed_settlement_button")
                        ) {
                            Text("Confirm Paid")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (celebrated) "Done" else "Close") }
        }
    )
}
