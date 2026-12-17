package com.example.caritakip

import android.app.Activity
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Date
import android.app.AlertDialog
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.NumberFormat
import java.util.Locale

data class Customer(val id: Long, val name: String, val phone: String, val total: Double, val paid: Double) {
    val balance: Double get() = total - paid
}

class DbHelper(context: android.content.Context) : SQLiteOpenHelper(context, "cari_takip.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT DEFAULT '')")
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT, customer_id INTEGER NOT NULL, kind TEXT NOT NULL, description TEXT, quantity REAL DEFAULT 0, unit_price REAL DEFAULT 0, amount REAL NOT NULL, created_at TEXT DEFAULT CURRENT_TIMESTAMP)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun customers(): List<Customer> {
        val out = mutableListOf<Customer>()
        val c = readableDatabase.rawQuery("""
            SELECT c.id,c.name,c.phone,
            COALESCE(SUM(CASE WHEN e.kind='SALE' THEN e.amount ELSE 0 END),0),
            COALESCE(SUM(CASE WHEN e.kind='PAYMENT' THEN e.amount ELSE 0 END),0)
            FROM customers c LEFT JOIN entries e ON e.customer_id=c.id
            GROUP BY c.id ORDER BY c.name COLLATE NOCASE
        """.trimIndent(), null)
        c.use { while (it.moveToNext()) out.add(Customer(it.getLong(0),it.getString(1),it.getString(2),it.getDouble(3),it.getDouble(4))) }
        return out
    }
    fun addCustomer(name: String, phone: String) {
        val v = android.content.ContentValues().apply { put("name",name); put("phone",phone) }
        writableDatabase.insert("customers",null,v)
    }
    fun addEntry(customerId: Long, kind: String, desc: String, qty: Double, price: Double, amount: Double) {
        val v = android.content.ContentValues().apply {
            put("customer_id",customerId); put("kind",kind); put("description",desc)
            put("quantity",qty); put("unit_price",price); put("amount",amount)
            put("created_at", SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr","TR")).format(Date()))
        }
        writableDatabase.insert("entries",null,v)
    }
    fun history(id: Long): List<String> {
        val out = mutableListOf<String>()
        val c = readableDatabase.rawQuery("SELECT kind,description,quantity,unit_price,amount,created_at FROM entries WHERE customer_id=? ORDER BY id DESC", arrayOf(id.toString()))
        c.use {
            while (it.moveToNext()) {
                val kind = if (it.getString(0)=="SALE") "Satış" else "Ödeme"
                val desc = it.getString(1) ?: ""
                val qty = it.getDouble(2)
                val price = it.getDouble(3)
                val amount = money(it.getDouble(4))
                val date = it.getString(5) ?: ""
                val extra = if (it.getString(0)=="SALE") " • $qty adet × ${money(price)}" else ""
                out.add("$date\n$kind: $desc$extra\nTutar: $amount")
            }
        }
        return out
    }
}

private fun money(v: Double): String =
    NumberFormat.getCurrencyInstance(Locale("tr","TR")).format(v)

private class SimpleWatcher(val changed: () -> Unit) : android.text.TextWatcher {
    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { changed() }
    override fun afterTextChanged(s: android.text.Editable?) {}
}

