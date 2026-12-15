package ru.slyshumuzyku.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.slyshumuzyku.app.music.*
import java.util.UUID
import kotlin.random.Random

private val IntervalMoss = Color(0xFF345E4C)
private val IntervalClay = Color(0xFFD78153)
private val IntervalSage = Color(0xFFE3E9DC)
private val IntervalCream = Color(0xFFF7F3EA)
private val IntervalPanel = Color(0xFFFFFFFF)
private val IntervalAlert = Color(0xFF9C482F)

private enum class IntervalPanelState { CATALOG, REFERENCE, BUILDER, INTRO, PLAY, RESULT }

@Composable
internal fun IntervalSection(
    onExit: () -> Unit,
    customSets: List<IntervalExerciseSet>,
    onSaveSets: (List<IntervalExerciseSet>) -> Unit,
    saveAnswer: (Boolean, String) -> Unit
) {
    var panel by remember { mutableStateOf(IntervalPanelState.CATALOG) }
    var mode by remember { mutableStateOf(IntervalMode.COMPARE) }
    var editing by remember { mutableStateOf<IntervalExerciseSet?>(null) }
    var current by remember { mutableStateOf<IntervalExerciseSet?>(null) }
    var referenceKind by remember { mutableStateOf(IntervalKind.MINOR_SECOND) }
    var draftTitle by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf("m2", "M2")) }
    var motion by remember { mutableStateOf(IntervalMotion.ASCENDING) }
    var anchorMode by remember { mutableStateOf(AnchorMode.SAME) }
    var lowNote by remember { mutableIntStateOf(55) }
    var highNote by remember { mutableIntStateOf(79) }
    var amount by remember { mutableIntStateOf(10) }
    var buildError by remember { mutableStateOf<String?>(null) }
    var sessionQuestions by remember { mutableStateOf(emptyList<IntervalQuestion>()) }
    var questionIndex by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableIntStateOf(-1) }
    var rightAnswers by remember { mutableIntStateOf(0) }
    var misses by remember { mutableStateOf(emptyList<IntervalQuestion>()) }
    var sessionSkill by remember { mutableStateOf("interval_recognize") }

    val availableSets = builtInIntervalSets() + customSets
    val question = sessionQuestions.getOrNull(questionIndex)
    val activeSet = current

    fun start(set: IntervalExerciseSet, retry: List<IntervalQuestion>? = null, showIntro: Boolean = false) {
        buildError = set.validationError()
        if (buildError != null) return
        current = set
        sessionSkill = if (set.mode == IntervalMode.COMPARE) "interval_compare" else "interval_recognize"
        sessionQuestions = retry ?: List(set.questionCount) { IntervalQuestionFactory.create(set) }
        questionIndex = 0
        selectedAnswer = -1
        rightAnswers = 0
        misses = emptyList()
        TonePlayer.stop()
        panel = if (retry == null && showIntro) IntervalPanelState.INTRO else IntervalPanelState.PLAY
    }

    fun openBuilder(forMode: IntervalMode = IntervalMode.COMPARE, source: IntervalExerciseSet? = null) {
        mode = forMode
        editing = source
        draftTitle = source?.title ?: "Моя тренировка"
        selectedIds = source?.intervalIds?.toSet() ?: if (forMode == IntervalMode.COMPARE) setOf("m2", "M2") else setOf("m2", "M2", "m3", "M3")
        motion = source?.motion ?: IntervalMotion.ASCENDING
        anchorMode = source?.anchorMode ?: AnchorMode.SAME
        lowNote = source?.minMidi ?: 55
        highNote = source?.maxMidi ?: 79
        amount = source?.questionCount ?: 10
        buildError = null
        panel = IntervalPanelState.BUILDER
    }

    fun back() {
        TonePlayer.stop()
        if (panel == IntervalPanelState.CATALOG) onExit() else panel = IntervalPanelState.CATALOG
    }

    BackHandler(enabled = panel != IntervalPanelState.CATALOG, onBack = ::back)
    DisposableEffect(panel) { onDispose { TonePlayer.stop() } }

    Column(Modifier.fillMaxSize().background(IntervalCream)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = ::back) { Text("‹  Назад", color = IntervalMoss) }
            Spacer(Modifier.weight(1f))
            Text("СЛЫШУ · ИНТЕРВАЛЫ", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        }
        when (panel) {
            IntervalPanelState.CATALOG -> IntervalCatalog(
                sets = availableSets,
                onOpen = { current = it; panel = IntervalPanelState.INTRO },
                onReference = { referenceKind = it; panel = IntervalPanelState.REFERENCE },
                onCreate = { openBuilder() },
                onEdit = { openBuilder(it.mode, it) },
                onDelete = { set -> onSaveSets(customSets.filterNot { it.id == set.id }) }
            )
            IntervalPanelState.REFERENCE -> IntervalReference(
                kind = referenceKind,
                onSelect = { referenceKind = it },
                onPractice = { selected ->
                    val partnerIds = when (selected) {
                        IntervalKind.MINOR_SECOND, IntervalKind.MAJOR_SECOND -> listOf("m2", "M2")
                        IntervalKind.MINOR_THIRD, IntervalKind.MAJOR_THIRD -> listOf("m3", "M3")
                        IntervalKind.PERFECT_FOURTH, IntervalKind.PERFECT_FIFTH -> listOf("P4", "P5")
                    }
                    val set = builtInIntervalSets().first { it.id == "recognize-near" }.copy(id = "reference-${selected.id}", title = "Узнай: ${selected.title}", intervalIds = (partnerIds + selected.id).distinct())
                    start(set, showIntro = true)
                }
            )
            IntervalPanelState.BUILDER -> IntervalBuilder(
                title = draftTitle, onTitle = { draftTitle = it }, mode = mode,
                selectedIds = selectedIds, onSelectedIds = { selectedIds = it },
                motion = motion, onMotion = { motion = it }, anchorMode = anchorMode, onAnchorMode = { anchorMode = it },
                low = lowNote, high = highNote,
                onLow = { lowNote = it.coerceAtMost(highNote - 3) }, onHigh = { highNote = it.coerceAtLeast(lowNote + 3) },
                amount = amount, onAmount = { amount = it }, error = buildError,
                onMode = { mode = it; selectedIds = if (it == IntervalMode.COMPARE) setOf("m2", "M2") else setOf("m2", "M2", "m3", "M3") },
                onCancel = { panel = IntervalPanelState.CATALOG },
                onSave = {
                    val proposed = IntervalExerciseSet(
                        id = editing?.id ?: "custom-${UUID.randomUUID()}", title = draftTitle.trim(), mode = mode,
                        intervalIds = IntervalKind.entries.filter { it.id in selectedIds }.map { it.id }, motion = motion,
                        minMidi = lowNote, maxMidi = highNote, questionCount = amount, anchorMode = anchorMode, custom = true
                    )
                    buildError = proposed.validationError()
                    if (buildError == null) {
                        val newSets = customSets.filterNot { it.id == proposed.id } + proposed
                        onSaveSets(newSets)
                        current = proposed
                        panel = IntervalPanelState.INTRO
                    }
                }
            )
            IntervalPanelState.INTRO -> activeSet?.let { set -> IntervalIntro(set, onStart = { start(set) }) }
            IntervalPanelState.PLAY -> if (activeSet != null && question != null) IntervalQuestionCard(
                set = activeSet, question = question, index = questionIndex + 1, total = sessionQuestions.size,
                selectedAnswer = selectedAnswer, onReplay = { playQuestion(question, selectedAnswer) },
                onAnswer = { answer ->
                    if (selectedAnswer == -1) {
                        selectedAnswer = answer
                        val correct = answer == question.correctIndex
                        if (correct) rightAnswers++ else misses = misses + question
                        saveAnswer(correct, sessionSkill)
                        if (!correct) {
                            playQuestion(question, answer)
                        } else TonePlayer.stop()
                    }
                },
                onNext = {
                    TonePlayer.stop()
                    if (questionIndex == sessionQuestions.lastIndex) panel = IntervalPanelState.RESULT
                    else { questionIndex++; selectedAnswer = -1 }
                }
            )
            IntervalPanelState.RESULT -> IntervalResult(
                answered = sessionQuestions.size, correct = rightAnswers, misses = misses.size,
                onRetry = { start(requireNotNull(activeSet), misses.takeIf { it.isNotEmpty() }) },
                onCatalog = { TonePlayer.stop(); panel = IntervalPanelState.CATALOG }
            )
        }
    }
}

