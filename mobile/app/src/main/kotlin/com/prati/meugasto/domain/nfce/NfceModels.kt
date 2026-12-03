package com.prati.meugasto.domain.nfce

import kotlinx.serialization.Serializable

@Serializable
data class NfceScrapedItem(
    val name: String,
    val code: String? = null,
    val quantity: Double,
    val unit: String,
    val price: Double
) {
    val unitPrice: Double
        get() = if (quantity > 0.0) price / quantity else price
}

@Serializable
data class NfceScrapedData(
    val accessKey: String,
    val supermarket: NfceSupermarketInfo,
    val items: List<NfceScrapedItem>,
    val totalPrice: Double,
    val date: String,
    /** Soma dos itens antes de desconto/acréscimo, quando o portal declara. */
    val itemsTotal: Double? = null,
    /** Desconto declarado pelo portal, quando presente. */
    val declaredDiscount: Double? = null,
    /** Forma de pagamento declarada pelo portal, quando presente. */
    val paymentMethod: String? = null
)

@Serializable
data class NfceSupermarketInfo(
    val name: String,
    val cnpj: String? = null,
    val city: String? = null,
    val state: String? = null,
    val type: com.prati.meugasto.domain.model.EstablishmentType = com.prati.meugasto.domain.model.EstablishmentDetector.detectType(name)
)

