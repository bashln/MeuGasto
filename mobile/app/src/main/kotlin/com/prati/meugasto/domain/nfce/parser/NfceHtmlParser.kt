package com.prati.meugasto.domain.nfce.parser

import com.prati.meugasto.domain.nfce.NfceQrCode
import com.prati.meugasto.domain.nfce.NfceScrapedData

/** Converte o HTML do portal da SEFAZ no payload de importação. */
interface NfceHtmlParser {
    fun parse(html: String, qr: NfceQrCode): NfceScrapedData
}

object NfceHtmlParsers {
    private val tabResult = TabResultParser()
    private val svrsItem = SvrsItemParser()

    fun forLayout(layout: com.prati.meugasto.domain.nfce.NfceLayout): NfceHtmlParser = when (layout) {
        com.prati.meugasto.domain.nfce.NfceLayout.TAB_RESULT -> tabResult
        com.prati.meugasto.domain.nfce.NfceLayout.SVRS_ITEM -> svrsItem
    }
}