private fun playQuestion(question: IntervalQuestion, selected: Int = -1) {
    if (question.isComparison) {
        if (selected == 0 || selected == 1) {
            val interval = if (selected == 0) question.first else requireNotNull(question.second)
            val root = if (selected == 0) question.firstRoot else question.secondRoot
            TonePlayer.playInterval(root, interval, question.motion)
        } else TonePlayer.playComparison(question)
    } else TonePlayer.playInterval(question.firstRoot, question.first, question.motion)
}

@Composable
private fun IntervalCatalog(
    sets: List<IntervalExerciseSet>, onOpen: (IntervalExerciseSet) -> Unit,
    onReference: (IntervalKind) -> Unit, onCreate: () -> Unit,
    onEdit: (IntervalExerciseSet) -> Unit, onDelete: (IntervalExerciseSet) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Интервалы", fontSize = 31.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028))
        Spacer(Modifier.height(5.dp)); Text("Сначала сравниваем расстояния, затем учимся узнавать их на слух.", fontSize = 15.sp, lineHeight = 22.sp, color = Color(0xFF55665B))
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            IntervalModeCard("Сравнение", "Два интервала · выбери шире", "↔", Modifier.weight(1f), IntervalMoss) { sets.firstOrNull { it.mode == IntervalMode.COMPARE }?.let(onOpen) }
            IntervalModeCard("Распознавание", "Один звук · назови интервал", "♪", Modifier.weight(1f), IntervalClay) { sets.firstOrNull { it.mode == IntervalMode.RECOGNIZE }?.let(onOpen) }
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ГОТОВЫЕ ТРЕНИРОВКИ", fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = IntervalMoss, modifier = Modifier.weight(1f))
            TextButton(onClick = onCreate) { Text("＋ Свой набор", color = IntervalMoss) }
        }
        sets.filterNot { it.custom }.forEach { set -> IntervalSetCard(set, onOpen) }
        if (sets.any { it.custom }) {
            Spacer(Modifier.height(18.dp)); Text("МОИ НАБОРЫ", fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = IntervalMoss)
            sets.filter { it.custom }.forEach { set ->
                IntervalSetCard(set, onOpen, trailing = {
                    TextButton(onClick = { onEdit(set) }) { Text("Изменить") }
                    TextButton(onClick = { onDelete(set) }) { Text("Удалить", color = IntervalAlert) }
                })
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("СПРАВОЧНИК", fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold, color = IntervalMoss)
        IntervalKind.entries.forEach { kind ->
            Card(onClick = { onReference(kind) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel)) {
                Row(Modifier.padding(horizontal = 17.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(kind.shortTitle, color = IntervalClay, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(52.dp))
                    Column(Modifier.weight(1f)) { Text(kind.title, color = Color(0xFF24332B), fontWeight = FontWeight.SemiBold); Text("${kind.semitones} полутон${plural(kind.semitones)}", color = Color(0xFF718075), fontSize = 13.sp) }
                    Text("›", fontSize = 24.sp, color = IntervalMoss)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun IntervalModeCard(title: String, subtitle: String, symbol: String, modifier: Modifier, tint: Color, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = modifier.heightIn(min = 148.dp), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = tint)) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(symbol, color = Color.White.copy(alpha = .86f), fontSize = 24.sp, fontWeight = FontWeight.Medium)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 20.sp)
            Text(subtitle, color = Color.White.copy(alpha = .78f), fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun IntervalSetCard(set: IntervalExerciseSet, onOpen: (IntervalExerciseSet) -> Unit, trailing: @Composable RowScope.() -> Unit = {}) {
    Card(onClick = { onOpen(set) }, modifier = Modifier.fillMaxWidth().padding(top = 9.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).background(IntervalSage, CircleShape), contentAlignment = Alignment.Center) { Text(if (set.mode == IntervalMode.COMPARE) "↔" else "♪", color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 19.sp) }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(set.title, color = Color(0xFF24332B), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("${set.intervals.joinToString(" · ") { it.shortTitle }}  ·  ${set.questionCount} вопросов", color = Color(0xFF718075), fontSize = 12.sp, lineHeight = 17.sp)
            }
            if (set.custom) trailing()
            else Text("›", fontSize = 24.sp, color = IntervalMoss)
        }
    }
}

@Composable
private fun IntervalReference(kind: IntervalKind, onSelect: (IntervalKind) -> Unit, onPractice: (IntervalKind) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Справочник", fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028))
        Spacer(Modifier.height(5.dp)); Text("Выбери интервал, посмотри его на стане и послушай тремя способами.", fontSize = 14.sp, lineHeight = 20.sp, color = Color(0xFF617065))
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            IntervalKind.entries.forEach { item ->
                FilterChip(selected = item == kind, onClick = { onSelect(item) }, label = { Text(item.shortTitle, fontSize = 12.sp) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(19.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) { Text(kind.title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFF24332B)); Text("${kind.semitones} полутон${plural(kind.semitones)}", color = IntervalMoss, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
                    Box(Modifier.background(IntervalSage, RoundedCornerShape(14.dp)).padding(horizontal = 13.dp, vertical = 8.dp)) { Text(kind.shortTitle, color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
                Spacer(Modifier.height(10.dp))
                StaffExample(kind)
                Text("Пример: ${MusicMath.noteName(67)} — ${MusicMath.noteName(67 + kind.semitones)}", color = Color(0xFF647368), fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(16.dp)); Text("ПОСЛУШАТЬ", color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp)
                IntervalMotion.entries.forEach { way ->
                    OutlinedButton(onClick = { TonePlayer.playInterval(67, kind, way) }, modifier = Modifier.fillMaxWidth().padding(top = 7.dp).height(50.dp), shape = RoundedCornerShape(15.dp)) {
                        Text("▶   ${way.title}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start, color = IntervalMoss)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onPractice(kind) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalMoss)) { Text("Потренировать этот интервал") }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(when (kind) {
            IntervalKind.MINOR_SECOND -> "Малая секунда звучит очень близко: между нотами всего один полутон. Слушай, насколько тесно ноты соприкасаются."
            IntervalKind.MAJOR_SECOND -> "Большая секунда шире малой на один полутон. В мелодии она часто воспринимается как спокойный шаг к соседней ноте."
            IntervalKind.MINOR_THIRD -> "Малая терция охватывает три полутона. Поймай её мягкую окраску и сравни со следующей, более широкой терцией."
            IntervalKind.MAJOR_THIRD -> "Большая терция содержит четыре полутона. Она помогает услышать мажорное трезвучие изнутри."
            IntervalKind.PERFECT_FOURTH -> "Чистая кварта — пять полутонов. Сравни её с квинтой, оставляя первую ноту неизменной."
            IntervalKind.PERFECT_FIFTH -> "Чистая квинта охватывает семь полутонов. Сначала слушай её от общей опоры, затем попробуй с другой ноты."
        }, color = Color(0xFF55665B), fontSize = 15.sp, lineHeight = 23.sp, modifier = Modifier.padding(bottom = 24.dp))
    }
}

@Composable
private fun StaffExample(kind: IntervalKind) {
    val color = IntervalMoss
    Canvas(Modifier.fillMaxWidth().height(124.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
        val left = size.width * .20f
        val right = size.width * .82f
        val top = 8.dp.toPx()
        val spacing = 15.dp.toPx()
        val staffLeft = 4.dp.toPx()
        val staffRight = size.width - 4.dp.toPx()
        repeat(5) { line -> drawLine(color.copy(alpha = .33f), Offset(staffLeft, top + line * spacing), Offset(staffRight, top + line * spacing), 1.dp.toPx()) }
        val bottomLine = top + spacing * 4
        val root = 67
        val other = root + kind.semitones
        fun diatonic(midi: Int): Int {
            val pitch = Math.floorMod(midi, 12)
            val step = when (pitch) { 0, 1 -> 0; 2, 3 -> 1; 4 -> 2; 5, 6 -> 3; 7, 8 -> 4; 9, 10 -> 5; else -> 6 }
            return (Math.floorDiv(midi, 12) - 4) * 7 + step
        }
        val e4Index = 2
        val y1 = bottomLine - (diatonic(root) - e4Index) * spacing / 2f
        val y2 = bottomLine - (diatonic(other) - e4Index) * spacing / 2f
        listOf(left to y1, right to y2).forEach { (x, y) ->
            if (y > bottomLine + 2.dp.toPx()) drawLine(color.copy(alpha = .55f), Offset(x - 8.dp.toPx(), y), Offset(x + 8.dp.toPx(), y), 1.dp.toPx())
            drawOval(color, topLeft = Offset(x - 5.dp.toPx(), y - 3.dp.toPx()), size = androidx.compose.ui.geometry.Size(10.dp.toPx(), 6.dp.toPx()))
            drawLine(color, Offset(x + 4.dp.toPx(), y), Offset(x + 4.dp.toPx(), y - 26.dp.toPx()), 1.4.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun IntervalIntro(set: IntervalExerciseSet, onStart: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text(if (set.mode == IntervalMode.COMPARE) "Слушай расстояние" else "Узнавай по звучанию", fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028), lineHeight = 34.sp)
        Spacer(Modifier.height(9.dp))
        Text(if (set.mode == IntervalMode.COMPARE) "В каждом вопросе прозвучат два интервала. Сравнивай их величину, а не громкость. Иногда ноты начнутся с разных опор." else "В каждом вопросе прозвучит один интервал. Выбери его название. Ответ и сыгранные ноты откроются после выбора.", fontSize = 15.sp, lineHeight = 23.sp, color = Color(0xFF5C6A60))
        Spacer(Modifier.height(16.dp))
        Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("ПАРАМЕТРЫ", color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp)
                Text("${set.intervals.joinToString(" · ") { it.title }}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF24332B))
                Text("${set.motion.title} · ${MusicMath.noteName(set.minMidi)}–${MusicMath.noteName(set.maxMidi)} · ${set.questionCount} вопросов", color = Color(0xFF66746A), fontSize = 13.sp)
                if (set.mode == IntervalMode.COMPARE) Text(set.anchorMode.title, color = Color(0xFF66746A), fontSize = 13.sp)
                set.validationError()?.let { Text(it, color = IntervalAlert) }
            }
        }
        Spacer(Modifier.height(15.dp)); Text("ЗВУЧАНИЕ ИНТЕРВАЛОВ", color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp)
        set.intervals.forEach { kind ->
            OutlinedButton(onClick = { TonePlayer.playInterval(feasibleRoots(listOf(kind), set.motion, set.minMidi, set.maxMidi).firstOrNull() ?: 67, kind, set.motion) }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                Text("▶   ${kind.title} · ${kind.semitones} полутон${plural(kind.semitones)}", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Start)
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = onStart, enabled = set.validationError() == null, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalMoss)) { Text("Начать · ${set.questionCount} вопросов", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun IntervalBuilder(
    title: String, onTitle: (String) -> Unit, mode: IntervalMode, selectedIds: Set<String>, onSelectedIds: (Set<String>) -> Unit,
    motion: IntervalMotion, onMotion: (IntervalMotion) -> Unit, anchorMode: AnchorMode, onAnchorMode: (AnchorMode) -> Unit,
    low: Int, high: Int, onLow: (Int) -> Unit, onHigh: (Int) -> Unit,
    amount: Int, onAmount: (Int) -> Unit, error: String?, onMode: (IntervalMode) -> Unit,
    onCancel: () -> Unit, onSave: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Собери тренировку", fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028))
        Spacer(Modifier.height(14.dp)); OutlinedTextField(title, onTitle, label = { Text("Название набора") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(17.dp)); Text("РЕЖИМ", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        IntervalMode.entries.forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { onMode(item) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = mode == item, onClick = { onMode(item) })
                Column(Modifier.padding(start = 7.dp)) { Text(item.title, fontWeight = FontWeight.SemiBold, color = Color(0xFF24332B)); Text(if (item == IntervalMode.COMPARE) "Два интервала в одном вопросе" else "Один интервал и выбор названия", color = Color(0xFF718075), fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(12.dp)); Text("ИНТЕРВАЛЫ", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        IntervalKind.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { kind ->
                    FilterChip(selected = kind.id in selectedIds, onClick = { onSelectedIds(if (kind.id in selectedIds) selectedIds - kind.id else selectedIds + kind.id) }, label = { Text(kind.shortTitle) }, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(14.dp)); Text("НАПРАВЛЕНИЕ", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        IntervalMotion.entries.forEach { item ->
            Row(Modifier.fillMaxWidth().clickable { onMotion(item) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = motion == item, onClick = { onMotion(item) }); Text(item.title, color = Color(0xFF24332B))
            }
        }
        if (mode == IntervalMode.COMPARE) {
            Spacer(Modifier.height(10.dp)); Text("ОПОРНАЯ НОТА", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            AnchorMode.entries.forEach { item ->
                Row(Modifier.fillMaxWidth().clickable { onAnchorMode(item) }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = anchorMode == item, onClick = { onAnchorMode(item) }); Text(item.title, color = Color(0xFF24332B))
                }
            }
        }
        Spacer(Modifier.height(10.dp)); Text("ДИАПАЗОН НОТ · ${MusicMath.noteName(low)} — ${MusicMath.noteName(high)}", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        RangeEditor("Нижняя граница", low, low > 48, { onLow(low - 1) }, low < high - 3, { onLow(low + 1) })
        RangeEditor("Верхняя граница", high, high > low + 3, { onHigh(high - 1) }, high < 84, { onHigh(high + 1) })
        Spacer(Modifier.height(12.dp)); Text("ВОПРОСЫ · $amount", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(5, 10, 15, 20).forEach { n -> FilterChip(selected = amount == n, onClick = { onAmount(n) }, label = { Text(n.toString()) }) } }
        error?.let { Text(it, color = IntervalAlert, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("Отмена") }
            Button(onClick = onSave, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalMoss)) { Text("Сохранить набор") }
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun RangeEditor(label: String, value: Int, canDown: Boolean, down: () -> Unit, canUp: Boolean, up: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color(0xFF617065), fontSize = 13.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = down, enabled = canDown) { Text("−") }
        Text(MusicMath.noteName(value), color = Color(0xFF24332B), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.widthIn(min = 42.dp), textAlign = TextAlign.Center)
        TextButton(onClick = up, enabled = canUp) { Text("+") }
    }
}

@Composable
private fun IntervalQuestionCard(
    set: IntervalExerciseSet, question: IntervalQuestion, index: Int, total: Int,
    selectedAnswer: Int, onReplay: () -> Unit, onAnswer: (Int) -> Unit, onNext: () -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text(if (set.mode == IntervalMode.COMPARE) "СРАВНЕНИЕ ИНТЕРВАЛОВ" else "РАСПОЗНАВАНИЕ ИНТЕРВАЛОВ", color = IntervalMoss, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Spacer(Modifier.height(8.dp)); Text(if (set.mode == IntervalMode.COMPARE) "Какой шире?" else "Какой это интервал?", fontSize = 29.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028))
        Spacer(Modifier.height(8.dp)); Text("Вопрос $index из $total", fontSize = 14.sp, color = Color(0xFF647368))
        Spacer(Modifier.height(7.dp)); LinearProgressIndicator(progress = { index / total.toFloat() }, modifier = Modifier.fillMaxWidth(), color = IntervalMoss, trackColor = IntervalSage)
        Spacer(Modifier.height(18.dp))
        Card(shape = RoundedCornerShape(23.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(19.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (set.mode == IntervalMode.COMPARE) "ДВА ЗВУЧАЩИХ РАССТОЯНИЯ" else "ОДИН ЗВУЧАЩИЙ ПРОМЕЖУТОК", color = Color(0xFF758278), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                Spacer(Modifier.height(13.dp))
                Button(onClick = onReplay, modifier = Modifier.fillMaxWidth().height(62.dp), shape = RoundedCornerShape(17.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalMoss)) { Text("▶   Повторить звук", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(12.dp))
                if (set.mode == IntervalMode.COMPARE) {
                    listOf("Первый интервал шире", "Второй интервал шире").forEachIndexed { i, label ->
                        AnswerButton(label, selectedAnswer == i, selectedAnswer != -1, if (selectedAnswer != -1 && i == question.correctIndex) IntervalSage else null) { onAnswer(i) }
                    }
                } else question.options.forEachIndexed { i, kind ->
                    AnswerButton(kind.title, selectedAnswer == i, selectedAnswer != -1, if (selectedAnswer != -1 && i == question.correctIndex) IntervalSage else null) { onAnswer(i) }
                }
                if (selectedAnswer != -1) {
                    val correct = selectedAnswer == question.correctIndex
                    Spacer(Modifier.height(13.dp))
                    Text(if (correct) "Верно — ${question.correctInterval.title.lowercase()}" else "Правильный ответ: ${question.correctInterval.title.lowercase()}", color = if (correct) IntervalMoss else IntervalAlert, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(revealedNotes(set, question), color = Color(0xFF617065), fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    if (!correct) {
                        Spacer(Modifier.height(9.dp))
                        val chosenKind = if (set.mode == IntervalMode.COMPARE) if (selectedAnswer == 0) question.first else requireNotNull(question.second) else question.options[selectedAnswer]
                        val chosenRoot = if (set.mode == IntervalMode.COMPARE && selectedAnswer == 1) question.secondRoot else question.firstRoot
                        OutlinedButton(onClick = { TonePlayer.playInterval(question.firstRoot, question.correctInterval, question.motion) }, modifier = Modifier.fillMaxWidth().height(44.dp), shape = RoundedCornerShape(13.dp)) { Text("▶  Правильный: ${question.correctInterval.title}") }
                        OutlinedButton(onClick = { TonePlayer.playInterval(chosenRoot, chosenKind, question.motion) }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp).height(44.dp), shape = RoundedCornerShape(13.dp)) { Text("▶  Мой выбор: ${chosenKind.title}") }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onNext, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalClay)) { Text(if (index == total) "К результатам" else "Следующий вопрос  →", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Spacer(Modifier.height(15.dp)); Text("Ноты и ответ откроются после выбора.", color = Color(0xFF879188), fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun AnswerButton(label: String, selected: Boolean, locked: Boolean, correctTint: Color?, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = !locked, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).heightIn(min = 51.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = correctTint ?: if (selected) IntervalSage else Color.Transparent, contentColor = Color(0xFF24332B), disabledContentColor = Color(0xFF24332B))) {
        Text(label, fontSize = 14.sp, fontWeight = if (selected || correctTint != null) FontWeight.SemiBold else FontWeight.Medium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

private fun revealedNotes(set: IntervalExerciseSet, question: IntervalQuestion): String = if (set.mode == IntervalMode.COMPARE) {
    val second = requireNotNull(question.second)
    val a = intervalNotePair(question.firstRoot, question.first, question.motion)
    val b = intervalNotePair(question.secondRoot, second, question.motion)
    "Первый: ${question.first.title}, ${MusicMath.noteName(a.first)}–${MusicMath.noteName(a.second)}. Второй: ${second.title}, ${MusicMath.noteName(b.first)}–${MusicMath.noteName(b.second)}."
} else {
    val pair = intervalNotePair(question.firstRoot, question.first, question.motion)
    "${MusicMath.noteName(pair.first)}–${MusicMath.noteName(pair.second)} · ${question.correctInterval.semitones} полутон${plural(question.correctInterval.semitones)}"
}

@Composable
private fun IntervalResult(answered: Int, correct: Int, misses: Int, onRetry: () -> Unit, onCatalog: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(30.dp)); Box(Modifier.size(78.dp).background(IntervalSage, CircleShape), contentAlignment = Alignment.Center) { Text("♪", color = IntervalMoss, fontSize = 34.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp)); Text("Тренировка завершена", fontSize = 27.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028), textAlign = TextAlign.Center)
        Spacer(Modifier.height(9.dp)); Text("${correct * 100 / answered}%", color = IntervalMoss, fontSize = 54.sp, fontWeight = FontWeight.Bold)
        Text("$correct верно из $answered вопросов", color = Color(0xFF617065), fontSize = 15.sp)
        Spacer(Modifier.height(18.dp))
        Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = IntervalPanel), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(19.dp)) {
                Text("ТВОЙ РЕЗУЛЬТАТ", color = IntervalMoss, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(12.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Верные ответы", color = Color(0xFF617065)); Text("$correct / $answered", fontWeight = FontWeight.Bold, color = Color(0xFF24332B)) }
                Spacer(Modifier.height(8.dp)); Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Ошибки к повторению", color = Color(0xFF617065)); Text(misses.toString(), fontWeight = FontWeight.Bold, color = if (misses == 0) IntervalMoss else IntervalClay) }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (misses > 0) Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = IntervalMoss)) { Text("Повторить ошибки · $misses", fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = onCatalog, modifier = Modifier.fillMaxWidth().padding(top = 9.dp).height(52.dp), shape = RoundedCornerShape(16.dp)) { Text("К тренировкам", color = IntervalMoss) }
        Spacer(Modifier.height(24.dp))
    }
}

private fun plural(count: Int): String = when (count % 10) { 1 -> ""; 2, 3, 4 -> "а"; else -> "ов" }
