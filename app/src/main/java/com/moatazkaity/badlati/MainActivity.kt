package com.moatazkaity.badlati

import android.os.Bundle
import android.app.DatePickerDialog
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import org.json.JSONObject
import org.json.JSONArray
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Navy = Color(0xFF14243A)
private val Gold = Color(0xFFC6A15B)
private val Cream = Color(0xFFF6F3EC)
private val DefaultGarment = Color(0xFF243B59)

private enum class Screen(val label: String) {
    CALENDAR("الرئيسية"), BOOKINGS("الحجوزات"), ADD("إضافة حجز"),
    REPORTS("التقارير"), SETTINGS("الإعدادات")
}
private enum class SettingsPage(val label: String) {
    MENU("إدارة بيانات القطع"), TYPES("أنواع القطع"), COLORS("الألوان"), SIZES("المقاسات")
}

data class Booking(
    val id: Long, val name: String, val phone: String,
    val pickup: LocalDate, val due: LocalDate,
    val amount: Int, val paid: Int,
    val pieces: List<GarmentPiece> = emptyList(),
    val status: String = "محجوز",
    val returnedAt: LocalDate? = null,
    val payments: List<Int> = emptyList()
)
data class GarmentPiece(val type: String, val color: String, val size: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Cream.toArgb()
        window.decorView.systemUiVisibility = window.decorView.systemUiVisibility or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        window.navigationBarColor = Navy.toArgb()
        setContent { BadlatiApp() }
    }
}

