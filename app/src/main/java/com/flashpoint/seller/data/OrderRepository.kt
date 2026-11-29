package com.flashpoint.seller.data

import com.flashpoint.seller.core.*
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume

class OrderRepository {
    private val db = Db.db

    fun orders(uid: String): Flow<List<OrderItem>> = callbackFlow {
        val q = db.getReference("orders").orderByChild("sellerUid").equalTo(uid)
        val l = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                trySend(snap.children.map { o ->
                    OrderItem(o.key.orEmpty(), o.s("customerName"), o.s("customerUid"), o.s("phone"), o.s("address"), o.s("notes"),
                        o.child("items").children.map { i ->
                            OrderLine(i.s("productId"), i.s("productName"), i.n("quantity").toInt(), i.d("price"), i.s("selectedVariant"), i.s("image"))
                        },
                        o.d("totalAmount"), o.d("deliveryCharge"), o.s("status"), o.n("createdAt"), o.n("deliveredAt"), o.s("deliveryName"))
                }.sortedByDescending { it.createdAt })
            }
            override fun onCancelled(e: DatabaseError) { close(e.toException()) }
        }
        q.addValueEventListener(l)
        awaitClose { q.removeEventListener(l) }
    }

    private suspend fun add(uid: String, productId: String, field: String, delta: Long, minResult: Long?): Boolean =
        suspendCancellableCoroutine { cont ->
            db.getReference("products/$uid/$productId/$field").runTransaction(object : Transaction.Handler {
                override fun doTransaction(d: MutableData): Transaction.Result {
                    val cur = (d.value as? Number)?.toLong() ?: 0L
                    val next = cur + delta
                    if (minResult != null && next < minResult) return Transaction.abort()
                    d.value = next
                    return Transaction.success(d)
                }
                override fun onComplete(e: DatabaseError?, committed: Boolean, s: DataSnapshot?) {
                    if (cont.isActive) cont.resume(committed && e == null)
                }
            })
        }

    /** Accepting reserves stock (transactions) and counts the sale, then moves the order to ACCEPTED. */
    suspend fun accept(uid: String, o: OrderItem) {
        val taken = mutableListOf<OrderLine>()
        for (l in o.items) {
            if (add(uid, l.productId, "stock", -l.qty.toLong(), 0L)) taken += l
            else {
                taken.forEach { add(uid, it.productId, "stock", it.qty.toLong(), null) } // put stock back
                throw ValidationException("Not enough stock for ${l.name}.")
            }
        }
        o.items.forEach { add(uid, it.productId, "salesCount", it.qty.toLong(), null) }
        setStatus(o.id, "ACCEPTED")
    }

    suspend fun setStatus(orderId: String, status: String) {
        db.reference.updateChildren(
            mapOf("orders/$orderId/status" to status, "orders/$orderId/updatedAt" to ServerValue.TIMESTAMP)).await()
    }
}
