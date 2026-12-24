package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Invoice
import com.example.data.LineItem
import com.example.data.formatCurrency
import com.example.data.formatQuantity
import com.example.data.formatTaxRate
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LabeledTextField
import com.example.ui.components.SectionHeading
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Red500
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import java.util.Locale

@Composable
fun ItemsTab(
    invoice: Invoice,
    onAddItem: (description: String, qtyRaw: String, priceRaw: String, taxRaw: String) -> Boolean,
    onRemoveItem: (String) -> Unit,
    onClearAllItems: () -> Unit,
    onUpdateInvoice: ((Invoice) -> Invoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    var desc by rememberSaveable { mutableStateOf("") }
    var qty by rememberSaveable { mutableStateOf("1") }
    var price by rememberSaveable { mutableStateOf("0.00") }
    var tax by rememberSaveable { mutableStateOf("0") }
    var showClearDialog by remember { mutableStateOf(false) }

    // Keep text fields synchronized cleanly when invoice is reset/loaded externally
    var discountText by remember(invoice.discount) {
        mutableStateOf(if (invoice.discount == 0.0) "0" else formatNumberInput(invoice.discount))
    }
    var shippingText by remember(invoice.shipping) {
        mutableStateOf(if (invoice.shipping == 0.0) "0" else formatNumberInput(invoice.shipping))
    }

    LaunchedEffect(invoice.discount) {
        val parsed = discountText.toDoubleOrNull() ?: 0.0
        if (parsed != invoice.discount) {
            discountText = if (invoice.discount == 0.0) "0" else formatNumberInput(invoice.discount)
        }
    }
    LaunchedEffect(invoice.shipping) {
        val parsed = shippingText.toDoubleOrNull() ?: 0.0
        if (parsed != invoice.shipping) {
            shippingText = if (invoice.shipping == 0.0) "0" else formatNumberInput(invoice.shipping)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeading(title = stringResource(R.string.section_invoice_items))
                if (invoice.items.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("clear_items_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = Red500,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            text = stringResource(R.string.action_clear_all),
                            color = Red500,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }

        // Add Item Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = Slate100,
                border = BorderStroke(1.dp, Slate200),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LabeledTextField(
                        label = stringResource(R.string.label_item_description),
                        value = desc,
                        onValueChange = { desc = it },
                        placeholder = "e.g. Web Development Services",
                        testTag = "item_desc_input",
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LabeledTextField(
                            label = stringResource(R.string.label_quantity),
                            value = qty,
                            onValueChange = { qty = it },
                            placeholder = "1",
                            keyboardType = KeyboardType.Decimal,
                            testTag = "item_qty_input",
                            modifier = Modifier.weight(1f),
                        )
                        LabeledTextField(
                            label = stringResource(R.string.label_unit_price),
                            value = price,
                            onValueChange = { price = it },
                            placeholder = "0.00",
                            keyboardType = KeyboardType.Decimal,
                            testTag = "item_price_input",
                            modifier = Modifier.weight(1.2f),
                        )
                        LabeledTextField(
                            label = stringResource(R.string.label_tax_percent),
                            value = tax,
                            onValueChange = { tax = it },
                            placeholder = "0",
                            keyboardType = KeyboardType.Decimal,
                            testTag = "item_tax_input",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Button(
                        onClick = {
                            if (onAddItem(desc, qty, price, tax)) {
                                desc = ""
                                qty = "1"
                                price = "0.00"
                                tax = "0"
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_item_button"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalBlue,
                            contentColor = PureWhite,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.action_add_item),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }

        // Current Items header
        item {
            Text(
                text = stringResource(R.string.current_items).uppercase(Locale.US),
                style = MaterialTheme.typography.labelMedium,
                color = Slate500,
            )
        }

        if (invoice.items.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShoppingBag,
                    title = stringResource(R.string.empty_items),
                    subtitle = stringResource(R.string.empty_items_hint),
                )
            }
        } else {
            items(items = invoice.items, key = { it.id }) { item ->
                LineItemCard(
                    item = item,
                    currency = invoice.invCurrency,
                    onRemove = { onRemoveItem(item.id) },
                )
            }
        }

        // Extra Configurations
        item {
            Spacer(Modifier.height(6.dp))
            SectionHeading(title = stringResource(R.string.section_extra_config))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledTextField(
                    label = stringResource(R.string.label_discount),
                    value = discountText,
                    onValueChange = { raw ->
                        discountText = raw
                        val parsed = raw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        onUpdateInvoice { it.copy(discount = parsed) }
                    },
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "inv_discount_input",
                    modifier = Modifier.weight(1f),
                )
                LabeledTextField(
                    label = stringResource(R.string.label_shipping),
                    value = shippingText,
                    onValueChange = { raw ->
                        shippingText = raw
                        val parsed = raw.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                        onUpdateInvoice { it.copy(shipping = parsed) }
                    },
                    placeholder = "0",
                    keyboardType = KeyboardType.Decimal,
                    testTag = "inv_shipping_input",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_notes),
                value = invoice.notes,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(notes = valStr) } },
                placeholder = "e.g. Payment due within 15 days. Bank Transfer details...",
                singleLine = false,
                minLines = 3,
                maxLines = 6,
                testTag = "inv_notes_input",
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.dialog_clear_items_title)) },
            text = { Text(stringResource(R.string.dialog_clear_items_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAllItems()
                    }
                ) {
                    Text(stringResource(R.string.action_clear_all), color = Red500)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun LineItemCard(
    item: LineItem,
    currency: String,
    onRemove: () -> Unit,
) {
    val taxSuffix = if (item.tax > 0.0) " (+${formatTaxRate(item.tax)} tax)" else ""
    val subLine = "${formatQuantity(item.quantity)} x ${formatCurrency(item.price, currency)} = ${formatCurrency(item.lineSubtotal, currency)}$taxSuffix"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Slate900,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("remove_item_button_${item.id}"),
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

private fun formatNumberInput(value: Double): String {
    return if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}