@Composable
private fun BadlatiApp() {
    var screen by remember { mutableStateOf(Screen.CALENDAR) }
    var previousScreen by remember { mutableStateOf(Screen.CALENDAR) }
    var settingsPage by remember { mutableStateOf(SettingsPage.MENU) }
    val context = LocalContext.current
    val database = remember { BadlatiDatabase(context.applicationContext) }
    val saved = remember { database.load() }
    var garmentTypes by remember { mutableStateOf(saved.types) }
    var garmentColors by remember { mutableStateOf(saved.colors) }
    var garmentSizes by remember { mutableStateOf(saved.sizes) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var bookings by remember { mutableStateOf(saved.bookings) }
    var nextId by remember { mutableLongStateOf(saved.nextId) }
    var selectedBooking by remember { mutableStateOf<Booking?>(null) }
    var backupMessage by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<SavedAppState?>(null) }
    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            val root = database.exportJson()
            context.contentResolver.openOutputStream(uri)?.use { it.write(root.toByteArray(Charsets.UTF_8)) }
            backupMessage = "تم إنشاء النسخة الاحتياطية بنجاح"
        } catch (e: Exception) { backupMessage = "تعذر إنشاء النسخة: ${e.message}" }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("تعذر قراءة الملف")
            pendingRestore = database.parseJson(json)
            backupMessage = "تم التحقق من الملف؛ أكد الاستعادة لاستبدال البيانات الحالية"
        } catch (e: Exception) { backupMessage = "ملف النسخة غير صالح: ${e.message}" }
    }

    LaunchedEffect(bookings, garmentTypes, garmentColors, garmentSizes, nextId) {
        database.save(SavedAppState(bookings, garmentTypes, garmentColors, garmentSizes, nextId))
    }

    BackHandler(enabled = screen == Screen.ADD || (screen == Screen.SETTINGS && settingsPage != SettingsPage.MENU)) {
        if (screen == Screen.ADD) screen = previousScreen else settingsPage = SettingsPage.MENU
    }
    fun openAdd() { previousScreen = screen; screen = Screen.ADD }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Gold, background = Cream)) {
        Scaffold(
            containerColor = Cream,
            bottomBar = {
                if (screen != Screen.ADD && !(screen == Screen.SETTINGS && settingsPage != SettingsPage.MENU)) {
                    NavigationBar(containerColor = Navy, contentColor = Color.White) {
                        val entries = listOf(
                            Screen.CALENDAR to Icons.Default.CalendarMonth,
                            Screen.BOOKINGS to Icons.Default.ListAlt,
                            Screen.ADD to Icons.Default.Add,
                            Screen.REPORTS to Icons.Default.Assessment,
                            Screen.SETTINGS to Icons.Default.Settings
                        )
                        entries.forEach { (target, icon) ->
                            NavigationBarItem(
                                selected = screen == target,
                                onClick = { if (target == Screen.ADD) openAdd() else { screen = target; settingsPage = SettingsPage.MENU } },
                                icon = { Icon(icon, contentDescription = target.label) },
                                label = { Text(target.label, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Gold, selectedTextColor = Gold,
                                    indicatorColor = Navy.copy(alpha = .25f),
                                    unselectedIconColor = Color.White.copy(alpha = .75f),
                                    unselectedTextColor = Color.White.copy(alpha = .75f)
                                )
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (screen == Screen.CALENDAR || screen == Screen.BOOKINGS) {
                    FloatingActionButton(onClick = { openAdd() }, containerColor = Gold, contentColor = Navy) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة حجز")
                    }
                }
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding)
                    .then(if (screen == Screen.ADD || (screen == Screen.SETTINGS && settingsPage != SettingsPage.MENU)) Modifier.imePadding().verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Header()
                Spacer(Modifier.height(14.dp))
                when (screen) {
                    Screen.CALENDAR -> CalendarScreen(month, { month = it }, selected, { selected = it }, bookings)
                    Screen.BOOKINGS -> BookingsScreen(bookings, onDelete = { id -> bookings = bookings.filterNot { it.id == id } }, onOpen = { selectedBooking = it })
                    Screen.ADD -> AddBookingScreen(
                        garmentTypes, garmentColors, garmentSizes,
                        onSave = { name, phone, pickup, due, amount, paid, pieces ->
                            bookings = bookings + Booking(nextId++, name, phone, pickup, due, amount, paid, pieces, payments = if (paid > 0) listOf(paid) else emptyList())
                            screen = Screen.BOOKINGS
                        }
                    )
                    Screen.REPORTS -> ReportsScreen(bookings)
                    Screen.SETTINGS -> SettingsScreen(
                        page = settingsPage, onPage = { settingsPage = it },
                        types = garmentTypes, colors = garmentColors, sizes = garmentSizes,
                        onTypes = { garmentTypes = it }, onColors = { garmentColors = it }, onSizes = { garmentSizes = it },
                        onBackup = { exportBackup.launch("Badlati-backup-${LocalDate.now()}.json") },
                        onRestore = { importBackup.launch(arrayOf("application/json", "text/json", "*/*")) }, backupMessage = backupMessage
                    )
                }
            }
            pendingRestore?.let { restored ->
                AlertDialog(onDismissRequest={ pendingRestore=null }, title={Text("تأكيد استعادة النسخة")}, text={Text("سيتم استبدال الحجوزات والإعدادات الحالية ببيانات النسخة الاحتياطية. هل تريد المتابعة؟")}, confirmButton={TextButton(onClick={ database.save(restored); bookings=restored.bookings; garmentTypes=restored.types; garmentColors=restored.colors; garmentSizes=restored.sizes; nextId=restored.nextId; pendingRestore=null; backupMessage="تم استيراد النسخة الاحتياطية" }){Text("استعادة")}}, dismissButton={TextButton(onClick={pendingRestore=null}){Text("إلغاء")}})
            }
            selectedBooking?.let { booking ->
                BookingDetailsDialog(booking, onDismiss = { selectedBooking = null }, onStatus = { status, returned ->
                    bookings = bookings.map { if (it.id == booking.id) it.copy(status = status, returnedAt = returned) else it }
                    selectedBooking = null
                }, onPayment = { value ->
                    bookings = bookings.map { if (it.id == booking.id) it.copy(paid = it.paid + value, payments = it.payments + value) else it }
                    selectedBooking = null
                })
            }
        }
    }
}

@Composable
private fun Header() {
    Column {
        Text("بدلتي", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("إدارة حجوزات تأجير البدلات", color = Color.Gray, fontSize = 13.sp)
    }
}

@Composable
private fun CalendarScreen(month: YearMonth, onMonth: (YearMonth) -> Unit, selected: LocalDate, onSelected: (LocalDate) -> Unit, bookings: List<Booking>) {
    val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", Locale("ar"))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("‹", fontSize = 30.sp, color = Navy, modifier = Modifier.clickable { onMonth(month.minusMonths(1)) })
        Text(month.format(fmt), color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("›", fontSize = 30.sp, color = Navy, modifier = Modifier.clickable { onMonth(month.plusMonths(1)) })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
        listOf("ح", "ن", "ث", "ر", "خ", "ج", "س").forEach { Text(it, color = Color.Gray, fontWeight = FontWeight.Bold) }
    }
    val offset = month.atDay(1).dayOfWeek.value % 7
    val cells = (0 until offset).map { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    cells.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            (week + List(7-week.size) { null }).forEach { day ->
                val busy = day != null && bookings.any { !day.isBefore(it.pickup) && !day.isAfter(it.due) }
                Box(Modifier.weight(1f).padding(vertical=3.dp).background(
                    when { day == null -> Color.Transparent; day == selected -> Navy; busy -> Gold.copy(alpha=.35f); else -> Color.White },
                    RoundedCornerShape(9.dp)
                ).clickable(enabled=day != null) { day?.let(onSelected) }.padding(vertical=10.dp), contentAlignment=Alignment.Center) {
                    if (day != null) Text("${day.dayOfMonth}", color=if(day==selected) Color.White else Navy, fontWeight=if(busy) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("حجوزات اليوم: $selected", color=Navy, fontWeight=FontWeight.Bold)
    val daily = bookings.filter { !selected.isBefore(it.pickup) && !selected.isAfter(it.due) }
    if (daily.isEmpty()) EmptyState("لا توجد حجوزات في هذا اليوم")
    else daily.forEach { BookingCard(it) }
}

@Composable
private fun BookingsScreen(bookings: List<Booking>, onDelete: (Long)->Unit, onOpen: (Booking)->Unit) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("الكل") }
    OutlinedTextField(query, { query = it }, modifier=Modifier.fillMaxWidth(), label={Text("بحث بالاسم أو الهاتف")}, singleLine=true)
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(5.dp)) {
        listOf("الكل", "الأسبوع القادم", "الشهر القادم", "منتهية").forEach { label ->
            FilterChip(selected=filter==label, onClick={filter=label}, label={Text(label, fontSize=11.sp)}, modifier=Modifier.weight(1f))
        }
    }
    val today = LocalDate.now()
    val nextWeekEnd = today.plusDays(7)
    val nextMonth = YearMonth.from(today).plusMonths(1)
    val filtered = bookings.filter { b ->
        (b.name.contains(query, true) || b.phone.contains(query)) &&
        when(filter) {
            "الأسبوع القادم" -> !b.pickup.isBefore(today.plusDays(1)) && !b.pickup.isAfter(nextWeekEnd)
            "الشهر القادم" -> YearMonth.from(b.pickup) == nextMonth
            "منتهية" -> b.due.isBefore(today)
            else -> true
        }
    }
    if(filtered.isEmpty()) EmptyState("لا توجد حجوزات مطابقة")
    else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        items(filtered, key={it.id}) { booking ->
            Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
                Column(Modifier.fillMaxWidth().padding(8.dp)) {
                    BookingCard(booking, onClick = { onOpen(booking) })
                    TextButton(onClick={onDelete(booking.id)}, modifier=Modifier.align(Alignment.End)) { Text("حذف الحجز", color=Color.Red) }
                }
            }
        }
    }
}

@Composable
private fun BookingCard(b: Booking, onClick: ()->Unit = {}) {
    Card(colors=CardDefaults.cardColors(containerColor=Color.White), shape=RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().clickable { onClick() }.padding(14.dp), verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(b.name, color=Navy, fontWeight=FontWeight.Bold, fontSize=19.sp)
            b.pieces.forEach { piece ->
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    GarmentIcon(piece.type, garmentColor(piece.color), Modifier.size(38.dp))
                    Text("${piece.type}  •  ${piece.color}  •  ${piece.size}", color=Navy, fontWeight=FontWeight.SemiBold, fontSize=17.sp)
                }
            }
            Text("الهاتف: ${b.phone.ifBlank { "غير مسجل" }}", color=Color.Gray, fontSize=12.sp)
            Text("الاستلام: ${dateText(b.pickup)}   •   الإرجاع: ${dateText(b.due)}", color=Color.Gray, fontSize=12.sp)
            Text("الحالة: ${if (b.status == "تم تسليم البدلة للزبون" && b.due.isBefore(LocalDate.now())) "متأخر في الإرجاع" else b.status}", color=if (b.status == "تم إرجاع البدلة") Color(0xFF2E7D32) else Navy, fontWeight=FontWeight.Bold, fontSize=13.sp)
            Text("القيمة: ${money(b.amount)}  •  المدفوع: ${money(b.paid)}  •  المتبقي: ${money(b.amount-b.paid)}", color=Navy, fontWeight=FontWeight.Bold, fontSize=16.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBookingScreen(garmentTypes: List<String>, garmentColors: List<String>, garmentSizes: List<String>, onSave: (String,String,LocalDate,LocalDate,Int,Int,List<GarmentPiece>)->Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf(TextFieldValue("")) }
    var paid by remember { mutableStateOf(TextFieldValue("")) }
    var pickup by remember { mutableStateOf(LocalDate.now()) }
    var due by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    var pickDate by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf(false) }
    val pieces = remember { mutableStateListOf<GarmentPiece>() }
    var pieceType by remember { mutableStateOf(garmentTypes.firstOrNull() ?: "جاكيت") }
    var pieceColor by remember { mutableStateOf("") }
    var pieceSize by remember { mutableStateOf("") }
    var showTypes by remember { mutableStateOf(false) }
    var showColors by remember { mutableStateOf(false) }
    var showSizes by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("بيانات الحجز", color=Navy, fontSize=19.sp, fontWeight=FontWeight.Bold)
        OutlinedTextField(name, {name=it}, modifier=Modifier.fillMaxWidth(), label={Text("اسم الزبون")}, singleLine=true)
        OutlinedTextField(phone, {phone=it}, modifier=Modifier.fillMaxWidth(), label={Text("رقم الهاتف")}, singleLine=true, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Phone))
        OutlinedButton(onClick={pickDate=true}, modifier=Modifier.fillMaxWidth()) { Text("موعد الاستلام: ${dateText(pickup)}") }
        OutlinedButton(onClick={dueDate=true}, modifier=Modifier.fillMaxWidth()) { Text("موعد الإرجاع: ${dateText(due)}") }
        Divider()
        Text("قطع الحجز", color=Navy, fontSize=18.sp, fontWeight=FontWeight.Bold)
        Box {
            OutlinedButton(onClick={showTypes=true}, modifier=Modifier.fillMaxWidth()) {
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    GarmentIcon(pieceType, DefaultGarment, Modifier.size(28.dp))
                    Text("نوع القطعة: $pieceType  ▾")
                }
            }
            DropdownMenu(expanded=showTypes, onDismissRequest={showTypes=false}) {
                garmentTypes.forEach { type -> DropdownMenuItem(text={Text(type)}, onClick={ pieceType=type; showTypes=false }) }
            }
        }
        Box {
            OutlinedButton(onClick={showColors=true}, modifier=Modifier.fillMaxWidth()) {
                Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    GarmentIcon(pieceType, if(pieceColor.isBlank()) DefaultGarment else garmentColor(pieceColor), Modifier.size(28.dp))
                    Text(if (pieceColor.isBlank()) "اختر اللون" else "اللون: ${colorDisplayName(pieceColor)}")
                }
            }
            DropdownMenu(expanded=showColors, onDismissRequest={showColors=false}) {
                garmentColors.forEach { color ->
                    DropdownMenuItem(
                        text={ Row(verticalAlignment=Alignment.CenterVertically) { Box(Modifier.size(14.dp).background(garmentColor(color), RoundedCornerShape(4.dp))); Spacer(Modifier.width(8.dp)); Text(colorDisplayName(color)) } },
                        onClick={ pieceColor=color; showColors=false }
                    )
                }
            }
        }
        Box {
            OutlinedButton(onClick={showSizes=true}, modifier=Modifier.fillMaxWidth()) { Text(if (pieceSize.isBlank()) "اختر المقاس" else "المقاس: $pieceSize") }
            DropdownMenu(expanded=showSizes, onDismissRequest={showSizes=false}) {
                garmentSizes.forEach { size -> DropdownMenuItem(text={Text(size)}, onClick={ pieceSize=size; showSizes=false }) }
            }
        }
        OutlinedButton(
            onClick={ pieces.add(GarmentPiece(pieceType, pieceColor, pieceSize)); pieceColor=""; pieceSize="" },
            enabled=pieceColor.isNotBlank() && pieceSize.isNotBlank(),
            modifier=Modifier.fillMaxWidth()
        ) { Text("＋ إضافة القطعة") }
        pieces.forEachIndexed { index, piece ->
            Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(10.dp)).padding(8.dp), verticalAlignment=Alignment.CenterVertically) {
                GarmentIcon(piece.type, garmentColor(piece.color), Modifier.size(34.dp))
                Text("${piece.type} • ${piece.color} • ${piece.size}", color=Navy, modifier=Modifier.weight(1f))
                TextButton(onClick={pieces.removeAt(index)}) { Text("حذف", color=Color.Red) }
            }
        }
        Divider()
        Text("المبالغ", color=Navy, fontSize=18.sp, fontWeight=FontWeight.Bold)
        MoneyInput(amount, { amount=it }, "قيمة التأجير")
        MoneyInput(paid, { paid=it }, "العربون / المدفوع")
        Button(
            onClick={ onSave(name,phone,pickup,due,amount.text.filter(Char::isDigit).toIntOrNull()?:0,paid.text.filter(Char::isDigit).toIntOrNull()?:0,pieces.toList()) },
            enabled=name.isNotBlank() && amount.text.any(Char::isDigit) && (paid.text.filter(Char::isDigit).toIntOrNull() ?: 0) <= (amount.text.filter(Char::isDigit).toIntOrNull() ?: 0) && !due.isBefore(pickup),
            modifier=Modifier.fillMaxWidth(), colors=ButtonDefaults.buttonColors(containerColor=Navy)
        ) { Text("حفظ الحجز") }
        if ((paid.text.filter(Char::isDigit).toIntOrNull() ?: 0) > (amount.text.filter(Char::isDigit).toIntOrNull() ?: 0)) Text("العربون لا يمكن أن يتجاوز قيمة التأجير", color=Color.Red, fontSize=12.sp)
    }
    val pickupState = rememberDatePickerState(initialSelectedDateMillis=pickup.toEpochDay()*86400000)
    val dueState = rememberDatePickerState(initialSelectedDateMillis=due.toEpochDay()*86400000)
    if(pickDate) DatePickerDialog(
        onDismissRequest={pickDate=false},
        confirmButton={TextButton(onClick={pickupState.selectedDateMillis?.let { pickup=LocalDate.ofEpochDay(it/86400000); if(due.isBefore(pickup)) due=pickup }; pickDate=false}){Text("تم")}},
        dismissButton={TextButton(onClick={pickDate=false}){Text("إلغاء")}}
    ) { DatePicker(pickupState) }
    if(dueDate) DatePickerDialog(
        onDismissRequest={dueDate=false},
        confirmButton={TextButton(onClick={dueState.selectedDateMillis?.let { val d=LocalDate.ofEpochDay(it/86400000); if(!d.isBefore(pickup)) due=d }; dueDate=false}){Text("تم")}},
        dismissButton={TextButton(onClick={dueDate=false}){Text("إلغاء")}}
    ) { DatePicker(dueState) }
}

