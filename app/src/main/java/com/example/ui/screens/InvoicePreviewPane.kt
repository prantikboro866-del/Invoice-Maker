package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Invoice
import com.example.data.formatCurrency
import com.example.data.formatQuantity
import com.example.data.formatTaxRate
import com.example.data.sanitizeDocId
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.Emerald500
import com.example.ui.theme.IceBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.util.InvoicePdfExporter
import com.example.util.LogoImageHelper
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun InvoicePreviewPane(
    invoice: Invoice,
    onShowMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = InvoicePdfExporter.writePdfToUri(context, uri, invoice)
                res.onSuccess {
                    onShowMessage("PDF saved successfully!", false)
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Failed to save PDF.", true)
                }
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Slate50),
    ) {
        // Floating Toolbar matching .preview-toolbar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = PureWhite,
            shadowElevation = 1.dp,
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(Emerald500),
                        )
                        Text(
                            text = stringResource(R.string.live_preview),
                            style = MaterialTheme.typography.labelMedium,
                            color = Slate500,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val res = InvoicePdfExporter.sharePdf(context, invoice)
                                    res.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Failed to share PDF.", true)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("share_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.action_share_pdf),
                                tint = DeepNavy,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        OutlinedButton(
                            onClick = { InvoicePdfExporter.printInvoice(context, invoice) },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("print_invoice_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = null,
                                tint = Slate900,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.action_print),
                                color = Slate900,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }

                        Button(
                            onClick = {
                                val fileName = "${sanitizeDocId(invoice.invNumber).ifBlank { "INVOICE" }}.pdf"
                                savePdfLauncher.launch(fileName)
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalBlue,
                                contentColor = PureWhite,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("download_pdf_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                text = "PDF",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
                HorizontalDivider(color = Slate200)
            }
        }

        // Scrollable A4 Paper Container
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            val paperWidth = maxWidth.coerceAtMost(640.dp)
            InvoicePaper(
                invoice = invoice,
                modifier = Modifier
                    .width(paperWidth)
                    .shadow(elevation = 8.dp, shape = RoundedCornerShape(4.dp)),
            )
        }
    }
}

