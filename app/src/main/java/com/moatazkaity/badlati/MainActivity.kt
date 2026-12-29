package com.moatazkaity.badlati

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Navy = Color(0xFF14243A)
private val Gold = Color(0xFFC6A15B)
private val Cream = Color(0xFFF6F3EC)

private enum class Screen(val label: String) {
    CALENDAR("الرئيسية"), BOOKINGS("الحجوزات"), ADD("إضافة حجز"), REPORTS("التقارير"), SETTINGS("الإعدادات")
}

data class Booking(
    val id: Long,
    val name: String,
    val phone: String,
    val pickup: LocalDate,
    val due: LocalDate,
    val amount: Int,
    val paid: Int
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(20, 36, 58)
        window.navigationBarColor = android.graphics.Color.rgb(20, 36, 58)
        setContent { BadlatiApp() }
    }
}

@Composable
private fun BadlatiApp() {
    var screen by remember { mutableStateOf(Screen.CALENDAR) }
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var bookings by remember { mutableStateOf(listOf<Booking>()) }
    var nextId by remember { mutableLongStateOf(1L) }

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Gold, background = Cream)) {
        Scaffold(
            containerColor = Cream,
            bottomBar = {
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
                            onClick = { screen = target },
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
            },
            floatingActionButton = {
                if (screen == Screen.CALENDAR || screen == Screen.BOOKINGS) {
                    FloatingActionButton(onClick = { screen = Screen.ADD }, containerColor = Gold, contentColor = Navy) {
                        Icon(Icons.Default.Add, contentDescription = "إضافة حجز")
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 12.dp)) {
                Header()
                Spacer(Modifier.height(14.dp))
                when (screen) {
                    Screen.CALENDAR -> CalendarScreen(month, { month = it }, selected, { selected = it }, bookings)
                    Screen.BOOKINGS -> BookingsScreen(bookings)
                    Screen.ADD -> AddBookingScreen(
                        onSave = { name, phone, pickup, due, amount, paid ->
                            bookings = bookings + Booking(nextId++, name, phone, pickup, due, amount, paid)
                            screen = Screen.BOOKINGS
                        }
                    )
                    Screen.REPORTS -> ReportsScreen(bookings)
                    Screen.SETTINGS -> SettingsScreen()
                }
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
private fun CalendarScreen(
    month: YearMonth, onMonth: (YearMonth) -> Unit,
    selected: LocalDate, onSelected: (LocalDate) -> Unit,
    bookings: List<Booking>
) {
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
    else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(daily) { BookingCard(it) } }
}

@Composable
private fun BookingsScreen(bookings: List<Booking>) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("الكل") }
    OutlinedTextField(query, { query = it }, modifier=Modifier.fillMaxWidth(), label={Text("بحث بالاسم أو الهاتف")}, singleLine=true)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        listOf("الكل", "قادمة", "نشطة", "منتهية").forEach { label ->
            FilterChip(selected=filter==label, onClick={filter=label}, label={Text(label)})
        }
    }
    val today = LocalDate.now()
    val filtered = bookings.filter {
        (it.name.contains(query, true) || it.phone.contains(query)) &&
        when(filter) {
            "قادمة" -> it.pickup.isAfter(today)
            "نشطة" -> !today.isBefore(it.pickup) && !today.isAfter(it.due)
            "منتهية" -> it.due.isBefore(today)
            else -> true
        }
    }
    if(filtered.isEmpty()) EmptyState("لا توجد حجوزات مطابقة")
    else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) { items(filtered) { BookingCard(it) } }
}

