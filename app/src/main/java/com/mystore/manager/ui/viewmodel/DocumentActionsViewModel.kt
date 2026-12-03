package com.mystore.manager.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.DateUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.datastore.AppSettings
import com.mystore.manager.data.datastore.SettingsDataStore
import com.mystore.manager.data.local.dao.PurchaseDao
import com.mystore.manager.data.local.dao.SaleDao
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.domain.model.PartyStatement
import com.mystore.manager.domain.repository.CustomerRepository
import com.mystore.manager.domain.repository.SupplierRepository
import com.mystore.manager.pdf.InvoiceTemplates
import com.mystore.manager.pdf.PdfGenerator
import com.mystore.manager.pdf.PdfPaperFormat
import com.mystore.manager.pdf.PrintableInvoiceData
import com.mystore.manager.pdf.PrintableInvoiceLine
import com.mystore.manager.printing.BluetoothEscPosPrinter
import com.mystore.manager.printing.PairedPrinterDevice
import com.mystore.manager.share.ShareHelper
import com.mystore.manager.share.WhatsAppApp
import com.mystore.manager.share.WhatsAppSender
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel مشترك لإجراءات المستندات:
 * توليد PDF، فتح/مشاركة PDF، إرسال عبر واتساب/SMS، والطباعة الحرارية عبر البلوتوث.
 */
