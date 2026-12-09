package id.ac.uii.gizipedia.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch
import id.ac.uii.gizipedia.domain.Product
import id.ac.uii.gizipedia.domain.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class Account(val uid: String, val email: String)

data class Contribution(
    val id: String,
    val uid: String,
    val barcode: String,
    val name: String,
    val brand: String,
    val ingredients: String,
    val note: String,
    /** Photo kinds stored under contributions/{id}/photos/{kind} (front / ingredients / nutrition). */
    val photos: List<String>,
    val status: String,
    val rejectReason: String,
    val createdAt: Long,
)

data class Report(val id: String, val barcode: String, val reason: String, val note: String, val createdAt: Long)

/**
 * Firebase access. [enabled] is false until app/google-services.json is added (FIREBASE_SETUP.md);
 * every caller checks it, so the rest of the app works without an account backend.
 * Security lives in firestore.rules, not here: the client is never trusted.
 * Photos are small JPEGs kept in Firestore so the project stays on the free Spark plan (Cloud Storage needs Blaze).
 */
class Cloud(context: Context) {
    val enabled: Boolean = FirebaseApp.getApps(context).isNotEmpty()

    init {
        if (enabled) {
            // shortcut: the app is demoed outside Play Store, so Play Integrity cannot attest it; register each
            // device's debug token (printed in Logcat) in Firebase Console > App Check. Switch to Play Integrity on release.
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        }
    }

    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    val account: Flow<Account?> = if (!enabled) flowOf(null) else callbackFlow {
        val l = FirebaseAuth.AuthStateListener { a -> trySend(a.currentUser?.let { Account(it.uid, it.email.orEmpty()) }) }
        auth.addAuthStateListener(l)
        awaitClose { auth.removeAuthStateListener(l) }
    }

    private fun uid(): String = auth.currentUser?.uid ?: throw IllegalStateException("Belum masuk")

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun signUp(email: String, password: String) {
        val user = auth.createUserWithEmailAndPassword(email.trim(), password).await().user ?: return
        db.collection("users").document(user.uid)
            .set(mapOf("role" to "USER", "createdAt" to FieldValue.serverTimestamp())).await()
    }