@Composable
private fun BookingCard(b: Booking) {
    Card(colors=CardDefaults.cardColors(containerColor=Color.White), shape=RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
            Text(b.name, color=Navy, fontWeight=FontWeight.Bold, fontSize=17.sp)
            Text("الهاتف: ${b.phone.ifBlank { "غير مسجل" }}", color=Color.Gray, fontSize=12.sp)
            Text("الاستلام: ${b.pickup}   •   الإرجاع: ${b.due}", color=Color.Gray, fontSize=12.sp)
            Text("القيمة: ${money(b.amount)}  •  المدفوع: ${money(b.paid)}  •  المتبقي: ${money(b.amount-b.paid)}", color=Navy)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBookingScreen(onSave: (String,String,LocalDate,LocalDate,Int,Int)->Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("0") }
    var pickup by remember { mutableStateOf(LocalDate.now()) }
    var due by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    var pickDate by remember { mutableStateOf(false) }
    var dueDate by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize(), verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Text("بيانات الحجز", color=Navy, fontSize=19.sp, fontWeight=FontWeight.Bold)
        OutlinedTextField(name, {name=it}, modifier=Modifier.fillMaxWidth(), label={Text("اسم الزبون")}, singleLine=true)
        OutlinedTextField(phone, {phone=it}, modifier=Modifier.fillMaxWidth(), label={Text("رقم الهاتف")}, singleLine=true)
        OutlinedButton(onClick={pickDate=true}, modifier=Modifier.fillMaxWidth()) { Text("موعد الاستلام: $pickup") }
        OutlinedButton(onClick={dueDate=true}, modifier=Modifier.fillMaxWidth()) { Text("موعد الإرجاع: $due") }
        OutlinedTextField(amount, {amount=it.filter(Char::isDigit)}, modifier=Modifier.fillMaxWidth(), label={Text("قيمة التأجير")}, singleLine=true)
        OutlinedTextField(paid, {paid=it.filter(Char::isDigit)}, modifier=Modifier.fillMaxWidth(), label={Text("العربون / المدفوع")}, singleLine=true)
        Button(
            onClick={onSave(name,phone,pickup,due,amount.toIntOrNull()?:0,paid.toIntOrNull()?:0)},
            enabled=name.isNotBlank() && amount.isNotBlank() && !due.isBefore(pickup),
            modifier=Modifier.fillMaxWidth(), colors=ButtonDefaults.buttonColors(containerColor=Navy)
        ) { Text("حفظ الحجز") }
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
private fun ReportsScreen(bookings: List<Booking>) {
    val total = bookings.sumOf { it.amount }
    val paid = bookings.sumOf { it.paid }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("ملخص الإيرادات", color=Navy, fontWeight=FontWeight.Bold, fontSize=20.sp)
        SummaryCard("إجمالي قيمة الحجوزات", money(total))
        SummaryCard("إجمالي المدفوع", money(paid))
        SummaryCard("المبالغ المتبقية", money(total-paid))
        SummaryCard("عدد الحجوزات", bookings.size.toString())
    }
}

@Composable
private fun SettingsScreen() {
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("الإعدادات", color=Navy, fontWeight=FontWeight.Bold, fontSize=20.sp)
        listOf("بيانات المحل", "أنواع القطع والمقاسات", "النسخ الاحتياطي والاستعادة", "تصدير Excel", "المظهر والألوان", "حول التطبيق").forEach {
            Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
                Text(it, modifier=Modifier.fillMaxWidth().clickable { }.padding(16.dp), color=Navy)
            }
        }
        Text("هذه عناصر المرحلة التأسيسية، وسيتم ربط إعداداتها في مراحل التطوير التالية.", color=Color.Gray, fontSize=12.sp)
    }
}

@Composable
private fun SummaryCard(label: String, value: String) {
    Card(colors=CardDefaults.cardColors(containerColor=Color.White)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement=Arrangement.SpaceBetween) {
            Text(label, color=Color.Gray)
            Text(value, color=Navy, fontWeight=FontWeight.Bold)
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(22.dp), contentAlignment=Alignment.Center) { Text(text, color=Color.Gray) }
}

private fun money(value: Int): String = "%,d".format(Locale.US, value)
