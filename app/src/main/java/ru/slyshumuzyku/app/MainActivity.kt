package ru.slyshumuzyku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import ru.slyshumuzyku.app.data.PracticeResult
import ru.slyshumuzyku.app.music.Direction
import ru.slyshumuzyku.app.music.IntervalExerciseSet
import ru.slyshumuzyku.app.music.CourseProgress
import ru.slyshumuzyku.app.music.MusicMath
import ru.slyshumuzyku.app.music.PitchQuestion
import ru.slyshumuzyku.app.music.TonePlayer

private val Ink = Color(0xFF192923)
private val Paper = Color(0xFFF5F3EC)
private val Leaf = Color(0xFF315F4B)
private val Tangerine = Color(0xFFFFA45B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as SlyshuApp
        setContent {
            val dark by app.settings.darkTheme.collectAsStateWithLifecycle(initialValue = false)
            MaterialTheme(colorScheme = if (dark) darkColorScheme(primary = Color(0xFFA7D5B8), background = Color(0xFF15221C), surface = Color(0xFF203027)) else lightColorScheme(primary = Leaf, background = Paper, surface = Color.White)) {
                SlyshuScreen(
                    dark = dark,
                    onDarkChange = { lifecycleScope.launch { app.settings.setDarkTheme(it) } },
                    intervalSets = app.settings.intervalSets.collectAsStateWithLifecycle(initialValue = emptyList()).value,
                    onSaveIntervalSets = { sets -> lifecycleScope.launch { app.settings.saveIntervalSets(sets) } },
                    courseProgress = app.settings.courseProgress.collectAsStateWithLifecycle(initialValue = CourseProgress()).value,
                    onSaveCourseProgress = { progress -> lifecycleScope.launch { app.settings.saveCourseProgress(progress) } },
                    scaleCourseProgress = app.settings.scaleCourseProgress.collectAsStateWithLifecycle(initialValue = CourseProgress()).value,
                    onSaveScaleCourseProgress = { progress -> lifecycleScope.launch { app.settings.saveScaleCourseProgress(progress) } },
                    attempts = app.database.results().observeAttemptCount(),
                    correct = app.database.results().observeCorrectCount(),
                    saveAnswer = { isCorrect, skill -> lifecycleScope.launch { app.database.results().insert(PracticeResult(correct = isCorrect, skill = skill)) } }
                )
            }
        }
    }

    override fun onDestroy() { TonePlayer.stop(); super.onDestroy() }
}

private enum class Page(val title: String) { TODAY("Сегодня"), TRAINING("Тренировки"), THEORY("Теория"), PROGRESS("Прогресс") }

@Composable
private fun SlyshuScreen(dark: Boolean, onDarkChange: (Boolean) -> Unit, intervalSets: List<IntervalExerciseSet>, onSaveIntervalSets: (List<IntervalExerciseSet>) -> Unit, courseProgress: CourseProgress, onSaveCourseProgress: (CourseProgress) -> Unit, scaleCourseProgress: CourseProgress, onSaveScaleCourseProgress: (CourseProgress) -> Unit, attempts: kotlinx.coroutines.flow.Flow<Int>, correct: kotlinx.coroutines.flow.Flow<Int>, saveAnswer: (Boolean, String) -> Unit) {
    var page by remember { mutableStateOf(Page.TODAY) }
    var quiz by remember { mutableStateOf(false) }
    var intervals by remember { mutableStateOf(false) }
    var course by remember { mutableStateOf(false) }
    var scaleCourse by remember { mutableStateOf(false) }
    var majorMinor by remember { mutableStateOf(false) }
    val attemptCount by attempts.collectAsStateWithLifecycle(initialValue = 0)
    val correctCount by correct.collectAsStateWithLifecycle(initialValue = 0)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Page.entries.forEach { item ->
                    val icon = when (item) { Page.TODAY -> Icons.Default.Home; Page.TRAINING -> Icons.Default.Equalizer; Page.THEORY -> Icons.Default.LibraryMusic; Page.PROGRESS -> Icons.Default.ShowChart }
                    NavigationBarItem(selected = page == item && !quiz && !intervals && !course && !scaleCourse && !majorMinor, onClick = { TonePlayer.stop(); quiz = false; intervals = false; course = false; scaleCourse = false; majorMinor = false; page = item }, icon = { Icon(icon, contentDescription = item.title) }, label = { Text(item.title) })
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (course) CourseSection(progress = courseProgress, onSaveProgress = onSaveCourseProgress, onExit = { course = false }, saveAnswer = saveAnswer)
            else if (scaleCourse) ScaleCourseSection(progress = scaleCourseProgress, onSaveProgress = onSaveScaleCourseProgress, onExit = { scaleCourse = false }, saveAnswer = saveAnswer)
            else if (majorMinor) MajorMinorSection(onExit = { majorMinor = false }, saveAnswer = saveAnswer)
            else if (intervals) IntervalSection(onExit = { intervals = false }, customSets = intervalSets, onSaveSets = onSaveIntervalSets, saveAnswer = saveAnswer)
            else if (quiz) PitchExercise(onBack = { quiz = false }, saveAnswer = { saveAnswer(it, "pitch_direction") })
            else when (page) {
                Page.TODAY -> TodayPage(onStart = { quiz = true }, onTheory = { page = Page.THEORY }, onContinueCourse = { course = true }, onScaleCourse = { scaleCourse = true })
                Page.TRAINING -> TrainingPage(onPitch = { quiz = true }, onIntervals = { intervals = true }, onScaleCourse = { scaleCourse = true }, onMajorMinor = { majorMinor = true })
                Page.THEORY -> TheoryPage(dark, onDarkChange)
                Page.PROGRESS -> ProgressPage(attemptCount, correctCount)
            }
        }
    }
}