class MainActivity : Activity() {
    private lateinit var db: DbHelper
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DbHelper(this)
        render()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(value: String, size: Float = 16f, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(0xFF172B3A.toInt())
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(dp(4),dp(5),dp(4),dp(5))
        }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { action() }
    }

    private fun render() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16),dp(18),dp(16),dp(12))
            setBackgroundColor(0xFFF4F7FA.toInt())
        }
        val title = text("Cari Takip", 25f, true)
        root.addView(title)
        root.addView(text("Müşteri hesapları • İnternetsiz kullanım", 13f))
        root.addView(button("+ Yeni müşteri") { addCustomerDialog() })
        val customers = db.customers()
        val totalBalance = customers.sumOf { it.balance }
        val totalPaid = customers.sumOf { it.paid }
        root.addView(text("Toplam müşteri: ${customers.size}    Tahsilat: ${money(totalPaid)}",14f,true))
        root.addView(text("Toplam kalan alacak: ${money(totalBalance)}",18f,true))
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (customers.isEmpty()) {
            list.addView(text("Henüz müşteri yok. “Yeni müşteri” ile ilk kaydı oluştur.",15f))
        } else {
            customers.forEach { customer ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12),dp(9),dp(12),dp(9))
                    setBackgroundColor(0xFFFFFFFF.toInt())
                }
                card.addView(text(customer.name,18f,true))
                if (customer.phone.isNotBlank()) card.addView(text(customer.phone,13f))
                card.addView(text("Satış: ${money(customer.total)}   Ödenen: ${money(customer.paid)}",13f))
                card.addView(text("Kalan bakiye: ${money(customer.balance)}",16f,true))
                card.addView(button("Hesabı aç / işlem ekle") { customerDialog(customer) })
                card.addView(button("WhatsApp ile hesap paylaş") { shareCustomer(customer) })
                val params = LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(10) }
                list.addView(card,params)
            }
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
    }

    private fun field(hint: String): EditText = EditText(this).apply {
        this.hint = hint
        setSingleLine(true)
    }

    private fun addCustomerDialog() {
        val name = field("Müşteri adı (zorunlu)")
        val phone = field("Telefon (isteğe bağlı)")
        val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),0,dp(20),0); addView(name); addView(phone) }
        AlertDialog.Builder(this).setTitle("Yeni müşteri").setView(box)
            .setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet") { _,_ ->
                if (name.text.toString().trim().isNotEmpty()) {
                    db.addCustomer(name.text.toString().trim(),phone.text.toString().trim()); render()
                } else Toast.makeText(this,"Müşteri adı gerekli",Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun customerDialog(c: Customer) {
        // Android AlertDialog'da setMessage() ve setItems() birlikte kullanıldığında
        // işlem listesi görünmeyebiliyor. Özeti ve seçenekleri tek özel görünümde göster.
        lateinit var dialog: AlertDialog
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(8))
            addView(text("Toplam satış: ${money(c.total)}", 16f, true))
            addView(text("Ödenen: ${money(c.paid)}", 15f))
            addView(text("Kalan bakiye: ${money(c.balance)}", 17f, true))
            addView(button("+ Satış / borç ekle") { dialog.dismiss(); saleDialog(c) })
            addView(button("Ödeme al") { dialog.dismiss(); paymentDialog(c) })
            addView(button("Hesap hareketlerini gör") { dialog.dismiss(); historyDialog(c) })
            addView(button("WhatsApp ile hesap paylaş") { dialog.dismiss(); shareCustomer(c) })
        }
        dialog = AlertDialog.Builder(this)
            .setTitle(c.name)
            .setView(box)
            .setNegativeButton("Kapat", null)
            .create()
        dialog.show()
    }

    private fun saleDialog(c: Customer) {
        val desc = field("Ürün / hizmet açıklaması")
        val qty = field("Adet")
        qty.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        val price = field("Birim fiyat (TL)")
        price.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        val paid = field("Bu satışta alınan ödeme (TL)")
        paid.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL

        val totalPreview = text("Toplam satış: 0,00 ₺", 15f, true)
        val remainingPreview = text("Kalan: 0,00 ₺", 15f, true)
        fun updatePreview() {
            val q = qty.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
            val p = price.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
            val a = paid.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
            totalPreview.text = "Toplam satış: ${money(q*p)}"
            remainingPreview.text = "Bu satıştan kalan: ${money((q*p-a).coerceAtLeast(0.0))}"
        }
        qty.addTextChangedListener(SimpleWatcher { updatePreview() })
        price.addTextChangedListener(SimpleWatcher { updatePreview() })
        paid.addTextChangedListener(SimpleWatcher { updatePreview() })

        val box = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),0,dp(20),0)
            addView(text("Tarih: ${SimpleDateFormat("dd.MM.yyyy", Locale("tr","TR")).format(Date())}",14f,true))
            addView(desc); addView(qty); addView(price); addView(totalPreview); addView(paid); addView(remainingPreview)
        }
        AlertDialog.Builder(this).setTitle("Yeni satış formu").setView(box)
            .setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet") { _,_ ->
                val q = qty.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
                val p = price.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
                val a = paid.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
                val total = q*p
                if (q > 0 && p >= 0 && a >= 0 && a <= total) {
                    db.addEntry(c.id,"SALE",desc.text.toString(),q,p,total)
                    if (a > 0) db.addEntry(c.id,"PAYMENT","Satış sırasında alınan ödeme",0.0,0.0,a)
                    render()
                } else {
                    Toast.makeText(this,"Adet, birim fiyat ve alınan tutarı kontrol et. Alınan tutar toplam satışı aşamaz.",Toast.LENGTH_LONG).show()
                }
            }.show()
    }

    private fun paymentDialog(c: Customer) {
        val amount = field("Ödeme tutarı (TL)")
        amount.inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        val desc = field("Açıklama (isteğe bağlı)")
        val box = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(20),0,dp(20),0); addView(amount); addView(desc) }
        AlertDialog.Builder(this).setTitle("Ödeme al").setView(box)
            .setNegativeButton("Vazgeç",null)
            .setPositiveButton("Kaydet") { _,_ ->
                val a = amount.text.toString().replace(",",".").toDoubleOrNull() ?: 0.0
                if (a > 0) { db.addEntry(c.id,"PAYMENT",desc.text.toString(),0.0,0.0,a); render() }
                else Toast.makeText(this,"Geçerli bir tutar gir",Toast.LENGTH_SHORT).show()
            }.show()
    }


    private fun shareCustomer(c: Customer) {
        val history = db.history(c.id)
        val today = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr","TR")).format(Date())
        val report = buildString {
            append("CARİ HESAP EKSTRESİ\n")
            append("Tarih: $today\n")
            append("Müşteri: ${c.name}\n")
            if (c.phone.isNotBlank()) append("Telefon: ${c.phone}\n")
            append("----------------------\n")
            append("Toplam satış/borç: ${money(c.total)}\n")
            append("Toplam ödenen: ${money(c.paid)}\n")
            append("KALAN BAKİYE: ${money(c.balance)}\n")
            append("----------------------\n")
            append("HAREKETLER\n")
            if (history.isEmpty()) append("Henüz işlem kaydı yok.\n")
            else history.forEach { append(it).append("\n\n") }
        }

        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        try {
            startActivity(whatsappIntent)
        } catch (_: Exception) {
            val genericShare = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, report)
            }
            startActivity(Intent.createChooser(genericShare, "Hesap ekstresini paylaş"))
        }
    }

    private fun historyDialog(c: Customer) {
        val items = db.history(c.id)
        val msg = if (items.isEmpty()) "Henüz hareket yok." else items.joinToString("\n\n")
        AlertDialog.Builder(this).setTitle("${c.name} - Hareketler").setMessage(msg)
            .setPositiveButton("Kapat",null).show()
    }
}