@Composable
private fun GarmentIcon(type: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val path = Path()
        when (type) {
            "جاكيت" -> {
                path.moveTo(w*.32f,h*.12f); path.lineTo(w*.18f,h*.22f); path.lineTo(w*.05f,h*.52f)
                path.lineTo(w*.22f,h*.62f); path.lineTo(w*.29f,h*.43f); path.lineTo(w*.29f,h*.91f)
                path.lineTo(w*.71f,h*.91f); path.lineTo(w*.71f,h*.43f); path.lineTo(w*.78f,h*.62f)
                path.lineTo(w*.95f,h*.52f); path.lineTo(w*.82f,h*.22f); path.lineTo(w*.68f,h*.12f)
                path.lineTo(w*.58f,h*.25f); path.lineTo(w*.5f,h*.18f); path.lineTo(w*.42f,h*.25f); path.close()
            }
            "صدرية" -> {
                path.moveTo(w*.32f,h*.12f); path.lineTo(w*.18f,h*.25f); path.lineTo(w*.27f,h*.9f)
                path.lineTo(w*.73f,h*.9f); path.lineTo(w*.82f,h*.25f); path.lineTo(w*.68f,h*.12f)
                path.lineTo(w*.58f,h*.3f); path.lineTo(w*.5f,h*.22f); path.lineTo(w*.42f,h*.3f); path.close()
            }
            "شميز" -> {
                path.moveTo(w*.3f,h*.12f); path.lineTo(w*.16f,h*.22f); path.lineTo(w*.04f,h*.5f)
                path.lineTo(w*.2f,h*.6f); path.lineTo(w*.29f,h*.42f); path.lineTo(w*.29f,h*.92f)
                path.lineTo(w*.71f,h*.92f); path.lineTo(w*.71f,h*.42f); path.lineTo(w*.8f,h*.6f)
                path.lineTo(w*.96f,h*.5f); path.lineTo(w*.84f,h*.22f); path.lineTo(w*.7f,h*.12f)
                path.lineTo(w*.58f,h*.25f); path.lineTo(w*.5f,h*.18f); path.lineTo(w*.42f,h*.25f); path.close()
            }
            "بنطلون" -> {
                path.moveTo(w*.22f,h*.12f); path.lineTo(w*.78f,h*.12f); path.lineTo(w*.74f,h*.9f)
                path.lineTo(w*.55f,h*.9f); path.lineTo(w*.5f,h*.48f); path.lineTo(w*.45f,h*.9f)
                path.lineTo(w*.26f,h*.9f); path.close()
            }
            else -> {
                path.moveTo(w*.12f,h*.58f); path.lineTo(w*.23f,h*.42f); path.lineTo(w*.48f,h*.42f)
                path.lineTo(w*.62f,h*.55f); path.lineTo(w*.9f,h*.62f); path.lineTo(w*.9f,h*.82f)
                path.lineTo(w*.12f,h*.82f); path.close()
            }
        }
        drawPath(path, tint)
        drawPath(path, Navy.copy(alpha=.35f), style=Stroke(width=(w*.035f).coerceAtLeast(1f)))
        if (type == "جاكيت" || type == "شميز") {
            drawLine(Color.White.copy(alpha=.8f), Offset(w*.5f,h*.24f), Offset(w*.5f,h*.87f), strokeWidth=(w*.025f).coerceAtLeast(1f))
        }
    }
}

