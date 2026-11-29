package com.flashpoint.seller.data

import android.content.Context
import android.net.Uri
import com.flashpoint.seller.core.*
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class CatalogRepository {
    private val db = Db.db

    private fun <T> listen(path: String, map: (DataSnapshot) -> T): Flow<T> = callbackFlow {
        val ref = db.getReference(path)
        val l = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) { trySend(map(snap)) }
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        ref.addValueEventListener(l)
        awaitClose { ref.removeEventListener(l) }
    }

    fun categories(uid: String): Flow<List<CategoryItem>> = listen("sellerCategories/$uid") { s ->
        s.children.map { CategoryItem(it.key.orEmpty(), it.s("name")) }.sortedBy { it.name.lowercase() }
    }

    suspend fun saveCategory(uid: String, id: String?, name: String) {
        if (name.isBlank()) throw ValidationException("Please complete all required fields.")
        val key = id ?: db.getReference("sellerCategories/$uid").push().key.orEmpty()
        val map = mutableMapOf<String, Any>("name" to name.trim(), "updatedAt" to ServerValue.TIMESTAMP)
        if (id == null) map["createdAt"] = ServerValue.TIMESTAMP
        val updates = HashMap<String, Any>()
        map.forEach { (k, v) -> updates["sellerCategories/$uid/$key/$k"] = v }
        if (id != null) {
            // keep the category name on products in sync
            db.getReference("products/$uid").get().await().children
                .filter { it.s("categoryId") == id }
                .forEach { updates["products/$uid/${it.key}/categoryName"] = name.trim() }
        }
        db.reference.updateChildren(updates).await()
    }

    /** Deletes a category; its products move to [moveTo] (or become uncategorised). */
    suspend fun deleteCategory(uid: String, c: CategoryItem, moveTo: CategoryItem?) {
        val updates = HashMap<String, Any?>()
        updates["sellerCategories/$uid/${c.id}"] = null
        db.getReference("products/$uid").get().await().children.filter { it.s("categoryId") == c.id }.forEach {
            updates["products/$uid/${it.key}/categoryId"] = moveTo?.id ?: ""
            updates["products/$uid/${it.key}/categoryName"] = moveTo?.name ?: ""
        }
        db.reference.updateChildren(updates).await()
    }

    fun products(uid: String): Flow<List<ProductItem>> = listen("products/$uid") { s ->
        s.children.map { p ->
            ProductItem(p.key.orEmpty(), p.s("name"), p.s("description"), p.d("price"), p.s("categoryId"), p.s("categoryName"),
                p.child("images").children.mapNotNull { i ->
                    val url = (i.child("url").value ?: i.value)?.toString().orEmpty()
                    if (url.startsWith("http")) ImageMeta(url, i.s("publicId"), i.n("width").toInt(), i.n("height").toInt(), i.n("bytes")) else null
                },
                p.child("available").value == true, p.n("stock"),
                p.child("variants").children.associate { a -> a.key.orEmpty() to a.children.mapNotNull { it.value?.toString() } }
                    .filterValues { it.isNotEmpty() },
                p.n("createdAt"), p.n("salesCount"))
        }.sortedByDescending { it.createdAt }
    }

    /** Uploads new images to Cloudinary (progress 0..100 across all images), then writes the product. */
    suspend fun saveProduct(
        ctx: Context, uid: String, d: ProductDraft, kept: List<ImageMeta>, newImages: List<Uri>, onProgress: (Int) -> Unit,
    ) {
        if (d.name.isBlank() || d.price <= 0 || d.stock < 0) throw ValidationException("Please complete all required fields.")
        if (kept.isEmpty() && newImages.isEmpty()) throw ValidationException("Please add at least one product image.")
        val uploaded = newImages.mapIndexed { i, uri ->
            CloudinaryUploader.upload(ctx, uri) { p -> onProgress((i * 100 + p) / newImages.size) }
        }
        val images = kept + uploaded
        val isNew = d.id.isBlank()
        val id = if (isNew) db.getReference("products/$uid").push().key.orEmpty() else d.id
        val map = HashMap<String, Any?>()
        map["name"] = d.name.trim(); map["description"] = d.description.trim(); map["price"] = d.price
        map["categoryId"] = d.categoryId; map["categoryName"] = d.categoryName
        map["available"] = d.available; map["stock"] = d.stock
        map["updatedAt"] = ServerValue.TIMESTAMP
        map["images"] = images.mapIndexed { i, m ->
            i.toString() to mapOf("url" to m.url, "publicId" to m.publicId, "width" to m.width, "height" to m.height, "bytes" to m.bytes)
        }.toMap()
        map["variants"] = if (d.variants.isEmpty()) null else d.variants
        if (isNew) { map["createdAt"] = ServerValue.TIMESTAMP; map["salesCount"] = 0 }
        db.getReference("products/$uid/$id").updateChildren(map).await()
    }

    suspend fun setAvailable(uid: String, id: String, available: Boolean) {
        db.getReference("products/$uid/$id/available").setValue(available).await()
    }

    suspend fun deleteProduct(uid: String, id: String) { db.getReference("products/$uid/$id").removeValue().await() }
}
