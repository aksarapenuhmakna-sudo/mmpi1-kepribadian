package com.mmpi1.kepribadian.engine

/**
 * Mesin skoring MMPI-1 (566 butir).
 *
 * Logika sengaja meniru 1:1 sheet "Hasil" dan "Norma" pada file
 * 79318fe2-11Software_Skoring_MMPI.xlsx:
 *  - RS (raw score) tiap skala = jumlah butir kunci yang cocok (YA di kunci "+", TIDAK di kunci "-").
 *  - Koreksi K ditambahkan ke Hs (0.5K), Pd (0.4K), Ma (0.2K) lewat tabel, dan penuh ke Pt dan Sc (1K).
 *  - Mf memakai kunci 5L untuk laki-laki dan 5P untuk perempuan.
 *  - T-skor diambil dari tabel norma dengan VLOOKUP "approximate" (baris terakhir dengan RS <= nilai).
 */

enum class Answer { YES, NO, NONE }

enum class Sex { MALE, FEMALE }

/** Satu kondisi interpretasi: berlaku jika T (op) threshold. op = ">" atau "<". */
internal class Cond(val op: String, val threshold: Int, val text: String)

internal class InterpRule(val conds: List<Cond>, val default: String)

/** normColumn = indeks kolom pada tabel norma (0 = RS). */
enum class Scale(val code: String, val label: String, val normColumn: Int) {
    QP("?/P", "? (Tidak Dijawab)", 1),
    L("L", "L (Kebohongan)", 2),
    F("F", "F (Validitas)", 3),
    K("K", "K (Defensif)", 4),
    HS("Hs", "Hs (Hipokondriasis)", 5),
    D("D", "D (Depresi)", 6),
    HY("Hy", "Hy (Histeria)", 7),
    PD("Pd", "Pd (Psikopat)", 8),
    MF("Mf", "Mf (Maskulinitas-Feminitas)", 9),
    PA("Pa", "Pa (Paranoia)", 10),
    PT("Pt", "Pt (Psikastenia)", 11),
    SC("Sc", "Sc (Skizofrenia)", 12),
    MA("Ma", "Ma (Hipomania)", 13),
    SI("Si", "Si (Introversi Sosial)", 14);

    /** Skala validitas (tampil di bagian validitas hasil). */
    val isValidity: Boolean
        get() = this == QP || this == L || this == F || this == K

    companion object {
        val validity: List<Scale> = listOf(QP, L, F, K)
        val clinical: List<Scale> = listOf(HS, D, HY, PD, MF, PA, PT, SC, MA, SI)
    }
}

data class ScaleScore(
    val scale: Scale,
    /** RS setelah koreksi K (nilai yang dipakai untuk T-skor). */
    val raw: Int,
    val t: Int,
    val interpretation: String
)

data class Mmpi1Result(
    val sex: Sex,
    val unanswered: Int,
    val scores: List<ScaleScore>
) {
    fun of(scale: Scale): ScaleScore = scores.first { it.scale == scale }
    val validityValid: Boolean get() = unanswered <= MmpiData.QP_INVALID_THRESHOLD
}

object Mmpi1Engine {

    private val normMale: Array<IntArray> by lazy { parseTable(MmpiData.NORM_MALE) }
    private val normFemale: Array<IntArray> by lazy { parseTable(MmpiData.NORM_FEMALE) }
    private val kTable: Array<IntArray> by lazy { parseTable(MmpiData.K_CORRECTION) }

    private fun parseTable(s: String): Array<IntArray> =
        s.split(';').map { line -> line.split(',').map { it.trim().toInt() }.toIntArray() }.toTypedArray()

    /** Setara VLOOKUP(key; tabel; ...; TRUE) pada tabel yang kolom pertamanya naik. */
    private fun approxRow(table: Array<IntArray>, key: Int): IntArray {
        var idx = 0
        for (i in table.indices) {
            if (table[i][0] <= key) idx = i else break
        }
        return table[idx]
    }

    /** Sel kosong pada tabel norma dibaca sebagai 0, seperti Excel. */
    private fun lookupT(table: Array<IntArray>, raw: Int, column: Int): Int {
        val v = approxRow(table, raw)[column]
        return if (v < 0) 0 else v
    }

    private fun countKeys(answers: List<Answer>, code: String): Int {
        var n = 0
        for (item in MmpiData.yesKeys.getValue(code)) if (answers[item - 1] == Answer.YES) n++
        for (item in MmpiData.noKeys.getValue(code)) if (answers[item - 1] == Answer.NO) n++
        return n
    }

    fun score(answers: List<Answer>, sex: Sex): Mmpi1Result {
        require(answers.size == MmpiData.ITEM_COUNT) { "Jumlah jawaban harus ${MmpiData.ITEM_COUNT}" }

        val unanswered = answers.count { it == Answer.NONE }
        val k = countKeys(answers, "K")
        val kRow = approxRow(kTable, k) // [K, Hs, Pd, Ma]

        val raw = HashMap<Scale, Int>()
        raw[Scale.QP] = unanswered
        raw[Scale.L] = countKeys(answers, "L")
        raw[Scale.F] = countKeys(answers, "F")
        raw[Scale.K] = k
        raw[Scale.HS] = countKeys(answers, "Hs") + kRow[1]
        raw[Scale.D] = countKeys(answers, "D")
        raw[Scale.HY] = countKeys(answers, "Hy")
        raw[Scale.PD] = countKeys(answers, "Pd") + kRow[2]
        raw[Scale.MF] = countKeys(answers, if (sex == Sex.MALE) "MF_M" else "MF_F")
        raw[Scale.PA] = countKeys(answers, "Pa")
        raw[Scale.PT] = countKeys(answers, "Pt") + k
        raw[Scale.SC] = countKeys(answers, "Sc") + k
        raw[Scale.MA] = countKeys(answers, "Ma") + kRow[3]
        raw[Scale.SI] = countKeys(answers, "Si")

        val table = if (sex == Sex.MALE) normMale else normFemale
        val scores = Scale.values().map { s ->
            val r = raw.getValue(s)
            val t = lookupT(table, r, s.normColumn)
            ScaleScore(s, r, t, interpret(s, t, unanswered))
        }
        return Mmpi1Result(sex, unanswered, scores)
    }

    private fun interpret(s: Scale, t: Int, unanswered: Int): String {
        if (s == Scale.QP) {
            return if (unanswered > MmpiData.QP_INVALID_THRESHOLD) MmpiData.QP_INVALID_TEXT else MmpiData.QP_VALID_TEXT
        }
        val rule = MmpiData.interpretation[s.code] ?: return ""
        for (c in rule.conds) {
            val hit = if (c.op == ">") t > c.threshold else t < c.threshold
            if (hit) return c.text
        }
        return rule.default
    }

    /** Ubah teks jawaban tersimpan ('Y' = ya, 'T' = tidak, '-' = kosong) menjadi daftar Answer. */
    fun decode(s: String): List<Answer> = s.map {
        when (it) {
            'Y' -> Answer.YES
            'T' -> Answer.NO
            else -> Answer.NONE
        }
    }

    fun encode(answers: List<Answer>): String = answers.map {
        when (it) {
            Answer.YES -> 'Y'
            Answer.NO -> 'T'
            Answer.NONE -> '-'
        }
    }.joinToString("")
}
