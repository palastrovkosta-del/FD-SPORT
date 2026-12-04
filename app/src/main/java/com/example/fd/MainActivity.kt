package com.example.fd

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.io.InputStream
import kotlin.math.*

// ==========================================
// МОДЕЛИ ДАННЫХ
// ==========================================
data class Exercise(val id: String, val title: String, val muscle: String, val desc: String, val imageUri: Uri? = null)
data class WorkoutItem(val id: String, val title: String, val reps: String, val muscle: String, var done: Boolean = false)
data class DaySchedule(val split: String, val items: MutableList<WorkoutItem>)
data class NoteItem(val id: String, var title: String, var text: String, var imageUri: Uri? = null, val date: String)
data class GpsRecord(val id: String, var title: String, val distanceKm: Double, val minutes: Int, val calories: Int, val sport: String, val date: String)

// Переменная уровня приложения, чтобы интро показывалось СТРОГО 1 РАЗ за сессию
private var hasIntroPlayedInThisSession = false

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LordNextNativeApp()
        }
    }
}

@Composable
fun LordNextNativeApp() {
    val context = LocalContext.current

    // Цветовая гамма (Cyber-Violet Dark)
    val bgDark = Color(0xFF0B0713)
    val cardBg = Color(0xFF1C122D).copy(alpha = 0.8f)
    val cardBorder = Color(0xFFC084FC).copy(alpha = 0.22f)
    val accentPurple = Color(0xFFA855F7)
    val accentPink = Color(0xFFEC4899)
    val gradientBrush = Brush.linearGradient(listOf(accentPurple, accentPink))

    // Управление показом интро (ровно 1 раз)
    var showIntro by remember { mutableStateOf(!hasIntroPlayedInThisSession) }
    var currentTab by remember { mutableStateOf(0) } // 0: Расписание, 1: Калькулятор, 2: GPS, 3: Банк, 4: Заметки

    // ЧИСТЫЕ БАЗЫ ДАННЫХ (БЕЗ ПРИМЕРОВ)
    val exerciseLibrary = remember { mutableStateListOf<Exercise>() }
    val scheduleMap = remember {
        mutableStateMapOf(
            "Пн" to DaySchedule("Понедельник", mutableStateListOf()),
            "Вт" to DaySchedule("Вторник", mutableStateListOf()),
            "Ср" to DaySchedule("Среда", mutableStateListOf()),
            "Чт" to DaySchedule("Четверг", mutableStateListOf()),
            "Пт" to DaySchedule("Пятница", mutableStateListOf()),
            "Сб" to DaySchedule("Суббота", mutableStateListOf()),
            "Вс" to DaySchedule("Воскресенье", mutableStateListOf())
        )
    }
    val notesList = remember { mutableStateListOf<NoteItem>() }
    val gpsHistory = remember { mutableStateListOf<GpsRecord>() }

    // Запуск звука Doki.mp3 для заставки, если файл есть в res/raw/doki.mp3
    DisposableEffect(showIntro) {
        var player: MediaPlayer? = null
        if (showIntro) {
            val resId = context.resources.getIdentifier("doki", "raw", context.packageName)
            if (resId != 0) {
                try {
                    player = MediaPlayer.create(context, resId)
                    player?.start()
                } catch (_: Exception) {}
            }
        }
        onDispose {
            try {
                player?.stop()
                player?.release()
            } catch (_: Exception) {}
        }
    }

    // Автоматическое скрытие интро через 4 секунды
    LaunchedEffect(showIntro) {
        if (showIntro) {
            delay(4000)
            showIntro = false
            hasIntroPlayedInThisSession = true
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(bgDark)) {
        if (showIntro) {
            // ЭКРАН ИНТРО-ЗАСТАВКИ
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF120C1B))
                    .clickable {
                        showIntro = false
                        hasIntroPlayedInThisSession = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LogoHeaderView(context = context, isLarge = true)
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Нажмите в любое место для пропуска",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }
        } else {
            // ОСНОВНОЙ ИНТЕРФЕЙС ПРИЛОЖЕНИЯ
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // ШАПКА: СТАТИЧНЫЙ КРУПНЫЙ ЛОГОТИП ПО СЕРЕДИНЕ (БЕЗ АНИМАЦИИ)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LogoHeaderView(context = context, isLarge = false)
                }

                // ЭКРАНЫ ПРИЛОЖЕНИЯ
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    when (currentTab) {
                        0 -> ScheduleTab(scheduleMap, exerciseLibrary, cardBg, cardBorder, gradientBrush)
                        1 -> CalculatorTab(cardBg, cardBorder, gradientBrush)
                        2 -> GpsTrackerTab(gpsHistory, cardBg, cardBorder, gradientBrush, context)
                        3 -> ExerciseLibraryTab(exerciseLibrary, cardBg, cardBorder, gradientBrush)
                        4 -> NotesTab(notesList, cardBg, cardBorder, gradientBrush, context)
                    }
                }

                // ПЛАВАЮЩИЙ DOCK-BAR (5 КНОПОК)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp, start = 14.dp, end = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = Color(0xFF130B21).copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth().height(62.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val icons = listOf(
                                Icons.Default.CalendarMonth,
                                Icons.Default.Calculate,
                                Icons.Default.LocationOn,
                                Icons.Default.FitnessCenter,
                                Icons.Default.EditNote
                            )
                            icons.forEachIndexed { index, icon ->
                                val isSelected = currentTab == index
                                IconButton(
                                    onClick = { currentTab = index },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) gradientBrush else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (isSelected) Color.White else Color(0xFF8F84A1),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// УНИВЕРСАЛЬНЫЙ ЛОГОТИП (ИЗОБРАЖЕНИЕ ИЛИ ТЕКСТ)
// ==========================================
@Composable
fun LogoHeaderView(context: Context, isLarge: Boolean) {
    val logoResId = remember {
        context.resources.getIdentifier("logo", "drawable", context.packageName)
    }

    if (logoResId != 0) {
        Image(
            painter = painterResource(id = logoResId),
            contentDescription = "Logo",
            modifier = Modifier
                .height(if (isLarge) 85.dp else 48.dp)
                .fillMaxWidth(if (isLarge) 0.85f else 0.7f),
            contentScale = ContentScale.Fit
        )
    } else {
        Text(
            text = "LORDNEXT",
            fontSize = if (isLarge) 36.sp else 24.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp,
            color = Color.White
        )
    }
}

// ==========================================
// 1. РАСПИСАНИЕ НА НЕДЕЛЮ (ИЗ БЛОКОВ)
// ==========================================
@Composable
fun ScheduleTab(
    scheduleMap: Map<String, DaySchedule>,
    library: List<Exercise>,
    cardBg: Color,
    cardBorder: Color,
    gradient: Brush
) {
    var selectedDay by remember { mutableStateOf("Пн") }
    var showBlockPicker by remember { mutableStateOf(false) }
    var repsInput by remember { mutableStateOf("4 x 15") }

    val days = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
    val currentDaySchedule = scheduleMap[selectedDay] ?: DaySchedule(selectedDay, mutableStateListOf())

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            days.forEach { day ->
                val isSel = day == selectedDay
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(2.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) Color(0xFFA855F7).copy(alpha = 0.28f) else Color.White.copy(alpha = 0.04f))
                        .border(1.dp, if (isSel) Color(0xFFC084FC) else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { selectedDay = day }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = day, color = if (isSel) Color.White else Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = currentDaySchedule.split, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    if (currentDaySchedule.items.isEmpty()) {
                        item {
                            Text("Нет запланированных тренировок", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 20.dp))
                        }
                    }
                    itemsIndexed(currentDaySchedule.items) { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.done,
                                onCheckedChange = { item.done = it },
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFC084FC))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("${item.reps} • ${item.muscle}", color = Color(0xFFC084FC), fontSize = 11.sp)
                            }
                            IconButton(onClick = { currentDaySchedule.items.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Button(
                    onClick = { showBlockPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().background(gradient, RoundedCornerShape(14.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                        Text("＋ Добавить упражнение из блоков", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showBlockPicker) {
        AlertDialog(
            onDismissRequest = { showBlockPicker = false },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBlockPicker = false }) { Text("Закрыть", color = Color.White) }
            },
            title = { Text("Выберите блок", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(
                        value = repsInput,
                        onValueChange = { repsInput = it },
                        label = { Text("Подходы и повторы") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        if (library.isEmpty()) {
                            item { Text("Сначала создайте упражнение во вкладке 'Упражнения'", color = Color.Gray, fontSize = 12.sp) }
                        }
                        itemsIndexed(library) { _, ex ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentDaySchedule.items.add(WorkoutItem(ex.id, ex.title, repsInput, ex.muscle))
                                        showBlockPicker = false
                                    }
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(ex.title, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(ex.muscle, color = Color.Gray, fontSize = 11.sp)
                                }
                                Text("+ Вставить", color = Color(0xFFC084FC), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            containerColor = Color(0xFF1A112B)
        )
    }
}

// ==========================================
// 2. КАЛЬКУЛЯТОР КАЛОРИЙ (КМ И ВРЕМЯ)
// ==========================================
@Composable
fun CalculatorTab(cardBg: Color, cardBorder: Color, gradient: Brush) {
    var modeKm by remember { mutableStateOf(true) }
    var selectedSport by remember { mutableStateOf("run") }
    var distOrTimeInput by remember { mutableStateOf("5.0") }
    var weightInput by remember { mutableStateOf("70") }

    val weight = weightInput.toDoubleOrNull() ?: 70.0
    val value = distOrTimeInput.toDoubleOrNull() ?: 0.0

    val calories = if (modeKm) {
        val coef = when (selectedSport) {
            "run" -> 1.03 * weight
            "walk" -> 0.72 * weight
            "bike" -> 0.35 * weight
            else -> 0.88 * weight
        }
        (coef * value).toInt()
    } else {
        val met = when (selectedSport) {
            "run" -> 9.8
            "walk" -> 4.0
            "bike" -> 7.5
            else -> 8.0
        }
        ((met * 3.5 * weight / 200.0) * value).toInt()
    }

    Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Калькулятор расхода энергии", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(12.dp)).padding(3.dp)) {
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (modeKm) Color(0xFFA855F7) else Color.Transparent).clickable { modeKm = true }.padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("По расстоянию (КМ)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (!modeKm) Color(0xFFA855F7) else Color.Transparent).clickable { modeKm = false }.padding(8.dp),
                    contentAlignment = Alignment.Center
                ) { Text("По времени (Мин)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = distOrTimeInput,
                onValueChange = { distOrTimeInput = it },
                label = { Text(if (modeKm) "Дистанция (КМ)" else "Время (Минут)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = weightInput,
                onValueChange = { weightInput = it },
                label = { Text("Вес тела (кг)") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier.fillMaxWidth().background(gradient, RoundedCornerShape(18.dp)).padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$calories", fontSize = 42.sp, fontWeight = FontWeight.Black, color = Color.White)
                    Text("ккал сожжено", fontSize = 13.sp, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
    }
}

// ==========================================
// 3. ШАГОМЕР И СПУТНИКОВЫЙ GPS ТРЕКЕР
// ==========================================
@Composable
fun GpsTrackerTab(
    gpsHistory: MutableList<GpsRecord>,
    cardBg: Color,
    cardBorder: Color,
    gradient: Brush,
    context: Context
) {
    var isTracking by remember { mutableStateOf(false) }
    var secondsElapsed by remember { mutableStateOf(0) }
    var distanceKm by remember { mutableStateOf(0.0) }
    var sportType by remember { mutableStateOf("Бег") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var trackNameInput by remember { mutableStateOf("") }

    val locationManager = remember { context.getSystemService(Context.LOCATION_SERVICE) as LocationManager }
    var previousLocation by remember { mutableStateOf<Location?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true
        if (granted) isTracking = true
    }

    LaunchedEffect(isTracking) {
        while (isTracking) {
            delay(1000)
            secondsElapsed++
        }
    }

    DisposableEffect(isTracking) {
        val listener = LocationListener { loc ->
            if (isTracking) {
                previousLocation?.let { prev ->
                    val meters = prev.distanceTo(loc)
                    if (meters > 2.5f) { // Отсекаем шум GPS
                        distanceKm += meters / 1000.0
                    }
                }
                previousLocation = loc
            }
        }
        if (isTracking && ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 1.5f, listener)
        }
        onDispose { locationManager.removeUpdates(listener) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(shape = RoundedCornerShape(20.dp), color = cardBg, border = BorderStroke(1.dp, cardBorder), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Спутниковый GPS Шагомер/Трекер", color = Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(10.dp))

                Text(String.format("%.2f", distanceKm), fontSize = 54.sp, fontWeight = FontWeight.Black, color = Color.White)
                Text("КИЛОМЕТРОВ", fontSize = 12.sp, color = Color(0xFFC084FC), fontWeight = FontWeight.Bold)

                Spacer(modifier = Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    val m = secondsElapsed / 60
                    val s = secondsElapsed % 60
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Время", color = Color.Gray, fontSize = 10.sp)
                        Text(String.format("%02d:%02d", m, s), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Калории", color = Color.Gray, fontSize = 10.sp)
                        Text("${(distanceKm * 65).toInt()} ккал", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isTracking) {
                        Button(
                            onClick = {
                                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) isTracking = true else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Старт") }
                    } else {
                        Button(onClick = { isTracking = false }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)), modifier = Modifier.weight(1f)) { Text("Пауза") }
                        Button(
                            onClick = {
                                isTracking = false
                                trackNameInput = "$sportType ${String.format("%.2f", distanceKm)} км"
                                showSaveDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            modifier = Modifier.weight(1f)
                        ) { Text("Стоп") }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text("История активности:", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold)

        LazyColumn(modifier = Modifier.weight(1f)) {
            if (gpsHistory.isEmpty()) {
                item { Text("История пуста. Начните первую пробежку!", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(14.dp)) }
            }
            itemsIndexed(gpsHistory) { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(Color.White.copy(alpha = 0.04f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("${item.distanceKm} км • ${item.minutes} мин • ${item.calories} ккал", color = Color(0xFFC084FC), fontSize = 11.sp)
                    }
                    IconButton(onClick = { gpsHistory.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Gray)
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    gpsHistory.add(0, GpsRecord(System.currentTimeMillis().toString(), trackNameInput, distanceKm, secondsElapsed / 60, (distanceKm * 65).toInt(), sportType, "Сегодня"))
                    distanceKm = 0.0; secondsElapsed = 0; showSaveDialog = false
                }) { Text("Сохранить", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { distanceKm = 0.0; secondsElapsed = 0; showSaveDialog = false }) { Text("Удалить", color = Color.Red) }
            },
            title = { Text("Сохранить маршрут?", color = Color.White) },
            text = {
                OutlinedTextField(
                    value = trackNameInput,
                    onValueChange = { trackNameInput = it },
                    label = { Text("Название (например: Бег вокруг дома 10 км)") }
                )
            },
            containerColor = Color(0xFF1A112B)
        )
    }
}

// ==========================================
// 4. БАНК УПРАЖНЕНИЙ
// ==========================================
@Composable
fun ExerciseLibraryTab(
    library: MutableList<Exercise>,
    cardBg: Color,
    cardBorder: Color,
    gradient: Brush
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> imageUri = uri }

    Column(modifier = Modifier.fillMaxSize()) {
        Button(
            onClick = { showCreateDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
            contentPadding = PaddingValues()
        ) {
            Box(modifier = Modifier.fillMaxWidth().background(gradient, RoundedCornerShape(14.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                Text("＋ Создать упражнение в банк", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (library.isEmpty()) {
                item { Text("В базе пока нет упражнений", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(20.dp)) }
            }
            itemsIndexed(library) { idx, ex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(cardBg, RoundedCornerShape(14.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ex.title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(ex.desc, color = Color.Gray, fontSize = 11.sp)
                        Text(ex.muscle, color = Color(0xFFC084FC), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { library.removeAt(idx) }) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Gray)
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        library.add(0, Exercise(System.currentTimeMillis().toString(), title, muscle, desc, imageUri))
                        title = ""; muscle = ""; desc = ""; imageUri = null; showCreateDialog = false
                    }
                }) { Text("Создать", color = Color.White) }
            },
            title = { Text("Новое упражнение", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Название") })
                    OutlinedTextField(value = muscle, onValueChange = { muscle = it }, label = { Text("Группа мышц") })
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Подходы / Характеристика") })
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(onClick = { photoPicker.launch("image/*") }) { Text("📷 Выбрать фото") }
                }
            },
            containerColor = Color(0xFF1A112B)
        )
    }
}

// ==========================================
// 5. ЗАМЕТКИ С ФОТОГРАФИЯМИ
// ==========================================
@Composable
fun NotesTab(
    notes: MutableList<NoteItem>,
    cardBg: Color,
    cardBorder: Color,
    gradient: Brush,
    context: Context
) {
    var showDialog by remember { mutableStateOf(false) }
    var noteTitle by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var noteImageUri by remember { mutableStateOf<Uri?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> noteImageUri = uri }

    Column(modifier = Modifier.fillMaxSize()) {
        Button(
            onClick = { showDialog = true },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
            contentPadding = PaddingValues()
        ) {
            Box(modifier = Modifier.fillMaxWidth().background(gradient, RoundedCornerShape(14.dp)).padding(14.dp), contentAlignment = Alignment.Center) {
                Text("✍️ Новая заметка с фото", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            if (notes.isEmpty()) {
                item { Text("Заметок пока нет", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(20.dp)) }
            }
            itemsIndexed(notes) { idx, note ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .background(cardBg, RoundedCornerShape(14.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    note.imageUri?.let { uri ->
                        loadBitmapFromUri(context, uri)?.let { bmp ->
                            Image(bitmap = bmp, contentDescription = null, modifier = Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(note.title, color = Color.White, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { notes.removeAt(idx) }) { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Gray) }
                    }
                    Text(note.text, color = Color(0xFFA79BB7), fontSize = 12.sp)
                    Text(note.date, color = Color.Gray, fontSize = 9.sp)
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    if (noteTitle.isNotBlank() || noteText.isNotBlank()) {
                        notes.add(0, NoteItem(System.currentTimeMillis().toString(), noteTitle, noteText, noteImageUri, "Сегодня"))
                        noteTitle = ""; noteText = ""; noteImageUri = null; showDialog = false
                    }
                }) { Text("Сохранить", color = Color.White) }
            },
            title = { Text("Заметка", color = Color.White) },
            text = {
                Column {
                    OutlinedTextField(value = noteTitle, onValueChange = { noteTitle = it }, label = { Text("Заголовок") })
                    OutlinedTextField(value = noteText, onValueChange = { noteText = it }, label = { Text("Текст заметки") })
                    Spacer(modifier = Modifier.height(6.dp))
                    Button(onClick = { photoPicker.launch("image/*") }) { Text("📷 Прикрепить фото") }
                }
            },
            containerColor = Color(0xFF1A112B)
        )
    }
}

// Загрузка фото из галереи Android
fun loadBitmapFromUri(context: Context, uri: Uri): androidx.compose.ui.graphics.ImageBitmap? {
    return try {
        val stream: InputStream? = context.contentResolver.openInputStream(uri)
        BitmapFactory.decodeStream(stream)?.asImageBitmap()
    } catch (_: Exception) { null }
}
