package com.mmpi1.kepribadian.data

import android.content.Context
import com.mmpi1.kepribadian.engine.MmpiData
import com.mmpi1.kepribadian.engine.Sex
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Biodata(
    val name: String,
    val age: Int,
    val education: String,
    val sex: Sex
)

/**
 * Satu sesi tes. Dipakai sebagai draft (belum selesai) dan juga sebagai riwayat (sudah selesai).
 * Semua data disimpan di penyimpanan internal aplikasi; tidak ada koneksi jaringan.
 */
data class TestSession(
    val id: Long,
    val biodata: Biodata,
    /** Panjang 566: 'Y' = ya, 'T' = tidak, '-' = tidak dijawab. */
    val answers: String,
    val createdAt: Long
)

class Storage(context: Context) {

    private val draftFile = File(context.filesDir, "draft.json")
    private val historyFile = File(context.filesDir, "history.json")

    fun loadDraft(): TestSession? = try {
        if (draftFile.exists()) fromJson(JSONObject(draftFile.readText())) else null
    } catch (e: Exception) {
        null
    }

    fun saveDraft(session: TestSession) {
        try {
            draftFile.writeText(toJson(session).toString())
        } catch (e: Exception) {
            // Penyimpanan gagal: aplikasi tetap berjalan, jawaban hanya ada di memori.
        }
    }

    fun clearDraft() {
        try {
            draftFile.delete()
        } catch (e: Exception) {
            // abaikan
        }
    }

    /** Riwayat tes selesai, terbaru di atas. */
    fun history(): List<TestSession> = readHistory().sortedByDescending { it.createdAt }

    fun find(id: Long): TestSession? = readHistory().firstOrNull { it.id == id }

    fun saveToHistory(session: TestSession) {
        writeHistory(readHistory().filter { it.id != session.id } + session)
    }

    fun delete(id: Long) {
        writeHistory(readHistory().filter { it.id != id })
    }

    private fun readHistory(): List<TestSession> = try {
        if (!historyFile.exists()) {
            emptyList()
        } else {
            val arr = JSONArray(historyFile.readText())
            (0 until arr.length()).mapNotNull { i ->
                try {
                    fromJson(arr.getJSONObject(i))
                } catch (e: Exception) {
                    null
                }
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun writeHistory(list: List<TestSession>) {
        try {
            val arr = JSONArray()
            list.forEach { arr.put(toJson(it)) }
            historyFile.writeText(arr.toString())
        } catch (e: Exception) {
            // best effort
        }
    }

    private fun toJson(s: TestSession): JSONObject = JSONObject()
        .put("id", s.id)
        .put("name", s.biodata.name)
        .put("age", s.biodata.age)
        .put("education", s.biodata.education)
        .put("sex", s.biodata.sex.name)
        .put("answers", s.answers)
        .put("createdAt", s.createdAt)

    private fun fromJson(o: JSONObject): TestSession {
        val answers = o.getString("answers")
        require(answers.length == MmpiData.ITEM_COUNT) { "jawaban rusak" }
        return TestSession(
            id = o.getLong("id"),
            biodata = Biodata(
                name = o.getString("name"),
                age = o.getInt("age"),
                education = o.optString("education", ""),
                sex = Sex.valueOf(o.getString("sex"))
            ),
            answers = answers,
            createdAt = o.getLong("createdAt")
        )
    }
}