@Composable
private fun InvoicePaper(
    invoice: Invoice,
    modifier: Modifier = Modifier,
) {
    val totals = remember(invoice) { invoice.computeTotals() }
    val currency = invoice.invCurrency.ifBlank { "$" }
    val logoBitmap: Bitmap? = remember(invoice.logo) {
        LogoImageHelper.decodeBase64ToBitmap(invoice.logo)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = PureWhite,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Navy Accent Strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(DeepNavy),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Header Section: Branding + Invoice Meta
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1.2f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.label_company_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(44.dp)
                                    .padding(bottom = 6.dp),
                            )
                        }
                        FallbackText(
                            value = invoice.bizName,
                            fallback = stringResource(R.string.fallback_company),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp),
                            activeColor = DeepNavy,
                        )
                        FallbackText(
                            value = invoice.bizEmail,
                            fallback = stringResource(R.string.fallback_biz_email),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            activeColor = Slate500,
                        )
                        FallbackText(
                            value = invoice.bizPhone,
                            fallback = stringResource(R.string.fallback_phone),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            activeColor = Slate500,
                        )
                        FallbackText(
                            value = invoice.bizAddress,
                            fallback = stringResource(R.string.fallback_biz_address),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                            activeColor = Slate500,
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.invoice_heading),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                            ),
                            color = DeepNavy,
                        )
                        Spacer(Modifier.height(4.dp))
                        MetaRow(
                            label = "Invoice No:",
                            value = invoice.invNumber.ifBlank { stringResource(R.string.fallback_inv_number) },
                            isFallback = invoice.invNumber.isBlank(),
                        )
                        MetaRow(
                            label = "Date:",
                            value = invoice.invDate.ifBlank { stringResource(R.string.fallback_date) },
                            isFallback = invoice.invDate.isBlank(),
                        )
                        MetaRow(
                            label = "Due Date:",
                            value = invoice.invDue.ifBlank { stringResource(R.string.fallback_date) },
                            isFallback = invoice.invDue.isBlank(),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.balance_due),
                            style = MaterialTheme.typography.labelSmall,
                            color = DeepNavy,
                        )
                        Text(
                            text = formatCurrency(totals.grandTotal, currency),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp,
                            ),
                            color = RoyalBlue,
                        )
                    }
                }

                HorizontalDivider(color = Slate200)

                // Client Billing Details
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = stringResource(R.string.bill_to).uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Slate400,
                    )
                    Spacer(Modifier.height(2.dp))
                    FallbackText(
                        value = invoice.clientCompany,
                        fallback = stringResource(R.string.fallback_client_company),
                        style = MaterialTheme.typography.titleSmall,
                        activeColor = Slate900,
                    )
                    FallbackText(
                        value = invoice.clientName,
                        fallback = stringResource(R.string.fallback_client_name),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp),
                        activeColor = Slate900,
                    )
                    FallbackText(
                        value = invoice.clientEmail,
                        fallback = stringResource(R.string.fallback_client_email),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        activeColor = Slate500,
                    )
                    FallbackText(
                        value = invoice.clientPhone,
                        fallback = stringResource(R.string.fallback_client_phone),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                        activeColor = Slate500,
                    )
                    FallbackText(
                        value = invoice.clientAddress,
                        fallback = stringResource(R.string.fallback_client_address),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 14.sp),
                        activeColor = Slate500,
                    )
                }

                // Items Table (horizontally scrollable on ultra-narrow displays)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    val tableWidth = 480.dp
                    Column(modifier = Modifier.width(tableWidth)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .background(IceBlue)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            TableHeaderCell("ITEM DESCRIPTION", Modifier.weight(2.6f), TextAlign.Start)
                            TableHeaderCell("QTY", Modifier.weight(0.6f), TextAlign.End)
                            TableHeaderCell("RATE", Modifier.weight(1.0f), TextAlign.End)
                            TableHeaderCell("TAX", Modifier.weight(0.7f), TextAlign.End)
                            TableHeaderCell("AMOUNT", Modifier.weight(1.1f), TextAlign.End)
                        }

                        if (invoice.items.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 26.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_preview_table),
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = Slate400,
                                )
                            }
                            HorizontalDivider(color = Slate200)
                        } else {
                            invoice.items.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 11.sp,
                                        ),
                                        color = Slate900,
                                        modifier = Modifier.weight(2.6f).padding(end = 8.dp),
                                    )
                                    TableBodyCell(formatQuantity(item.quantity), Modifier.weight(0.6f))
                                    TableBodyCell(formatCurrency(item.price, currency), Modifier.weight(1.0f))
                                    TableBodyCell(formatTaxRate(item.tax), Modifier.weight(0.7f))
                                    TableBodyCell(formatCurrency(item.lineSubtotal, currency), Modifier.weight(1.1f))
                                }
                                HorizontalDivider(color = Slate200)
                            }
                        }
                    }
                }

                // Summary & Terms Footer
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Totals breakdown
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SummaryRow(
                            label = stringResource(R.string.subtotal),
                            value = formatCurrency(totals.subtotal, currency),
                        )
                        SummaryRow(
                            label = stringResource(R.string.tax_total),
                            value = formatCurrency(totals.taxTotal, currency),
                        )
                        if (totals.discount > 0.0) {
                            SummaryRow(
                                label = stringResource(R.string.discount),
                                value = "-${formatCurrency(totals.discount, currency)}",
                            )
                        }
                        if (totals.shipping > 0.0) {
                            SummaryRow(
                                label = stringResource(R.string.shipping),
                                value = "+${formatCurrency(totals.shipping, currency)}",
                            )
                        }
                        HorizontalDivider(
                            color = DeepNavy,
                            thickness = 2.dp,
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.total_amount),
                                style = MaterialTheme.typography.titleSmall,
                                color = DeepNavy,
                            )
                            Text(
                                text = formatCurrency(totals.grandTotal, currency),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = RoyalBlue,
                            )
                        }
                    }

                    // Notes & Payment Terms
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.notes_and_terms).uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = Slate400,
                        )
                        FallbackText(
                            value = invoice.notes,
                            fallback = stringResource(R.string.fallback_notes),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 15.sp),
                            activeColor = Slate500,
                        )
                    }
                }

                // Bottom Thank You Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = Slate200)
                    Text(
                        text = stringResource(R.string.thank_you_business),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                        color = Slate400,
                    )
                }
            }
        }
    }
}

@Composable
private fun FallbackText(
    value: String,
    fallback: String,
    style: androidx.compose.ui.text.TextStyle,
    activeColor: androidx.compose.ui.graphics.Color,
) {
    val isBlank = value.isBlank()
    Text(
        text = if (isBlank) fallback else value,
        style = if (isBlank) style.copy(fontStyle = FontStyle.Italic) else style,
        color = if (isBlank) Slate400 else activeColor,
    )
}

@Composable
private fun MetaRow(
    label: String,
    value: String,
    isFallback: Boolean,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = Slate500,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                fontStyle = if (isFallback) FontStyle.Italic else FontStyle.Normal,
            ),
            color = if (isFallback) Slate400 else Slate900,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier,
    align: TextAlign,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
        color = DeepNavy,
        textAlign = align,
        modifier = modifier,
    )
}

@Composable
private fun TableBodyCell(
    text: String,
    modifier: Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
        color = Slate900,
        textAlign = TextAlign.End,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Slate500,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Slate900,
        )
    }
}
