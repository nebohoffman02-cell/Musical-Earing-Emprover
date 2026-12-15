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

private val CourseGreen = Color(0xFF315F4B)
private val CourseOrange = Color(0xFFFFA45B)
private val CoursePaper = Color(0xFFF5F3EC)

@Composable
internal fun CourseSection(
    progress: CourseProgress,
    onSaveProgress: (CourseProgress) -> Unit,
    onExit: () -> Unit,
    saveAnswer: (Boolean, String) -> Unit
) {
    var saved by remember { mutableStateOf(progress) }
    var chapterIndex by remember { mutableIntStateOf(progress.chapterIndex.coerceIn(0, 2)) }
    var step by remember { mutableStateOf(progress.step) }
    var showChapters by remember { mutableStateOf(false) }
    val chapters = remember { beginnerCourseChapters() }

    LaunchedEffect(progress) { saved = progress }
    fun move(index: Int, nextStep: CourseStep, completed: Boolean = false, score: Int? = null) {
        chapterIndex = index
        step = nextStep
        val completedSet = if (completed) saved.completedChapters + index else saved.completedChapters
        val scores = if (score == null) saved.checkpointScores else saved.checkpointScores + (index to score)
        val next = saved.copy(chapterIndex = index, step = nextStep, completedChapters = completedSet, checkpointScores = scores)
        saved = next
        onSaveProgress(next)
    }

    BackHandler(enabled = true) {
        TonePlayer.stop()
        if (showChapters) onExit() else showChapters = true
    }

    Column(Modifier.fillMaxSize().background(CoursePaper)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { TonePlayer.stop(); if (showChapters) onExit() else showChapters = true }) { Text(if (showChapters) "← На главную" else "← Все главы", color = CourseGreen) }
            Spacer(Modifier.weight(1f))
            Text("КУРС · ОСНОВЫ СЛУХА", color = CourseGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        if (showChapters) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Text("Основы слуха", fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F3028))
                Text("Три главы: от высоты ноты до различения терций.", color = Color(0xFF55665B), modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
                chapters.forEachIndexed { index, chapter ->
                    val isDone = index in saved.completedChapters
                    val isCurrent = index == saved.chapterIndex
                    Card(onClick = {
                        TonePlayer.stop()
                        val targetStep = if (isCurrent && !isDone) saved.step else CourseStep.THEORY
                        showChapters = false
                        move(index, targetStep)
                    }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("ГЛАВА ${index + 1}  ·  ${if (isDone) "ПРОЙДЕНА" else if (isCurrent) "ТЕКУЩАЯ" else "ВПЕРЕДИ"}", color = CourseGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
                                Text(chapter.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                                Text(chapter.trainingDescription, color = Color(0xFF637267), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 5.dp))
                                saved.checkpointScores[index]?.let { Text("Последняя проверка: $it%", color = CourseGreen, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
                            }
                            Text(if (isDone) "✓" else "›", color = CourseGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        } else {
            val chapter = chapters[chapterIndex]
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Text("ГЛАВА ${chapterIndex + 1} ИЗ ${chapters.size}", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(7.dp))
                Text(chapter.title, color = Color(0xFF1F3028), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                CourseProgressLine(step)
                Spacer(Modifier.height(18.dp))
                when (step) {
                    CourseStep.THEORY -> CourseTheory(chapter.explanation, onNext = { move(chapterIndex, CourseStep.EXAMPLE) })
                    CourseStep.EXAMPLE -> CourseExample(chapterIndex, chapter.exampleDescription, onNext = { move(chapterIndex, CourseStep.TRAINING) })
                    CourseStep.TRAINING -> CourseQuiz(chapterIndex, checkpoint = false, description = chapter.trainingDescription, saveAnswer = saveAnswer) { move(chapterIndex, CourseStep.CHECKPOINT, score = it) }
                    CourseStep.CHECKPOINT -> CourseQuiz(chapterIndex, checkpoint = true, description = chapter.checkpointDescription, saveAnswer = saveAnswer) {
                        move(chapterIndex, CourseStep.COMPLETE, completed = true, score = it)
                    }
                    CourseStep.COMPLETE -> CourseComplete(
                        chapterIndex, saved.checkpointScores[chapterIndex] ?: 0,
                        onRepeat = { move(chapterIndex, CourseStep.THEORY) },
                        onNext = {
                            if (chapterIndex < chapters.lastIndex) move(chapterIndex + 1, CourseStep.THEORY)
                            else showChapters = true
                        }
                    )
                }
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun CourseProgressLine(step: CourseStep) {
    val labels = listOf("Теория", "Пример", "Тренировка", "Проверка")
    val active = when (step) { CourseStep.THEORY -> 0; CourseStep.EXAMPLE -> 1; CourseStep.TRAINING -> 2; CourseStep.CHECKPOINT, CourseStep.COMPLETE -> 3 }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        labels.forEachIndexed { index, label ->
            Column(Modifier.weight(1f)) {
                LinearProgressIndicator(progress = { if (index <= active) 1f else 0f }, modifier = Modifier.fillMaxWidth().height(4.dp), color = CourseGreen, trackColor = Color(0xFFDDE3D8))
                Text(label, fontSize = 10.sp, color = if (index == active) CourseGreen else Color(0xFF748077), modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
}

@Composable
private fun CourseTheory(text: String, onNext: () -> Unit) {
    CourseCard {
        Text("КОРОТКАЯ ТЕОРИЯ", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(12.dp)); Text(text, fontSize = 17.sp, lineHeight = 26.sp, color = Color(0xFF26362D))
        Spacer(Modifier.height(20.dp)); CoursePrimaryButton("Перейти к примеру  →", onNext)
    }
}

@Composable
private fun CourseExample(chapter: Int, description: String, onNext: () -> Unit) {
    var heard by remember(chapter) { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    CourseCard {
        Text("ЗВУЧАЩИЙ ПРИМЕР", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(12.dp)); Text(description, fontSize = 16.sp, lineHeight = 24.sp, color = Color(0xFF26362D))
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = {
            TonePlayer.stop()
            when (chapter) {
                0 -> TonePlayer.playPair(60, 67)
                1 -> TonePlayer.playIntervals(60, listOf(IntervalKind.MINOR_SECOND, IntervalKind.MAJOR_SECOND), IntervalMotion.ASCENDING)
                else -> {
                    val set = courseIntervalSet(2, checkpoint = false, questionCount = 3)
                    val example = IntervalQuestionFactory.create(set, Random(3))
                    TonePlayer.playComparison(example)
                }
            }
            heard = true
        }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) { Text("▶  Послушать пример", fontWeight = FontWeight.SemiBold) }
        if (heard) Text("Хорошо. Пример можно включить ещё раз.", color = CourseGreen, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp))
        Spacer(Modifier.height(12.dp)); CoursePrimaryButton("К тренировке  →", onNext, enabled = heard)
    }
}

@Composable
private fun CourseQuiz(chapter: Int, checkpoint: Boolean, description: String, saveAnswer: (Boolean, String) -> Unit, onFinish: (Int) -> Unit) {
    val questions = remember(chapter, checkpoint) { createCourseQuestions(chapter, checkpoint, if (checkpoint) 3 else 4) }
    var index by remember(chapter, checkpoint) { mutableIntStateOf(0) }
    var selected by remember(chapter, checkpoint) { mutableIntStateOf(-1) }
    var right by remember(chapter, checkpoint) { mutableIntStateOf(0) }
    var finished by remember(chapter, checkpoint) { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { TonePlayer.stop() } }
    if (finished) {
        CourseCard {
            Text(if (checkpoint) "ПРОВЕРКА ЗАВЕРШЕНА" else "ТРЕНИРОВКА ЗАВЕРШЕНА", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(10.dp)); Text("$right из ${questions.size} верно", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF26362D))
            Spacer(Modifier.height(6.dp)); Text("${right * 100 / questions.size}% точности", fontSize = 16.sp, color = Color(0xFF637267))
            Spacer(Modifier.height(18.dp)); CoursePrimaryButton(if (checkpoint) "Завершить главу  →" else "Перейти к проверке  →", onClick = { onFinish(right * 100 / questions.size) })
        }
    } else {
        val question = questions[index]
        CourseCard {
            Text(if (checkpoint) "КОРОТКАЯ ПРОВЕРКА" else "ТРЕНИРОВКА", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
            Spacer(Modifier.height(8.dp)); Text(description, fontSize = 14.sp, lineHeight = 21.sp, color = Color(0xFF637267))
            Spacer(Modifier.height(14.dp)); LinearProgressIndicator(progress = { (index + if (selected >= 0) 1 else 0).toFloat() / questions.size }, modifier = Modifier.fillMaxWidth().height(5.dp), color = CourseGreen, trackColor = Color(0xFFDDE3D8))
            Spacer(Modifier.height(7.dp)); Text("Вопрос ${index + 1} из ${questions.size}", color = Color(0xFF637267), fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            when (question) {
                is CourseQuestion.Pitch -> PitchCoursePrompt(question.value, selected, onAnswer = { answer ->
                    if (selected < 0) { selected = answer; val correct = answer == Direction.entries.indexOf(question.value.correct); if (correct) right++; saveAnswer(correct, "pitch_direction") }
                })
                is CourseQuestion.Interval -> IntervalCoursePrompt(question.value, selected, onAnswer = { answer ->
                    if (selected < 0) {
                        selected = answer
                        val correct = answer == question.value.correctIndex
                        if (correct) right++
                        val skill = if (question.value.isComparison) "interval_compare" else "interval_recognize"
                        saveAnswer(correct, skill)
                        if (!correct) playCourseInterval(question.value, answer)
                    }
                })
            }
            if (selected >= 0) {
                Spacer(Modifier.height(10.dp))
                CoursePrimaryButton(if (index == questions.lastIndex) "К результату  →" else "Следующий вопрос  →", onClick = {
                    TonePlayer.stop()
                    if (index == questions.lastIndex) finished = true else { index++; selected = -1 }
                })
            }
        }
    }
}

@Composable
private fun PitchCoursePrompt(question: PitchQuestion, selected: Int, onAnswer: (Int) -> Unit) {
    Text(if (selected < 0) "Как изменилась вторая нота?" else "${MusicMath.noteName(question.firstMidi)} → ${MusicMath.noteName(question.secondMidi)}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF26362D))
    Spacer(Modifier.height(10.dp)); OutlinedButton(onClick = { TonePlayer.playPair(question.firstMidi, question.secondMidi) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("▶  Послушать ещё раз") }
    Direction.entries.forEachIndexed { index, answer ->
        OutlinedButton(onClick = { onAnswer(index) }, enabled = selected < 0, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text(answer.title) }
    }
    if (selected >= 0) Text(if (selected == Direction.entries.indexOf(question.correct)) "✓ Верно" else "Ответ: ${question.correct.title}", color = if (selected == Direction.entries.indexOf(question.correct)) CourseGreen else Color(0xFF9C4E32), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun IntervalCoursePrompt(question: IntervalQuestion, selected: Int, onAnswer: (Int) -> Unit) {
    Text(if (question.isComparison) "Какой интервал шире?" else "Как называется этот интервал?", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF26362D))
    Spacer(Modifier.height(10.dp)); OutlinedButton(onClick = { playCourseInterval(question) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("▶  Послушать ещё раз") }
    val labels = if (question.isComparison) listOf("Первый интервал шире", "Второй интервал шире") else question.options.map { it.title }
    labels.forEachIndexed { answer, label ->
        OutlinedButton(onClick = { onAnswer(answer) }, enabled = selected < 0, modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text(label) }
    }
    if (selected >= 0) {
        val correct = selected == question.correctIndex
        Text(if (correct) "✓ Верно" else "Ответ: ${labels[question.correctIndex]}", color = if (correct) CourseGreen else Color(0xFF9C4E32), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
        if (!correct && question.isComparison) {
            TextButton(onClick = { playCourseInterval(question, question.correctIndex) }) { Text("▶ Правильный вариант") }
            TextButton(onClick = { playCourseInterval(question, selected) }) { Text("▶ Мой вариант") }
        }
    }
}

private fun playCourseInterval(question: IntervalQuestion, selected: Int = -1) {
    if (!question.isComparison) TonePlayer.playInterval(question.firstRoot, question.first, question.motion)
    else if (selected == 0 || selected == 1) {
        val interval = if (selected == 0) question.first else requireNotNull(question.second)
        val root = if (selected == 0) question.firstRoot else question.secondRoot
        TonePlayer.playInterval(root, interval, question.motion)
    } else TonePlayer.playComparison(question)
}

@Composable
private fun CourseComplete(chapter: Int, score: Int, onRepeat: () -> Unit, onNext: () -> Unit) {
    CourseCard {
        Text("ГЛАВА ПРОЙДЕНА", color = CourseGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(12.dp)); Text(listOf("Отлично слышишь высоту.", "Теперь ты различаешь секунды.", "Терции больше не загадка.")[chapter], fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF26362D))
        Spacer(Modifier.height(8.dp)); Text("Результат проверки: $score%", color = Color(0xFF637267), fontSize = 16.sp)
        Spacer(Modifier.height(20.dp)); CoursePrimaryButton(if (chapter < 2) "Следующая глава  →" else "К списку глав  →", onNext)
        Spacer(Modifier.height(8.dp)); TextButton(onClick = onRepeat, modifier = Modifier.fillMaxWidth()) { Text("Пройти главу ещё раз", color = CourseGreen) }
    }
}

@Composable
private fun CourseCard(content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(20.dp), content = content)
    }
}

@Composable
private fun CoursePrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, colors = ButtonDefaults.buttonColors(containerColor = CourseGreen, contentColor = Color.White, disabledContainerColor = Color(0xFFADB9AF)), modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}
