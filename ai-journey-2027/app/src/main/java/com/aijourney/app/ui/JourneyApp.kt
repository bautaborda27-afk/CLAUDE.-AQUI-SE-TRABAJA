package com.aijourney.app.ui

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.aijourney.app.R
import com.aijourney.app.ui.components.AppIcon
import com.aijourney.app.ui.goals.CategoryScreen
import com.aijourney.app.ui.goals.GoalsScreen
import com.aijourney.app.ui.home.HomeScreen
import com.aijourney.app.ui.projects.ProjectScreen
import com.aijourney.app.ui.projects.ProjectsScreen
import com.aijourney.app.ui.routine.RoutineScreen
import com.aijourney.app.ui.routine.TaskEditorScreen
import com.aijourney.app.ui.settings.SettingsScreen
import com.aijourney.app.ui.stats.HistoryScreen
import com.aijourney.app.ui.stats.StatsScreen
import com.aijourney.app.ui.theme.Ink
import com.aijourney.app.ui.theme.JourneyTheme
import com.aijourney.core.Category
import java.time.LocalDate

private enum class Section(val route: String, val label: String, @param:DrawableRes val icon: Int) {
    HOME("home", "Inicio", R.drawable.ic_home),
    ROUTINE("routine", "Mi rutina", R.drawable.ic_routine),
    GOALS("goals", "Objetivos", R.drawable.ic_goals),
    STATS("stats", "Estadísticas", R.drawable.ic_stats),
    PROJECTS("projects", "Proyectos", R.drawable.ic_projects),
}

private object Routes {
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val DAY = "routine?date={date}"
    const val CATEGORY = "category/{category}"
    const val PROJECT = "project/{id}"
    const val TASK = "task?id={id}&category={category}&title={title}"

    fun day(date: LocalDate) = "routine?date=${date.toEpochDay()}"
    fun category(category: Category) = "category/${category.name}"
    fun project(id: Long) = "project/$id"
    fun task(id: Long) = "task?id=$id"
    fun newTask(category: Category? = null, title: String = "") =
        "task?id=0&category=${category?.name.orEmpty()}&title=${Uri.encode(title)}"
}

@Composable
fun JourneyApp(viewModel: JourneyViewModel) {
    val accent by viewModel.accent.collectAsStateWithLifecycle()
    JourneyTheme(Color(accent.argb)) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val section = Section.entries.firstOrNull { it.route == route || (it == Section.ROUTINE && route == Routes.DAY) }

        Scaffold(
            containerColor = Ink.Background,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                // Sin barra de secciones, igual se reserva el lugar de los botones del sistema.
                if (section != null) BottomBar(section) { nav.openSection(it.route) }
                else Spacer(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars))
            },
        ) { insets ->
            NavHost(
                navController = nav,
                startDestination = Section.HOME.route,
                modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
            ) {
                composable(Section.HOME.route) {
                    HomeScreen(
                        viewModel = viewModel,
                        onSettings = { nav.navigate(Routes.SETTINGS) },
                        onDay = { nav.openSection(Routes.day(it)) },
                        onNewTask = { nav.navigate(Routes.newTask()) },
                        onEditTask = { nav.navigate(Routes.task(it)) },
                    )
                }
                composable(
                    Routes.DAY,
                    arguments = listOf(navArgument("date") { type = NavType.LongType; defaultValue = Long.MIN_VALUE }),
                ) { backStack ->
                    val day = backStack.arguments?.getLong("date")?.takeIf { it != Long.MIN_VALUE }
                    RoutineScreen(
                        viewModel = viewModel,
                        initialDate = day?.let(LocalDate::ofEpochDay),
                        onNewTask = { nav.navigate(Routes.newTask()) },
                        onEditTask = { nav.navigate(Routes.task(it)) },
                    )
                }
                composable(Section.GOALS.route) {
                    GoalsScreen(viewModel, onCategory = { nav.navigate(Routes.category(it)) })
                }
                composable(Routes.CATEGORY) { backStack ->
                    CategoryScreen(
                        viewModel = viewModel,
                        category = Category.valueOf(backStack.arguments?.getString("category")!!),
                        onBack = nav::popBackStack,
                        onNewTask = { category, title -> nav.navigate(Routes.newTask(category, title)) },
                        onEditTask = { nav.navigate(Routes.task(it)) },
                        onProjects = { nav.openSection(Section.PROJECTS.route) },
                    )
                }
                composable(Section.STATS.route) {
                    StatsScreen(viewModel, onHistory = { nav.navigate(Routes.HISTORY) })
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(viewModel, onBack = nav::popBackStack, onEditTask = { nav.navigate(Routes.task(it)) })
                }
                composable(Section.PROJECTS.route) {
                    ProjectsScreen(viewModel, onProject = { nav.navigate(Routes.project(it)) })
                }
                composable(Routes.PROJECT, arguments = listOf(navArgument("id") { type = NavType.LongType })) { backStack ->
                    ProjectScreen(viewModel, backStack.arguments?.getLong("id") ?: 0L, onBack = nav::popBackStack)
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(viewModel, onBack = nav::popBackStack)
                }
                composable(
                    Routes.TASK,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("category") { defaultValue = "" },
                        navArgument("title") { defaultValue = "" },
                    ),
                ) { backStack ->
                    val args = backStack.arguments
                    TaskEditorScreen(
                        viewModel = viewModel,
                        taskId = args?.getLong("id") ?: 0L,
                        presetCategory = Category.entries.firstOrNull { it.name == args?.getString("category") },
                        presetTitle = args?.getString("title").orEmpty(),
                        onClose = nav::popBackStack,
                    )
                }
            }
        }
    }
}

/** Cambia de sección sin apilar pantallas: "Atrás" siempre vuelve a Inicio. */
private fun NavController.openSection(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id)
    launchSingleTop = true
}

@Composable
private fun BottomBar(current: Section, onSelect: (Section) -> Unit) {
    Column(Modifier.background(Ink.Background).navigationBarsPadding()) {
        HorizontalDivider(color = Ink.Line)
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            Section.entries.forEach { section ->
                val active = section == current
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected = active, role = Role.Tab) { onSelect(section) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(section.icon, tint = if (active) MaterialTheme.colorScheme.primary else Ink.Faint)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        section.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) Ink.Text else Ink.Faint,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