    suspend fun resetPassword(email: String) {
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    fun signOut() = auth.signOut()

    suspend fun isAdmin(): Boolean {
        val u = auth.currentUser ?: return false
        return db.collection("users").document(u.uid).get().await().getString("role") == "ADMIN"
    }

    suspend fun verifiedProduct(barcode: String): Product? {
        if (!enabled) return null
        val d = withTimeout(8_000) { db.collection("products").document(barcode).get().await() }
        if (!d.exists()) return null
        return Product(
            barcode = barcode,
            name = d.getString("name").orEmpty(),
            brand = d.getString("brand").orEmpty(),
            ingredients = d.getString("ingredients").orEmpty(),
            allergenTags = emptyList(),
            traceTags = emptyList(),
            nutrition = null,
            imageUrl = null,
            source = Source.GIZIPEDIA,
        )
    }

    /** True when a verified product or a pending contribution already uses this barcode. */
    suspend fun barcodeTaken(barcode: String): Boolean {
        if (db.collection("products").document(barcode).get().await().exists()) return true
        return myContributions().any { it.barcode == barcode && it.status == "PENDING" }
    }

    suspend fun submitContribution(
        barcode: String, name: String, brand: String, ingredients: String, note: String, photos: Map<String, ByteArray>,
    ) {
        val uid = uid()
        val doc = db.collection("contributions").document()
        val batch = db.batch()
        batch.set(
            doc,
            mapOf(
                "uid" to uid, "barcode" to barcode, "name" to name.trim(), "brand" to brand.trim(),
                "ingredients" to ingredients.trim(), "note" to note.trim(), "photos" to photos.keys.toList(),
                "status" to "PENDING", "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        photos.forEach { (kind, bytes) ->
            batch.set(doc.collection("photos").document(kind), mapOf("uid" to uid, "data" to Blob.fromBytes(bytes)))
        }
        batch.commit().await()
    }

    suspend fun myContributions(): List<Contribution> =
        db.collection("contributions").whereEqualTo("uid", uid()).get().await().documents
            .map(::contribution).sortedByDescending { it.createdAt }

    suspend fun pendingContributions(): List<Contribution> =
        db.collection("contributions").whereEqualTo("status", "PENDING").get().await().documents
            .map(::contribution).sortedBy { it.createdAt }

    suspend fun photo(contributionId: String, kind: String): ByteArray? =
        db.collection("contributions").document(contributionId).collection("photos").document(kind).get().await()
            .getBlob("data")?.toBytes()

    suspend fun approve(c: Contribution, name: String, brand: String, ingredients: String) {
        val batch = db.batch()
        batch.set(
            db.collection("products").document(c.barcode),
            mapOf(
                "name" to name.trim(), "brand" to brand.trim(), "ingredients" to ingredients.trim(),
                "verifiedBy" to uid(), "verifiedAt" to FieldValue.serverTimestamp(),
            )
        )
        close(batch, c, mapOf("status" to "APPROVED"))
    }

    suspend fun reject(c: Contribution, reason: String) =
        close(db.batch(), c, mapOf("status" to "REJECTED", "rejectReason" to reason.trim()))

    /** Sets the final status and drops the photos: they only serve the review and cost free-plan storage. */
    private suspend fun close(batch: WriteBatch, c: Contribution, status: Map<String, Any>) {
        val ref = db.collection("contributions").document(c.id)
        batch.update(ref, status)
        c.photos.forEach { batch.delete(ref.collection("photos").document(it)) }
        batch.commit().await()
    }

    suspend fun report(barcode: String, reason: String, note: String) {
        db.collection("reports").document().set(
            mapOf(
                "uid" to uid(), "barcode" to barcode, "reason" to reason, "note" to note.trim(),
                "status" to "OPEN", "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun openReports(): List<Report> =
        db.collection("reports").whereEqualTo("status", "OPEN").get().await().documents.map { d ->
            Report(d.id, d.getString("barcode").orEmpty(), d.getString("reason").orEmpty(), d.getString("note").orEmpty(), d.time())
        }.sortedBy { it.createdAt }

    suspend fun resolveReport(id: String) {
        db.collection("reports").document(id).update(mapOf("status" to "DONE")).await()
    }

    /** Deletes the user's contributions, photos, reports and account. Approved products stay, without the user's id. */
    suspend fun deleteAccount(password: String?) {
        val user = auth.currentUser ?: return
        if (password != null) user.reauthenticate(EmailAuthProvider.getCredential(user.email.orEmpty(), password)).await()
        val uid = user.uid
        for (c in myContributions()) {
            val ref = db.collection("contributions").document(c.id)
            c.photos.forEach { ref.collection("photos").document(it).delete().await() }
            ref.delete().await()
        }
        db.collection("reports").whereEqualTo("uid", uid).get().await().documents.forEach { it.reference.delete().await() }
        db.collection("users").document(uid).delete().await()
        user.delete().await()
    }

    /** Newer ingredient rules from Firestore as a rules.json-shaped string, or null when the app is up to date. */
    suspend fun newerRules(localVersion: Int): String? {
        if (!enabled) return null
        val version = withTimeout(8_000) { db.collection("ruleset").document("meta").get().await() }.getLong("version")?.toInt() ?: return null
        if (version <= localVersion) return null
        val items = db.collection("ruleset_items").get().await().documents
        val rules = JSONArray()
        items.forEach { d ->
            val o = JSONObject(d.data ?: return@forEach).put("id", d.id)
            rules.put(o)
        }
        return JSONObject().put("version", version).put("rules", rules).toString()
    }

    private fun DocumentSnapshot.time() = getTimestamp("createdAt")?.toDate()?.time ?: 0L

    @Suppress("UNCHECKED_CAST")
    private fun contribution(d: DocumentSnapshot) = Contribution(
        id = d.id,
        uid = d.getString("uid").orEmpty(),
        barcode = d.getString("barcode").orEmpty(),
        name = d.getString("name").orEmpty(),
        brand = d.getString("brand").orEmpty(),
        ingredients = d.getString("ingredients").orEmpty(),
        note = d.getString("note").orEmpty(),
        photos = (d.get("photos") as? List<String>).orEmpty(),
        status = d.getString("status").orEmpty(),
        rejectReason = d.getString("rejectReason").orEmpty(),
        createdAt = d.time(),
    )
}