@Composable
private fun TodayPage(onStart: () -> Unit, onTheory: () -> Unit, onContinueCourse: () -> Unit, onScaleCourse: () -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 18.dp)) {
        Text("СЛЫШУ МУЗЫКУ", color = Leaf, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
        Spacer(Modifier.height(28.dp))
        Text("Музыка начинается\nс внимательного слуха.", color = MaterialTheme.colorScheme.onBackground, fontSize = 31.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text("Пять минут сегодня — и мелодии станут ближе.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .68f), fontSize = 16.sp)
        Spacer(Modifier.height(26.dp))
        Card(onClick = onContinueCourse, shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFE3E9DC)), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("КУРС · 3 ГЛАВЫ", color = Leaf, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.height(7.dp)); Text("Основы слуха", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("Продолжить курс  →", color = Leaf, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                }
                Text("→", color = Leaf, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(onClick = onScaleCourse, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5CB)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                Text("НОВЫЙ КУРС · 3 ГЛАВЫ", color = Leaf, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Гаммы и тональности", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
                Text("Продолжить курс  →", color = Leaf, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Leaf), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp)) {
                Text("ЗАНЯТИЕ НА 5 МИНУТ", color = Color(0xFFCEE2D2), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp))
                Text("Выше, ниже или так же?", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text("Сравни две ноты на слух", color = Color.White.copy(alpha = .8f), fontSize = 15.sp)
                Spacer(Modifier.height(22.dp))
                Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Tangerine, contentColor = Ink), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Начать занятие  →", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).background(Color(0xFFFFE5CB), CircleShape), contentAlignment = Alignment.Center) { Text("♪", fontSize = 27.sp, color = Leaf) }
            Spacer(Modifier.width(14.dp))
            Column { Text("Первый шаг", fontWeight = FontWeight.SemiBold, fontSize = 16.sp); Text("Как мы слышим высоту звука", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), fontSize = 14.sp) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onTheory) { Text("Читать") }
        }
        Spacer(Modifier.height(20.dp))
        Text("Занимайтесь в своём ритме. Интернет не нужен.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .52f), fontSize = 13.sp)
    }
}

@Composable
private fun TrainingPage(onPitch: () -> Unit, onIntervals: () -> Unit, onScaleCourse: () -> Unit, onMajorMinor: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Тренировки", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp)); Text("Выбери навык и прислушайся к деталям.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        Spacer(Modifier.height(22.dp))
        TrainingCard("01", "Направление звука", "Выше · ниже · одинаково", true, onPitch)
        TrainingCard("02", "Интервалы", "Сравнение · распознавание · справочник", true, onIntervals)
        TrainingCard("03", "Мажор или минор?", "Узнай лад по звучанию гаммы", true, onMajorMinor)
        TrainingCard("04", "Гаммы и тональности", "Тоника · лад · параллельные тональности", true, onScaleCourse)
    }
}

