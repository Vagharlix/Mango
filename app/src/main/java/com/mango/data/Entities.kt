package com.mango.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class Sex { MALE, FEMALE }

/** Physical-activity multipliers applied to Mifflin-St Jeor BMR (McArdle, Katch & Katch, Exercise Physiology). */
enum class ActivityLevel(val multiplier: Double, val label: String) {
    SEDENTARY(1.2, "Sedentary – desk job, little exercise"),
    LIGHT(1.375, "Light – 1-3 sessions / week"),
    MODERATE(1.55, "Moderate – 3-5 sessions / week"),
    VERY_ACTIVE(1.725, "Very active – 6-7 sessions / week"),
    ATHLETE(1.9, "Athlete – double sessions or physical job"),
}

enum class MealType(val label: String, val energyShare: Double) {
    BREAKFAST("Breakfast", 0.25),
    LUNCH("Lunch", 0.30),
    DINNER("Dinner", 0.30),
    SNACK("Snack", 0.15),
}

enum class MealStatus { PLANNED, COOKED, SKIPPED }

enum class FoodCategory { PRODUCE, PROTEIN, DAIRY, GRAIN, LEGUME, NUT_SEED, FAT_OIL, PANTRY, SPICE, OTHER }

/** Kitchen appliances some recipes or prep methods need (the user ticks what they have). */
enum class KitchenTool(val label: String) {
    PRESSURE_COOKER("Pressure cooker / Instant Pot"),
    DEEP_FRYER("Deep fryer"),
    AIR_FRYER("Air fryer"),
}

/** Whether the planner buys whole chickens and breaks them down instead of buying parts. */
enum class WholeChickenMode(val label: String, val description: String) {
    OFF("Off", "Buy chicken parts as needed"),
    WHEN_IT_FITS("When it fits", "Buy a whole bird when the week uses at least half of it"),
    ALWAYS("Always", "Buy a whole bird whenever chicken is on the menu – the rest goes in the freezer"),
}

@Serializable
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val age: Int = 30,
    val heightCm: Double = 175.0,
    val weightKg: Double = 70.0,
    val sex: Sex = Sex.MALE,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    /** ISO day of week, 1 = Monday … 7 = Sunday. */
    val groceryDay: Int = 7,
    val dislikedIngredients: List<String> = emptyList(),
    val southernHemisphere: Boolean = false,
    /** Number of different breakfasts rotated through a week. */
    val breakfastVariety: Int = 2,
    /** Spice-rack staples the user does NOT keep stocked (they then appear on shopping lists). */
    val stapleOptOut: List<String> = emptyList(),
    /** Breakfast recipes the rotation may use (empty = any breakfast). */
    val breakfastPicks: List<Long> = emptyList(),
    /** Carb types switched off (e.g. "quinoa"); recipes adapt to the remaining ones. */
    val carbOff: List<String> = emptyList(),
    /** Protein types switched off (e.g. "pork"); recipes adapt to the remaining ones. */
    val proteinOff: List<String> = emptyList(),
    /** Temporary replacements for items that can't be found (food → replacement) until [manualSwapsUntil]. */
    val manualSwaps: Map<String, String> = emptyMap(),
    val manualSwapsUntil: Long = 0,
    /** Whole chickens instead of parts: off, when the week uses most of the bird, or always. */
    val wholeChicken: WholeChickenMode = WholeChickenMode.WHEN_IT_FITS,
    /** Usual size of the whole chicken bought (kg); parts are counted as pieces, weights are only estimates. */
    val chickenKg: Double = 1.6,
    /** Appliances the user has (recipes and stock methods adapt). */
    val kitchen: List<KitchenTool> = emptyList(),
    /** Day a whole chicken was bought and still needs breaking down (0 = nothing to do). */
    val breakdownOn: Long = 0,
    /** Protein target in g per kg of body weight, picked by the user within [com.mango.domain.NutritionEngine.PROTEIN_CHOICES]. */
    val proteinPerKg: Double = 1.8,
)

