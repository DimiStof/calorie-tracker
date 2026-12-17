@file:OptIn(ExperimentalMaterial3Api::class)

package com.calorietracker.app

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = AppState(this)
        setContent { CalorieTheme { App(state) } }
    }
}

@Composable
fun CalorieTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()
    MaterialTheme(colorScheme = scheme, content = content)
}

// ---------- helpers ----------

fun parseNum(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()
fun fmtKcal(d: Double): String = Math.round(d).toString()
fun fmtKpg(d: Double): String = String.format(Locale.US, "%.2f", d)
fun fmtGrams(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else String.format(Locale.US, "%.1f", d)

fun dateLabel(date: LocalDate): String {
    val base = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(date)
    return if (date == LocalDate.now()) "Today, $base" else base
}

sealed interface Overlay {
    object None : Overlay
    data class AddEntry(val preselect: Food? = null) : Overlay
    data class FoodEdit(val food: Food?) : Overlay
    data class MealEdit(val meal: Meal?) : Overlay
    data class Scan(val returnToAdd: Boolean) : Overlay
}

// ---------- root ----------

@Composable
fun App(state: AppState) {
    var tab by remember { mutableIntStateOf(0) }
    var overlay by remember { mutableStateOf<Overlay>(Overlay.None) }
    var date by remember { mutableStateOf(LocalDate.now()) }

    BackHandler(enabled = overlay != Overlay.None) { overlay = Overlay.None }

    Surface(Modifier.fillMaxSize()) {
        when (val o = overlay) {
            Overlay.None -> MainScaffold(
                state = state,
                tab = tab,
                onTab = { tab = it },
                date = date,
                onDate = { date = it },
                onOverlay = { overlay = it }
            )
            is Overlay.AddEntry -> AddEntryScreen(
                state = state,
                date = date,
                preselect = o.preselect,
                onBack = { overlay = Overlay.None },
                onScan = { overlay = Overlay.Scan(returnToAdd = true) }
            )
            is Overlay.FoodEdit -> FoodEditScreen(
                state = state,
                food = o.food,
                onBack = { overlay = Overlay.None }
            )
            is Overlay.MealEdit -> MealEditScreen(
                state = state,
                meal = o.meal,
                onBack = { overlay = Overlay.None }
            )
            is Overlay.Scan -> ScanScreen(
                state = state,
                onBack = { overlay = Overlay.None },
                onSaved = { food ->
                    overlay = if (o.returnToAdd) Overlay.AddEntry(food) else Overlay.None
                }
            )
        }
    }
}

@Composable
fun MainScaffold(
    state: AppState,
    tab: Int,
    onTab: (Int) -> Unit,
    date: LocalDate,
    onDate: (LocalDate) -> Unit,
    onOverlay: (Overlay) -> Unit
) {
    val tabs = listOf("Today", "Foods", "Meals")
    val icons = listOf(Icons.Default.Home, Icons.Default.ShoppingCart, Icons.Default.Menu)
    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, label ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { onTab(i) },
                        icon = { Icon(icons[i], contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        },
        floatingActionButton = {
            when (tab) {
                0 -> ExtendedFloatingActionButton(
                    onClick = { onOverlay(Overlay.AddEntry()) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Add food") }
                )
                1 -> ExtendedFloatingActionButton(
                    onClick = { onOverlay(Overlay.FoodEdit(null)) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("New food") }
                )
                else -> ExtendedFloatingActionButton(
                    onClick = { onOverlay(Overlay.MealEdit(null)) },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("New meal") }
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> TodayScreen(state, date, onDate)
                1 -> FoodsScreen(state, onOverlay)
                else -> MealsScreen(state, date, onOverlay)
            }
        }
    }
}

@Composable
fun ScreenFrame(
    title: String,
    onBack: () -> Unit,
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (scroll) Modifier.verticalScroll(scrollState) else Modifier),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun NumField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

// ---------- Today ----------

@Composable
fun TodayScreen(state: AppState, date: LocalDate, onDate: (LocalDate) -> Unit) {
    val iso = date.toString()
    val entries = state.log.filter { it.date == iso }
    val total = entries.sumOf { it.kcal }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = { onDate(date.minusDays(1)) }) { Text("<") }
            Text(dateLabel(date), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { onDate(date.plusDays(1)) }) { Text(">") }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Total calories", style = MaterialTheme.typography.labelLarge)
                Text("${fmtKcal(total)} kcal", style = MaterialTheme.typography.displaySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (entries.isEmpty()) {
            Text("Nothing logged yet. Tap Add food.", style = MaterialTheme.typography.bodyMedium)
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(entries, key = { it.id }) { e ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.name, style = MaterialTheme.typography.bodyLarge)
                        if (e.grams != null) {
                            Text("${fmtGrams(e.grams)} g", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Text("${fmtKcal(e.kcal)} kcal", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { state.deleteLog(e.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                }
            }
        }
    }
}

// ---------- Add entry ----------

@Composable
fun AddEntryScreen(
    state: AppState,
    date: LocalDate,
    preselect: Food?,
    onBack: () -> Unit,
    onScan: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) }
    ScreenFrame("Add food", onBack, scroll = mode == 1) {
        TabRow(selectedTabIndex = mode) {
            Tab(selected = mode == 0, onClick = { mode = 0 }, text = { Text("Saved food") })
            Tab(selected = mode == 1, onClick = { mode = 1 }, text = { Text("Quick / manual") })
        }
        if (mode == 0) {
            SavedFoodPicker(state, date, preselect, onDone = onBack, onScan = onScan)
        } else {
            ManualEntry(state, date, onDone = onBack)
        }
    }
}

@Composable
fun ColumnScope.SavedFoodPicker(
    state: AppState,
    date: LocalDate,
    preselect: Food?,
    onDone: () -> Unit,
    onScan: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(preselect) }
    var gramsText by remember { mutableStateOf("") }

    OutlinedButton(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
        Text("Scan a label to add a new food")
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search saved foods") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    if (state.foods.isEmpty()) {
        Text(
            "No saved foods yet. Use Quick / manual, scan a label, or add one in the Foods tab.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
    val matches = state.foods
        .filter { it.name.contains(query, ignoreCase = true) }
        .sortedBy { it.name.lowercase() }
    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
        items(matches, key = { it.id }) { f ->
            val isSelected = selected?.id == f.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .clickable { selected = f }
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(f.name)
                Text("${fmtKcal(f.kcalPerGram * 100)} kcal / 100 g")
            }
        }
    }
    val sel = selected
    if (sel != null) {
        val g = parseNum(gramsText)
        NumField(gramsText, { gramsText = it }, "Grams of ${sel.name}")
        if (g != null && g > 0) {
            Text(
                "${fmtKcal(g * sel.kcalPerGram)} kcal",
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Button(
            enabled = g != null && g > 0,
            onClick = {
                if (g != null && g > 0) {
                    state.addLog(
                        LogEntry(
                            date = date.toString(),
                            name = sel.name,
                            grams = g,
                            kcal = g * sel.kcalPerGram
                        )
                    )
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Add to ${dateLabel(date)}") }
    }
}

@Composable
fun ManualEntry(state: AppState, date: LocalDate, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var kcalText by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }
    var save by remember { mutableStateOf(false) }

    val kcal = parseNum(kcalText)
    val grams = parseNum(gramsText)
    val canSave = kcal != null && grams != null && grams > 0 && name.isNotBlank()

    OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    NumField(kcalText, { kcalText = it }, "Calories (kcal)")
    NumField(gramsText, { gramsText = it }, "Grams (optional)")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = save && canSave,
            onCheckedChange = { save = it },
            enabled = canSave
        )
        val perGram = if (canSave) fmtKpg(kcal!! / grams!!) else "-"
        Text("Save to my foods ($perGram kcal per gram)")
    }
    Button(
        enabled = kcal != null && kcal >= 0,
        onClick = {
            if (kcal != null && kcal >= 0) {
                if (save && canSave) {
                    state.upsertFood(Food(name = name.trim(), kcalPerGram = kcal / grams!!))
                }
                state.addLog(
                    LogEntry(
                        date = date.toString(),
                        name = name.trim().ifBlank { "Food" },
                        grams = grams,
                        kcal = kcal
                    )
                )
                onDone()
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { Text("Add to ${dateLabel(date)}") }
}

// ---------- Foods ----------

@Composable
fun FoodsScreen(state: AppState, onOverlay: (Overlay) -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedButton(
            onClick = { onOverlay(Overlay.Scan(returnToAdd = false)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Scan a label") }
        Spacer(Modifier.height(8.dp))
        if (state.foods.isEmpty()) {
            Text(
                "Saved foods keep their calories per gram so you only enter them once.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(state.foods.sortedBy { it.name.lowercase() }, key = { it.id }) { f ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOverlay(Overlay.FoodEdit(f)) }
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(f.name, style = MaterialTheme.typography.bodyLarge)
                    Text("${fmtKpg(f.kcalPerGram)} kcal/g  (${fmtKcal(f.kcalPerGram * 100)} per 100 g)")
                }
            }
        }
    }
}

@Composable
fun FoodEditScreen(state: AppState, food: Food?, onBack: () -> Unit) {
    var name by remember { mutableStateOf(food?.name ?: "") }
    var per100 by remember { mutableStateOf(true) }
    var valueText by remember {
        mutableStateOf(if (food != null) fmtGrams(food.kcalPerGram * 100) else "")
    }

    fun switchBasis(toPer100: Boolean) {
        val v = parseNum(valueText)
        if (v != null && toPer100 != per100) {
            valueText = if (toPer100) fmtGrams(v * 100)
            else String.format(Locale.US, "%.3f", v / 100)
        }
        per100 = toPer100
    }

    val v = parseNum(valueText)
    val kpg = if (v == null) null else if (per100) v / 100 else v

    ScreenFrame(if (food == null) "New food" else "Edit food", onBack) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = per100, onClick = { switchBasis(true) })
            Text("Calories per 100 g")
            Spacer(Modifier.width(16.dp))
            RadioButton(selected = !per100, onClick = { switchBasis(false) })
            Text("Calories per 1 g")
        }
        NumField(valueText, { valueText = it }, if (per100) "kcal per 100 g" else "kcal per gram")
        if (kpg != null) {
            Text("= ${String.format(Locale.US, "%.3f", kpg)} kcal per gram")
        }
        Button(
            enabled = kpg != null && kpg >= 0 && name.isNotBlank(),
            onClick = {
                if (kpg != null && kpg >= 0 && name.isNotBlank()) {
                    state.upsertFood(
                        Food(
                            id = food?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            kcalPerGram = kpg
                        )
                    )
                    onBack()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save") }
        if (food != null) {
            OutlinedButton(
                onClick = {
                    state.deleteFood(food.id)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Delete food") }
        }
    }
}

// ---------- Meals ----------

@Composable
fun MealsScreen(state: AppState, date: LocalDate, onOverlay: (Overlay) -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (state.meals.isEmpty()) {
            Text(
                "Save a meal once, then add it to any day with one tap.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.meals, key = { it.id }) { m ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(m.name, style = MaterialTheme.typography.titleMedium)
                            Text("${fmtKcal(m.kcal)} kcal", style = MaterialTheme.typography.titleMedium)
                        }
                        m.items.forEach { i ->
                            Text(
                                "${i.name}  ${fmtGrams(i.grams)} g  -  ${fmtKcal(i.kcal)} kcal",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Row {
                            TextButton(onClick = {
                                state.addLog(
                                    LogEntry(
                                        date = date.toString(),
                                        name = m.name,
                                        grams = m.grams,
                                        kcal = m.kcal
                                    )
                                )
                                Toast.makeText(
                                    ctx,
                                    "Added ${m.name} to ${dateLabel(date)}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }) { Text("Add to ${dateLabel(date)}") }
                            TextButton(onClick = { onOverlay(Overlay.MealEdit(m)) }) { Text("Edit") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MealEditScreen(state: AppState, meal: Meal?, onBack: () -> Unit) {
    var name by remember { mutableStateOf(meal?.name ?: "") }
    val items = remember {
        mutableStateListOf<MealItem>().also { list -> meal?.let { list.addAll(it.items) } }
    }

    var pick by remember { mutableStateOf<Food?>(null) }
    var custom by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customKcal100 by remember { mutableStateOf("") }
    var gramsText by remember { mutableStateOf("") }

    ScreenFrame(if (meal == null) "New meal" else "Edit meal", onBack) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Meal name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text("Ingredients", style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) Text("No ingredients yet.", style = MaterialTheme.typography.bodySmall)
        items.forEachIndexed { idx, i ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(i.name)
                    Text("${fmtGrams(i.grams)} g", style = MaterialTheme.typography.bodySmall)
                }
                Text("${fmtKcal(i.kcal)} kcal")
                IconButton(onClick = { items.removeAt(idx) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove")
                }
            }
        }
        Text(
            "Meal total: ${fmtKcal(items.sumOf { it.kcal })} kcal",
            style = MaterialTheme.typography.titleMedium
        )

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add ingredient", style = MaterialTheme.typography.titleSmall)
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (custom) "Custom ingredient" else pick?.name ?: "Choose a saved food")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Custom (type calories)") },
                            onClick = {
                                custom = true
                                pick = null
                                expanded = false
                            }
                        )
                        state.foods.sortedBy { it.name.lowercase() }.forEach { f ->
                            DropdownMenuItem(
                                text = { Text(f.name) },
                                onClick = {
                                    pick = f
                                    custom = false
                                    expanded = false
                                }
                            )
                        }
                    }
                }
                if (custom) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Ingredient name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    NumField(customKcal100, { customKcal100 = it }, "kcal per 100 g")
                }
                NumField(gramsText, { gramsText = it }, "Grams")

                val g = parseNum(gramsText)
                val kpg: Double? =
                    if (custom) parseNum(customKcal100)?.div(100) else pick?.kcalPerGram
                val itemName = if (custom) customName.trim() else (pick?.name ?: "")
                if (g != null && g > 0 && kpg != null) {
                    Text("${fmtKcal(g * kpg)} kcal")
                }
                Button(
                    enabled = g != null && g > 0 && kpg != null && itemName.isNotBlank(),
                    onClick = {
                        if (g != null && g > 0 && kpg != null && itemName.isNotBlank()) {
                            items.add(MealItem(itemName, g, kpg))
                            gramsText = ""
                            customName = ""
                            customKcal100 = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Add ingredient") }
            }
        }

        Button(
            enabled = name.isNotBlank() && items.isNotEmpty(),
            onClick = {
                state.upsertMeal(
                    Meal(
                        id = meal?.id ?: UUID.randomUUID().toString(),
                        name = name.trim(),
                        items = items.toList()
                    )
                )
                onBack()
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save meal") }
        if (meal != null) {
            OutlinedButton(
                onClick = {
                    state.deleteMeal(meal.id)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Delete meal") }
        }
    }
}

// ---------- Label scan ----------

fun runOcr(ctx: Context, uri: Uri, onResult: (String) -> Unit, onError: (String) -> Unit) {
    try {
        val image = InputImage.fromFilePath(ctx, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { onResult(it.text) }
            .addOnFailureListener { onError(it.message ?: "Could not read the photo") }
    } catch (e: Exception) {
        onError(e.message ?: "Could not open the photo")
    }
}

@Composable
fun ScanScreen(state: AppState, onBack: () -> Unit, onSaved: (Food) -> Unit) {
    val ctx = LocalContext.current
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var ocrText by remember { mutableStateOf<String?>(null) }
    var candidates by remember { mutableStateOf(listOf<Double>()) }
    var name by remember { mutableStateOf("") }
    var kcalText by remember { mutableStateOf("") }
    var per100 by remember { mutableStateOf(true) }
    var servingText by remember { mutableStateOf("") }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = photoUri
        if (ok && uri != null) {
            busy = true
            error = null
            runOcr(
                ctx, uri,
                onResult = { text ->
                    busy = false
                    ocrText = text
                    val parsed = LabelParser.parse(text)
                    candidates = parsed.kcalCandidates
                    kcalText = parsed.kcalCandidates.firstOrNull()?.let { fmtKcal(it) } ?: ""
                    per100 = parsed.mentionsPer100 || parsed.servingGrams == null
                    servingText = parsed.servingGrams?.let { fmtGrams(it) } ?: ""
                },
                onError = { msg ->
                    busy = false
                    error = msg
                }
            )
        }
    }

    fun takePhoto() {
        val dir = File(ctx.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "label_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        photoUri = uri
        launcher.launch(uri)
    }

    val kcal = parseNum(kcalText)
    val serving = parseNum(servingText)
    val kpg: Double? = when {
        kcal == null -> null
        per100 -> kcal / 100
        serving != null && serving > 0 -> kcal / serving
        else -> null
    }

    ScreenFrame("Scan a label", onBack) {
        Text(
            "Photograph the nutrition panel with the Energy / Calories row in view and well lit.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = { takePhoto() }, modifier = Modifier.fillMaxWidth()) {
            Text(if (ocrText == null) "Take photo of label" else "Retake photo")
        }
        if (busy) Text("Reading label...")
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        val text = ocrText
        if (text != null) {
            if (candidates.isEmpty()) {
                Text("I couldn't find calories on that photo. Type them below.")
            } else {
                Text("Calorie values found (tap the right one):")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    candidates.take(4).forEach { c ->
                        OutlinedButton(onClick = { kcalText = fmtKcal(c) }) {
                            Text("${fmtKcal(c)} kcal")
                        }
                    }
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Food name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            NumField(kcalText, { kcalText = it }, "Calories (kcal)")
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = per100, onClick = { per100 = true })
                Text("per 100 g")
                Spacer(Modifier.width(16.dp))
                RadioButton(selected = !per100, onClick = { per100 = false })
                Text("per serving")
            }
            if (!per100) NumField(servingText, { servingText = it }, "Serving size (g)")
            if (kpg != null) Text("= ${String.format(Locale.US, "%.3f", kpg)} kcal per gram")
            Button(
                enabled = kpg != null && name.isNotBlank(),
                onClick = {
                    if (kpg != null && name.isNotBlank()) {
                        val saved = state.upsertFood(Food(name = name.trim(), kcalPerGram = kpg))
                        onSaved(saved)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save food") }
            Text("What I read:", style = MaterialTheme.typography.labelMedium)
            Text(text.take(400), style = MaterialTheme.typography.bodySmall)
        }
    }
}
