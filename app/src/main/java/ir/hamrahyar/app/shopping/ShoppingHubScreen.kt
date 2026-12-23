package ir.hamrahyar.app.shopping

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import ir.hamrahyar.app.data.HamrahYarDatabase
import ir.hamrahyar.app.data.ShoppingInputValidator
import ir.hamrahyar.app.data.ShoppingFilter
import ir.hamrahyar.app.data.ShoppingSortOrder
import ir.hamrahyar.app.data.ShoppingItemEntity
import ir.hamrahyar.app.data.ShoppingListEntity
import ir.hamrahyar.app.data.ShoppingMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShoppingHubScreen(
    database: HamrahYarDatabase,
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lists by database.shoppingDao().observeLists().collectAsState(initial = emptyList())
    val templates by database.shoppingDao().observeTemplates().collectAsState(initial = emptyList())
    var selectedListId by remember { mutableStateOf<Long?>(null) }
    var showTemplates by remember { mutableStateOf(false) }
    var showCreateList by remember { mutableStateOf(false) }
    var showAddItem by remember { mutableStateOf(false) }
    var editingItemId by remember { mutableStateOf<Long?>(null) }
    var listName by remember { mutableStateOf("") }
    var itemName by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("عدد") }
    var unitPrice by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("متفرقه") }
    var itemSearchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(ShoppingSortOrder.DEFAULT) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val visibleLists = if (showTemplates) templates else lists
    val selectedList = (lists + templates).firstOrNull { it.id == selectedListId }
    LaunchedEffect(visibleLists, showTemplates) {
        if (selectedListId == null || visibleLists.none { it.id == selectedListId }) {
            selectedListId = visibleLists.firstOrNull()?.id
        }
    }
    val itemsFlow: Flow<List<ShoppingItemEntity>> = remember(selectedListId) {
        selectedListId?.let { database.shoppingDao().observeItems(it) } ?: flowOf(emptyList())
    }
    val shoppingItems by itemsFlow.collectAsState(initial = emptyList())
    val total = ShoppingMath.total(shoppingItems)
    val purchasedTotal = ShoppingMath.total(shoppingItems, purchasedOnly = true)
    val purchasedTotalExact = ShoppingMath.totalOrNull(shoppingItems, purchasedOnly = true)
    val hasPurchasedItems = shoppingItems.any { it.isPurchased }
    val unpricedPurchasedCount = ShoppingMath.unpricedPurchasedCount(shoppingItems)
    val purchasedTotalOverflow = hasPurchasedItems && unpricedPurchasedCount == 0 && purchasedTotalExact == null
    val visibleItems = ShoppingFilter.sort(ShoppingFilter.filter(shoppingItems, itemSearchQuery), sortOrder)
    LaunchedEffect(selectedListId) { itemSearchQuery = "" }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("بازگشت به مالی") }
            Text("فهرست‌های خرید", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FilterChip(selected = !showTemplates, onClick = { showTemplates = false; selectedListId = null }, label = { Text("فهرست‌ها") })
            FilterChip(selected = showTemplates, onClick = { showTemplates = true; selectedListId = null }, label = { Text("الگوهای پرتکرار") })
            Button(onClick = { listName = ""; showCreateList = true }) { Text(if (showTemplates) "الگوی جدید" else "فهرست جدید") }
        }
        if (visibleLists.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visibleLists, key = { it.id }) { list ->
                    FilterChip(selected = selectedListId == list.id, onClick = { selectedListId = list.id }, label = { Text(list.name) })
                }
            }
        }
        if (selectedList == null) {
            Card(shape = RoundedCornerShape(16.dp)) {
                Text(
                    if (showTemplates) "هنوز الگویی ذخیره نشده است. پس از ساخت فهرست، آن را به‌عنوان الگو ذخیره کن."
                    else "هنوز فهرست خریدی نداری. یک فهرست برای خرید بعدی بساز.",
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(selectedList.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (showTemplates) "اقلام الگو: ${shoppingItems.size} قلم"
                        else "باقی‌مانده: ${ShoppingMath.remainingCount(shoppingItems)} قلم",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (showTemplates) {
                    Button(onClick = {
                        scope.launch {
                            try {
                                val newId = withContext(Dispatchers.IO) {
                                    database.withTransaction {
                                        val source = database.shoppingDao().findList(selectedList.id)
                                            ?: return@withTransaction null
                                        val createdId = database.shoppingDao().insertList(
                                            ShoppingListEntity(name = source.name, updatedAtMillis = System.currentTimeMillis())
                                        )
                                        database.shoppingDao().getItems(source.id).forEach { old ->
                                            database.shoppingDao().insertItem(
                                                old.copy(
                                                    id = 0,
                                                    listId = createdId,
                                                    isPurchased = false,
                                                    createdAtMillis = System.currentTimeMillis(),
                                                    updatedAtMillis = System.currentTimeMillis()
                                                )
                                            )
                                        }
                                        createdId
                                    }
                                }
                                if (newId == null) {
                                    Toast.makeText(context, "الگوی انتخاب‌شده دیگر در دسترس نیست.", Toast.LENGTH_LONG).show()
                                } else {
                                    showTemplates = false
                                    selectedListId = newId
                                    Toast.makeText(context, "فهرست از روی الگو ساخته شد.", Toast.LENGTH_SHORT).show()
                                }
                            } catch (_: Exception) {
                                Toast.makeText(context, "ساخت فهرست انجام نشد؛ الگو و اطلاعات آن حفظ شدند.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("استفاده از الگو") }
                } else {
                    if (selectedList.financialExpenseId == null) {
                        TextButton(onClick = {
                            scope.launch(Dispatchers.IO) {
                                database.shoppingDao().updateList(selectedList.copy(isTemplate = true, updatedAtMillis = System.currentTimeMillis()))
                            }
                            selectedListId = null
                            Toast.makeText(context, "فهرست به الگو تبدیل شد.", Toast.LENGTH_SHORT).show()
                        }) { Text("ذخیره الگو") }
                    }
                    TextButton(onClick = {
                        scope.launch(Dispatchers.IO) { database.shoppingDao().archiveList(selectedList.id, System.currentTimeMillis()) }
                        selectedListId = null
                    }) { Text("بایگانی") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SummaryValue("برآورد کل", total, Modifier.weight(1f))
                if (showTemplates) {
                    Card(Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("تعداد اقلام", style = MaterialTheme.typography.labelSmall)
                            Text("${shoppingItems.size} قلم", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    if (purchasedTotalOverflow) {
                        Card(Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("خریداری‌شده", style = MaterialTheme.typography.labelSmall)
                                Text("بیش از سقف قابل ثبت", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    } else {
                        SummaryValue("خریداری‌شده", purchasedTotal, Modifier.weight(1f))
                    }
                }
            }
            if (!showTemplates && unpricedPurchasedCount > 0) {
                Text(
                    "قیمت ${unpricedPurchasedCount} قلم خریداری‌شده ثبت نشده است؛ برای جلوگیری از ثبت هزینه ناقص، ابتدا قیمت همه اقلام خریداری‌شده را وارد کن.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!showTemplates && purchasedTotalOverflow) {
                Text(
                    "مبلغ خرید از ظرفیت عددی قابل ثبت بیشتر است؛ مقدار یا قیمت اقلام را بررسی و اصلاح کن.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (!showTemplates && purchasedTotalExact != null && purchasedTotalExact > 0L && unpricedPurchasedCount == 0 && selectedList.financialExpenseId == null) {
                OutlinedButton(onClick = {
                    scope.launch(Dispatchers.IO) {
                        val saved = database.recordShoppingExpense(selectedList.id)
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, if (saved) "هزینه خرید به دفتر مالی افزوده شد." else "هزینه‌ای برای ثبت وجود ندارد یا قبلاً ثبت شده است.", Toast.LENGTH_LONG).show()
                        }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("ثبت هزینه خریداری‌شده در بخش مالی") }
            } else if (selectedList.financialExpenseId != null) {
                Text("هزینه این فهرست قبلاً در دفتر مالی ثبت شده است.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            if (showTemplates || selectedList.financialExpenseId == null) {
                Button(onClick = {
                    editingItemId = null
                    itemName = ""; quantity = "1"; unit = "عدد"; unitPrice = ""; category = "متفرقه"; validationError = null; showAddItem = true
                }, modifier = Modifier.fillMaxWidth()) { Text("افزودن کالا") }
            }
            if (shoppingItems.isNotEmpty()) {
                OutlinedTextField(
                    value = itemSearchQuery,
                    onValueChange = { itemSearchQuery = it },
                    label = { Text("جست‌وجوی کالا یا دسته‌بندی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (shoppingItems.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = sortOrder == ShoppingSortOrder.DEFAULT,
                            onClick = { sortOrder = ShoppingSortOrder.DEFAULT },
                            label = { Text("پیش‌فرض") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortOrder == ShoppingSortOrder.NAME,
                            onClick = { sortOrder = ShoppingSortOrder.NAME },
                            label = { Text("نام کالا") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortOrder == ShoppingSortOrder.CATEGORY,
                            onClick = { sortOrder = ShoppingSortOrder.CATEGORY },
                            label = { Text("دسته‌بندی") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = sortOrder == ShoppingSortOrder.PRICE,
                            onClick = { sortOrder = ShoppingSortOrder.PRICE },
                            label = { Text("قیمت واحد") }
                        )
                    }
                }
            }
            if (shoppingItems.isEmpty()) {
                Card(shape = RoundedCornerShape(14.dp)) { Text("هنوز کالایی در این فهرست نیست.", modifier = Modifier.padding(14.dp)) }
            } else if (visibleItems.isEmpty()) {
                Card(shape = RoundedCornerShape(14.dp)) { Text("کالایی با این عبارت پیدا نشد.", modifier = Modifier.padding(14.dp)) }
            } else {
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visibleItems, key = { it.id }) { item ->
                        Card(shape = RoundedCornerShape(14.dp)) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = !showTemplates && item.isPurchased,
                                    enabled = !showTemplates && selectedList.financialExpenseId == null,
                                    onCheckedChange = { checked ->
                                        scope.launch(Dispatchers.IO) {
                                            database.shoppingDao().updateItem(item.copy(isPurchased = checked, updatedAtMillis = System.currentTimeMillis()))
                                        }
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, fontWeight = FontWeight.SemiBold)
                                    Text("${item.quantity} ${item.unit} • ${item.category}", style = MaterialTheme.typography.bodySmall)
                                    item.unitPriceToman?.let { price ->
                                        Text("جمع: ${ShoppingMath.lineTotal(item.quantity, price).toPersianDigits()} تومان", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (showTemplates || selectedList.financialExpenseId == null) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        TextButton(onClick = {
                                            editingItemId = item.id
                                            itemName = item.name
                                            quantity = item.quantity.toString()
                                            unit = item.unit
                                            unitPrice = item.unitPriceToman?.toString().orEmpty()
                                            category = item.category
                                            validationError = null
                                            showAddItem = true
                                        }) { Text("ویرایش") }
                                        TextButton(onClick = {
                                            scope.launch(Dispatchers.IO) { database.shoppingDao().deleteItem(item.listId, item.id) }
                                        }) { Text("حذف") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateList) {
        AlertDialog(
            onDismissRequest = { showCreateList = false },
            title = { Text(if (showTemplates) "ساخت الگو" else "ساخت فهرست خرید") },
            text = { OutlinedTextField(value = listName, onValueChange = { listName = it }, label = { Text("نام فهرست") }, singleLine = true) },
            confirmButton = {
                Button(enabled = listName.isNotBlank(), onClick = {
                    val name = listName.trim()
                    scope.launch(Dispatchers.IO) {
                        val id = database.shoppingDao().insertList(ShoppingListEntity(name = name, isTemplate = showTemplates))
                        withContext(Dispatchers.Main) { selectedListId = id }
                    }
                    listName = ""; showCreateList = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showCreateList = false }) { Text("انصراف") } }
        )
    }

    if (showAddItem && selectedList != null) {
        AlertDialog(
            onDismissRequest = { showAddItem = false },
            title = { Text(if (editingItemId == null) "افزودن کالا" else "ویرایش کالا") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("نام کالا") }, singleLine = true)
                    OutlinedTextField(value = quantity, onValueChange = { quantity = ShoppingInputValidator.normalizeDigits(it).filter { ch -> ch.isDigit() } }, label = { Text("تعداد") }, singleLine = true)
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("واحد؛ مثل عدد یا بسته") }, singleLine = true)
                    OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = ShoppingInputValidator.normalizeDigits(it).filter { ch -> ch.isDigit() || ch == '٬' || ch == ',' } }, label = { Text("قیمت واحد به تومان؛ اختیاری") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("دسته‌بندی") }, singleLine = true)
                    validationError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsedQuantity = ShoppingInputValidator.parsePositiveQuantity(quantity)
                    val parsedPrice = ShoppingInputValidator.parseOptionalPrice(unitPrice)
                    when {
                        itemName.isBlank() -> validationError = "نام کالا را وارد کن."
                        parsedQuantity == null -> validationError = "تعداد باید عدد صحیح بزرگ‌تر از صفر باشد."
                        unit.isBlank() -> validationError = "واحد کالا را وارد کن."
                        unitPrice.isNotBlank() && parsedPrice == null -> validationError = "قیمت واحد معتبر نیست."
                        else -> {
                            val listId = selectedList.id
                            val itemId = editingItemId
                            scope.launch(Dispatchers.IO) {
                                if (itemId == null) {
                                    database.shoppingDao().insertItem(ShoppingItemEntity(
                                        listId = listId, name = itemName.trim(), quantity = parsedQuantity,
                                        unit = unit.trim(), unitPriceToman = parsedPrice, category = category.trim().ifBlank { "متفرقه" }
                                    ))
                                } else {
                                    val existing = shoppingItems.firstOrNull { it.id == itemId }
                                    if (existing != null && existing.listId == listId) {
                                        database.shoppingDao().updateItem(existing.copy(
                                            name = itemName.trim(), quantity = parsedQuantity,
                                            unit = unit.trim(), unitPriceToman = parsedPrice,
                                            category = category.trim().ifBlank { "متفرقه" },
                                            updatedAtMillis = System.currentTimeMillis()
                                        ))
                                    }
                                }
                                database.shoppingDao().updateList(selectedList.copy(updatedAtMillis = System.currentTimeMillis()))
                            }
                            editingItemId = null
                            showAddItem = false
                        }
                    }
                }) { Text("ذخیره کالا") }
            },
            dismissButton = { TextButton(onClick = { showAddItem = false }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun SummaryValue(title: String, amount: Long, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall)
            Text(amount.toPersianDigits() + " تومان", fontWeight = FontWeight.Bold)
        }
    }
}

private fun Long.toPersianDigits(): String {
    val digits = charArrayOf('۰','۱','۲','۳','۴','۵','۶','۷','۸','۹')
    return toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}
