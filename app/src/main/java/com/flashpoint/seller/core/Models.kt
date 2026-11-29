package com.flashpoint.seller.core

data class SellerProfile(
    val name: String = "", val email: String = "", val phone: String = "", val address: String = "",
    val category: String = "", val description: String = "", val openingHours: String = "",
    val closingHours: String = "", val approved: Boolean = false, val status: String = "PENDING",
    val exists: Boolean = false, val photo: String = "",
)

data class ImageMeta(val url: String, val publicId: String = "", val width: Int = 0, val height: Int = 0, val bytes: Long = 0)

data class CategoryItem(val id: String, val name: String)

data class ProductItem(
    val id: String, val name: String, val description: String, val price: Double,
    val categoryId: String, val categoryName: String, val images: List<ImageMeta>,
    val available: Boolean, val stock: Long, val variants: Map<String, List<String>>,
    val createdAt: Long, val salesCount: Long,
)

data class ProductDraft(
    val id: String, val name: String, val description: String, val price: Double,
    val categoryId: String, val categoryName: String, val available: Boolean, val stock: Long,
    val variants: Map<String, List<String>>,
)

data class OrderLine(val productId: String, val name: String, val qty: Int, val price: Double, val variant: String, val image: String)

data class OrderItem(
    val id: String, val customerName: String, val customerUid: String, val phone: String, val address: String,
    val notes: String, val items: List<OrderLine>, val total: Double, val deliveryCharge: Double,
    val status: String, val createdAt: Long, val deliveredAt: Long, val deliveryName: String,
) {
    /** What the seller earns: the order total without the delivery charge. */
    val sales: Double get() = total - deliveryCharge
}

data class NotificationInfo(
    val id: String, val title: String, val message: String, val imageUrl: String,
    val linkUrl: String, val buttonText: String, val read: Boolean, val createdAt: Long,
)

data class UserInfo(val uid: String, val email: String)
