package com.prati.meugasto.domain.nfce.parser

import com.prati.meugasto.domain.nfce.NfcePayloadValidator
import com.prati.meugasto.domain.nfce.NfceQrCode
import com.prati.meugasto.domain.nfce.NfceScrapedData
import com.prati.meugasto.domain.nfce.NfceScrapedItem
import org.jsoup.Jsoup

/**
 * Template comum `#tabResult` usado por ES, PE, RJ, SC e SP.
 */
internal class TabResultParser : NfceHtmlParser {
    override fun parse(html: String, qr: NfceQrCode): NfceScrapedData {
        val doc = Jsoup.parse(html)
        val rows = doc.select("#tabResult tr").takeIf { it.isNotEmpty() }
            ?: doc.select("tr")
        val items = rows
            .mapNotNull { row ->
                val name = NfcePortalReader.itemName(row) ?: return@mapNotNull null
                val price = NfcePortalReader.itemPrice(row) ?: return@mapNotNull null
                if (price <= 0.0) return@mapNotNull null

                NfceScrapedItem(
                    name = name,
                    code = NfcePortalReader.itemCode(row),
                    quantity = NfcePortalReader.itemQuantity(row),
                    unit = NfcePortalReader.itemUnit(row),
                    price = price
                )
            }

        val totals = NfcePortalReader.totals(doc)
        val total = totals.amountToPay ?: totals.itemsTotal ?: items.sumOf { it.price }

        return NfcePayloadValidator.validateScrapedData(
            NfceScrapedData(
                accessKey = qr.accessKey,
                supermarket = NfcePortalReader.supermarket(doc, qr.uf),
                items = items,
                totalPrice = total,
                date = NfcePortalReader.date(html),
                itemsTotal = totals.itemsTotal,
                declaredDiscount = totals.discount,
                paymentMethod = NfcePortalReader.paymentMethod(doc)
            )
        )
    }
}