private fun colorDisplayName(value: String): String = value.substringBefore("::").trim().ifBlank { value }

private fun garmentColor(name: String): Color {
    val raw = name.substringAfter("::", name).trim()
    if (raw.startsWith("#")) return runCatching { Color(android.graphics.Color.parseColor(raw)) }.getOrDefault(DefaultGarment)
    return when(raw) {
        "أسود" -> Color(0xFF242424)
        "كحلي" -> Color(0xFF243B59)
        "رمادي" -> Color(0xFF858585)
        "أبيض" -> Color(0xFFF5F5F2)
        "بني" -> Color(0xFF795548)
        "بيج" -> Color(0xFFD8C3A5)
        "زيتي" -> Color(0xFF66734B)
        "خمري" -> Color(0xFF7B263B)
        "أزرق" -> Color(0xFF2874B8)
        else -> DefaultGarment
    }
}

@Composable
private fun MoneyInput(value: TextFieldValue, onValue: (TextFieldValue)->Unit, label: String) {
    OutlinedTextField(
        value=value,
        onValueChange={ incoming ->
            val digitsBeforeCursor = incoming.text.take(incoming.selection.start).count(Char::isDigit)
            val digits = incoming.text.filter(Char::isDigit)
            val formatted = digits.reversed().chunked(3).joinToString(",").reversed()
            var cursor=0; var seen=0
            while(cursor<formatted.length && seen<digitsBeforeCursor) { if(formatted[cursor].isDigit()) seen++; cursor++ }
            onValue(TextFieldValue(formatted, TextRange(cursor)))
        },
        modifier=Modifier.fillMaxWidth(), label={Text(label)}, singleLine=true,
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number)
    )
}

