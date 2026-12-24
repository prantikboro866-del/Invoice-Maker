package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class InvoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeInvoices(expectedUserId: String): Flow<List<Invoice>> = flow {
        val uid = requireUserId()
        check(uid == expectedUserId) { "Signed-in user changed." }
        val path = "users/$uid/invoices"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("invoices")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Invoice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateUserProfile(
        expectedUserId: String,
        defaultBizName: String,
        email: String,
    ): Result<UserProfile> {
        val docPath = "users/$expectedUserId"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Signed-in user changed." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existingProfile = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfile(id = uid, userId = uid, bizName = defaultBizName, email = email)
                Result.success(existingProfile)
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "bizName" to defaultBizName.trim().take(120),
                    "email" to email.trim().take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(UserProfile(id = uid, userId = uid, bizName = defaultBizName.trim(), email = email.trim()))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveInvoice(expectedUserId: String, invoice: Invoice): Result<SaveInvoiceResult> {
        val docId = sanitizeDocId(invoice.invNumber)
        if (docId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invoice number must contain letters or digits."))
        }
        if (invoice.bizName.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter your Company Name before saving."))
        }
        if (invoice.logo.length > 250_000) {
            return Result.failure(IllegalArgumentException("Company logo is too large. Please pick a smaller image."))
        }
        val docPath = "users/$expectedUserId/invoices/$docId"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Signed-in user changed." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("invoices")
                .document(docId)

            val existing = docRef.get().await()
            val mutableFields = invoice.toMutableFieldsMap()

            if (existing.exists()) {
                val updatePayload = mutableFields + ("updatedAt" to FieldValue.serverTimestamp())
                docRef.update(updatePayload).await()
                Result.success(SaveInvoiceResult(docId = docId, isUpdate = true))
            } else {
                val createPayload = mutableFields + mapOf(
                    "userId" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(createPayload).await()
                Result.success(SaveInvoiceResult(docId = docId, isUpdate = false))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteInvoice(expectedUserId: String, docId: String): Result<Unit> {
        val docPath = "users/$expectedUserId/invoices/$docId"
        return try {
            val uid = requireUserId()
            check(uid == expectedUserId) { "Signed-in user changed." }
            require(docId.isNotBlank()) { "Invoice ID must not be blank." }
            db.collection("users")
                .document(uid)
                .collection("invoices")
                .document(docId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

data class SaveInvoiceResult(
    val docId: String,
    val isUpdate: Boolean,
)
