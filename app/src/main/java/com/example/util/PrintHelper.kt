package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.util.Base64
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.ClosingReport
import com.example.model.Party
import com.example.model.PartyType
import com.example.model.PartyVoucher
import com.example.model.PosInvoice
import com.example.model.RepairTicket
import com.example.model.ShopSettings
import java.io.File
import java.net.URLEncoder

object PrintHelper {

    fun openWhatsApp(
        context: Context,
        ticket: RepairTicket,
        shopSettings: ShopSettings = ShopSettings()
    ): Boolean {
        val cleanPhone = ticket.customerPhone.filter { it.isDigit() }
        val intlPhone = when {
            cleanPhone.startsWith("967") -> cleanPhone
            cleanPhone.startsWith("0") -> "967${cleanPhone.drop(1)}"
            cleanPhone.length == 9 -> "967$cleanPhone"
            else -> cleanPhone
        }
        val shopName = shopSettings.shopName.ifBlank { "الأصيل فون" }
        val template = shopSettings.whatsappTemplate.ifBlank {
            ShopSettings().whatsappTemplate
        }
        val msg = template
            .replace("{customer}", ticket.customerName)
            .replace("{shop}", shopName)
            .replace("{device}", ticket.deviceModel)
            .replace("{id}", ticket.id)
            .replace("{status}", ticket.status.label)
            .replace("{total}", Formatters.money(ticket.totalAmount))

        val encoded = URLEncoder.encode(msg, "UTF-8")
        val url = if (intlPhone.isNotBlank()) {
            "https://wa.me/$intlPhone?text=$encoded"
        } else {
            "https://wa.me/?text=$encoded"
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun printClosingReport(
        context: Context,
        report: ClosingReport,
        shopSettings: ShopSettings = ShopSettings()
    ) {
        val shopName = escapeHtml(shopSettings.shopName.ifBlank { "الأصيل فون" })
        val rowsHtml = report.vaultLines.joinToString("") { line ->
            val badge = if (line.isMatched) {
                "<span style='color:#059669;font-weight:bold'>مطابق</span>"
            } else {
                "<span style='color:#DC2626;font-weight:bold'>فرق (${Formatters.number(line.difference)})</span>"
            }
            """
            <tr>
              <td>${escapeHtml(line.accountCode)} - ${escapeHtml(line.accountName)}</td>
              <td>${Formatters.money(line.expectedAmount)}</td>
              <td>${Formatters.money(line.countedAmount)}</td>
              <td>$badge</td>
            </tr>
            """.trimIndent()
        }

        val html = """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; padding: 20px; color: #0f172a; }
                .header { border-bottom: 2px solid #0f172a; padding-bottom: 12px; margin-bottom: 16px; display: flex; justify-content: space-between; align-items: center; }
                .brand { display: flex; align-items: center; gap: 12px; }
                .badge { background: #0f172a; color: #fff; padding: 4px 10px; border-radius: 6px; font-family: monospace; }
                table { width: 100%; border-collapse: collapse; margin-top: 12px; }
                th, td { border: 1px solid #cbd5e1; padding: 8px; text-align: right; font-size: 13px; }
                th { background: #f1f5f9; }
                .summary { margin-top: 16px; display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
                .box { border: 1px solid #e2e8f0; border-radius: 8px; padding: 10px; }
                .footer { margin-top: 20px; padding-top: 10px; border-top: 1px dashed #cbd5e1; text-align: center; color: #475569; font-size: 12px; }
                @media print { body { padding: 0; } }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand">
                  ${buildLogoHtml(shopSettings)}
                  <div>
                    <h2 style="margin:0;">$shopName — تقرير إقفال اليومية</h2>
                    <p style="margin:4px 0 0;color:#475569;">${buildContactLine(shopSettings)}</p>
                    <p style="margin:2px 0 0;color:#475569;">التاريخ: ${Formatters.dateTime(report.createdAtMillis)} | المسؤول: ${escapeHtml(report.operatorEmail)}</p>
                  </div>
                </div>
                <div class="badge">${escapeHtml(report.id)}</div>
              </div>
              <h3>ملخص الصناديق المستقلة</h3>
              <table>
                <thead><tr><th>الصندوق</th><th>المتوقع</th><th>الفعلي المعدود</th><th>الحالة</th></tr></thead>
                <tbody>$rowsHtml</tbody>
              </table>
              <div class="summary">
                <div class="box">إيراد الصيانة والبرمجة: <b>${Formatters.money(report.repairAndProgRevenue)}</b></div>
                <div class="box">مبيعات الإكسسوارات: <b>${Formatters.money(report.accessoriesSales)}</b></div>
                <div class="box">عمولات الرصيد والمحافظ: <b>${Formatters.money(report.walletCommissions)}</b></div>
                <div class="box">إيرادات الطباعة (1015): <b>${Formatters.money(report.printRevenue)}</b></div>
                <div class="box">المصاريف التشغيلية: <b>${Formatters.money(report.operatingExpenses)}</b></div>
                <div class="box">أدوات واشتراكات البرمجة: <b>${Formatters.money(report.toolsExpenses)}</b></div>
                <div class="box">إجمالي المعدود: <b>${Formatters.money(report.totalCounted)}</b></div>
              </div>
              <h3 style="margin-top:16px;">صافي الربح التراكمي: ${Formatters.money(report.netProfit)}</h3>
              <div class="footer">${escapeHtml(shopSettings.invoiceFooter)}</div>
            </body>
            </html>
        """.trimIndent()

        printHtml(context, "تقرير إقفال ${report.id}", html)
    }

    fun printPosInvoice(
        context: Context,
        invoice: PosInvoice,
        shopSettings: ShopSettings = ShopSettings()
    ) {
        val shopName = escapeHtml(shopSettings.shopName.ifBlank { "الأصيل فون" })
        val rows = invoice.lines.joinToString("") { l ->
            "<tr><td>${escapeHtml(l.itemName)}</td><td>${l.quantity}</td><td>${Formatters.money(l.unitPrice)}</td><td>${Formatters.money(l.lineTotal)}</td></tr>"
        }
        val html = """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; padding: 16px; color: #0f172a; }
                .header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #0f172a; padding-bottom: 10px; margin-bottom: 12px; }
                .brand { display: flex; align-items: center; gap: 10px; }
                .badge { background: #0f172a; color: #fff; padding: 4px 10px; border-radius: 6px; font-family: monospace; }
                table { width: 100%; border-collapse: collapse; margin-top: 10px; }
                th, td { border: 1px solid #cbd5e1; padding: 6px; text-align: right; font-size: 13px; }
                th { background: #f1f5f9; }
                .footer { margin-top: 18px; padding-top: 8px; border-top: 1px dashed #cbd5e1; text-align: center; color: #475569; font-size: 12px; }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand">
                  ${buildLogoHtml(shopSettings)}
                  <div>
                    <h2 style="margin:0;">$shopName — فاتورة مبيعات</h2>
                    <p style="margin:2px 0 0;color:#475569;font-size:12px;">${buildContactLine(shopSettings)}</p>
                  </div>
                </div>
                <div class="badge">${escapeHtml(invoice.id)}</div>
              </div>
              <p>العميل: ${escapeHtml(invoice.customerName)} | الدفع: ${invoice.paymentMethod.label} | الحالة: ${invoice.status.label} | التاريخ: ${Formatters.dateTime(invoice.createdAtMillis)}</p>
              <table>
                <thead><tr><th>الصنف</th><th>الكمية</th><th>السعر</th><th>الإجمالي</th></tr></thead>
                <tbody>$rows</tbody>
              </table>
              <p>الخصم: ${Formatters.money(invoice.discount)}</p>
              <h3>الصافي المستحق: ${Formatters.money(invoice.netTotal)}</h3>
              <div class="footer">${escapeHtml(shopSettings.invoiceFooter)}</div>
            </body>
            </html>
        """.trimIndent()
        printHtml(context, "فاتورة ${invoice.id}", html)
    }

    fun printRepairTicket(
        context: Context,
        ticket: RepairTicket,
        shopSettings: ShopSettings = ShopSettings()
    ) {
        val shopName = escapeHtml(shopSettings.shopName.ifBlank { "الأصيل فون" })
        val partsRows = if (ticket.parts.isEmpty()) {
            "<tr><td colspan='3'>لا توجد قطع مضافة</td></tr>"
        } else {
            ticket.parts.joinToString("") { part ->
                "<tr><td>${escapeHtml(part.name)}</td><td>${part.quantity}</td><td>${Formatters.money(part.sellPrice * part.quantity)}</td></tr>"
            }
        }
        val html = """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; padding: 16px; color: #0f172a; }
                .header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #0f172a; padding-bottom: 10px; margin-bottom: 12px; }
                .brand { display: flex; align-items: center; gap: 10px; }
                .badge { background: #0f172a; color: #fff; padding: 4px 10px; border-radius: 6px; font-family: monospace; }
                .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin-bottom: 12px; font-size: 13px; }
                .box { border: 1px solid #cbd5e1; border-radius: 6px; padding: 8px; }
                table { width: 100%; border-collapse: collapse; margin-top: 8px; }
                th, td { border: 1px solid #cbd5e1; padding: 6px; text-align: right; font-size: 13px; }
                th { background: #f1f5f9; }
                .footer { margin-top: 18px; padding-top: 8px; border-top: 1px dashed #cbd5e1; text-align: center; color: #475569; font-size: 12px; }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand">
                  ${buildLogoHtml(shopSettings)}
                  <div>
                    <h2 style="margin:0;">$shopName — سند استلام جهاز</h2>
                    <p style="margin:2px 0 0;color:#475569;font-size:12px;">${buildContactLine(shopSettings)}</p>
                  </div>
                </div>
                <div class="badge">${escapeHtml(ticket.id)}</div>
              </div>
              <div class="grid">
                <div class="box"><b>العميل:</b> ${escapeHtml(ticket.customerName)}<br/><b>الهاتف:</b> ${escapeHtml(ticket.customerPhone)}</div>
                <div class="box"><b>الجهاز:</b> ${escapeHtml(ticket.deviceModel)}<br/><b>القسم:</b> ${ticket.type.label} (${ticket.status.label})</div>
                <div class="box"><b>العطل:</b> ${escapeHtml(ticket.faultDescription)}</div>
                <div class="box"><b>الملحقات:</b> ${escapeHtml(ticket.accessories.ifBlank { "بدون" })}<br/><b>نمط القفل:</b> ${escapeHtml(ticket.lockPattern.ifBlank { "غير محدد" })}</div>
              </div>
              <table>
                <thead><tr><th>قطعة الغيار / الخدمة</th><th>الكمية</th><th>الإجمالي</th></tr></thead>
                <tbody>$partsRows</tbody>
              </table>
              <p>أجرة اليد / البرمجة: <b>${Formatters.money(ticket.laborFee)}</b></p>
              <h3>الإجمالي الكلي: ${Formatters.money(ticket.totalAmount)}</h3>
              <p style="font-size:12px;color:#475569;">تاريخ الاستلام: ${Formatters.dateTime(ticket.createdAtMillis)}</p>
              <div class="footer">${escapeHtml(shopSettings.invoiceFooter)}</div>
            </body>
            </html>
        """.trimIndent()
        printHtml(context, "سند ${ticket.id}", html)
    }

    fun printAccountStatement(
        context: Context,
        party: Party,
        vouchers: List<PartyVoucher>,
        shopSettings: ShopSettings = ShopSettings()
    ) {
        val shopName = escapeHtml(shopSettings.shopName.ifBlank { "الأصيل فون" })
        val activeVouchers = vouchers.filter { it.partyId == party.id && !it.isCancelled }
        val rows = if (activeVouchers.isEmpty()) {
            "<tr><td colspan='4'>لا توجد سندات مسجلة لهذا الطرف</td></tr>"
        } else {
            activeVouchers.joinToString("") { v ->
                "<tr><td>${escapeHtml(v.id)}</td><td>${v.type.label}</td><td>${Formatters.money(v.amount)}</td><td>${Formatters.dateTime(v.createdAtMillis)} — ${escapeHtml(v.note)}</td></tr>"
            }
        }
        val balanceDesc = if (party.type == PartyType.CUSTOMER) {
            if (party.balance >= 0) "مستحق لنا على العميل" else "رصيد لصالح العميل"
        } else {
            if (party.balance >= 0) "مستحق للمورد علينا" else "رصيد لصالحنا لدى المورد"
        }
        val html = """
            <!DOCTYPE html>
            <html dir="rtl" lang="ar">
            <head>
              <meta charset="utf-8"/>
              <style>
                body { font-family: sans-serif; padding: 16px; color: #0f172a; }
                .header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #0f172a; padding-bottom: 10px; margin-bottom: 12px; }
                .brand { display: flex; align-items: center; gap: 10px; }
                table { width: 100%; border-collapse: collapse; margin-top: 10px; }
                th, td { border: 1px solid #cbd5e1; padding: 6px; text-align: right; font-size: 13px; }
                th { background: #f1f5f9; }
                .footer { margin-top: 18px; padding-top: 8px; border-top: 1px dashed #cbd5e1; text-align: center; color: #475569; font-size: 12px; }
              </style>
            </head>
            <body>
              <div class="header">
                <div class="brand">
                  ${buildLogoHtml(shopSettings)}
                  <div>
                    <h2 style="margin:0;">$shopName — كشف حساب ${party.type.label}</h2>
                    <p style="margin:2px 0 0;color:#475569;font-size:12px;">${buildContactLine(shopSettings)}</p>
                  </div>
                </div>
              </div>
              <p><b>الاسم:</b> ${escapeHtml(party.name)} | <b>الهاتف:</b> ${escapeHtml(party.phone.ifBlank { "-" })}</p>
              <h3>الرصيد الحالي ($balanceDesc): ${Formatters.money(kotlin.math.abs(party.balance))}</h3>
              <table>
                <thead><tr><th>رقم السند</th><th>النوع</th><th>المبلغ</th><th>التاريخ والبيان</th></tr></thead>
                <tbody>$rows</tbody>
              </table>
              <div class="footer">${escapeHtml(shopSettings.invoiceFooter)}</div>
            </body>
            </html>
        """.trimIndent()
        printHtml(context, "كشف حساب ${party.name}", html)
    }

    private fun buildContactLine(shopSettings: ShopSettings): String {
        val parts = listOfNotNull(
            shopSettings.phone.takeIf { it.isNotBlank() }?.let { "هاتف: ${escapeHtml(it)}" },
            shopSettings.address.takeIf { it.isNotBlank() }?.let { "العنوان: ${escapeHtml(it)}" }
        )
        return parts.joinToString(" | ").ifBlank { "نظام الإدارة والمحاسبة" }
    }

    private fun buildLogoHtml(shopSettings: ShopSettings): String {
        val path = shopSettings.logoUri
        if (path.isNotBlank()) {
            val file = File(path)
            if (file.exists() && file.length() in 1..1_500_000) {
                val base64 = runCatching {
                    Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
                }.getOrNull()
                if (base64 != null) {
                    return "<img src=\"data:image/jpeg;base64,$base64\" style=\"height:48px;width:48px;border-radius:10px;object-fit:cover;\"/>"
                }
            }
        }
        val initial = escapeHtml(shopSettings.shopName.trim().take(2).ifBlank { "أف" })
        return "<div style=\"height:44px;width:44px;border-radius:10px;background:#0f172a;color:#fff;display:flex;align-items:center;justify-content:center;font-weight:bold;font-size:15px;\">$initial</div>"
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun printHtml(context: Context, jobName: String, html: String) {
        val webView = WebView(context)
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?) = false
            override fun onPageFinished(view: WebView?, url: String?) {
                val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
                val adapter = webView.createPrintDocumentAdapter(jobName)
                printManager.print(jobName, adapter, PrintAttributes.Builder().build())
            }
        }
        webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
    }
}