@Composable
private fun SettingsScreen(
    page: SettingsPage, onPage: (SettingsPage)->Unit,
    types: List<String>, colors: List<String>, sizes: List<String>,
    onTypes: (List<String>)->Unit, onColors: (List<String>)->Unit, onSizes: (List<String>)->Unit,
    onBackup: () -> Unit, onRestore: () -> Unit, backupMessage: String
) {
    if (page == SettingsPage.MENU) {
        Text("إدارة بيانات القطع", color=Navy, fontWeight=FontWeight.Bold, fontSize=20.sp)
        Spacer(Modifier.height(12.dp))
        listOf(SettingsPage.TYPES, SettingsPage.COLORS, SettingsPage.SIZES).forEach { item ->
            Card(
                modifier=Modifier.fillMaxWidth().padding(vertical=4.dp).clickable { onPage(item) },
                colors=CardDefaults.cardColors(containerColor=Color.White),
                shape=RoundedCornerShape(12.dp)
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=13.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                    Text(item.label, color=Navy, fontWeight=FontWeight.SemiBold, fontSize=15.sp)
                    Text("‹", color=Gold, fontSize=24.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("النسخ الاحتياطي", color=Navy, fontWeight=FontWeight.Bold, fontSize=18.sp)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Button(onClick=onBackup, modifier=Modifier.weight(1f), colors=ButtonDefaults.buttonColors(containerColor=Navy)) { Text("تصدير نسخة") }
            OutlinedButton(onClick=onRestore, modifier=Modifier.weight(1f)) { Text("استعادة نسخة") }
        }
        if (backupMessage.isNotBlank()) Text(backupMessage, color=Navy, fontSize=12.sp)
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={onPage(SettingsPage.MENU)}) { Icon(Icons.Default.ArrowBack, contentDescription="رجوع", tint=Navy) }
            Text(page.label, color=Navy, fontWeight=FontWeight.Bold, fontSize=19.sp)
        }
        Spacer(Modifier.height(6.dp))
        when(page) {
            SettingsPage.TYPES -> ManageOptions("إضافة نوع قطعة", types, onTypes)
            SettingsPage.COLORS -> ManageOptions("إضافة لون", colors, onColors, true)
            SettingsPage.SIZES -> ManageOptions("إضافة مقاس", sizes, onSizes)
            else -> Unit
        }
    }
}