/** Nutrients per 100 g. Values from USDA FoodData Central. */
@Serializable
@Entity(tableName = "foods", indices = [Index(value = ["name"], unique = true)])
data class Food(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: FoodCategory,
    val kcal: Double,
    val protein: Double,
    val carbs: Double,
    val fat: Double,
    val fiber: Double = 0.0,
    val vitaminC: Double = 0.0,
    val omega3: Double = 0.0,
    val shelfLifeDays: Int = 7,
    /** Allergen / dislike groups, e.g. "pork", "dairy", "nuts", "gluten". */
    val groups: List<String> = emptyList(),
    /** Months (1-12, northern hemisphere) when this produce is in season; empty = not seasonal. */
    val seasonMonths: List<Int> = emptyList(),
    val unitGrams: Double? = null,
    val unitName: String? = null,
    val isUserAdded: Boolean = false,
    /** Interchangeable-ingredient group (e.g. "beans"): one member is used for the whole week. */
    val swapGroup: String? = null,
    /** Spice or long-life staple kept in the spice rack rather than bought per week. */
    val isStaple: Boolean = false,
    /** Carb type the user can switch off (rice, pasta, potatoes…). */
    val carbType: String? = null,
    /** Protein type the user can switch off (chicken, beef, pork, fish…). */
    val proteinType: String? = null,
    /** Family of similar produce offered as replacements when an item can't be found. */
    val family: String? = null,
)

/** Local barcode cache: maps a scanned product to a food in the catalog (generic or created from Open Food Facts). */
@Serializable
@Entity(tableName = "barcode_products")
data class BarcodeProduct(
    @PrimaryKey val barcode: String,
    val productName: String,
    val foodId: Long,
)

@Entity(tableName = "pantry", indices = [Index("foodId")])
data class PantryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val foodId: Long,
    val grams: Double,
    val expiresOnEpochDay: Long,
    val addedOnEpochDay: Long,
    /** In the freezer: keeps for months (quality), needs a night in the fridge before use. */
    val frozen: Boolean = false,
)

@Serializable
data class RecipeIngredient(val food: String, val grams: Double)

@Serializable
data class Nutrients(
    val kcal: Double = 0.0,
    val protein: Double = 0.0,
    val carbs: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val vitaminC: Double = 0.0,
    val omega3: Double = 0.0,
) {
    operator fun plus(o: Nutrients) = Nutrients(
        kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat,
        fiber + o.fiber, vitaminC + o.vitaminC, omega3 + o.omega3,
    )

    operator fun times(k: Double) = Nutrients(
        kcal * k, protein * k, carbs * k, fat * k, fiber * k, vitaminC * k, omega3 * k,
    )
}

@Serializable
@Entity(tableName = "recipes")
data class Recipe(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mealType: MealType,
    val cuisine: String = "",
    val servings: Int = 1,
    val prepMinutes: Int = 20,
    val ingredients: List<RecipeIngredient> = emptyList(),
    val steps: List<String> = emptyList(),
    /** Cached per-serving nutrients, recomputed from [ingredients] on seed and on every edit. */
    @Embedded(prefix = "ps_") val perServing: Nutrients = Nutrients(),
    val isCustom: Boolean = false,
    val isUserModified: Boolean = false,
    val isHidden: Boolean = false,
    /** How many main meals one cooking session can cover (1 = cook fresh each time). */
    val batchMeals: Int = 1,
    /** Reference the recipe was written from (e.g. a Guardian or GialloZafferano classic); empty = Mango original. */
    val source: String = "",
    /** Appliances this recipe needs – any one of them (e.g. deep fryer or air fryer); empty = none. */
    val needsAny: List<KitchenTool> = emptyList(),
)

/** One planned meal. Composite key keeps exactly one slot per day and meal type. */
@Serializable
@Entity(tableName = "meal_slots", primaryKeys = ["epochDay", "mealType"])
data class MealSlot(
    val epochDay: Long,
    val mealType: MealType,
    val recipeId: Long,
    val portions: Double,
    val status: MealStatus = MealStatus.PLANNED,
    /** Ingredient substitutions for this meal (recipe food → food actually used), see MealPlanner.consolidate. */
    val swaps: Map<String, String> = emptyMap(),
    /** Shared by all meals of one batch-cooking session; 0 = not batch cooked. */
    val batchId: Long = 0,
    /** True for the meals eaten from a batch cooked earlier (no cooking, no extra pantry deduction). */
    val isLeftover: Boolean = false,
)

/**
 * What Mango 1 knew about climbing, kept aside when the training moved to its own app (Klimb): the climbing part of
 * a Mango 1 backup, as JSON. Mango only stores it and writes it to a file on request.
 */
@Entity(tableName = "climbing_export")
data class ClimbingExport(@PrimaryKey val id: Int = 1, val json: String)
