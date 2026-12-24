package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bizName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LineItem(
    val id: String = UUID.randomUUID().toString(),
    val description: String = "",
    val quantity: Double = 1.0,
    val price: Double = 0.0,
    val tax: Double = 0.0,
) {
    val lineSubtotal: Double
        get() = quantity * price

    val lineTax: Double
        get() = if (tax > 0.0) lineSubtotal * (tax / 100.0) else 0.0

    fun toMap(): Map<String, Any> = mapOf(
        "id" to id.ifBlank { UUID.randomUUID().toString() },
        "description" to description.take(500),
        "quantity" to quantity,
        "price" to price,
        "tax" to tax,
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val logo: String = "",
    val bizName: String = "",
    val bizEmail: String = "",
    val bizPhone: String = "",
    val bizAddress: String = "",
    val invNumber: String = "",
    val invCurrency: String = "$",
    val invDate: String = todayIso(),
    val invDue: String = plusDaysIso(14),
    val clientCompany: String = "",
    val clientName: String = "",
    val clientEmail: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val items: List<LineItem> = emptyList(),
    val discount: Double = 0.0,
    val shipping: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun computeTotals(): InvoiceTotals {
        var subtotal = 0.0
        var taxTotal = 0.0
        items.forEach { item ->
            val lineSub = item.quantity * item.price
            subtotal += lineSub
            if (item.tax > 0.0) {
                taxTotal += lineSub * (item.tax / 100.0)
            }
        }
        val grandTotal = (subtotal + taxTotal - discount + shipping)
        return InvoiceTotals(
            subtotal = subtotal,
            taxTotal = taxTotal,
            discount = discount,
            shipping = shipping,
            grandTotal = grandTotal,
        )
    }

    fun toMutableFieldsMap(): Map<String, Any> = mapOf(
        "logo" to logo.take(250_000),
        "bizName" to bizName.trim().take(120),
        "bizEmail" to bizEmail.trim().take(200),
        "bizPhone" to bizPhone.trim().take(60),
        "bizAddress" to bizAddress.trim().take(500),
        "invNumber" to invNumber.trim().take(64),
        "invCurrency" to invCurrency.ifBlank { "$" }.let { if (it in ALLOWED_CURRENCIES) it else "$" },
        "invDate" to invDate.trim().take(32),
        "invDue" to invDue.trim().take(32),
        "clientCompany" to clientCompany.trim().take(120),
        "clientName" to clientName.trim().take(120),
        "clientEmail" to clientEmail.trim().take(200),
        "clientPhone" to clientPhone.trim().take(60),
        "clientAddress" to clientAddress.trim().take(500),
        "items" to items.take(100).map { it.toMap() },
        "discount" to discount.coerceIn(0.0, 100_000_000.0),
        "shipping" to shipping.coerceIn(0.0, 100_000_000.0),
        "notes" to notes.trim().take(2000),
    )

    companion object {
        val ALLOWED_CURRENCIES = setOf("$", "€", "£", "₹", "¥", "A$", "C$")
    }
}

data class InvoiceTotals(
    val subtotal: Double,
    val taxTotal: Double,
    val discount: Double,
    val shipping: Double,
    val grandTotal: Double,
)

data class CurrencyOption(
    val symbol: String,
    val label: String,
)

val SUPPORTED_CURRENCIES = listOf(
    CurrencyOption("$", "USD ($)"),
    CurrencyOption("€", "EUR (€)"),
    CurrencyOption("£", "GBP (£)"),
    CurrencyOption("₹", "INR (₹)"),
    CurrencyOption("¥", "JPY (¥)"),
    CurrencyOption("A$", "AUD (A$)"),
    CurrencyOption("C$", "CAD (C$)"),
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun formatCurrency(amount: Double, symbol: String): String {
    val formatter = NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
    val prefix = if (amount < 0) "-$symbol" else symbol
    return "$prefix${formatter.format(kotlin.math.abs(amount))}"
}

fun formatQuantity(qty: Double): String {
    return if (qty % 1.0 == 0.0) qty.toLong().toString() else String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
}

fun formatTaxRate(tax: Double): String {
    return if (tax % 1.0 == 0.0) "${tax.toLong()}%" else "${String.format(Locale.US, "%.2f", tax).trimEnd('0').trimEnd('.')}%"
}

fun todayIso(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(Date())
}

fun plusDaysIso(days: Int): String {
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, days)
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sdf.format(cal.time)
}

fun formatDateDisplay(isoDate: String): String {
    if (isoDate.isBlank()) return ""
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(isoDate) ?: return isoDate
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
        formatter.format(parsed)
    } catch (_: Exception) {
        isoDate
    }
}

fun sanitizeDocId(invoiceNumber: String): String {
    val cleaned = invoiceNumber
        .trim()
        .replace(Regex("[^a-zA-Z0-9_\\-]"), "-")
        .replace(Regex("-+"), "-")
        .trim('-')
        .take(128)
    return cleaned
}

fun computeInitials(bizName: String, email: String): String {
    val trimmedBiz = bizName.trim()
    if (trimmedBiz.isNotEmpty()) {
        val words = trimmedBiz.split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (words.size >= 2) {
            ("${words[0].first()}${words[1].first()}").uppercase(Locale.US)
        } else {
            words[0].take(2).uppercase(Locale.US)
        }
    }
    if (email.isNotBlank()) {
        return email.trim().take(2).uppercase(Locale.US)
    }
    return "IN"
}

fun createDemoInvoice(): Invoice = Invoice(
    bizName = "Stellaris Digital Agency",
    bizEmail = "accounts@stellaris.design",
    bizPhone = "+1 (800) 555-0199",
    bizAddress = "450 Blue Ocean Boulevard, Suite 300\nSan Francisco, CA 94107",
    invNumber = "INV-2026-8941",
    invCurrency = "$",
    invDate = "2026-06-07",
    invDue = "2026-06-22",
    clientCompany = "Apex Software Labs",
    clientName = "Sarah Jenkins",
    clientEmail = "billing@apexlabs.io",
    clientPhone = "+1 (415) 888-0245",
    clientAddress = "100 Silicon Highway, Block B\nSan Jose, CA 95112",
    items = listOf(
        LineItem(
            id = "demo-1",
            description = "UI/UX Interactive Dashboard Design - Design & Wireframing sprints",
            quantity = 42.0,
            price = 150.0,
            tax = 8.0,
        ),
        LineItem(
            id = "demo-2",
            description = "Frontend Architecture Implementation (Design System & Motion integration)",
            quantity = 60.0,
            price = 180.0,
            tax = 8.0,
        ),
        LineItem(
            id = "demo-3",
            description = "Database Modeling & API Optimization consultations",
            quantity = 12.0,
            price = 200.0,
            tax = 0.0,
        ),
    ),
    discount = 500.0,
    shipping = 50.0,
    notes = "Payment is due within 15 days of invoice issue date.\n\nWire Transfer details:\nBank: Blue Ribbon Trust\nAccount: 1294-8841-0941\nRouting: 021000021\n\nThank you for working with Stellaris. We appreciate your partnership!",
)
