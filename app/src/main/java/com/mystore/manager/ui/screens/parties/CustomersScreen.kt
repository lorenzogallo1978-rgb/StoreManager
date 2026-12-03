package com.mystore.manager.ui.screens.parties

import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CustomerEntity
import com.mystore.manager.ui.components.ConfirmActionDialog
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.LabeledNumberField
import com.mystore.manager.ui.components.SearchBarField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.PartiesViewModel

@Composable
fun CustomersScreen(
    currencySymbol: String = "ل.س",
    onOpenStatement: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: PartiesViewModel = hiltViewModel()
) {
    val query by viewModel.customerQuery.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val customers = viewModel.customersPaged.collectAsLazyPagingItems()
    val snackbarHostState = remember { SnackbarHostState() }

    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var showFormDialog by remember { mutableStateOf(false) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    LaunchedEffect(message) {
        message?.let { (msg, _) ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = { StoreTopBar(title = "العملاء", onBack = onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingCustomer = null
                showFormDialog = true
            }) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة عميل")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SearchBarField(
                query = query,
                onQueryChange = viewModel::setCustomerQuery,
                placeholder = "ابحث بالاسم أو الهاتف...",
                modifier = Modifier.padding(12.dp)
            )

            if (customers.loadState.refresh is LoadState.NotLoading && customers.itemCount == 0) {
                EmptyStateView(
                    icon = Icons.Filled.People,
                    title = "لا يوجد عملاء",
                    actionLabel = "إضافة عميل",
                    onAction = {
                        editingCustomer = null
                        showFormDialog = true
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(count = customers.itemCount) { index ->
                        val c = customers[index]
                        if (c != null) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenStatement(c.id) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(c.name, fontWeight = FontWeight.Bold)
                                        if (c.phone.isNotBlank()) {
                                            Text(c.phone, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Text(
                                            text = if (c.currentBalance > 0L) {
                                                "عليه: ${MoneyUtils.format(c.currentBalance, currencySymbol)}"
                                            } else {
                                                "الرصيد: 0"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (c.currentBalance > 0L) DebtOrange else ProfitGreen
                                        )
                                    }
                                    IconButton(onClick = { onOpenStatement(c.id) }) {
                                        Icon(Icons.Filled.ReceiptLong, contentDescription = "كشف حساب")
                                    }
                                    if (c.id != DatabaseSeeder.CASH_CUSTOMER_ID) {
                                        IconButton(onClick = {
                                            editingCustomer = c
                                            showFormDialog = true
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                                        }
                                        IconButton(onClick = { deletingCustomer = c }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        CustomerFormDialog(
            initial = editingCustomer,
            currencySymbol = currencySymbol,
            onSave = {
                viewModel.saveCustomer(it) { showFormDialog = false }
            },
            onDismiss = { showFormDialog = false }
        )
    }

    deletingCustomer?.let { target ->
        ConfirmActionDialog(
            title = "حذف عميل",
            message = "هل تريد حذف العميل (${target.name})؟",
            confirmText = "حذف",
            onConfirm = { viewModel.deleteCustomer(target.id) },
            onDismiss = { deletingCustomer = null }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerEntity?,
    currencySymbol: String,
    onSave: (CustomerEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var address by remember { mutableStateOf(initial?.address ?: "") }
    var creditLimit by remember {
        mutableStateOf(if ((initial?.creditLimit ?: 0L) > 0L) initial!!.creditLimit.toString() else "")
    }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val projection = arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME
                )
                context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val id = cursor.getString(0)
                        val displayName = cursor.getString(1) ?: ""
                        if (name.isBlank()) name = displayName
                        context.contentResolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(id),
                            null
                        )?.use { phoneCursor ->
                            if (phoneCursor.moveToFirst()) {
                                phone = phoneCursor.getString(0) ?: ""
                            }
                        }
                    }
                }
            }
        }
    }

    val contactPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) contactPickerLauncher.launch(null)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "إضافة عميل" else "تعديل عميل", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.READ_CONTACTS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) contactPickerLauncher.launch(null)
                        else contactPermLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Contacts, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("استيراد من جهات الاتصال")
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("الاسم *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("الهاتف (يفضّل برمز الدولة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("العنوان") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LabeledNumberField(
                    value = creditLimit,
                    onValueChange = { creditLimit = it },
                    label = "الحد الائتماني للدين (0 = بلا حد)",
                    suffix = currencySymbol
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    (initial ?: CustomerEntity(name = "")).copy(
                        name = name,
                        phone = phone,
                        address = address,
                        creditLimit = MoneyUtils.parseToLong(creditLimit),
                        notes = notes
                    )
                )
            }) { Text("حفظ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