@Composable
private fun ManageOptions(title: String, values: List<String>, onChange: (List<String>)->Unit, showSwatch: Boolean = false) {
    var newValue by remember(title) { mutableStateOf("") }
    var hue by remember { mutableFloatStateOf(210f) }
    var saturation by remember { mutableFloatStateOf(.65f) }
    var brightness by remember { mutableFloatStateOf(.85f) }
    val pickedColor = Color.hsv(hue, saturation, brightness)
    Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        if (showSwatch) {
            Text("اختيار لون مخصص", color=Navy, fontWeight=FontWeight.Bold)
            Box(Modifier.fillMaxWidth().height(42.dp).background(pickedColor, RoundedCornerShape(10.dp)))
            Text("درجة اللون", color=Color.Gray, fontSize=12.sp); Slider(hue, { hue=it }, valueRange=0f..360f)
            Text("التشبع", color=Color.Gray, fontSize=12.sp); Slider(saturation, { saturation=it }, valueRange=0f..1f)
            Text("الإضاءة", color=Color.Gray, fontSize=12.sp); Slider(brightness, { brightness=it }, valueRange=0f..1f)
            Button(
                onClick={
                    val label = newValue.trim()
                    val hex = "#%06X".format(Locale.US, pickedColor.toArgb() and 0xFFFFFF)
                    val stored = "$label::$hex"
                    if (label.isNotBlank() && values.none { colorDisplayName(it).equals(label, ignoreCase = true) }) {
                        onChange(values + stored)
                        newValue = ""
                    }
                },
                enabled = newValue.isNotBlank(),
                modifier=Modifier.fillMaxWidth(),
                colors=ButtonDefaults.buttonColors(containerColor=Navy)
            ) { Text("إضافة اللون المختار بالاسم") }
        }
        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(newValue, {newValue=it}, modifier=Modifier.weight(1f), label={Text(title)}, singleLine=true)
            Button(
                onClick={ if(newValue.isNotBlank() && newValue.trim() !in values) { onChange(values + newValue.trim()); newValue="" } },
                colors=ButtonDefaults.buttonColors(containerColor=Navy),
                contentPadding=PaddingValues(horizontal=12.dp, vertical=10.dp)
            ) { Text("إضافة") }
        }
        Card(colors=CardDefaults.cardColors(containerColor=Color.White), shape=RoundedCornerShape(12.dp)) {
            Column(Modifier.fillMaxWidth().heightIn(max=440.dp).verticalScroll(rememberScrollState()).padding(horizontal=12.dp, vertical=4.dp)) {
                values.forEach { value ->
                    Row(Modifier.fillMaxWidth().padding(vertical=3.dp), verticalAlignment=Alignment.CenterVertically) {
                        if(showSwatch) Box(Modifier.size(17.dp).background(garmentColor(value), RoundedCornerShape(5.dp)))
                        Text(if (showSwatch) colorDisplayName(value) else value, color=Navy, fontSize=14.sp, modifier=Modifier.weight(1f))
                        TextButton(onClick={onChange(values - value)}) { Text("حذف", color=Color(0xFFB3261E), fontSize=12.sp) }
                    }
                    HorizontalDivider(color=Cream)
                }
            }
        }
    }
}

