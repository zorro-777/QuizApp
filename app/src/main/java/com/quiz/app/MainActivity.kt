package com.quiz.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// الإجابة الصحيحة هي الأولى دائماً، وتُخلط الخيارات عند العرض
data class Q(val text: String, val options: kotlin.collections.List<String>)
data class Category(val name: String, val icon: String, val color: Color, val questions: kotlin.collections.List<Q>)

const val ROUND = 10

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFB9A7FF))
                else lightColorScheme(primary = Color(0xFF5B3FD6))
            MaterialTheme(colors) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) { App() }
            }
        }
    }
}

@Composable
fun App() {
    val prefs = LocalContext.current.getSharedPreferences("scores", Context.MODE_PRIVATE)
    val best = remember {
        mutableStateListOf<Int>().apply { categories.indices.forEach { add(prefs.getInt("best$it", 0)) } }
    }
    var tab by remember { mutableIntStateOf(0) }
    var playing by remember { mutableIntStateOf(-1) }
    val tabs = listOf("الرئيسية" to Icons.Default.Home,
        "الأقسام" to Icons.AutoMirrored.Filled.List, "إنجازاتي" to Icons.Default.Star)

    Scaffold(bottomBar = {
        if (playing < 0) NavigationBar {
            tabs.forEachIndexed { i, (label, icon) ->
                NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label) })
            }
        }
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (playing >= 0) {
                val index = playing
                Game(categories[index], onExit = { playing = -1 }) { score ->
                    if (score > best[index]) {
                        best[index] = score
                        prefs.edit().putInt("best$index", score).apply()
                    }
                }
            } else when (tab) {
                0 -> {
                    Banner("🧠 تحدي العقول", "نقاطك: ${best.sum() * 10}", Color(0xFF5B3FD6))
                    Button({ playing = categories.indices.random() }, Modifier.fillMaxWidth().height(56.dp)) {
                        Icon(Icons.Default.PlayArrow, null)
                        Text("تحدٍّ عشوائي", fontSize = 18.sp)
                    }
                    Text("اختر قسماً من تبويب الأقسام، واستعمل التلميح بحكمة.")
                }
                1 -> categories.forEachIndexed { i, c ->
                    Banner("${c.icon}  ${c.name}", "${c.questions.size} سؤالاً وتحدياً", c.color) { playing = i }
                }
                else -> categories.forEachIndexed { i, c ->
                    val total = minOf(ROUND, c.questions.size)
                    Text("${c.icon} ${c.name}: ${best[i]} من $total", fontWeight = FontWeight.Bold)
                    LinearProgressIndicator({ best[i] / total.toFloat() }, Modifier.fillMaxWidth(), color = c.color)
                    if (best[i] == total) Text("🏆 وسام الخبير")
                }
            }
        }
    }
}

@Composable
fun Banner(title: String, subtitle: String, color: Color, onClick: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(color, color.copy(alpha = .7f))), RoundedCornerShape(24.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() }
            .padding(24.dp),
    ) {
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = Color.White)
    }
}

@Composable
fun Game(category: Category, onExit: () -> Unit, onFinish: (Int) -> Unit) {
    var round by remember { mutableIntStateOf(0) }
    val questions = remember(round) { category.questions.shuffled().take(ROUND) }
    var index by remember(round) { mutableIntStateOf(0) }
    var score by remember(round) { mutableIntStateOf(0) }
    var hintAt by remember(round) { mutableIntStateOf(-1) }
    BackHandler(onBack = onExit)

    if (index >= questions.size) {
        LaunchedEffect(round) { onFinish(score) }
        Banner(if (score == questions.size) "🏆 ممتاز!" else "👏 أحسنت!",
            "نتيجتك $score من ${questions.size}", category.color)
        Button({ round++ }, Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Refresh, null)
            Text("العب من جديد")
        }
        OutlinedButton(onExit, Modifier.fillMaxWidth()) { Text("رجوع") }
        return
    }

    val question = questions[index]
    val answer = question.options.first()
    val options = remember(round, index) { question.options.shuffled() }
    var picked by remember(round, index) { mutableStateOf<String?>(null) }
    val hidden = if (hintAt == index) options.filter { it != answer }.take(2) else emptyList()

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onExit) { Icon(Icons.Default.Close, "خروج") }
        Text("سؤال ${index + 1} من ${questions.size}", Modifier.weight(1f))
        Text("⭐ $score")
    }
    LinearProgressIndicator({ (index + 1f) / questions.size }, Modifier.fillMaxWidth(), color = category.color)
    Banner(category.icon, question.text, category.color)
    options.filter { it !in hidden }.forEach { option ->
        val fill = when {
            picked == null -> MaterialTheme.colorScheme.surfaceVariant
            option == answer -> Color(0xFF2E7D32)
            option == picked -> Color(0xFFC62828)
            else -> MaterialTheme.colorScheme.surfaceVariant
        }
        val highlighted = picked != null && (option == answer || option == picked)
        Surface(
            onClick = { if (picked == null) { picked = option; if (option == answer) score++ } },
            color = fill,
            contentColor = if (highlighted) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(option, Modifier.padding(18.dp), fontSize = 18.sp, textAlign = TextAlign.Center) }
    }
    if (picked == null) {
        TextButton({ hintAt = index }, enabled = hintAt < 0) { Text("💡 تلميح: حذف إجابتين (مرة واحدة)") }
    } else {
        Button({ index++ }, Modifier.fillMaxWidth()) { Text("التالي") }
    }
}
