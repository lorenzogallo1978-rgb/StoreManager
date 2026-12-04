package com.mystore.manager.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.data.local.entity.InvoiceType
import com.mystore.manager.data.local.entity.PartyType
import com.mystore.manager.pdf.PdfPaperFormat
import com.mystore.manager.ui.components.BluetoothPrinterDialog
import com.mystore.manager.ui.components.DebtReminderMessageDialog
import com.mystore.manager.ui.components.PdfFormatPickerDialog
import com.mystore.manager.ui.components.SendInvoiceOptionsDialog
import com.mystore.manager.ui.screens.backup.BackupScreen
import com.mystore.manager.ui.screens.cash.CashAndExpensesScreen
import com.mystore.manager.ui.screens.dashboard.DashboardScreen
import com.mystore.manager.ui.screens.debts.DebtsScreen
import com.mystore.manager.ui.screens.invoices.InvoiceDetailScreen
import com.mystore.manager.ui.screens.invoices.InvoicesListScreen
import com.mystore.manager.ui.screens.parties.CustomersScreen
import com.mystore.manager.ui.screens.parties.StatementScreen
import com.mystore.manager.ui.screens.parties.SuppliersScreen
import com.mystore.manager.ui.screens.products.LowStockScreen
import com.mystore.manager.ui.screens.products.ProductFormScreen
import com.mystore.manager.ui.screens.products.ProductsScreen
import com.mystore.manager.ui.screens.purchases.PurchaseCreateScreen
import com.mystore.manager.ui.screens.reports.ReportsScreen
import com.mystore.manager.ui.screens.sales.PosSaleScreen
import com.mystore.manager.ui.screens.scanner.BarcodeScannerScreen
import com.mystore.manager.ui.screens.settings.AuditLogScreen
import com.mystore.manager.ui.screens.settings.SecuritySettingsScreen
import com.mystore.manager.ui.screens.settings.SettingsScreen
import com.mystore.manager.ui.viewmodel.DocumentActionsViewModel
import com.mystore.manager.ui.viewmodel.SettingsViewModel

private data class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val bottomTabs = listOf(
    BottomNavTab(Routes.DASHBOARD, "الرئيسية", Icons.Filled.Dashboard),
    BottomNavTab(Routes.POS_SALE, "بيع", Icons.Filled.PointOfSale),
    BottomNavTab(Routes.PRODUCTS, "المنتجات", Icons.Filled.Inventory2),
    BottomNavTab(Routes.INVOICES, "الفواتير", Icons.Filled.Receipt),
    BottomNavTab(Routes.DEBTS, "الديون", Icons.Filled.AccountBalance)
)

private const val KEY_SCANNED_BARCODE = "scanned_barcode"

