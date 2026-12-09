package com.studyverse.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.*

private val Ink = Color(0xFF0B1020)
private val Panel = Color(0xFF171F35)
private val Violet = Color(0xFF9B8CFF)
private val Cyan = Color(0xFF5DE1E6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { StudyVerseApp() } }
}

@Composable
fun StudyVerseApp() {
    val nav = rememberNavController()
    val tabs = listOf("Home", "Library", "Groups", "Tutor", "Lab")
    val routes = listOf("home", "library", "groups", "tutor", "lab")
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Violet, secondary = Cyan)) {
        Scaffold(containerColor = Ink, bottomBar = {
            NavigationBar(containerColor = Panel) {
                tabs.forEachIndexed { i, title ->
                    val selected = nav.currentBackStackEntryAsState().value?.destination?.route == routes[i]
                    NavigationBarItem(selected = selected, onClick = { nav.navigate(routes[i]) { launchSingleTop = true; popUpTo("home") } },
                        icon = { Icon(when (i) { 0 -> Icons.Default.Home; 1 -> Icons.Default.MenuBook; 2 -> Icons.Default.Groups; 3 -> Icons.Default.AutoAwesome; else -> Icons.Default.Science }, contentDescription = title) },
                        label = { Text(title) })
                }
            }
        }) { padding ->
            NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(padding)) {
                composable("home") { HomeScreen() }; composable("library") { LibraryScreen() }
                composable("groups") { GroupsScreen() }; composable("tutor") { TutorScreen() }; composable("lab") { LabScreen() }
            }
        }
    }
}

@Composable private fun Page(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Ink).padding(20.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Spacer(Modifier.height(5.dp)); Text(subtitle, color = Color.LightGray)
        Spacer(Modifier.height(20.dp)); content()
    }
}
@Composable private fun Tile(title: String, detail: String, tag: String = "Explore") {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Color.White); Text(tag, color = Cyan) }
            Spacer(Modifier.height(7.dp)); Text(detail, color = Color.LightGray)
        }
    }
}
@Composable private fun HomeScreen() = Page("StudyVerse", "Learn together. Share knowledge. Go beyond the textbook.") {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF28234D)), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text("YOUR LEARNING UNIVERSE", color = Cyan, style = MaterialTheme.typography.labelMedium)
            Text("Small steps. Big discoveries.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Find notes, meet study partners and explore science.", color = Color.LightGray)
        }
    }
    Spacer(Modifier.height(20.dp)); Text("Continue learning", color = Color.White, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(12.dp)); Tile("Class 10 · Mathematics", "Real Numbers • Polynomials • Linear Equations", "12 chapters")
    Tile("Physics study circle", "Join learners revising motion and energy.", "Community")
    Tile("Daily challenge", "Try one concept-building question today.", "New")
}
@Composable private fun LibraryScreen() = Page("Study Library", "Choose a class, subject and chapter to find learning resources.") {
    var selectedClass by remember { mutableStateOf("Class 10") }; var selectedSubject by remember { mutableStateOf("Mathematics") }
    Text("Your class", color = Color.White, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Class 9", "Class 10", "Class 11", "Class 12").forEach { FilterChip(selected = selectedClass == it, onClick = { selectedClass = it }, label = { Text(it) }) } }
    Spacer(Modifier.height(16.dp)); Text("Subject", color = Color.White, fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Mathematics", "Science").forEach { FilterChip(selected = selectedSubject == it, onClick = { selectedSubject = it }, label = { Text(it) }) } }
    Spacer(Modifier.height(16.dp)); Text("Chapters · $selectedClass · $selectedSubject", color = Color.White, fontWeight = FontWeight.Bold)
    val chapters = if (selectedSubject == "Science") listOf("Chemical Reactions", "Life Processes", "Light – Reflection and Refraction", "Electricity") else listOf("Real Numbers", "Polynomials", "Pair of Linear Equations", "Quadratic Equations")
    LazyColumn { items(chapters) { Tile(it, "Browse shared notes, summaries and practice resources.", "Open") } }
}
@Composable private fun GroupsScreen() = Page("Study groups", "Find your people and learn as a team.") {
    Tile("Class 10 Science Hub", "248 learners · Doubt solving and revision", "Join")
    Tile("Maths problem solvers", "86 learners · Daily practice", "Join")
    Tile("Create a study group", "Start a focused space for your classmates.", "Create")
    Text("Live group membership and messaging need the backend integration.", color = Color.LightGray)
}
@Composable private fun TutorScreen() = Page("AI Study Tutor", "Ask a question and get a clear, step-by-step explanation.") {
    var question by remember { mutableStateOf("") }; var submitted by remember { mutableStateOf(false) }
    OutlinedTextField(value = question, onValueChange = { question = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Type your question") }, minLines = 3)
    Spacer(Modifier.height(12.dp)); Button(onClick = { submitted = question.isNotBlank() }, enabled = question.isNotBlank()) { Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text("Explain this") }
    if (submitted) { Spacer(Modifier.height(18.dp)); Tile("AI provider not connected", "Your question is captured in this prototype. Connect a secure AI service to generate real explanations.") }
    else Text("Photo questions and generated solutions will follow with the AI service integration.", color = Color.LightGray)
}
@Composable private fun LabScreen() = Page("Interactive Science Lab", "Explore scientific ideas through guided simulations.") {
    Tile("Electric circuits", "Explore voltage, current and resistance.", "Simulation")
    Tile("Solar system", "Discover orbital motion and scale.", "3D model")
    Tile("Human heart", "Follow blood flow through the chambers.", "3D model")
    Tile("Next milestone", "Add manipulable 3D objects, experiment controls, labels and guided observations.", "Planned")
}
