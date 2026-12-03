package com.prati.meugasto.domain.nfce.parser

import com.prati.meugasto.domain.nfce.NfcePortalDataParser
import com.prati.meugasto.domain.nfce.NfceSupermarketInfo
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Leitura comum aos portais: cabeçalho, totais, quantidade e forma de pagamento. */
internal object NfcePortalReader {
    private val cnpjPattern = Regex("""\b\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}\b""")
    private val quantityPattern = Regex("""(\d+(?:[.,]\d+)?)""")

    data class Totals(
        val itemsTotal: Double? = null,
        val discount: Double? = null,
        val amountToPay: Double? = null
    )

    fun supermarket(doc: Document, uf: String): NfceSupermarketInfo {
        val name = doc.selectFirst(".txtTopo")?.text()?.trim()
            ?.takeIf(String::isNotBlank)
            ?: doc.selectFirst("[class*=NFCE_Cabecalho_Emitente_RazaoSocial]")?.text()?.trim()
                ?.takeIf(String::isNotBlank)
            ?: "Estabelecimento ($uf)"

        val cnpj = cnpjPattern.find(doc.text())?.value

        return NfceSupermarketInfo(name = name, cnpj = cnpj, state = uf)
    }

    fun totals(doc: Document): Totals {
        var itemsTotal: Double? = null
        var discount: Double? = null
        var amountToPay: Double? = null

        doc.select("div#linhaTotal, div#totalNota > div").forEach { row ->
            val label = row.selectFirst("label")?.text()?.lowercase() ?: return@forEach
            val rawValue = row.selectFirst("span.totalNumb")?.text() ?: return@forEach
            val value = NfcePortalDataParser.parseCurrency(rawValue) ?: return@forEach

            when {
                label.contains("desconto") -> discount = value
                label.contains("valor a pagar") -> amountToPay = value
                label.contains("valor total") -> itemsTotal = value
            }
        }

        return Totals(itemsTotal = itemsTotal, discount = discount, amountToPay = amountToPay).let { totals ->
            if (totals.amountToPay != null || totals.itemsTotal != null) return totals

            val text = doc.text()
            totals.copy(
                amountToPay = moneyAfterLabel(text, "valor a pagar"),
                itemsTotal = moneyAfterLabel(text, "valor total")
            )
        }
    }

    private fun moneyAfterLabel(text: String, label: String): Double? {
        val pattern = Regex("""(?i)$label[^0-9]*([\d.,]+)""")
        return pattern.find(text)?.groupValues?.get(1)?.let(NfcePortalDataParser::parseCurrency)
    }

    fun paymentMethod(doc: Document): String? {
        doc.select("label.tx")
            .map { it.text().trim() }
            .firstOrNull { it.isNotBlank() && !it.contains("troco", ignoreCase = true) }
            ?.let { return it }

        val label = doc.selectFirst("div#linhaForma label")?.text()?.substringAfter(":", "")?.trim()
        return label?.takeIf { it.isNotBlank() && !it.contains("forma de pagamento", ignoreCase = true) }
    }

    fun itemName(row: Element): String? =
        (row.selectFirst(".txtTit") ?: row.selectFirst(".txtFixa"))
            ?.text()?.trim()?.replace(Regex("\\s+"), " ")?.takeIf(String::isNotBlank)

    fun itemCode(row: Element): String? =
        row.selectFirst(".RCod")?.text()?.filter(Char::isDigit)?.takeIf(String::isNotBlank)

    fun itemQuantity(row: Element): Double {
        val raw = row.selectFirst(".Rqtd")?.text() ?: return 1.0
        val number = quantityPattern.find(raw)?.value ?: return 1.0
        return number.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
    }

    fun itemUnit(row: Element): String {
        val raw = row.selectFirst(".RUN")?.text()?.trim().orEmpty()
        return raw.substringAfter(":", raw).trim().ifBlank { "UN" }
    }

    fun itemPrice(row: Element): Double? =
        (row.selectFirst(".valor") ?: row.selectFirst(".RVALOR"))
            ?.text()?.let(NfcePortalDataParser::parseCurrency)

    fun date(html: String): String =
        NfcePortalDataParser.parseEmissionDate(html)
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
}
