package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Invoice
import com.example.data.UiState
import com.example.data.formatCurrency
import com.example.data.formatDateDisplay
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeading
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Red500
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

@Composable
fun SavedTab(
    state: UiState<List<Invoice>>,
    onSelectInvoice: (Invoice) -> Unit,
    onDeleteInvoice: (Invoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingDelete by remember { mutableStateOf<Invoice?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeading(title = stringResource(R.string.section_saved_invoices))
                Text(
                    text = stringResource(R.string.saved_invoices_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate500,
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        when (state) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = RoyalBlue)
                    }
                }
            }

            is UiState.Error -> {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Unable to load saved invoices",
                        subtitle = state.message,
                    )
                }
            }

            is UiState.Success -> {
                if (state.data.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.FolderOpen,
                            title = stringResource(R.string.empty_saved),
                            subtitle = stringResource(R.string.empty_saved_hint),
                        )
                    }
                } else {
                    items(
                        items = state.data,
                        key = { it.id.ifBlank { it.invNumber } },
                    ) { invoice ->
                        SavedInvoiceCard(
                            invoice = invoice,
                            onClick = { onSelectInvoice(invoice) },
                            onDelete = { pendingDelete = invoice },
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_invoice_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.dialog_delete_invoice_body,
                        target.invNumber.ifBlank { target.id },
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteInvoice(target)
                    }
                ) {
                    Text(stringResource(R.string.action_delete), color = Red500)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun SavedInvoiceCard(
    invoice: Invoice,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val totals = remember(invoice) { invoice.computeTotals() }
    val clientDisplay = invoice.clientCompany.ifBlank { invoice.clientName }.ifBlank { "Unnamed Client" }
    val dateDisplay = formatDateDisplay(invoice.invDate)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_invoice_card_${invoice.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 14.dp, bottom = 6.dp, end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = invoice.invNumber.ifBlank { invoice.id },
                    style = MaterialTheme.typography.titleSmall,
                    color = DeepNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = dateDisplay,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                )
            }

            Text(
                text = "To: $clientDisplay",
                style = MaterialTheme.typography.bodyMedium,
                color = Slate900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
            )

            HorizontalDivider(
                color = Slate200,
                modifier = Modifier.padding(end = 8.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatCurrency(totals.grandTotal, invoice.invCurrency.ifBlank { "$" }),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = RoyalBlue,
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_saved_button_${invoice.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = Slate500,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