@HiltViewModel
class DocumentActionsViewModel @Inject constructor(
    private val saleDao: SaleDao,
    private val purchaseDao: PurchaseDao,
    private val customerRepository: CustomerRepository,
    private val supplierRepository: SupplierRepository,
    private val settingsDataStore: SettingsDataStore,
    private val pdfGenerator: PdfGenerator,
    private val whatsAppSender: WhatsAppSender,
    private val shareHelper: ShareHelper,
    private val bluetoothPrinter: BluetoothEscPosPrinter
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _pairedPrinters = MutableStateFlow<List<PairedPrinterDevice>>(emptyList())
    val pairedPrinters: StateFlow<List<PairedPrinterDevice>> = _pairedPrinters.asStateFlow()

    fun installedWhatsAppApps(): List<WhatsAppApp> = whatsAppSender.installedApps()

    fun exportAndOpenInvoicePdf(
        invoiceId: Long,
        invoiceType: InvoiceType,
        format: PdfPaperFormat
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings)
            if (data == null) {
                _isBusy.value = false
                _message.value = "تعذّر تحميل بيانات الفاتورة"
                return@launch
            }
            when (val res = pdfGenerator.generateInvoicePdf(data, settings, format)) {
                is AppResult.Success -> {
                    val openRes = shareHelper.openPdf(res.data)
                    if (openRes is AppResult.Error) {
                        // إذا لم يوجد عارض PDF، نفتح قائمة المشاركة للنظام
                        shareHelper.shareFile(res.data, "application/pdf", "مشاركة الفاتورة")
                    }
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun sendInvoiceViaWhatsAppText(
        invoiceId: Long,
        invoiceType: InvoiceType,
        preferredApp: WhatsAppApp? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings)
            if (data == null) {
                _isBusy.value = false
                _message.value = "تعذّر تحميل الفاتورة"
                return@launch
            }
            val msg = shareHelper.formatTemplate(
                template = settings.templateInvoice,
                settings = settings,
                partyName = data.partyName,
                invoiceNumber = data.invoiceNumber,
                dateTimestamp = data.dateTimestamp,
                totalAmount = data.totalAmount,
                paidAmount = data.paidAmount,
                remainingAmount = data.remainingAmount
            )
            when (val res = whatsAppSender.openChatWithMessage(
                phone = data.partyPhone,
                message = msg,
                countryCode = settings.countryCode,
                preferredApp = preferredApp
            )) {
                is AppResult.Success -> Unit
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun sendInvoicePdfViaWhatsApp(
        invoiceId: Long,
        invoiceType: InvoiceType,
        format: PdfPaperFormat,
        preferredApp: WhatsAppApp? = null
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings)
            if (data == null) {
                _isBusy.value = false
                _message.value = "تعذّر تحميل الفاتورة"
                return@launch
            }
            when (val pdfRes = pdfGenerator.generateInvoicePdf(data, settings, format)) {
                is AppResult.Success -> {
                    val caption = shareHelper.formatTemplate(
                        template = settings.templateInvoice,
                        settings = settings,
                        partyName = data.partyName,
                        invoiceNumber = data.invoiceNumber,
                        dateTimestamp = data.dateTimestamp,
                        totalAmount = data.totalAmount,
                        paidAmount = data.paidAmount,
                        remainingAmount = data.remainingAmount
                    )
                    val sendRes = whatsAppSender.sendPdfToWhatsApp(
                        pdfFile = pdfRes.data,
                        captionText = caption,
                        phoneForJidHint = data.partyPhone,
                        countryCode = settings.countryCode,
                        preferredApp = preferredApp
                    )
                    if (sendRes is AppResult.Error) {
                        _message.value = "${sendRes.message} — تم فتح المشاركة العامة"
                        shareHelper.shareFile(pdfRes.data, "application/pdf", "مشاركة الفاتورة", caption)
                    }
                }
                is AppResult.Error -> _message.value = pdfRes.message
            }
            _isBusy.value = false
        }
    }

    fun shareInvoiceGeneral(
        invoiceId: Long,
        invoiceType: InvoiceType,
        format: PdfPaperFormat
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings)
            if (data == null) {
                _isBusy.value = false
                _message.value = "تعذّر تحميل الفاتورة"
                return@launch
            }
            when (val res = pdfGenerator.generateInvoicePdf(data, settings, format)) {
                is AppResult.Success -> {
                    shareHelper.shareFile(res.data, "application/pdf", "مشاركة فاتورة ${data.invoiceNumber}")
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun sendInvoiceViaSms(invoiceId: Long, invoiceType: InvoiceType) {
        viewModelScope.launch {
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings) ?: return@launch
            val msg = shareHelper.formatTemplate(
                template = settings.templateInvoice,
                settings = settings,
                partyName = data.partyName,
                invoiceNumber = data.invoiceNumber,
                dateTimestamp = data.dateTimestamp,
                totalAmount = data.totalAmount,
                paidAmount = data.paidAmount,
                remainingAmount = data.remainingAmount
            )
            val res = shareHelper.sendSms(data.partyPhone, msg)
            if (res is AppResult.Error) _message.value = res.message
        }
    }

    fun exportAndOpenStatementPdf(statement: PartyStatement, partyType: PartyType) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            when (val res = pdfGenerator.generateStatementPdf(statement, partyType, settings)) {
                is AppResult.Success -> {
                    val openRes = shareHelper.openPdf(res.data)
                    if (openRes is AppResult.Error) {
                        shareHelper.shareFile(res.data, "application/pdf", "كشف حساب ${statement.partyName}")
                    }
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun sendStatementViaWhatsApp(statement: PartyStatement, partyType: PartyType) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            when (val res = pdfGenerator.generateStatementPdf(statement, partyType, settings)) {
                is AppResult.Success -> {
                    val caption = shareHelper.formatTemplate(
                        template = settings.templateStatement,
                        settings = settings,
                        partyName = statement.partyName,
                        balance = statement.currentBalance
                    )
                    val sendRes = whatsAppSender.sendPdfToWhatsApp(
                        pdfFile = res.data,
                        captionText = caption,
                        phoneForJidHint = statement.partyPhone,
                        countryCode = settings.countryCode
                    )
                    if (sendRes is AppResult.Error) {
                        _message.value = sendRes.message
                        shareHelper.shareFile(res.data, "application/pdf", "كشف حساب ${statement.partyName}", caption)
                    }
                }
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun sendDebtReminder(customer: CustomerEntity, customMessage: String? = null) {
        viewModelScope.launch {
            val settings = settingsDataStore.current()
            val text = customMessage?.takeIf { it.isNotBlank() } ?: shareHelper.formatTemplate(
                template = settings.templateDebtReminder,
                settings = settings,
                partyName = customer.name,
                balance = customer.currentBalance
            )
            when (val res = whatsAppSender.openChatWithMessage(
                phone = customer.phone,
                message = text,
                countryCode = settings.countryCode
            )) {
                is AppResult.Success -> Unit
                is AppResult.Error -> {
                    _message.value = res.message
                    shareHelper.shareText(text, "تذكير سداد")
                }
            }
        }
    }

    fun formatDefaultDebtReminder(customer: CustomerEntity, onReady: (String) -> Unit) {
        viewModelScope.launch {
            val settings = settingsDataStore.current()
            val text = shareHelper.formatTemplate(
                template = settings.templateDebtReminder,
                settings = settings,
                partyName = customer.name,
                balance = customer.currentBalance
            )
            onReady(text)
        }
    }

    // ==================== طباعة البلوتوث ====================

    fun hasBluetoothPermission(): Boolean = bluetoothPrinter.hasConnectPermission()

    fun refreshPairedPrinters() {
        when (val res = bluetoothPrinter.getPairedPrinters()) {
            is AppResult.Success -> {
                _pairedPrinters.value = res.data
                if (res.data.isEmpty()) {
                    _message.value = "لا توجد طابعات بلوتوث مقترنة. اقترن بالطابعة من إعدادات الهاتف أولاً."
                }
            }
            is AppResult.Error -> _message.value = res.message
        }
    }

    fun printViaBluetooth(
        deviceAddress: String,
        invoiceId: Long,
        invoiceType: InvoiceType
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val settings = settingsDataStore.current()
            val data = loadPrintableInvoice(invoiceId, invoiceType, settings)
            if (data == null) {
                _isBusy.value = false
                _message.value = "تعذّر تحميل الفاتورة"
                return@launch
            }
            when (val res = bluetoothPrinter.printInvoice(deviceAddress, data, settings)) {
                is AppResult.Success -> _message.value = "تمت طباعة الفاتورة بنجاح ✅"
                is AppResult.Error -> _message.value = res.message
            }
            _isBusy.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    private suspend fun loadPrintableInvoice(
        invoiceId: Long,
        invoiceType: InvoiceType,
        settings: AppSettings
    ): PrintableInvoiceData? {
        return if (invoiceType == InvoiceType.SALE) {
            val inv = saleDao.getInvoiceById(invoiceId) ?: return null
            val customer = customerRepository.getCustomerById(inv.customerId)
            val items = saleDao.getInvoiceItemsSync(invoiceId)
            PrintableInvoiceData(
                title = "فاتورة مبيعات",
                invoiceNumber = inv.invoiceNumber,
                dateTimestamp = inv.date,
                dueDateTimestamp = inv.dueDate,
                partyLabel = "العميل",
                partyName = customer?.name ?: "زبون نقدي",
                partyPhone = customer?.phone.orEmpty(),
                paymentTypeTitle = inv.paymentType.title,
                paymentStatusTitle = inv.paymentStatus.title,
                lines = items.map {
                    PrintableInvoiceLine(
                        name = it.productName,
                        quantityDisplay = QuantityUtils.toDisplay(it.quantity, it.unit),
                        unitPrice = it.unitPrice,
                        discount = it.discountAmount,
                        total = it.totalAmount
                    )
                },
                subtotal = inv.subtotal,
                discountAmount = inv.discountAmount,
                taxRate = inv.taxRate,
                taxAmount = inv.taxAmount,
                shippingCost = 0L,
                totalAmount = inv.totalAmount,
                paidAmount = inv.paidAmount,
                remainingAmount = inv.remainingAmount,
                notes = inv.notes,
                qrContent = InvoiceTemplates.buildInvoiceQrContent(
                    settings = settings,
                    invoiceNumber = inv.invoiceNumber,
                    dateFormatted = DateUtils.formatDate(inv.date),
                    totalAmount = inv.totalAmount
                )
            )
        } else {
            val inv = purchaseDao.getInvoiceById(invoiceId) ?: return null
            val supplier = supplierRepository.getSupplierById(inv.supplierId)
            val items = purchaseDao.getInvoiceItemsSync(invoiceId)
            PrintableInvoiceData(
                title = "فاتورة مشتريات",
                invoiceNumber = inv.invoiceNumber,
                dateTimestamp = inv.date,
                dueDateTimestamp = inv.dueDate,
                partyLabel = "المورد",
                partyName = supplier?.name ?: "-",
                partyPhone = supplier?.phone.orEmpty(),
                paymentTypeTitle = inv.paymentType.title,
                paymentStatusTitle = inv.paymentStatus.title,
                lines = items.map {
                    PrintableInvoiceLine(
                        name = it.productName,
                        quantityDisplay = QuantityUtils.toDisplay(it.quantity, it.unit),
                        unitPrice = it.unitPrice,
                        discount = 0L,
                        total = it.totalAmount
                    )
                },
                subtotal = inv.subtotal,
                discountAmount = inv.discountAmount,
                taxRate = 0.0,
                taxAmount = 0L,
                shippingCost = inv.shippingCost,
                totalAmount = inv.totalAmount,
                paidAmount = inv.paidAmount,
                remainingAmount = inv.remainingAmount,
                notes = inv.notes,
                qrContent = InvoiceTemplates.buildInvoiceQrContent(
                    settings = settings,
                    invoiceNumber = inv.invoiceNumber,
                    dateFormatted = DateUtils.formatDate(inv.date),
                    totalAmount = inv.totalAmount
                )
            )
        }
    }
}