@Composable
private fun TrainingCard(number: String, title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    Card(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(if (enabled) Color(0xFFFFE5CB) else MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { Text(number, color = Leaf, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(14.dp)); Column { Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp); Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .6f)) }
        }
    }
}

@Composable
private fun TheoryPage(dark: Boolean, onDarkChange: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Text("Теория", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(18.dp))
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(22.dp)) {
                Text("УРОК 01 · СЛУХ", color = Leaf, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp)); Text("Высота звука", fontSize = 23.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp)); Text("Звук рождается из колебаний. Чем чаще колебания, тем выше мы слышим ноту. У каждой ноты своя частота: например, камертон Ля звучит на 440 колебаниях в секунду.", fontSize = 16.sp, lineHeight = 25.sp)
                Spacer(Modifier.height(12.dp)); Text("Попробуй сравнить две ноты в тренировке: первая станет точкой отсчёта.", color = Leaf, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        Spacer(Modifier.height(22.dp)); Text("Внешний вид", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text("Тёмная тема", modifier = Modifier.weight(1f)); Switch(checked = dark, onCheckedChange = onDarkChange) }
        Spacer(Modifier.height(12.dp)); Text("Названия нот: До–Ре–Ми. Все примеры синтезируются прямо на устройстве.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), fontSize = 14.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun ProgressPage(attempts: Int, correct: Int) {
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("Прогресс", fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp)); Text("Каждый ответ сохраняется на этом устройстве.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f))
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("Попытки", attempts.toString(), Modifier.weight(1f))
            StatCard("Верно", correct.toString(), Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp)); StatCard("Точность", if (attempts == 0) "—" else "${correct * 100 / attempts}%", Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp)); Text("Продолжай тренировать направление звука — здесь появятся результаты занятий.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), lineHeight = 21.sp)
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(20.dp)) { Text(label, color = MaterialTheme.colorScheme.onBackground.copy(alpha = .65f), fontSize = 14.sp); Spacer(Modifier.height(6.dp)); Text(value, fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Leaf) }
    }
}

@Composable
private fun PitchExercise(onBack: () -> Unit, saveAnswer: (Boolean) -> Unit) {
    var question by remember { mutableStateOf(PitchQuestion.create()) }
    var selected by remember { mutableStateOf<Direction?>(null) }
    var nextSeed by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp)) {
        TextButton(onClick = onBack) { Text("←  Назад") }
        Spacer(Modifier.height(10.dp)); Text("СЛУХ · УРОК 01", color = Leaf, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(8.dp)); Text("Как изменилась\nвысота?", fontSize = 31.sp, lineHeight = 37.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp)); Text("Сначала послушай пару, затем выбери ответ.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .67f), fontSize = 15.sp)
        Spacer(Modifier.height(22.dp))
        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("НОТЫ · ${MusicMath.noteName(question.firstMidi)}  →  ${MusicMath.noteName(question.secondMidi)}", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .55f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { TonePlayer.playPair(question.firstMidi, question.secondMidi) }, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(64.dp)) { Text("▶   Послушать ещё раз", fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(14.dp))
                Direction.entries.forEach { answer ->
                    OutlinedButton(onClick = { if (selected == null) { selected = answer; saveAnswer(answer == question.correct) } }, enabled = selected == null, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).height(52.dp), shape = RoundedCornerShape(15.dp)) {
                        Text(answer.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                selected?.let { answer ->
                    val isCorrect = answer == question.correct
                    Spacer(Modifier.height(10.dp))
                    Text(if (isCorrect) "✓  Верно! Вторая нота ${answer.title.lowercase()} первой." else "↻  Ответ: ${question.correct.title.lowercase()}. Сравни высоту ещё раз.", color = if (isCorrect) Leaf else Color(0xFF9C4E32), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp)
                    TextButton(onClick = { TonePlayer.playPair(question.firstMidi, question.secondMidi) }) { Text("Сравнить звуки") }
                    Button(onClick = { TonePlayer.stop(); nextSeed++; question = PitchQuestion.create(kotlin.random.Random(nextSeed)); selected = null }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text("Следующий вопрос   →", fontSize = 16.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp)); Text("Тембр: чистый синтезированный тон · октава ${Math.floorDiv(question.firstMidi, 12) - 1}", color = MaterialTheme.colorScheme.onBackground.copy(alpha = .55f), fontSize = 12.sp)
    }
}
