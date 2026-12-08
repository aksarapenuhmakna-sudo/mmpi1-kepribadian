@file:OptIn(ExperimentalMaterial3Api::class)

package com.mmpi1.kepribadian.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mmpi1.kepribadian.R
import com.mmpi1.kepribadian.data.Biodata
import com.mmpi1.kepribadian.data.Storage
import com.mmpi1.kepribadian.data.TestSession
import com.mmpi1.kepribadian.engine.Answer
import com.mmpi1.kepribadian.engine.Mmpi1Engine
import com.mmpi1.kepribadian.engine.Mmpi1Result
import com.mmpi1.kepribadian.engine.MmpiData
import com.mmpi1.kepribadian.engine.Scale
import com.mmpi1.kepribadian.engine.ScaleScore
import com.mmpi1.kepribadian.engine.Sex
import com.mmpi1.kepribadian.pdf.exportResultPdf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROUTE_HOME = "home"
private const val ROUTE_IDENTITY = "identity"
private const val ROUTE_TEST = "test"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_ABOUT = "about"
private const val ROUTE_RESULT = "result:"

const val DISCLAIMER_TEXT =
    "Hasil ini adalah alat bantu. Interpretasi wajib dilakukan oleh psikolog atau tenaga profesional yang berwenang."

@Composable
fun MmpiApp(storage: Storage) {
    var route by rememberSaveable { mutableStateOf(ROUTE_HOME) }
    var session by remember { mutableStateOf(storage.loadDraft()) }
    var confirmNewTest by remember { mutableStateOf(false) }

    fun go(to: String) {
        route = to
    }

    BackHandler(enabled = route != ROUTE_HOME) {
        go(
            when {
                route == ROUTE_TEST -> ROUTE_HOME
                route.startsWith(ROUTE_RESULT) -> ROUTE_HISTORY
                else -> ROUTE_HOME
            }
        )
    }

    val active = session
    when {
        route == ROUTE_TEST && active != null -> TestScreen(
            session = active,
            onAnswersChanged = { updated ->
                storage.saveDraft(updated)
                session = updated
            },
            onExit = { go(ROUTE_HOME) },
            onFinish = { finished ->
                storage.saveToHistory(finished)
                storage.clearDraft()
                session = null
                go(ROUTE_RESULT + finished.id)
            }
        )

        route.startsWith(ROUTE_RESULT) -> {
            val id = route.removePrefix(ROUTE_RESULT).toLongOrNull()
            val record = id?.let { storage.find(it) }
            if (record != null) {
                ResultScreen(
                    record = record,
                    onBack = { go(ROUTE_HISTORY) },
                    onDelete = {
                        storage.delete(record.id)
                        go(ROUTE_HISTORY)
                    }
                )
            } else {
                HistoryScreen(
                    storage = storage,
                    onOpen = { go(ROUTE_RESULT + it) },
                    onBack = { go(ROUTE_HOME) }
                )
            }
        }

        route == ROUTE_IDENTITY -> IdentityScreen(
            onBack = { go(ROUTE_HOME) },
            onStart = { biodata ->
                val now = System.currentTimeMillis()
                val fresh = TestSession(
                    id = now,
                    biodata = biodata,
                    answers = "-".repeat(MmpiData.ITEM_COUNT),
                    createdAt = now
                )
                storage.saveDraft(fresh)
                session = fresh
                go(ROUTE_TEST)
            }
        )

        route == ROUTE_HISTORY -> HistoryScreen(
            storage = storage,
            onOpen = { go(ROUTE_RESULT + it) },
            onBack = { go(ROUTE_HOME) }
        )

        route == ROUTE_ABOUT -> AboutScreen(onBack = { go(ROUTE_HOME) })

        else -> HomeScreen(
            hasDraft = active != null,
            onNewTest = {
                if (active != null) confirmNewTest = true else go(ROUTE_IDENTITY)
            },
            onContinue = { go(ROUTE_TEST) },
            onHistory = { go(ROUTE_HISTORY) },
            onAbout = { go(ROUTE_ABOUT) }
        )
    }

    if (confirmNewTest) {
        AlertDialog(
            onDismissRequest = { confirmNewTest = false },
            title = { Text("Mulai tes baru?") },
            text = { Text("Tes yang sedang berjalan akan dihapus dan belum tersimpan ke riwayat.") },
            confirmButton = {
                TextButton(onClick = {
                    storage.clearDraft()
                    session = null
                    confirmNewTest = false
                    go(ROUTE_IDENTITY)
                }) { Text("Ya, hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmNewTest = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun HomeScreen(
    hasDraft: Boolean,
    onNewTest: () -> Unit,
    onContinue: () -> Unit,
    onHistory: () -> Unit,
    onAbout: () -> Unit
) {
    val context = LocalContext.current
    var showKopi by remember { mutableStateOf(false) }
    // Dibaca dari versionName di app/build.gradle.kts, jadi ikut berubah otomatis saat versi dinaikkan.
    val versionName = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavItem(R.drawable.ic_nav_history, "Riwayat", onHistory)
                NavItem(R.drawable.ic_nav_whatsapp, "WhatsApp") { openWhatsApp(context) }
                NavItem(R.drawable.ic_nav_coffee, "Traktir Kopi") { showKopi = true }
            }
        }
    ) { padding ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.logo_mmpi),
            contentDescription = "Logo MMPI-1",
            modifier = Modifier.size(160.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "MMPI-1 Kepribadian",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Minnesota Multiphasic Personality Inventory\n566 butir • Berjalan offline",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))

        if (hasDraft) {
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Lanjutkan Tes")
            }
            Spacer(Modifier.height(10.dp))
        }
        OutlinedButton(onClick = onNewTest, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Tes Baru")
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onAbout) {
            Text("Tentang & Disclaimer")
        }
        Text(
            text = "Versi $versionName",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
    }
    }

    if (showKopi) {
        AlertDialog(
            onDismissRequest = { showKopi = false },
            title = { Text("Traktir Kopi") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(R.drawable.qris_kopi),
                        contentDescription = "QRIS Traktir Kopi",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(420.dp)
                    )
                    Text(
                        "Jika Anda suka dengan aplikasi ini, jangan ragu untuk sukarela membantu kami agar aplikasi terus berkembang dan gratis, terimakasih",
                        textAlign = TextAlign.Center
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showKopi = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun RowScope.NavItem(icon: Int, label: String, onClick: () -> Unit) {
    NavigationBarItem(
        selected = false,
        onClick = onClick,
        icon = {
            // Image (bukan Icon) agar warna asli logo tidak ditimpa tint.
            Image(
                painter = painterResource(icon),
                contentDescription = label,
                modifier = Modifier.size(26.dp)
            )
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
    )
}

private fun openWhatsApp(context: Context) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/62817301113"))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada aplikasi untuk membuka WhatsApp", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun IdentityScreen(onBack: () -> Unit, onStart: (Biodata) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var age by rememberSaveable { mutableStateOf("") }
    var education by rememberSaveable { mutableStateOf("") }
    var sexName by rememberSaveable { mutableStateOf(Sex.MALE.name) }

    val ageValue = age.toIntOrNull()
    val valid = name.isNotBlank() && ageValue != null && ageValue in 1..120

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Identitas Klien") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Kembali") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = age,
                onValueChange = { age = it.filter { c -> c.isDigit() }.take(3) },
                label = { Text("Usia (tahun)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = education,
                onValueChange = { education = it },
                label = { Text("Pendidikan terakhir") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text("Jenis kelamin", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = sexName == Sex.MALE.name,
                    onClick = { sexName = Sex.MALE.name },
                    label = { Text("Laki-laki") }
                )
                FilterChip(
                    selected = sexName == Sex.FEMALE.name,
                    onClick = { sexName = Sex.FEMALE.name },
                    label = { Text("Perempuan") }
                )
            }
            Text(
                "Jenis kelamin menentukan tabel norma dan kunci skala Mf.",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    onStart(
                        Biodata(
                            name = name.trim(),
                            age = ageValue ?: 0,
                            education = education.trim(),
                            sex = Sex.valueOf(sexName)
                        )
                    )
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text("Mulai Tes")
            }
        }
    }
}

/** Indeks butir pertama yang belum dijawab (atau 0 jika semua sudah dijawab). */
private fun firstUnanswered(answers: String): Int {
    val i = answers.indexOf('-')
    return if (i < 0) 0 else i
}

@Composable
fun TestScreen(
    session: TestSession,
    onAnswersChanged: (TestSession) -> Unit,
    onExit: () -> Unit,
    onFinish: (TestSession) -> Unit
) {
    val total = MmpiData.ITEM_COUNT
    var index by rememberSaveable(session.id) { mutableStateOf(firstUnanswered(session.answers)) }
    var confirmFinish by remember { mutableStateOf(false) }

    val answered = session.answers.count { it != '-' }
    val currentChar = session.answers[index]

    fun writeAnswer(ch: Char) {
        val sb = StringBuilder(session.answers)
        sb.setCharAt(index, ch)
        onAnswersChanged(session.copy(answers = sb.toString()))
        if (index < total - 1) index++
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Butir ${index + 1} / $total") },
                navigationIcon = { TextButton(onClick = onExit) { Text("Keluar") } },
                actions = {
                    TextButton(onClick = { confirmFinish = true }) { Text("Selesai") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LinearProgressIndicator(
                progress = { answered.toFloat() / total },
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                "Terjawab $answered dari $total",
                style = MaterialTheme.typography.labelLarge
            )

            Card(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = MmpiData.items[index],
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnswerButton(
                    label = "YA",
                    selected = currentChar == 'Y',
                    modifier = Modifier.weight(1f)
                ) { writeAnswer('Y') }
                AnswerButton(
                    label = "TIDAK",
                    selected = currentChar == 'T',
                    modifier = Modifier.weight(1f)
                ) { writeAnswer('T') }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (index > 0) index-- },
                    enabled = index > 0
                ) { Text("Sebelumnya") }
                TextButton(onClick = { writeAnswer('-') }) { Text("Lewati") }
                OutlinedButton(
                    onClick = { if (index < total - 1) index++ },
                    enabled = index < total - 1
                ) { Text("Berikutnya") }
            }
        }
    }

    if (confirmFinish) {
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Selesaikan tes?") },
            text = {
                Text(
                    "Terjawab $answered dari $total butir. Butir yang belum dijawab tidak dihitung " +
                        "sebagai YA maupun TIDAK. Hasil akan langsung disimpan ke riwayat."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmFinish = false
                    onFinish(session)
                }) { Text("Selesaikan") }
            },
            dismissButton = {
                TextButton(onClick = { confirmFinish = false }) { Text("Lanjutkan tes") }
            }
        )
    }
}

@Composable
private fun AnswerButton(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val mod = modifier.height(60.dp)
    if (selected) {
        Button(onClick = onClick, modifier = mod) {
            Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(onClick = onClick, modifier = mod) {
            Text(label, fontSize = 18.sp)
        }
    }
}

@Composable
fun ResultScreen(record: TestSession, onBack: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val result = remember(record.id) {
        Mmpi1Engine.score(Mmpi1Engine.decode(record.answers), record.biodata.sex)
    }
    var confirmDelete by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hasil Tes") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Riwayat") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        record.biodata.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Usia ${record.biodata.age} tahun • ${sexLabel(record.biodata.sex)}")
                    Text("Pendidikan: ${record.biodata.education.ifBlank { "-" }}")
                    Text("Tanggal tes: ${formatDate(record.createdAt)}")
                    Text("Butir tidak dijawab: ${result.unanswered} dari ${MmpiData.ITEM_COUNT}")
                }
            }

            SectionTitle("Skala Validitas")
            Scale.validity.forEach { ScoreCard(result.of(it)) }

            SectionTitle("Profil Klinis (T-skor)")
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    ProfileChart(points = Scale.clinical.map { it.code to result.of(it).t })
                }
            }
            Text(
                "Garis merah putus-putus = T 70 (batas klinis). Titik merah = T ≥ 70.",
                style = MaterialTheme.typography.bodySmall
            )

            SectionTitle("Interpretasi Skala Klinis")
            Scale.clinical.forEach { ScoreCard(result.of(it)) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    runCatching { exportResultPdf(context, record, result) }
                        .onSuccess { Toast.makeText(context, "PDF tersimpan: $it", Toast.LENGTH_LONG).show() }
                        .onFailure { Toast.makeText(context, "Gagal membuat PDF: ${it.message}", Toast.LENGTH_LONG).show() }
                }) {
                    Text("Unduh PDF")
                }
                OutlinedButton(onClick = { shareText(context, summaryText(record, result)) }) {
                    Text("Bagikan")
                }
                OutlinedButton(onClick = { confirmDelete = true }) {
                    Text("Hapus")
                }
            }
            Text(DISCLAIMER_TEXT, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Hapus hasil tes?") },
            text = { Text("Data tes ini akan dihapus permanen dari perangkat.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
fun HistoryScreen(storage: Storage, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    val records = remember { storage.history() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riwayat Tes") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Kembali") } }
            )
        }
    ) { padding ->
        if (records.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Belum ada riwayat tes.", textAlign = TextAlign.Center)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    HistoryItem(record = record, onClick = { onOpen(record.id) })
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(record: TestSession, onClick: () -> Unit) {
    val result = remember(record.id) {
        Mmpi1Engine.score(Mmpi1Engine.decode(record.answers), record.biodata.sex)
    }
    val top = Scale.clinical.maxByOrNull { result.of(it).t }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(record.biodata.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "${formatDate(record.createdAt)} • ${sexLabel(record.biodata.sex)} • ${record.biodata.age} tahun",
                style = MaterialTheme.typography.bodySmall
            )
            if (top != null) {
                Text(
                    "Skala klinis tertinggi: ${top.label} (T ${result.of(top).t})",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tentang") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Kembali") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.logo_mmpi),
                contentDescription = "Logo MMPI-1",
                modifier = Modifier.size(120.dp).align(Alignment.CenterHorizontally)
            )
            Text("MMPI-1 Kepribadian", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Aplikasi skoring MMPI-1 yang berjalan sepenuhnya offline. Perhitungan (RS, koreksi K, " +
                    "T-skor, dan interpretasi) mengikuti sheet \"Hasil\" dan \"Norma\" pada file " +
                    "Software Skoring MMPI."
            )
            Text("Disclaimer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                "• Alat bantu ini tidak menggantikan penilaian psikolog. Interpretasi harus dilakukan oleh " +
                    "tenaga profesional yang berwenang.\n" +
                    "• Butir dan norma MMPI-1 adalah materi berhak cipta (University of Minnesota / Pearson). " +
                    "Pastikan lisensi penggunaan tes sudah dimiliki.\n" +
                    "• Data klien hanya disimpan di perangkat ini dan tidak dikirim ke mana pun."
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp)
    )
}

@Composable
private fun ScoreCard(score: ScaleScore) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = score.scale.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "T ${score.t}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = tColor(score.t)
                )
            }
            Text("RS ${score.raw}", style = MaterialTheme.typography.bodySmall)
            Text(score.interpretation.ifBlank { "-" }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun tColor(t: Int): Color = when {
    t >= 70 -> BrandRed
    t >= 65 -> Color(0xFFB36B00)
    else -> Color.Unspecified
}

private fun sexLabel(sex: Sex): String = if (sex == Sex.MALE) "Laki-laki" else "Perempuan"

private fun formatDate(ms: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(ms))

private fun summaryText(record: TestSession, result: Mmpi1Result): String = buildString {
    appendLine("Hasil MMPI-1 Kepribadian")
    appendLine("Nama: ${record.biodata.name}")
    appendLine(
        "Usia: ${record.biodata.age} tahun, ${sexLabel(record.biodata.sex)}, " +
            "pendidikan: ${record.biodata.education.ifBlank { "-" }}"
    )
    appendLine("Tanggal: ${formatDate(record.createdAt)}")
    appendLine("Butir tidak dijawab: ${result.unanswered}")
    appendLine()
    result.scores.forEach { appendLine("${it.scale.label}: RS ${it.raw}, T ${it.t}") }
    appendLine()
    appendLine(DISCLAIMER_TEXT)
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Bagikan hasil tes"))
}
