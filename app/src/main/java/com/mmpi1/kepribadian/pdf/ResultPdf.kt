package com.mmpi1.kepribadian.pdf

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import com.mmpi1.kepribadian.R
import com.mmpi1.kepribadian.data.TestSession
import com.mmpi1.kepribadian.engine.Mmpi1Result
import com.mmpi1.kepribadian.engine.MmpiData
import com.mmpi1.kepribadian.engine.Scale
import com.mmpi1.kepribadian.engine.Sex
import com.mmpi1.kepribadian.ui.DISCLAIMER_TEXT
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PAGE_W = 595   // A4 dalam poin
private const val PAGE_H = 842
private const val MARGIN = 40f
private const val CONTENT_W = 515

/** Penulis sederhana: mengatur posisi vertikal dan pindah halaman otomatis. */
private class PdfWriter(private val doc: PdfDocument) {
    private var pageNo = 0
    private var page: PdfDocument.Page = newPage()
    var y = MARGIN

    val canvas: Canvas
        get() = page.canvas

    private fun newPage(): PdfDocument.Page {
        pageNo++
        return doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
    }

    fun ensure(height: Float) {
        if (y + height > PAGE_H - MARGIN) {
            doc.finishPage(page)
            page = newPage()
            y = MARGIN
        }
    }

    fun text(s: String, paint: TextPaint, gap: Float = 4f) {
        val layout = StaticLayout.Builder.obtain(s, 0, s.length, paint, CONTENT_W).build()
        ensure(layout.height.toFloat())
        canvas.save()
        canvas.translate(MARGIN, y)
        layout.draw(canvas)
        canvas.restore()
        y += layout.height + gap
    }

    fun space(height: Float) {
        y += height
    }

    fun finish() {
        doc.finishPage(page)
    }
}

private fun paint(size: Float, bold: Boolean = false, mono: Boolean = false): TextPaint =
    TextPaint().apply {
        isAntiAlias = true
        textSize = size
        color = Color.BLACK
        typeface = when {
            mono -> Typeface.MONOSPACE
            bold -> Typeface.DEFAULT_BOLD
            else -> Typeface.DEFAULT
        }
    }

/**
 * Membuat PDF laporan hasil tes dan menyimpannya ke folder Download.
 * Seluruh proses berjalan offline (memakai PdfDocument bawaan Android).
 * Mengembalikan lokasi berkas untuk ditampilkan ke pengguna.
 */
fun exportResultPdf(context: Context, record: TestSession, result: Mmpi1Result): String {
    val doc = PdfDocument()
    val w = PdfWriter(doc)

    // Logo di kepala laporan
    val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_mmpi)
    val small = Bitmap.createScaledBitmap(logo, 80, 80, true)
    w.canvas.drawBitmap(small, MARGIN, w.y, null)
    w.space(88f)

    w.text("Laporan Tes MMPI-1 Kepribadian", paint(18f, bold = true), gap = 8f)

    val dateText = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(record.createdAt))
    listOf(
        "Nama: ${record.biodata.name}",
        "Usia: ${record.biodata.age} tahun",
        "Jenis kelamin: ${if (record.biodata.sex == Sex.MALE) "Laki-laki" else "Perempuan"}",
        "Pendidikan: ${record.biodata.education.ifBlank { "-" }}",
        "Tanggal tes: $dateText",
        "Butir tidak dijawab: ${result.unanswered} dari ${MmpiData.ITEM_COUNT}"
    ).forEach { w.text(it, paint(11f)) }

    fun table(title: String, scales: List<Scale>) {
        w.space(10f)
        w.text(title, paint(13f, bold = true))
        w.text("Skala".padEnd(30) + "RS".padStart(6) + "T".padStart(6), paint(10f, mono = true))
        scales.forEach { s ->
            val sc = result.of(s)
            val flag = if (sc.t >= 70) " *" else ""
            w.text(
                s.label.padEnd(30) + sc.raw.toString().padStart(6) + sc.t.toString().padStart(6) + flag,
                paint(10f, mono = true)
            )
        }
    }
    table("Skala Validitas", Scale.validity)
    table("Profil Klinis (T-skor)", Scale.clinical)
    w.text("* T 70 atau lebih (batas klinis)", paint(9f))

    w.space(10f)
    w.text("Interpretasi", paint(13f, bold = true))
    (Scale.validity + Scale.clinical).forEach { s ->
        val sc = result.of(s)
        w.text("${s.label}, T ${sc.t}", paint(11f, bold = true), gap = 2f)
        w.text(sc.interpretation.ifBlank { "-" }, paint(10f))
    }

    w.space(10f)
    w.text(DISCLAIMER_TEXT, paint(9f))
    w.finish()

    val bytes = ByteArrayOutputStream().also { doc.writeTo(it) }.toByteArray()
    doc.close()

    val safeName = record.biodata.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifEmpty { "klien" }
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(Date(record.createdAt))
    return saveToDownloads(context, "MMPI1_${safeName}_$stamp.pdf", bytes)
}

private fun saveToDownloads(context: Context, name: String, bytes: ByteArray): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("Gagal membuat berkas di Download")
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Gagal menulis berkas")
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        return "Download/$name"
    }
    // Android 7–9: simpan di folder Download khusus aplikasi (tanpa izin penyimpanan tambahan).
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    val file = File(dir, name)
    file.writeBytes(bytes)
    return file.absolutePath
}
