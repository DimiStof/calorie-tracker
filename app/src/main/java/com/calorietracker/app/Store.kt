package com.calorietracker.app

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A food you've saved, with its calories per single gram. */
data class Food(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val kcalPerGram: Double
)

data class MealItem(val name: String, val grams: Double, val kcalPerGram: Double) {
    val kcal: Double get() = grams * kcalPerGram
}

data class Meal(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val items: List<MealItem>
) {
    val kcal: Double get() = items.sumOf { it.kcal }
    val grams: Double get() = items.sumOf { it.grams }
}

/** One thing eaten on a given day. date is ISO yyyy-MM-dd. */
data class LogEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val name: String,
    val grams: Double?,
    val kcal: Double
)

/** All app data, held in observable lists and persisted to SharedPreferences as JSON. */
class AppState(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences("calorie_tracker", Context.MODE_PRIVATE)

    val foods = mutableStateListOf<Food>()
    val meals = mutableStateListOf<Meal>()
    val log = mutableStateListOf<LogEntry>()

    init {
        runCatching {
            val a = JSONArray(prefs.getString("foods", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                foods.add(Food(o.getString("id"), o.getString("name"), o.getDouble("kpg")))
            }
        }
        runCatching {
            val a = JSONArray(prefs.getString("meals", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val itemsJson = o.getJSONArray("items")
                val items = ArrayList<MealItem>()
                for (j in 0 until itemsJson.length()) {
                    val ij = itemsJson.getJSONObject(j)
                    items.add(MealItem(ij.getString("n"), ij.getDouble("g"), ij.getDouble("k")))
                }
                meals.add(Meal(o.getString("id"), o.getString("name"), items))
            }
        }
        runCatching {
            val a = JSONArray(prefs.getString("log", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                log.add(
                    LogEntry(
                        id = o.getString("id"),
                        date = o.getString("date"),
                        name = o.getString("name"),
                        grams = if (o.isNull("grams")) null else o.getDouble("grams"),
                        kcal = o.getDouble("kcal")
                    )
                )
            }
        }
    }

    private fun saveFoods() {
        val a = JSONArray()
        foods.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("kpg", it.kcalPerGram))
        }
        prefs.edit().putString("foods", a.toString()).apply()
    }

    private fun saveMeals() {
        val a = JSONArray()
        meals.forEach { m ->
            val items = JSONArray()
            m.items.forEach { i ->
                items.put(JSONObject().put("n", i.name).put("g", i.grams).put("k", i.kcalPerGram))
            }
            a.put(JSONObject().put("id", m.id).put("name", m.name).put("items", items))
        }
        prefs.edit().putString("meals", a.toString()).apply()
    }

    private fun saveLog() {
        val a = JSONArray()
        log.forEach { e ->
            a.put(
                JSONObject()
                    .put("id", e.id)
                    .put("date", e.date)
                    .put("name", e.name)
                    .put("grams", e.grams ?: JSONObject.NULL)
                    .put("kcal", e.kcal)
            )
        }
        prefs.edit().putString("log", a.toString()).apply()
    }

    /** Adds the food, or updates it if the id or name (ignoring case) already exists. */
    fun upsertFood(food: Food): Food {
        val idx = foods.indexOfFirst {
            it.id == food.id || it.name.equals(food.name, ignoreCase = true)
        }
        val saved = if (idx >= 0) food.copy(id = foods[idx].id) else food
        if (idx >= 0) foods[idx] = saved else foods.add(saved)
        saveFoods()
        return saved
    }

    fun deleteFood(id: String) {
        foods.removeAll { it.id == id }
        saveFoods()
    }

    fun upsertMeal(meal: Meal) {
        val idx = meals.indexOfFirst { it.id == meal.id }
        if (idx >= 0) meals[idx] = meal else meals.add(meal)
        saveMeals()
    }

    fun deleteMeal(id: String) {
        meals.removeAll { it.id == id }
        saveMeals()
    }

    fun addLog(entry: LogEntry) {
        log.add(entry)
        saveLog()
    }

    fun deleteLog(id: String) {
        log.removeAll { it.id == id }
        saveLog()
    }

    fun totalFor(isoDate: String): Double =
        log.filter { it.date == isoDate }.sumOf { it.kcal }
}