@Composable
fun AppNavHost(
    settingsViewModel: SettingsViewModel = hiltViewModel(),
    docViewModel: DocumentActionsViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val currency = settings.currencySymbol
    val defaultThermalFormat = if (settings.receiptWidthMm <= 60) {
        PdfPaperFormat.THERMAL_58MM
    } else {
        PdfPaperFormat.THERMAL_80MM
    }

    val docMessage by docViewModel.message.collectAsStateWithLifecycle()
    val isDocBusy by docViewModel.isBusy.collectAsStateWithLifecycle()
    val pairedPrinters by docViewModel.pairedPrinters.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var pdfTargetInvoice by remember { mutableStateOf<Pair<Long, InvoiceType>?>(null) }
    var whatsAppTargetInvoice by remember { mutableStateOf<Pair<Long, InvoiceType>?>(null) }
    var printTargetInvoice by remember { mutableStateOf<Pair<Long, InvoiceType>?>(null) }
    var reminderTarget by remember { mutableStateOf<Pair<CustomerEntity, String>?>(null) }

    LaunchedEffect(docMessage) {
        docMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            docViewModel.clearMessage()
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = bottomTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.DASHBOARD
            ) {
                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        onNavigateToSale = { navController.navigate(Routes.POS_SALE) },
                        onNavigateToPurchase = { navController.navigate(Routes.PURCHASE_CREATE) },
                        onNavigateToDebts = { navController.navigate(Routes.DEBTS) },
                        onNavigateToCashAndExpenses = { navController.navigate(Routes.CASH_AND_EXPENSES) },
                        onNavigateToLowStock = { navController.navigate(Routes.LOW_STOCK) },
                        onNavigateToCustomers = { navController.navigate(Routes.CUSTOMERS) },
                        onNavigateToSuppliers = { navController.navigate(Routes.SUPPLIERS) },
                        onNavigateToReports = { navController.navigate(Routes.REPORTS) },
                        onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }

                composable(Routes.POS_SALE) { entry ->
                    val scanned by entry.savedStateHandle
                        .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                        .collectAsStateWithLifecycle()
                    PosSaleScreen(
                        currencySymbol = currency,
                        scannedBarcode = scanned,
                        onConsumeScannedBarcode = { entry.savedStateHandle.remove<String>(KEY_SCANNED_BARCODE) },
                        onOpenScanner = { navController.navigate(Routes.BARCODE_SCANNER) },
                        onInvoiceSaved = { invoiceId ->
                            navController.navigate(Routes.saleInvoiceDetail(invoiceId))
                        }
                    )
                }

                composable(Routes.PRODUCTS) { entry ->
                    val scanned by entry.savedStateHandle
                        .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                        .collectAsStateWithLifecycle()
                    ProductsScreen(
                        currencySymbol = currency,
                        scannedBarcode = scanned,
                        onConsumeScannedBarcode = { entry.savedStateHandle.remove<String>(KEY_SCANNED_BARCODE) },
                        onOpenScanner = { navController.navigate(Routes.BARCODE_SCANNER) },
                        onAddProduct = { navController.navigate(Routes.productForm(0L)) },
                        onEditProduct = { id -> navController.navigate(Routes.productForm(id)) },
                        onOpenLowStock = { navController.navigate(Routes.LOW_STOCK) }
                    )
                }

                composable(
                    route = Routes.PRODUCT_FORM,
                    arguments = listOf(navArgument("productId") { type = NavType.LongType })
                ) { entry ->
                    val productId = entry.arguments?.getLong("productId") ?: 0L
                    val scanned by entry.savedStateHandle
                        .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                        .collectAsStateWithLifecycle()
                    ProductFormScreen(
                        productId = productId,
                        currencySymbol = currency,
                        scannedBarcode = scanned,
                        onConsumeScannedBarcode = { entry.savedStateHandle.remove<String>(KEY_SCANNED_BARCODE) },
                        onOpenScanner = { navController.navigate(Routes.BARCODE_SCANNER) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.LOW_STOCK) {
                    LowStockScreen(
                        onEditProduct = { id -> navController.navigate(Routes.productForm(id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.BARCODE_SCANNER) {
                    BarcodeScannerScreen(
                        onBarcodeScanned = { code ->
                            navController.previousBackStackEntry
                                ?.savedStateHandle
                                ?.set(KEY_SCANNED_BARCODE, code)
                            navController.popBackStack()
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PURCHASE_CREATE) { entry ->
                    val scanned by entry.savedStateHandle
                        .getStateFlow<String?>(KEY_SCANNED_BARCODE, null)
                        .collectAsStateWithLifecycle()
                    PurchaseCreateScreen(
                        currencySymbol = currency,
                        scannedBarcode = scanned,
                        onConsumeScannedBarcode = { entry.savedStateHandle.remove<String>(KEY_SCANNED_BARCODE) },
                        onOpenScanner = { navController.navigate(Routes.BARCODE_SCANNER) },
                        onInvoiceSaved = { invoiceId ->
                            navController.popBackStack()
                            navController.navigate(Routes.purchaseInvoiceDetail(invoiceId))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.INVOICES) {
                    InvoicesListScreen(
                        currencySymbol = currency,
                        onOpenSaleDetail = { id -> navController.navigate(Routes.saleInvoiceDetail(id)) },
                        onOpenPurchaseDetail = { id -> navController.navigate(Routes.purchaseInvoiceDetail(id)) },
                        onCreateSale = { navController.navigate(Routes.POS_SALE) },
                        onCreatePurchase = { navController.navigate(Routes.PURCHASE_CREATE) }
                    )
                }

                composable(
                    route = Routes.SALE_INVOICE_DETAIL,
                    arguments = listOf(navArgument("invoiceId") { type = NavType.LongType })
                ) { entry ->
                    val id = entry.arguments?.getLong("invoiceId") ?: 0L
                    InvoiceDetailScreen(
                        invoiceId = id,
                        invoiceType = InvoiceType.SALE,
                        currencySymbol = currency,
                        onExportPdf = { invId, type -> pdfTargetInvoice = invId to type },
                        onSendWhatsApp = { invId, type -> whatsAppTargetInvoice = invId to type },
                        onPrintThermal = { invId, type -> printTargetInvoice = invId to type },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.PURCHASE_INVOICE_DETAIL,
                    arguments = listOf(navArgument("invoiceId") { type = NavType.LongType })
                ) { entry ->
                    val id = entry.arguments?.getLong("invoiceId") ?: 0L
                    InvoiceDetailScreen(
                        invoiceId = id,
                        invoiceType = InvoiceType.PURCHASE,
                        currencySymbol = currency,
                        onExportPdf = { invId, type -> pdfTargetInvoice = invId to type },
                        onSendWhatsApp = { invId, type -> whatsAppTargetInvoice = invId to type },
                        onPrintThermal = { invId, type -> printTargetInvoice = invId to type },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.DEBTS) {
                    DebtsScreen(
                        currencySymbol = currency,
                        onOpenCustomerStatement = { id -> navController.navigate(Routes.customerStatement(id)) },
                        onOpenSupplierStatement = { id -> navController.navigate(Routes.supplierStatement(id)) },
                        onSendDebtReminder = { customer ->
                            docViewModel.formatDefaultDebtReminder(customer) { defaultMsg ->
                                reminderTarget = customer to defaultMsg
                            }
                        }
                    )
                }

                composable(Routes.CUSTOMERS) {
                    CustomersScreen(
                        currencySymbol = currency,
                        onOpenStatement = { id -> navController.navigate(Routes.customerStatement(id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SUPPLIERS) {
                    SuppliersScreen(
                        currencySymbol = currency,
                        onOpenStatement = { id -> navController.navigate(Routes.supplierStatement(id)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.STATEMENT,
                    arguments = listOf(
                        navArgument("partyType") { type = NavType.StringType },
                        navArgument("partyId") { type = NavType.LongType }
                    )
                ) { entry ->
                    val typeStr = entry.arguments?.getString("partyType") ?: PartyType.CUSTOMER.name
                    val partyType = runCatching { PartyType.valueOf(typeStr) }.getOrDefault(PartyType.CUSTOMER)
                    val partyId = entry.arguments?.getLong("partyId") ?: 0L
                    StatementScreen(
                        partyType = partyType,
                        partyId = partyId,
                        currencySymbol = currency,
                        onExportStatementPdf = { st, pType ->
                            docViewModel.exportAndOpenStatementPdf(st, pType)
                        },
                        onSendStatementWhatsApp = { st, pType ->
                            docViewModel.sendStatementViaWhatsApp(st, pType)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CASH_AND_EXPENSES) {
                    CashAndExpensesScreen(
                        currencySymbol = currency,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REPORTS) {
                    ReportsScreen(
                        currencySymbol = currency,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onOpenAuditLog = { navController.navigate(Routes.AUDIT_LOG) },
                        onOpenSecuritySettings = { navController.navigate(Routes.SECURITY_SETTINGS) },
                        onOpenBackup = { navController.navigate(Routes.BACKUP) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SECURITY_SETTINGS) {
                    SecuritySettingsScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.BACKUP) {
                    BackupScreen(onBack = { navController.popBackStack() })
                }

                composable(Routes.AUDIT_LOG) {
                    AuditLogScreen(onBack = { navController.popBackStack() })
                }
            }

            if (isDocBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }
    }

    pdfTargetInvoice?.let { (invId, type) ->
        PdfFormatPickerDialog(
            defaultFormat = PdfPaperFormat.A4,
            onConfirm = { format -> docViewModel.exportAndOpenInvoicePdf(invId, type, format) },
            onShareGeneral = { format -> docViewModel.shareInvoiceGeneral(invId, type, format) },
            onDismiss = { pdfTargetInvoice = null }
        )
    }

    whatsAppTargetInvoice?.let { (invId, type) ->
        SendInvoiceOptionsDialog(
            installedWhatsAppApps = docViewModel.installedWhatsAppApps(),
            defaultPdfFormat = defaultThermalFormat,
            onSendWhatsAppText = { app -> docViewModel.sendInvoiceViaWhatsAppText(invId, type, app) },
            onSendWhatsAppPdf = { format, app -> docViewModel.sendInvoicePdfViaWhatsApp(invId, type, format, app) },
            onSendSms = { docViewModel.sendInvoiceViaSms(invId, type) },
            onShareGeneralPdf = { format -> docViewModel.shareInvoiceGeneral(invId, type, format) },
            onDismiss = { whatsAppTargetInvoice = null }
        )
    }

    printTargetInvoice?.let { (invId, type) ->
        BluetoothPrinterDialog(
            hasPermission = docViewModel.hasBluetoothPermission(),
            pairedPrinters = pairedPrinters,
            receiptWidthMm = settings.receiptWidthMm,
            onRequestRefresh = { docViewModel.refreshPairedPrinters() },
            onSelectPrinter = { device -> docViewModel.printViaBluetooth(device.address, invId, type) },
            onDismiss = { printTargetInvoice = null }
        )
    }

    reminderTarget?.let { (customer, initialMsg) ->
        DebtReminderMessageDialog(
            customerName = customer.name,
            initialMessage = initialMsg,
            onSend = { editedMsg -> docViewModel.sendDebtReminder(customer, editedMsg) },
            onDismiss = { reminderTarget = null }
        )
    }
}
