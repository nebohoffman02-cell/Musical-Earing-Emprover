package ru.slyshumuzyku.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.slyshumuzyku.app.music.*
import kotlin.random.Random

private val ScaleGreen = Color(0xFF315F4B)
private val ScaleInk = Color(0xFF26362D)
private val ScaleGray = Color(0xFF637267)

private data class ScaleChapter(val title: String, val theory: String, val example: String, val practice: String, val check: String)
private val scaleChapters = listOf(
    ScaleChapter("Тоника, лад и гамма", "Тоника — нота-дом, к которой музыка стремится. Лад задаёт характер и расстояния между ступенями, а гамма — ноты лада, сыгранные по порядку. В До мажоре До — тоника, мажор — лад, а До–Ре–Ми–Фа–Соль–Ля–Си — гамма.", "Послушай гамму До мажор целиком, затем включай каждую ступень отдельно.", "Услышь гамму и найди её первую ступень — тонику.", "В трёх новых гаммах найди тонику на слух."),
    ScaleChapter("Мажор и натуральный минор", "У мажора шаги между соседними ступенями: 2–2–1–2–2–2–1 полутонов. У натурального минора: 2–1–2–2–1–2–2. На одной тонике До мажор звучит светлее, До минор — мягче и темнее.", "Сравни До мажор и До натуральный минор: тоника одна, изменились ступени и расстояния между ними.", "Определи мажор или минор от разных тоник. До ответа название и ноты гаммы скрыты.", "Определи лад в трёх новых звучаниях; после ответа сравни оба лада от той же тоники."),
    ScaleChapter("Параллельные тональности", "Параллельные тональности используют одинаковые ноты, но имеют разные тоники. От мажорной тоники иди вниз на три полутона, чтобы найти тонику параллельного минора. В обратную сторону от минорной тоники поднимись на три полутона. Например, До мажор ↔ Ля минор.", "Послушай гаммы До мажор и Ля минор: ноты одинаковые, но музыка приходит домой в разные ноты.", "Слушай короткую упорядоченную фразу с разрешением в тонику. Реши, к какой из двух параллельных тональностей она пришла.", "Определи тонику в новых фразах для пар Соль мажор ↔ Ми минор и Ре мажор ↔ Си минор." )
)

private sealed interface ScaleTask {
    data class Tonic(val scale: MusicalScale) : ScaleTask
    data class Mode(val scale: MusicalScale) : ScaleTask
    data class Relative(val question: RelativeKeyQuestion) : ScaleTask
}

private fun makeTask(chapter: Int, random: Random): ScaleTask = when (chapter) {
    0 -> {
        val (scale, _) = createModeQuestion(random)
        ScaleTask.Tonic(scale)
    }
    1 -> ScaleTask.Mode(createModeQuestion(random).first)
    else -> {
        val pair = beginnerRelativePairs().random(random)
        val target = ScaleMode.entries.random(random)
        ScaleTask.Relative(createRelativeKeyQuestion(pair, target))
    }
}