@Composable
private fun ReportsScreen(bookings: List<Booking>) {
    var rangeStart by remember { mutableStateOf(LocalDate.now().withDayOfMonth(1)) }
    var rangeEnd by remember { mutableStateOf(LocalDate.now()) }
    val context = LocalContext.current
    val validRange = !rangeEnd.isBefore(rangeStart)
    val rangeRows = if (validRange) bookings.filter { !it.pickup.isBefore(rangeStart) && !it.pickup.isAfter(rangeEnd) } else emptyList()
    val total = rangeRows.sumOf { it.amount }
    val paid = rangeRows.sumOf { it.paid }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("تقرير الحجوزات حسب الفترة", color=Navy, fontWeight=FontWeight.Bold, fontSize=20.sp)
        Text("حدد تاريخ البداية والنهاية لعرض نتائج الفترة المطلوبة.", color=Color.Gray, fontSize=13.sp)
        OutlinedButton(
            onClick = {
                DatePickerDialog(context, { _, year, month, day -> rangeStart = LocalDate.of(year, month + 1, day) }, rangeStart.year, rangeStart.monthValue - 1, rangeStart.dayOfMonth).show()
            }, modifier=Modifier.fillMaxWidth()
        ) { Text("تاريخ البداية: ${dateText(rangeStart)}", color=Navy) }
        OutlinedButton(
            onClick = {
                DatePickerDialog(context, { _, year, month, day -> rangeEnd = LocalDate.of(year, month + 1, day) }, rangeEnd.year, rangeEnd.monthValue - 1, rangeEnd.dayOfMonth).show()
            }, modifier=Modifier.fillMaxWidth()
        ) { Text("تاريخ النهاية: ${dateText(rangeEnd)}", color=Navy) }
        if (!validRange) {
            Text("تاريخ النهاية يجب أن يكون بعد تاريخ البداية أو مساوياً له.", color=Color(0xFFB3261E), fontSize=13.sp)
        } else {
            Text("الفترة: ${dateText(rangeStart)} — ${dateText(rangeEnd)}", color=Navy, fontWeight=FontWeight.SemiBold)
            SummaryCard("قيمة التأجير", money(total))
            SummaryCard("المدفوع", money(paid))
            SummaryCard("المتبقي", money(total-paid))
            SummaryCard("عدد الحجوزات", rangeRows.size.toString())
        }
    }
}

