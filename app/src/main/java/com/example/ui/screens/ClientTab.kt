package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Invoice
import com.example.ui.components.LabeledTextField
import com.example.ui.components.SectionHeading

@Composable
fun ClientTab(
    invoice: Invoice,
    onUpdateInvoice: ((Invoice) -> Invoice) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeading(title = stringResource(R.string.section_client_details))
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_client_company),
                value = invoice.clientCompany,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(clientCompany = valStr) } },
                placeholder = "e.g. Wayne Enterprises",
                testTag = "client_company_input",
            )
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_client_contact),
                value = invoice.clientName,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(clientName = valStr) } },
                placeholder = "e.g. Bruce Wayne",
                testTag = "client_name_input",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LabeledTextField(
                    label = stringResource(R.string.label_email),
                    value = invoice.clientEmail,
                    onValueChange = { valStr -> onUpdateInvoice { it.copy(clientEmail = valStr) } },
                    placeholder = "bruce@wayne.com",
                    keyboardType = KeyboardType.Email,
                    testTag = "client_email_input",
                    modifier = Modifier.weight(1f),
                )
                LabeledTextField(
                    label = stringResource(R.string.label_phone),
                    value = invoice.clientPhone,
                    onValueChange = { valStr -> onUpdateInvoice { it.copy(clientPhone = valStr) } },
                    placeholder = "+1 (555) 999-8888",
                    keyboardType = KeyboardType.Phone,
                    testTag = "client_phone_input",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            LabeledTextField(
                label = stringResource(R.string.label_billing_address),
                value = invoice.clientAddress,
                onValueChange = { valStr -> onUpdateInvoice { it.copy(clientAddress = valStr) } },
                placeholder = "1007 Mountain Drive, Gotham City, NJ 07001",
                singleLine = false,
                minLines = 3,
                testTag = "client_address_input",
            )
        }
    }
}
