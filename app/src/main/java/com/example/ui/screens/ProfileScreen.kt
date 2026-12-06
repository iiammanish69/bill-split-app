package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyCode
import com.example.domain.CurrencyFormatter
import com.example.domain.EntitlementPlan
import com.example.domain.ThemeMode
import com.example.ui.components.HairlineCard
import com.example.ui.components.StatusChip
import com.example.ui.theme.LedgerMonoFont
import com.example.ui.theme.SplitUpColors
import com.example.viewmodel.SplitUpUiState

@Composable
fun ProfileScreen(
    state: SplitUpUiState,
    userEmail: String?,
    entitlement: EntitlementPlan,
    onSaveProfile: (
        displayName: String,
        preferredCurrency: CurrencyCode,
        upiId: String?,
        monthlyBudgetMinor: Long,
        darkThemeMode: ThemeMode,
        aiConsentGranted: Boolean
    ) -> Unit,
    onBuildCsvExport: () -> String,
    onSignOut: () -> Unit,
    onRequestSignInFromDemo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = SplitUpColors.current
    val profile = state.profile

    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var upiId by remember(profile.upiId) { mutableStateOf(profile.upiId.orEmpty()) }
    var preferredCurrency by remember(profile.preferredCurrency) {
        mutableStateOf(CurrencyCode.safeValueOf(profile.preferredCurrency))
    }
    var monthlyBudgetText by remember(profile.monthlyBudgetMinor, preferredCurrency) {
        mutableStateOf(CurrencyFormatter.minorToEditableMajor(profile.monthlyBudgetMinor, preferredCurrency))
    }
    var themeMode by remember(profile.darkThemeMode) {
        mutableStateOf(ThemeMode.safeValueOf(profile.darkThemeMode))
    }
    var aiConsent by remember(profile.aiConsentGranted) { mutableStateOf(profile.aiConsentGranted) }

    var showExportPreview by remember { mutableStateOf(false) }
    var exportPreviewCsv by remember { mutableStateOf("") }
    var showProSheet by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Identity Card
        item {
            HairlineCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.displayName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = if (state.demoMode) "Local Demo Mode (On-Device Only)" else (userEmail ?: "Signed in with Google"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusChip(
                        text = if (state.demoMode) "DEMO" else entitlement.tierName.uppercase(),
                        containerColor = if (state.demoMode) ext.warningContainer else ext.positiveContainer,
                        contentColor = if (state.demoMode) ext.warning else ext.positive
                    )
                }
                if (state.demoMode) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRequestSignInFromDemo,
                        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("profile_demo_signin_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Sign in with Google for Cloud Sync")
                    }
                }
            }
        }

        // Financial Preferences & UPI ID
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("FINANCIAL PROFILE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = upiId,
                    onValueChange = { upiId = it },
                    label = { Text("Your UPI ID (for receiving settlements)") },
                    placeholder = { Text("yourname@okaxis") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_upi_input")
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = monthlyBudgetText,
                    onValueChange = { monthlyBudgetText = it },
                    label = { Text("Monthly personal budget (${preferredCurrency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_budget_input")
                )
                Spacer(Modifier.height(12.dp))
                Text("PREFERRED CURRENCY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CurrencyCode.entries) { code ->
                        FilterChip(
                            selected = preferredCurrency == code,
                            onClick = { preferredCurrency = code },
                            label = { Text("${code.symbol} ${code.name}") }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = themeMode == mode,
                            onClick = { themeMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AI Financial Assistant Access", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Allow sharing aggregated monthly summary with Gemini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = aiConsent, onCheckedChange = { aiConsent = it })
                }

                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val budgetMinor = CurrencyFormatter.parseMajorToMinor(monthlyBudgetText, preferredCurrency)
                        onSaveProfile(displayName, preferredCurrency, upiId.ifBlank { null }, budgetMinor, themeMode, aiConsent)
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save Preferences")
                }
            }
        }

        // Data Export & SplitUp Pro
        item {
            HairlineCard(contentPadding = 16.dp) {
                Text("DATA & PLAN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        exportPreviewCsv = onBuildCsvExport()
                        showExportPreview = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("export_csv_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Download, contentDescription = "Export CSV", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Preview & Export Ledger (CSV)")
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showProSheet = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("view_pro_plan_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.Verified, contentDescription = "SplitUp Pro", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("SplitUp Plan & Entitlements")
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Sign out", tint = ext.negative, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.demoMode) "Exit Demo Mode" else "Sign Out",
                    color = ext.negative,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showExportPreview) {
        AlertDialog(
            onDismissRequest = { showExportPreview = false },
            title = { Text("Export Preview (CSV)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Review your authorized expense ledger before sharing externally (${state.expenses.size} rows):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = exportPreviewCsv.lines().take(12).joinToString("\n"),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = LedgerMonoFont)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "SplitUp Expense Export")
                            putExtra(Intent.EXTRA_TEXT, exportPreviewCsv)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share SplitUp CSV"))
                        showExportPreview = false
                    }
                ) { Text("Share CSV") }
            },
            dismissButton = {
                TextButton(onClick = { showExportPreview = false }) { Text("Cancel") }
            }
        )
    }

    if (showProSheet) {
        AlertDialog(
            onDismissRequest = { showProSheet = false },
            title = { Text("SplitUp Free & Pro", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("FREE (INCLUDED ALWAYS)", style = MaterialTheme.typography.labelSmall, color = ext.positive)
                    Text(
                        "• Unlimited manual expense splitting\n• Unlimited groups (Trip, Roommate, Couple)\n• Smart debt simplification & UPI handoff\n• Offline-ready ledger & CSV export",
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(color = ext.hairline)
                    Text("SPLITUP PRO (COMING WITH PLAY BILLING)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "• High-volume AI receipt scans (currently ${entitlement.monthlyReceiptScansIncluded}/mo included)\n• Multi-trip archival PDF bundles\n• Custom recurring rule automation",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "No billing is charged until Google Play In-App Billing is configured.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.subtleText
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showProSheet = false }) { Text("Got it") } }
        )
    }
}