@Composable
private fun BookingDetailsDialog(b: Booking, onDismiss: ()->Unit, onStatus: (String, LocalDate?)->Unit, onPayment: (Int)->Unit) {
    var payment by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=onDismiss, title={Text(b.name)}, text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("الحالة: ${b.status}")
            Text("موعد الإرجاع: ${dateText(b.due)}")
            Text("المدفوع: ${money(b.paid)} / ${money(b.amount)}")
            OutlinedTextField(payment, { payment=it.filter(Char::isDigit) }, label={Text("دفعة إضافية")}, keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            Text("التأخير يُحتسب تلقائياً بعد موعد الإرجاع إذا لم تُستلم البدلة.", fontSize=12.sp, color=Color.Gray)
        }
    }, confirmButton={
        Column(horizontalAlignment=Alignment.End) {
            TextButton(enabled=payment.toIntOrNull()?.let { it>0 && b.paid+it<=b.amount } == true, onClick={onPayment(payment.toInt()); onDismiss()}) { Text("إضافة دفعة") }
            TextButton(onClick={onStatus("تم تسليم البدلة للزبون", null)}) { Text("تأكيد تسليم البدلة") }
            TextButton(onClick={onStatus("تم إرجاع البدلة", LocalDate.now())}) { Text("تأكيد استلام البدلة") }
            TextButton(onClick=onDismiss) { Text("إغلاق") }
        }
    })
}

@Composable
private fun SummaryCard(label: String, value: String) {
    Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement=Arrangement.SpaceBetween) {
            Text(label, color=Color.Gray, fontSize=13.sp)
            Text(value, color=Navy, fontWeight=FontWeight.Bold)
        }
    }
}
@Composable
private fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment=Alignment.Center) { Text(text, color=Color.Gray) }
}
private fun dateText(date: LocalDate): String = "%02d-%02d-%04d".format(Locale.US, date.dayOfMonth, date.monthValue, date.year)
private fun money(value: Int): String = "%,d".format(Locale.US, value)
