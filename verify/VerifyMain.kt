import com.mmpi1.kepribadian.engine.*
import java.io.File

// Harness uji: baca kasus "M|F <566 karakter Y/T/->" lalu cetak skor per kasus (JSON per baris).
fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

fun main(args: Array<String>) {
    val cases = File(args[0]).readLines().filter { it.isNotBlank() }
    val out = StringBuilder()
    for (line in cases) {
        val parts = line.trim().split(" ")
        val sex = if (parts[0] == "M") Sex.MALE else Sex.FEMALE
        val res = Mmpi1Engine.score(Mmpi1Engine.decode(parts[1]), sex)
        out.append("{\"scores\":[")
        out.append(res.scores.joinToString(",") { s ->
            "{\"code\":${q(s.scale.code)},\"raw\":${s.raw},\"t\":${s.t},\"interp\":${q(s.interpretation)}}"
        })
        out.append("]}\n")
    }
    File(args[1]).writeText(out.toString())
    println("cases=" + cases.size)
}
