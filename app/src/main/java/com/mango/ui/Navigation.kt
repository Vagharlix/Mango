package com.mango.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

object Routes {
    const val MEALS = "meals"
    const val GROCERY = "grocery"
    const val PANTRY = "pantry"
    const val OPTIONS = "options"
    const val BODY = "options/body"
    const val DISLIKES = "options/dislikes"
    const val ABOUT = "options/about"
    const val BACKUP = "options/backup"
    const val KITCHEN = "options/kitchen"
    const val KLIMB = "options/klimb"
    const val SCANNER = "scanner"
    const val RECIPES = "recipes"
    const val RECIPE = "recipe/{id}?portions={portions}&swaps={swaps}"
    const val EDITOR = "editor/{id}"
    const val STAPLES = "staples"
    const val FOOD_PREFS = "foodprefs"
    fun recipe(id: Long, portions: Double? = null, swaps: Map<String, String> = emptyMap()) =
        "recipe/$id?portions=${portions ?: 1.0}&swaps=" + Uri.encode(swaps.entries.joinToString("|") { "${it.key}>${it.value}" })

    fun decodeSwaps(raw: String?): Map<String, String> =
        raw.orEmpty().split('|').mapNotNull { e -> e.split('>').takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    fun editor(id: Long) = "editor/$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.MEALS, "Meals", Icons.Filled.Restaurant),
    Tab(Routes.GROCERY, "Grocery", Icons.Filled.ShoppingCart),
    Tab(Routes.PANTRY, "Pantry", Icons.Filled.Kitchen),
    Tab(Routes.OPTIONS, "Options", Icons.Filled.Settings),
)

@Composable
fun MangoNavHost() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.MEALS, modifier = Modifier.padding(padding)) {
            composable(Routes.MEALS) {
                MealsScreen(
                    onOpenRecipe = { id, portions, swaps -> nav.navigate(Routes.recipe(id, portions, swaps)) },
                    onOpenRecipes = { nav.navigate(Routes.RECIPES) },
                    onOpenGrocery = { nav.switchTab(Routes.GROCERY) },
                    onSetupProfile = { nav.navigate(Routes.BODY) },
                )
            }
            composable(Routes.GROCERY) {
                GroceryScreen(
                    onOpenRecipe = { id, portions, swaps -> nav.navigate(Routes.recipe(id, portions, swaps)) },
                    onOpenFoodPrefs = { nav.navigate(Routes.FOOD_PREFS) },
                )
            }
            composable(Routes.PANTRY) {
                PantryScreen(onScan = { nav.navigate(Routes.SCANNER) }, onOpenStaples = { nav.navigate(Routes.STAPLES) })
            }
            composable(Routes.STAPLES) { StaplesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.OPTIONS) {
                OptionsScreen(
                    onOpenBody = { nav.navigate(Routes.BODY) },
                    onOpenFoodPrefs = { nav.navigate(Routes.FOOD_PREFS) },
                    onOpenDislikes = { nav.navigate(Routes.DISLIKES) },
                    onOpenStaples = { nav.navigate(Routes.STAPLES) },
                    onOpenAbout = { nav.navigate(Routes.ABOUT) },
                    onOpenBackup = { nav.navigate(Routes.BACKUP) },
                    onOpenKitchen = { nav.navigate(Routes.KITCHEN) },
                    onOpenKlimb = { nav.navigate(Routes.KLIMB) },
                )
            }
            composable(Routes.BODY) { BodyScreen(onBack = { nav.popBackStack() }, onRestore = { nav.navigate(Routes.BACKUP) }) }
            composable(Routes.DISLIKES) { DislikesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.KLIMB) { KlimbExportScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.BACKUP) { BackupScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.KITCHEN) { KitchenScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.FOOD_PREFS) { FoodPreferencesScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SCANNER) { ScannerScreen(onDone = { nav.popBackStack() }) }
            composable(Routes.RECIPES) {
                RecipesScreen(
                    onOpen = { nav.navigate(Routes.recipe(it)) },
                    onCreate = { nav.navigate(Routes.editor(0)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(
                Routes.RECIPE,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType },
                    navArgument("portions") { type = NavType.FloatType; defaultValue = 1f },
                    navArgument("swaps") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                RecipeDetailScreen(
                    id = entry.arguments?.getLong("id") ?: 0,
                    initialServings = (entry.arguments?.getFloat("portions") ?: 1f).toDouble(),
                    swaps = Routes.decodeSwaps(entry.arguments?.getString("swaps")),
                    onEdit = { nav.navigate(Routes.editor(it)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable(Routes.EDITOR, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                RecipeEditorScreen(id = entry.arguments?.getLong("id") ?: 0, onDone = { nav.popBackStack() })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