@Composable
internal fun ScaleCourseSection(progress: CourseProgress, onSaveProgress: (CourseProgress) -> Unit, onExit: () -> Unit, saveAnswer: (Boolean, String) -> Unit) {
    var saved by remember { mutableStateOf(progress) }
    var chapterIndex by remember { mutableIntStateOf(progress.chapterIndex.coerceIn(0, 2)) }
    var step by remember { mutableStateOf(progress.step) }
    var showChapters by remember { mutableStateOf(false) }
    LaunchedEffect(progress) { saved = progress }
    fun move(index: Int, next: CourseStep, completed: Boolean = false, score: Int? = null) {
        chapterIndex = index; step = next
        val nextProgress = saved.copy(
            chapterIndex = index, step = next,
            completedChapters = if (completed) saved.completedChapters + index else saved.completedChapters,
            checkpointScores = if (score == null) saved.checkpointScores else saved.checkpointScores + (index to score)
        )
        saved = nextProgress; onSaveProgress(nextProgress)
    }
    BackHandler {
        TonePlayer.stop()
        if (showChapters) onExit() else showChapters = true
    }
    Column(Modifier.fillMaxSize().background(Color(0xFFF5F3EC))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { TonePlayer.stop(); if (showChapters) onExit() else showChapters = true }) { Text(if (showChapters) "← На главную" else "← Все главы", color = ScaleGreen) }
            Spacer(Modifier.weight(1f)); Text("КУРС · ГАММЫ", color = ScaleGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (showChapters) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
                Text("Гаммы и тональности", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
                Text("Три главы · теория, звучащий пример, практика и проверка", color = ScaleGray, modifier = Modifier.padding(top = 7.dp, bottom = 14.dp))
                scaleChapters.forEachIndexed { index, ch ->
                    val done = index in saved.completedChapters
                    Card(onClick = { TonePlayer.stop(); val resume = if (saved.chapterIndex == index && !done) saved.step else CourseStep.THEORY; showChapters = false; move(index, resume) }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(18.dp)) {
                            Text("ГЛАВА ${index + 1} · ${if (done) "ПРОЙДЕНА" else if (saved.chapterIndex == index) "ТЕКУЩАЯ" else "ВПЕРЕДИ"}", color = ScaleGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(ch.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 5.dp))
                            Text(ch.practice, color = ScaleGray, fontSize = 13.sp, modifier = Modifier.padding(top = 5.dp))
                            saved.checkpointScores[index]?.let { Text("Проверка: $it%", color = ScaleGreen, modifier = Modifier.padding(top = 5.dp)) }
                        }
                    }
                }
            }
        } else {
            val ch = scaleChapters[chapterIndex]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Text("ГЛАВА ${chapterIndex + 1} ИЗ 3", color = ScaleGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(ch.title, color = ScaleInk, fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 14.dp))
                ScaleProgressLine(step)
                Spacer(Modifier.height(17.dp))
                when (step) {
                    CourseStep.THEORY -> ScaleCard {
                        ScaleLabel("КОРОТКАЯ ТЕОРИЯ"); Spacer(Modifier.height(12.dp)); Text(ch.theory, fontSize = 16.sp, lineHeight = 24.sp, color = ScaleInk)
                        Spacer(Modifier.height(18.dp)); ScaleButton("Перейти к примеру  →") { move(chapterIndex, CourseStep.EXAMPLE) }
                    }
                    CourseStep.EXAMPLE -> ScaleExample(chapterIndex, ch.example) { move(chapterIndex, CourseStep.TRAINING) }
                    CourseStep.TRAINING -> ScaleQuiz(chapterIndex, checkpoint = false, ch.practice, saveAnswer) { move(chapterIndex, CourseStep.CHECKPOINT, score = it) }
                    CourseStep.CHECKPOINT -> ScaleQuiz(chapterIndex, checkpoint = true, ch.check, saveAnswer) { move(chapterIndex, CourseStep.COMPLETE, completed = true, score = it) }
                    CourseStep.COMPLETE -> ScaleCard {
                        ScaleLabel("ГЛАВА ПРОЙДЕНА"); Spacer(Modifier.height(12.dp)); Text("Результат проверки: ${saved.checkpointScores[chapterIndex] ?: 0}%", fontSize = 20.sp, color = ScaleInk)
                        Spacer(Modifier.height(18.dp)); ScaleButton(if (chapterIndex < 2) "Следующая глава  →" else "К списку глав  →") {
                            if (chapterIndex < 2) move(chapterIndex + 1, CourseStep.THEORY) else showChapters = true
                        }
                        TextButton(onClick = { move(chapterIndex, CourseStep.THEORY) }, modifier = Modifier.fillMaxWidth()) { Text("Пройти главу ещё раз", color = ScaleGreen) }
                    }
                }
                Spacer(Modifier.height(25.dp))
            }
        }
    }
}

