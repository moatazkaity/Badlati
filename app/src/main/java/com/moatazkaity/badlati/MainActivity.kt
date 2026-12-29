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

data class Booking(val name: String, val phone: String, val pickup: LocalDate, val due: LocalDate, val amount: Int, val paid: Int)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BadlatiApp() }
    }
}

@Composable
fun BadlatiApp() {
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selected by remember { mutableStateOf(LocalDate.now()) }
    var showAdd by remember { mutableStateOf(false) }
    var bookings by remember { mutableStateOf(listOf<Booking>()) }
    val fmt = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ar"))

    MaterialTheme(colorScheme = lightColorScheme(primary = Navy, secondary = Gold, background = Cream)) {
        Scaffold(containerColor = Cream, floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }, containerColor = Gold, contentColor = Navy) { Text("+", fontSize = 26.sp) }
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(18.dp)) {
                Text("بدلتي", color = Navy, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("إدارة حجوزات تأجير البدلات", color = Color.Gray, fontSize = 14.sp)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("‹", fontSize = 30.sp, color = Navy, modifier = Modifier.clickable { month = month.minusMonths(1) })
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("ar"))), color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("›", fontSize = 30.sp, color = Navy, modifier = Modifier.clickable { month = month.plusMonths(1) })
                }
                Spacer(Modifier.height(10.dp))
                val first = month.atDay(1)
                val offset = (first.dayOfWeek.value % 7)
                val cells = (0 until offset).map { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
                val weeks = cells.chunked(7).map { it + List(7 - it.size) { null } }
                weeks.forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        week.forEach { day ->
                            val hasBooking = day != null && bookings.any { !day.isBefore(it.pickup) && !day.isAfter(it.due) }
                            Box(Modifier.weight(1f).padding(vertical = 3.dp).background(
                                when { day == null -> Color.Transparent; day == selected -> Navy; hasBooking -> Gold.copy(alpha=.35f); else -> Color.White },
                                RoundedCornerShape(10.dp)
                            ).clickable(enabled = day != null) { selected = day!! }.padding(vertical = 11.dp), contentAlignment = Alignment.Center) {
                                if (day != null) Text(day.dayOfMonth.toString(), color = if(day == selected) Color.White else Navy, fontWeight = if(hasBooking) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("حجوزات ${selected.format(fmt)}", color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(8.dp))
                val daily = bookings.filter { !selected.isBefore(it.pickup) && !selected.isAfter(it.due) }
                if (daily.isEmpty()) Text("لا توجد حجوزات في هذا اليوم", color = Color.Gray, modifier = Modifier.padding(top=12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(daily) { b ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                Text(b.name, color = Navy, fontWeight = FontWeight.Bold)
                                Text("استلام: ${b.pickup}  •  إرجاع: ${b.due}", color = Color.Gray, fontSize = 12.sp)
                                Text("القيمة: ${b.amount}  •  المدفوع: ${b.paid}  •  المتبقي: ${b.amount-b.paid}", color = Navy)
                            }
                        }
                    }
                }
            }
        }
        if (showAdd) AddBookingDialog(onDismiss = { showAdd = false }, onSave = { bookings = bookings + it; showAdd = false })
    }
}

@Composable
fun AddBookingDialog(onDismiss: () -> Unit, onSave: (Booking) -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var paid by remember { mutableStateOf("0") }
    var pickup by remember { mutableStateOf(LocalDate.now()) }
    var due by remember { mutableStateOf(LocalDate.now().plusDays(1)) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("حجز جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("اسم الزبون") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("رقم الهاتف") }, singleLine = true)
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit) }, label = { Text("قيمة التأجير") }, singleLine = true)
                OutlinedTextField(paid, { paid = it.filter(Char::isDigit) }, label = { Text("العربون / المدفوع") }, singleLine = true)
                Text("الاستلام: $pickup  |  الإرجاع: $due", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { pickup = pickup.plusDays(1); if (due.isBefore(pickup)) due = pickup }) { Text("تقديم الاستلام") }
                    TextButton(onClick = { due = due.plusDays(1) }) { Text("تأخير الإرجاع") }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && amount.isNotBlank(), onClick = {
            onSave(Booking(name, phone, pickup, due, amount.toIntOrNull() ?: 0, paid.toIntOrNull() ?: 0))
        }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } })
}
