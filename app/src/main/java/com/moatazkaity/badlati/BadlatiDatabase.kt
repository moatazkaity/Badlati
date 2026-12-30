package com.moatazkaity.badlati

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

internal data class SavedAppState(
    val bookings: List<Booking>,
    val types: List<String>,
    val colors: List<String>,
    val sizes: List<String>,
    val nextId: Long
)

internal class BadlatiDatabase(context: Context) :
    SQLiteOpenHelper(context, "badlati.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE app_state (id INTEGER PRIMARY KEY CHECK(id=1), payload TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun load(): SavedAppState {
        val defaults = SavedAppState(
            emptyList(),
            listOf("جاكيت", "صدرية", "شميز", "بنطلون", "جزمة"),
            listOf("أسود", "كحلي", "رمادي", "أبيض", "بني", "بيج", "زيتي", "خمري", "أزرق"),
            listOf("XS", "S", "M", "L", "XL", "XXL", "XXXL", "36", "38", "40", "42", "44", "46", "48", "50", "52", "54", "56", "58", "60", "مقاس موحد"),
            1L
        )
        val payload = readableDatabase.rawQuery(
            "SELECT payload FROM app_state WHERE id=1", null
        ).use { if (it.moveToFirst()) it.getString(0) else return defaults }

        return try {
            val root = JSONObject(payload)
            val rows = root.optJSONArray("bookings") ?: JSONArray()
            val bookings = buildList {
                for (i in 0 until rows.length()) {
                    val item = rows.getJSONObject(i)
                    val parts = item.optJSONArray("pieces") ?: JSONArray()
                    val pieces = buildList {
                        for (j in 0 until parts.length()) {
                            val p = parts.getJSONObject(j)
                            add(GarmentPiece(p.getString("type"), p.getString("color"), p.getString("size")))
                        }
                    }
                    add(Booking(
                        item.getLong("id"), item.getString("name"), item.optString("phone"),
                        LocalDate.parse(item.getString("pickup")),
                        LocalDate.parse(item.getString("due")),
                        item.getInt("amount"), item.getInt("paid"), pieces,
                        item.optString("status", "محجوز"),
                        item.optString("returnedAt").takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) },
                        item.optJSONArray("payments").toIntList()
                    ))
                }
            }
            SavedAppState(
                bookings,
                root.optJSONArray("types").toListOr(defaults.types),
                root.optJSONArray("colors").toListOr(defaults.colors),
                root.optJSONArray("sizes").toListOr(defaults.sizes),
                root.optLong("nextId", (bookings.maxOfOrNull { it.id } ?: 0L) + 1L)
            )
        } catch (_: Exception) { defaults }
    }

    fun exportJson(): String {
        val root = readableDatabase.rawQuery("SELECT payload FROM app_state WHERE id=1", null).use {
            if (it.moveToFirst()) it.getString(0) else JSONObject().put("bookings", JSONArray()).toString()
        }
        return JSONObject().put("format", "badlati-backup").put("schema", 2)
            .put("createdAt", java.time.Instant.now().toString()).put("data", JSONObject(root)).toString()
    }

    fun parseJson(json: String): SavedAppState {
        val root = JSONObject(json)
        val data = if (root.has("data")) root.getJSONObject("data") else root
        return parsePayload(data.toString())
    }

    private fun parsePayload(payload: String): SavedAppState {
        val root = JSONObject(payload)
        val defaults = loadDefaults()
        val rows = root.optJSONArray("bookings") ?: JSONArray()
        val bookings = buildList {
            for (i in 0 until rows.length()) {
                val item = rows.getJSONObject(i); val parts = item.optJSONArray("pieces") ?: JSONArray()
                val pieces = buildList { for (j in 0 until parts.length()) { val p=parts.getJSONObject(j); add(GarmentPiece(p.getString("type"),p.getString("color"),p.getString("size"))) } }
                add(Booking(item.getLong("id"),item.getString("name"),item.optString("phone"),LocalDate.parse(item.getString("pickup")),LocalDate.parse(item.getString("due")),item.getInt("amount"),item.getInt("paid"),pieces,item.optString("status","محجوز"),item.optString("returnedAt").takeIf{it.isNotBlank()}?.let{LocalDate.parse(it)},item.optJSONArray("payments").toIntList()))
            }
        }
        return SavedAppState(bookings,root.optJSONArray("types").toListOr(defaults.types),root.optJSONArray("colors").toListOr(defaults.colors),root.optJSONArray("sizes").toListOr(defaults.sizes),root.optLong("nextId",(bookings.maxOfOrNull{it.id}?:0L)+1))
    }

    private fun loadDefaults() = SavedAppState(emptyList(), listOf("جاكيت","صدرية","شميز","بنطلون","جزمة"), listOf("أسود","كحلي","رمادي","أبيض","بني","بيج","زيتي","خمري","أزرق"), listOf("XS","S","M","L","XL","XXL","XXXL","36","38","40","42","44","46","48","50","52","54","56","58","60","مقاس موحد"),1L)

    fun save(state: SavedAppState) {
        val root = JSONObject()
            .put("nextId", state.nextId)
            .put("types", JSONArray(state.types))
            .put("colors", JSONArray(state.colors))
            .put("sizes", JSONArray(state.sizes))

        val rows = JSONArray()
        state.bookings.forEach { b ->
            val pieces = JSONArray()
            b.pieces.forEach { p ->
                pieces.put(JSONObject().put("type", p.type).put("color", p.color).put("size", p.size))
            }
            rows.put(JSONObject()
                .put("id", b.id).put("name", b.name).put("phone", b.phone)
                .put("pickup", b.pickup.toString()).put("due", b.due.toString())
                .put("amount", b.amount).put("paid", b.paid).put("pieces", pieces)
                .put("status", b.status).put("returnedAt", b.returnedAt?.toString() ?: "")
                .put("payments", JSONArray(b.payments)))
        }
        root.put("bookings", rows)

        val values = ContentValues().apply {
            put("id", 1)
            put("payload", root.toString())
        }
        writableDatabase.insertWithOnConflict(
            "app_state", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
    }
}

private fun JSONArray?.toListOr(fallback: List<String>): List<String> {
    if (this == null) return fallback
    return buildList {
        for (i in 0 until length()) add(optString(i))
    }.ifEmpty { fallback }
}

private fun JSONArray?.toIntList(): List<Int> = if (this == null) emptyList() else buildList { for (i in 0 until length()) add(optInt(i)) }