@Composable
private fun ScaleExample(chapter: Int, description: String, onNext: () -> Unit) {
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    val cMajor = remember { generateScale(ScaleKey('C', 0, 60), ScaleMode.MAJOR) }
    ScaleCard {
        ScaleLabel("ЗВУЧАЩИЙ ПРИМЕР"); Spacer(Modifier.height(10.dp)); Text(description, fontSize = 15.sp, lineHeight = 23.sp, color = ScaleInk)
        Spacer(Modifier.height(14.dp))
        if (chapter == 0) {
            ScaleButton("▶  До мажор целиком") { TonePlayer.playNotes(cMajor.notes.dropLast(1).map { it.midi }) }
            Text("Ступени — включай по одной", color = ScaleGray, modifier = Modifier.padding(top = 12.dp, bottom = 5.dp))
            cMajor.notes.dropLast(1).forEachIndexed { index, note -> ScaleButton("${index + 1}. ${note.russianName}  ▶") { TonePlayer.playNotes(listOf(note.midi)) } }
        } else if (chapter == 1) {
            val minor = generateScale(ScaleKey('C', 0, 60), ScaleMode.NATURAL_MINOR)
            Text("Шаги: мажор 2–2–1–2–2–2–1 · минор 2–1–2–2–1–2–2", color = ScaleGreen, fontWeight = FontWeight.SemiBold, lineHeight = 22.sp)
            ScaleButton("▶  До мажор") { TonePlayer.playNotes(cMajor.notes.dropLast(1).map { it.midi }) }
            ScaleButton("▶  До натуральный минор") { TonePlayer.playNotes(minor.notes.dropLast(1).map { it.midi }) }
            Text("До мажор: ${cMajor.notes.dropLast(1).joinToString(" · ") { it.russianName }}\nДо минор: ${minor.notes.dropLast(1).joinToString(" · ") { it.russianName }}", color = ScaleGray, modifier = Modifier.padding(top = 10.dp))
        } else {
            val pair = beginnerRelativePairs().first()
            ScaleButton("▶  До мажор") { TonePlayer.playNotes(pair.majorScale.notes.dropLast(1).map { it.midi }) }
            ScaleButton("▶  Ля минор") { TonePlayer.playNotes(pair.minorScale.notes.dropLast(1).map { it.midi }) }
            Text("Общий набор: До · Ре · Ми · Фа · Соль · Ля · Си", color = ScaleGray, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp)); ScaleButton("К тренировке  →", onNext)
    }
}

@Composable
private fun ScaleQuiz(chapter: Int, checkpoint: Boolean, description: String, saveAnswer: (Boolean, String) -> Unit, onFinish: (Int) -> Unit) {
    val count = if (checkpoint) 3 else 5
    val tasks = remember(chapter, checkpoint) { List(count) { makeTask(chapter, Random((chapter + 1) * 100 + (if (checkpoint) 9 else 3) + it * 17)) } }
    ScaleQuestionRun(tasks, description, checkpoint, saveAnswer, onFinish)
}

