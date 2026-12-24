package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Invoice
import com.example.data.SUPPORTED_CURRENCIES
import com.example.ui.components.DatePickerField
import com.example.ui.components.LabeledTextField
import com.example.ui.components.SectionHeading
import com.example.ui.theme.IceBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Red500
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.util.LogoImageHelper
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun BusinessTab(
    invoice: Invoice,
    onUpdateInvoice: ((Invoice) -> Invoice) -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val logoBitmap: Bitmap? = remember(invoice.logo) {
        LogoImageHelper.decodeBase64ToBitmap(invoice.logo)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = LogoImageHelper.encodeUriToBase64(context, uri)
                res.onSuccess { encoded ->
                    onUpdateInvoice { it.copy(logo = encoded) }
                    onShowMessage("Company logo updated.", false)
                }.onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Failed to load logo.", true)
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeading(title = stringResource(R.string.section_business_details))
        }

        // Company Logo Uploader (Zero-permission Photo Picker)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.label_company_logo).uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate900,
                )
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("logo_uploader_box")
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    shape = RoundedCornerShape(10.dp),
                    color = if (logoBitmap != null) PureWhite else Slate100,
                    border = BorderStroke(1.5.dp, if (logoBitmap != null) RoyalBlue.copy(alpha = 0.4f) else Slate200),
                ) {
                    if (logoBitmap != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.label_company_logo),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(6.dp)),
                            )
                            IconButton(
                                onClick = {
                                    onUpdateInvoice { it.copy(logo = "") }
                                    onShowMessage("Logo removed.", false)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("remove_logo_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(Red500),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.remove_logo),
                                        tint = PureWhite,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(IceBlue),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = null,
                                    tint = RoyalBlue,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                text = stringResource(R.string.upload_logo),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Slate500,
                            )
                        }
                    }
                }
            }
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_company_name),
                value = invoice.bizName,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(bizName = valStr) } },
                placeholder = "e.g. Acme Corporation",
                testTag = "biz_name_input",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledTextField(
                    label = stringResource(R.string.label_email),
                    value = invoice.bizEmail,
                    onValueChange = { valStr -> onUpdateInvoice { it.copy(bizEmail = valStr) } },
                    placeholder = "billing@acme.com",
                    keyboardType = KeyboardType.Email,
                    testTag = "biz_email_input",
                    modifier = Modifier.weight(1f),
                )
                LabeledTextField(
                    label = stringResource(R.string.label_phone),
                    value = invoice.bizPhone,
                    onValueChange = { valStr -> onUpdateInvoice { it.copy(bizPhone = valStr) } },
                    placeholder = "+1 (555) 000-1234",
                    keyboardType = KeyboardType.Phone,
                    testTag = "biz_phone_input",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_address),
                value = invoice.bizAddress,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(bizAddress = valStr) } },
                placeholder = "123 Business St, Suite 100, New York, NY 10001",
                singleLine = false,
                minLines = 3,
                testTag = "biz_address_input",
            )
        }

        item {
            Spacer(Modifier.height(6.dp))
            SectionHeading(title = stringResource(R.string.section_invoice_metadata))
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledTextField(
                    label = stringResource(R.string.label_invoice_number),
                    value = invoice.invNumber,
                    onValueChange = { valStr -> onUpdateInvoice { it.copy(invNumber = valStr) } },
                    placeholder = "INV-2026-001",
                    testTag = "inv_number_input",
                    modifier = Modifier.weight(1f),
                )
                CurrencyDropdownField(
                    selectedSymbol = invoice.invCurrency,
                    onSelected = { symbol -> onUpdateInvoice { it.copy(invCurrency = symbol) } },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DatePickerField(
                    label = stringResource(R.string.label_issue_date),
                    value = invoice.invDate,
                    onDateSelected = { date -> onUpdateInvoice { it.copy(invDate = date) } },
                    testTag = "inv_date_picker",
                    modifier = Modifier.weight(1f),
                )
                DatePickerField(
                    label = stringResource(R.string.label_due_date),
                    value = invoice.invDue,
                    onDateSelected = { date -> onUpdateInvoice { it.copy(invDue = date) } },
                    testTag = "inv_due_picker",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CurrencyDropdownField(
    selectedSymbol: String,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedOption = SUPPORTED_CURRENCIES.firstOrNull { it.symbol == selectedSymbol }
        ?: SUPPORTED_CURRENCIES.first()

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.label_currency).uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = Slate900,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("currency_dropdown")
                    .clickable { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, Slate200),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = selectedOption.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = stringResource(R.string.label_currency),
                        tint = Slate500,
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                SUPPORTED_CURRENCIES.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelected(option.symbol)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}