@Composable
internal fun MajorMinorSection(onExit: () -> Unit, saveAnswer: (Boolean, String) -> Unit) {
    var started by remember { mutableStateOf(false) }
    var run by remember { mutableIntStateOf(0) }
    BackHandler { TonePlayer.stop(); onExit() }
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    Column(Modifier.fillMaxSize().background(Color(0xFFF5F3EC)).verticalScroll(rememberScrollState()).padding(22.dp)) {
        TextButton(onClick = { TonePlayer.stop(); onExit() }) { Text("← Тренировки", color = ScaleGreen) }
        Text("Мажор или минор?", fontSize = 29.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
        Spacer(Modifier.height(12.dp))
        if (!started) ScaleCard {
            ScaleLabel("СВОБОДНАЯ ТРЕНИРОВКА"); Spacer(Modifier.height(10.dp))
            Text("Слушай гамму и выбери лад. Тоники меняются. До ответа ноты и название скрыты; после ответа можно увидеть состав и сравнить мажор с минором от той же тоники.", fontSize = 16.sp, lineHeight = 24.sp, color = ScaleInk)
            Spacer(Modifier.height(18.dp)); ScaleButton("Начать · 10 вопросов  →") { started = true; run++ }
        } else {
            key(run) { ScaleQuestionRun(List(10) { ScaleTask.Mode(createModeQuestion(Random(run * 71 + it * 13)).first) }, "Определи лад звучащей гаммы.", true, saveAnswer, onFinish = { started = false }, finishLabel = "Закончить тренировку", modeLabel = "СВОБОДНАЯ ТРЕНИРОВКА") }
        }
    }
}

@Composable
private fun ScaleQuestionRun(tasks: List<ScaleTask>, description: String, checkpoint: Boolean, saveAnswer: (Boolean, String) -> Unit, onFinish: (Int) -> Unit, finishLabel: String = if (checkpoint) "Завершить главу  →" else "Перейти к проверке  →", modeLabel: String = if (checkpoint) "КОРОТКАЯ ПРОВЕРКА" else "ПРАКТИКА") {
    var index by remember(tasks) { mutableIntStateOf(0) }
    var selected by remember(tasks) { mutableIntStateOf(-1) }
    var right by remember(tasks) { mutableIntStateOf(0) }
    var finished by remember(tasks) { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    fun choose(value: Int, correct: Int, skill: String) {
        if (selected < 0) {
            selected = value
            if (value == correct) right++
            saveAnswer(value == correct, skill)
        }
    }
    if (finished) {
        ScaleCard {
            ScaleLabel(if (checkpoint) "ПРОВЕРКА ЗАВЕРШЕНА" else "ТРЕНИРОВКА ЗАВЕРШЕНА")
            Spacer(Modifier.height(10.dp)); Text("$right из ${tasks.size} верно · ${right * 100 / tasks.size}%", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
            Spacer(Modifier.height(16.dp)); ScaleButton(finishLabel) { onFinish(right * 100 / tasks.size) }
        }
        return
    }
    val task = tasks[index]
    ScaleCard {
        ScaleLabel(modeLabel)
        Text(description, fontSize = 14.sp, lineHeight = 21.sp, color = ScaleGray, modifier = Modifier.padding(top = 8.dp))
        LinearProgressIndicator(progress = { (index + if (selected >= 0) 1 else 0).toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        Text("Вопрос ${index + 1} из ${tasks.size}", color = ScaleGray, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        when (task) {
            is ScaleTask.Tonic -> {
                Text(if (selected < 0) "Какая нота — тоника этой гаммы?" else "${task.scale.title}: ${task.scale.notes.dropLast(1).joinToString(" · ") { it.russianName }}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
                ScaleButton("▶  Послушать гамму") { TonePlayer.playNotes(task.scale.notes.dropLast(1).map { it.midi }) }
                task.scale.notes.dropLast(1).forEachIndexed { idx, note -> ScaleAnswer("${idx + 1}. ${note.russianName}", selected, idx) { choose(idx, task.scale.notes.dropLast(1).indexOfFirst { it.degree == 1 }, "scale_tonic") }
                }
                if (selected >= 0) Text(if (selected == task.scale.notes.dropLast(1).indexOfFirst { it.degree == 1 }) "✓ Верно: тоника — ${task.scale.key.tonicName}" else "Тоника: ${task.scale.key.tonicName}", color = if (selected == task.scale.notes.dropLast(1).indexOfFirst { it.degree == 1 }) ScaleGreen else Color(0xFF9C4E32), modifier = Modifier.padding(top = 7.dp))
                if (selected >= 0) ScaleButton("▶  Ещё раз") { TonePlayer.playNotes(task.scale.notes.dropLast(1).map { it.midi }) }
            }
            is ScaleTask.Mode -> {
                Text(if (selected < 0) "Какой лад звучит?" else "${task.scale.title}: ${task.scale.notes.dropLast(1).joinToString(" · ") { it.russianName }}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
                ScaleButton("▶  Послушать гамму") { TonePlayer.playNotes(task.scale.notes.dropLast(1).map { it.midi }) }
                ScaleMode.entries.forEachIndexed { answerIndex, mode -> ScaleAnswer(mode.title, selected, answerIndex) { choose(answerIndex, ScaleMode.entries.indexOf(task.scale.mode), "scale_mode") } }
                if (selected >= 0) {
                    val correct = ScaleMode.entries.indexOf(task.scale.mode)
                    Text(if (selected == correct) "✓ Верно: ${task.scale.title}" else "Ответ: ${task.scale.title}", color = if (selected == correct) ScaleGreen else Color(0xFF9C4E32), modifier = Modifier.padding(top = 6.dp))
                    Text("Шаги: ${task.scale.semitoneSteps.joinToString("–")}", color = ScaleGreen, modifier = Modifier.padding(top = 7.dp))
                    ScaleButton("▶  ${task.scale.key.tonicName} мажор") { TonePlayer.playNotes(generateScale(task.scale.key, ScaleMode.MAJOR).notes.dropLast(1).map { it.midi }) }
                    ScaleButton("▶  ${task.scale.key.tonicName} натуральный минор") { TonePlayer.playNotes(generateScale(task.scale.key, ScaleMode.NATURAL_MINOR).notes.dropLast(1).map { it.midi }) }
                }
            }
            is ScaleTask.Relative -> {
                val q = task.question
                Text(if (selected < 0) "К какой тональности пришла фраза?" else "Фраза разрешилась в ${q.targetKey.title(q.targetMode)}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ScaleInk)
                ScaleButton("▶  Послушать фразу с разрешением") { TonePlayer.playNotes(q.phrase) }
                listOf(q.pair.major.title(ScaleMode.MAJOR), q.pair.minor.title(ScaleMode.NATURAL_MINOR)).forEachIndexed { answerIndex, label -> ScaleAnswer(label, selected, answerIndex) { choose(answerIndex, q.answerIndex, "relative_key") } }
                if (selected >= 0) {
                    Text(if (selected == q.answerIndex) "✓ Верно: ${q.targetKey.title(q.targetMode)}" else "Ответ: ${q.targetKey.title(q.targetMode)}", color = if (selected == q.answerIndex) ScaleGreen else Color(0xFF9C4E32), modifier = Modifier.padding(top = 6.dp))
                    Text("Обе гаммы используют одни ноты, их тоники различаются на три полутона.", color = ScaleGray, fontSize = 14.sp, modifier = Modifier.padding(top = 5.dp))
                    ScaleButton("▶  ${q.pair.major.title(ScaleMode.MAJOR)}") { TonePlayer.playNotes(q.pair.majorScale.notes.dropLast(1).map { it.midi }) }
                    ScaleButton("▶  ${q.pair.minor.title(ScaleMode.NATURAL_MINOR)}") { TonePlayer.playNotes(q.pair.minorScale.notes.dropLast(1).map { it.midi }) }
                }
            }
        }
        if (selected >= 0) {
            Spacer(Modifier.height(10.dp)); ScaleButton(if (index == tasks.lastIndex) "К результату  →" else "Следующий вопрос  →") {
                TonePlayer.stop()
                if (index == tasks.lastIndex) finished = true else { index++; selected = -1 }
            }
        }
    }
}

@Composable
private fun ScaleAnswer(label: String, selected: Int, answer: Int, onAnswer: () -> Unit) {
    OutlinedButton(onClick = onAnswer, enabled = selected < 0, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(46.dp), shape = RoundedCornerShape(14.dp)) {
        Text(if (selected == answer) "$label  ·  твой ответ" else label)
    }
}

@Composable
private fun ScaleProgressLine(step: CourseStep) {
    val labels = listOf("Теория", "Пример", "Практика", "Проверка")
    val active = when (step) { CourseStep.THEORY -> 0; CourseStep.EXAMPLE -> 1; CourseStep.TRAINING -> 2; else -> 3 }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { labels.forEachIndexed { i, label ->
        Column(Modifier.weight(1f)) { LinearProgressIndicator(progress = { if (i <= active) 1f else 0f }, modifier = Modifier.fillMaxWidth().height(4.dp), color = ScaleGreen, trackColor = Color(0xFFDDE3D8)); Text(label, fontSize = 10.sp, color = ScaleGray, modifier = Modifier.padding(top = 5.dp)) }
    } }
}

@Composable
private fun ScaleCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(20.dp), content = content) }
}

@Composable private fun ScaleLabel(value: String) { Text(value, color = ScaleGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
@Composable private fun ScaleButton(label: String, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).heightIn(min = 48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = ScaleGreen)) { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}
