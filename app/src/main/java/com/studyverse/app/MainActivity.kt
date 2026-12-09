package com.studyverse.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.PI
import kotlin.math.sqrt

private val Night = Color(0xFF080D1A)
private val SurfaceDark = Color(0xFF151D31)
private val Violet = Color(0xFF9D8CFF)
private val Aqua = Color(0xFF5DE1E6)
private val Muted = Color(0xFFB9C2D5)

class MainActivity : ComponentActivity() {
    private lateinit var database: StudyVerseDatabase
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        database = StudyVerseDatabase(this)
        setContent { StudyVerseApp(database) }
    }
    override fun onDestroy() {
        if (::database.isInitialized) database.close()
        super.onDestroy()
    }
}

private enum class MainTab(val label: String) {
    HOME("Home"), LIBRARY("Library"), NOTES("Notes"), COMMUNITY("Community"), TUTOR("Tutor"), LAB("Lab")
}

@Composable
private fun StudyVerseApp(database: StudyVerseDatabase) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("studyverse_profile", Context.MODE_PRIVATE) }
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var profileName by remember { mutableStateOf(prefs.getString("name", "") ?: "") }
    var profileClass by remember { mutableStateOf(prefs.getString("class", "Class 10") ?: "Class 10") }
    var showProfile by remember { mutableStateOf(profileName.isBlank()) }
    var noteFilter by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, secondary = Aqua, background = Night, surface = SurfaceDark, onPrimary = Night)) {
        Scaffold(containerColor = Night, bottomBar = {
            NavigationBar(containerColor = SurfaceDark, contentColor = Color.White) {
                MainTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab, onClick = { currentTab = tab },
                        icon = {
                            Icon(when (tab) {
                                MainTab.HOME -> Icons.Default.Home
                                MainTab.LIBRARY -> Icons.Default.MenuBook
                                MainTab.NOTES -> Icons.Default.Description
                                MainTab.COMMUNITY -> Icons.Default.Groups
                                MainTab.TUTOR -> Icons.Default.AutoAwesome
                                MainTab.LAB -> Icons.Default.Science
                            }, contentDescription = tab.label)
                        },
                        label = { Text(tab.label, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Aqua, selectedTextColor = Aqua, indicatorColor = Violet.copy(alpha = 0.18f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                    )
                }
            }
        }) { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) {
                when (currentTab) {
                    MainTab.HOME -> HomeScreen(profileName, profileClass, { showProfile = true }, { currentTab = it })
                    MainTab.LIBRARY -> LibraryScreen(profileClass) { noteFilter = it; currentTab = MainTab.NOTES }
                    MainTab.NOTES -> NotesScreen(database, profileName.ifBlank { "Student" }, noteFilter, refresh) { refresh++ }
                    MainTab.COMMUNITY -> CommunityScreen(database, profileName.ifBlank { "Student" }, refresh) { refresh++ }
                    MainTab.TUTOR -> TutorScreen(prefs)
                    MainTab.LAB -> LabScreen()
                }
                if (showProfile) ProfileDialog(profileName, profileClass, profileName.isBlank(),
                    { name, className ->
                        profileName = name; profileClass = className
                        prefs.edit().putString("name", name).putString("class", className).apply()
                        showProfile = false
                    }, { if (profileName.isNotBlank()) showProfile = false })
            }
        }
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String, trailing: @Composable (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp)); Text(subtitle, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        trailing?.invoke()
    }
}

@Composable
private fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Night).verticalScroll(rememberScrollState()).padding(18.dp), content = content)
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun FeatureCard(title: String, description: String, tag: String? = null, onClick: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth().padding(bottom = 10.dp).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                if (tag != null) Text(tag, color = Aqua, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(6.dp)); Text(description, color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun HomeScreen(profileName: String, profileClass: String, onProfile: () -> Unit, onNavigate: (MainTab) -> Unit) {
    PageColumn {
        PageHeader("StudyVerse", "Your learning universe") {
            IconButton(onClick = onProfile) { Icon(Icons.Default.AccountCircle, "Profile", tint = Aqua, modifier = Modifier.size(32.dp)) }
        }
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF29234F)), shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(20.dp)) {
                Text("WELCOME BACK", color = Aqua, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(profileName.ifBlank { "Student" }, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                Text(profileClass, color = Muted)
                Spacer(Modifier.height(12.dp)); Text("Learn together. Share knowledge. Discover more.", color = Color.White)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { onNavigate(MainTab.LIBRARY) }) { Icon(Icons.Default.MenuBook, null); Spacer(Modifier.width(8.dp)); Text("Open my library") }
            }
        }
        Spacer(Modifier.height(22.dp)); SectionTitle("Your study space")
        FeatureCard("Shared notes", "Create chapter notes, search resources and save useful material.", "NOTES") { onNavigate(MainTab.NOTES) }
        FeatureCard("Study groups & chat", "Create a study circle and keep conversations in one place.", "COMMUNITY") { onNavigate(MainTab.COMMUNITY) }
        FeatureCard("AI Study Tutor", "Ask questions and get step-by-step help through your configured AI service.", "TUTOR") { onNavigate(MainTab.TUTOR) }
        FeatureCard("Interactive Science Lab", "Change circuit values, explore planetary motion and test a pendulum.", "LAB") { onNavigate(MainTab.LAB) }
        Spacer(Modifier.height(12.dp))
        Text("Your notes and community activity are saved on this device in this offline-first build.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun chaptersFor(subject: String): List<String> = when (subject) {
    "Mathematics" -> listOf("Real Numbers", "Polynomials", "Pair of Linear Equations", "Quadratic Equations", "Arithmetic Progressions", "Triangles", "Coordinate Geometry", "Trigonometry")
    "Science" -> listOf("Chemical Reactions", "Acids, Bases and Salts", "Life Processes", "Light – Reflection and Refraction", "Electricity", "Magnetic Effects of Current")
    "English" -> listOf("Reading Skills", "Writing Skills", "Grammar", "Literature")
    else -> listOf("History", "Geography", "Civics", "Economics")
}

@Composable
private fun LibraryScreen(profileClass: String, onBrowseNotes: (String) -> Unit) {
    var selectedClass by remember { mutableStateOf(profileClass) }
    var selectedSubject by remember { mutableStateOf("Mathematics") }
    PageColumn {
        PageHeader("Study Library", "Choose a class, book and chapter")
        Spacer(Modifier.height(18.dp)); SectionTitle("Select class")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Class 9", "Class 10", "Class 11", "Class 12").forEach { value ->
                FilterChip(selected = selectedClass == value, onClick = { selectedClass = value }, label = { Text(value) })
            }
        }
        Spacer(Modifier.height(16.dp)); SectionTitle("Subjects")
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Mathematics", "Science").forEach { value -> FilterChip(selected = selectedSubject == value, onClick = { selectedSubject = value }, label = { Text(value) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("English", "Social Studies").forEach { value -> FilterChip(selected = selectedSubject == value, onClick = { selectedSubject = value }, label = { Text(value) }) }
        }
        Spacer(Modifier.height(14.dp))
        FeatureCard("$selectedClass · $selectedSubject", "Textbook chapter index • Study notes • Shared resources", "BOOK")
        SectionTitle("Chapters")
        chaptersFor(selectedSubject).forEachIndexed { index, chapter ->
            Card(Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { onBrowseNotes(chapter) },
                colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d".format(index + 1), color = Aqua, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(14.dp))
                    Text(chapter, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Medium)
                    Icon(Icons.Default.ChevronRight, contentDescription = "Browse chapter notes", tint = Muted)
                }
            }
        }
        Text("Chapter lists are starter curriculum data. The syllabus can be mapped to your exact board and textbook edition.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun NotesScreen(database: StudyVerseDatabase, author: String, initialFilter: String, refresh: Int, onChanged: () -> Unit) {
    var query by remember { mutableStateOf(initialFilter) }
    var savedOnly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    val notes = remember(refresh, query, savedOnly) { database.getNotes(query, savedOnly) }
    val context = LocalContext.current
    LaunchedEffect(initialFilter) { query = initialFilter }

    PageColumn {
        PageHeader("Notes & Resources", "Publish, discover and save chapter material") {
            FilledIconButton(onClick = { showEditor = true }) { Icon(Icons.Default.Add, contentDescription = "Create note") }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search title, subject, chapter or text") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !savedOnly, onClick = { savedOnly = false }, label = { Text("All notes") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = savedOnly, onClick = { savedOnly = true }, label = { Text("Saved") })
            Spacer(Modifier.weight(1f)); Text("${notes.size} items", color = Muted, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(12.dp))
        if (notes.isEmpty()) FeatureCard("No notes found", "Create a chapter note with the + button, or change your search.")
        notes.forEach { note ->
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(note.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(5.dp))
                    Text("${note.subject}  •  ${note.chapter}", color = Aqua, style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(9.dp)); Text(note.content, color = Muted)
                    Spacer(Modifier.height(8.dp)); Text("Shared by ${note.author}", color = Muted, style = MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { database.setSaved(note.id, !note.saved); onChanged() }) {
                            Icon(if (note.saved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, contentDescription = "Save note", tint = Aqua)
                        }
                        IconButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(Intent.EXTRA_SUBJECT, note.title)
                                putExtra(Intent.EXTRA_TEXT, "${note.title}\n${note.subject} · ${note.chapter}\n\n${note.content}\n\nShared by ${note.author}")
                            }
                            context.startActivity(Intent.createChooser(share, "Share study note"))
                        }) { Icon(Icons.Default.Share, contentDescription = "Share note", tint = Muted) }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { database.deleteNote(note.id); onChanged() }) {
                            Icon(Icons.Default.DeleteOutline, null, tint = Color(0xFFFF8C9B)); Spacer(Modifier.width(4.dp)); Text("Delete", color = Color(0xFFFF8C9B))
                        }
                    }
                }
            }
        }
        Text("Notes created here are stored locally on this device. Remote publishing and cross-device sharing need a connected backend.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
    if (showEditor) NoteEditorDialog(
        onDismiss = { showEditor = false },
        onSave = { title, subject, chapter, content ->
            database.addNote(title, subject, chapter, content, author)
            showEditor = false; query = ""; savedOnly = false; onChanged()
        }
    )
}

@Composable
private fun NoteEditorDialog(onDismiss: () -> Unit, onSave: (String, String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Science") }
    var chapter by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Create study note") },
        text = {
            Column(Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Note title") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Science", "Mathematics", "English").forEach { FilterChip(selected = subject == it, onClick = { subject = it }, label = { Text(it) }) }
                }
                OutlinedTextField(chapter, { chapter = it }, label = { Text("Chapter") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(content, { content = it }, label = { Text("Write your notes or resource summary") }, minLines = 4)
            }
        },
        confirmButton = { Button(onClick = { onSave(title, subject, chapter, content) }, enabled = title.isNotBlank() && chapter.isNotBlank() && content.isNotBlank()) { Text("Publish locally") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun CommunityScreen(database: StudyVerseDatabase, currentUser: String, refresh: Int, onChanged: () -> Unit) {
    var openedGroupId by remember { mutableStateOf<Long?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    val groups = remember(refresh) { database.getGroups() }
    val openedGroup = groups.firstOrNull { it.id == openedGroupId }
    if (openedGroup == null) {
        PageColumn {
            PageHeader("Community", "Study circles and private conversations") {
                FilledIconButton(onClick = { showCreate = true }) { Icon(Icons.Default.Add, contentDescription = "Create group") }
            }
            Spacer(Modifier.height(16.dp)); FeatureCard("Start a study group", "Create a focused group for a class, subject or exam.", "NEW")
            groups.forEach { group ->
                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp).clickable { openedGroupId = group.id },
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (group.kind == "direct") Icons.Default.Person else Icons.Default.Groups, null, tint = Aqua, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(group.title, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(group.description, color = Muted, style = MaterialTheme.typography.bodySmall)
                            Text(group.className, color = Aqua, style = MaterialTheme.typography.labelSmall)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = Muted)
                    }
                }
            }
            Text("Groups and chats are stored on this device. Live members and cross-device messaging need a connected backend.", color = Muted, style = MaterialTheme.typography.bodySmall)
        }
    } else {
        ChatScreen(openedGroup, currentUser, remember(refresh, openedGroup.id) { database.getMessages(openedGroup.id) },
            { openedGroupId = null }, { body -> database.sendMessage(openedGroup.id, currentUser, body); onChanged() })
    }
    if (showCreate) CreateGroupDialog(
        onDismiss = { showCreate = false },
        onCreate = { title, description, className -> database.createGroup(title, description, className); showCreate = false; onChanged() }
    )
}

@Composable
private fun CreateGroupDialog(onDismiss: () -> Unit, onCreate: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("Class 10") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Create study group") },
        text = {
            Column {
                OutlinedTextField(title, { title = it }, label = { Text("Group name") }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text("Purpose / description") }, minLines = 2)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Class 9", "Class 10", "Class 11", "Class 12").forEach { FilterChip(selected = className == it, onClick = { className = it }, label = { Text(it) }) }
                }
            }
        },
        confirmButton = { Button(onClick = { onCreate(title, description, className) }, enabled = title.isNotBlank() && description.isNotBlank()) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ChatScreen(group: StudyGroup, currentUser: String, messages: List<ChatMessage>, onBack: () -> Unit, onSend: (String) -> Unit) {
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Night).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(group.title, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (group.kind == "direct") "Direct conversation · local" else "Study group · local", color = Muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            messages.forEach { message ->
                val mine = message.sender == currentUser
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Card(colors = CardDefaults.cardColors(containerColor = if (mine) Color(0xFF39315F) else SurfaceDark),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 300.dp).padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            if (!mine) Text(message.sender, color = Aqua, style = MaterialTheme.typography.labelSmall)
                            Text(message.body, color = Color.White)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(draft, { draft = it }, modifier = Modifier.weight(1f), placeholder = { Text("Write a message…") }, maxLines = 4)
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick = { if (draft.isNotBlank()) { onSend(draft.trim()); draft = "" } }, enabled = draft.isNotBlank()) { Icon(Icons.Default.Send, contentDescription = "Send") }
        }
    }
}

@Composable
private fun TutorScreen(prefs: android.content.SharedPreferences) {
    var endpoint by remember { mutableStateOf(prefs.getString("ai_endpoint", "") ?: "") }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    PageColumn {
        PageHeader("AI Study Tutor", "Step-by-step help for study questions")
        Spacer(Modifier.height(16.dp))
        FeatureCard("Connect your AI service", "Add your secure server URL. Use a server-side proxy that returns an OpenAI-compatible chat completion. Never place a private provider API key inside the Android app.")
        OutlinedTextField(endpoint, { endpoint = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text("AI proxy URL (HTTPS)") }, placeholder = { Text("https://your-server.example/v1/chat/completions") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { prefs.edit().putString("ai_endpoint", endpoint.trim()).apply(); answer = "AI endpoint saved on this device." }) {
            Icon(Icons.Default.Save, null); Spacer(Modifier.width(8.dp)); Text("Save endpoint")
        }
        Spacer(Modifier.height(18.dp)); SectionTitle("Ask a question")
        OutlinedTextField(question, { question = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Type a question or paste a problem") }, minLines = 4)
        Spacer(Modifier.height(10.dp))
        Button(onClick = {
            prefs.edit().putString("ai_endpoint", endpoint.trim()).apply()
            loading = true; answer = "Working on your explanation…"
            callTutor(endpoint.trim(), question.trim()) { result -> answer = result; loading = false }
        }, enabled = question.isNotBlank() && endpoint.startsWith("https://") && !loading) {
            Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(8.dp)); Text(if (loading) "Thinking…" else "Explain step by step")
        }
        if (answer.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(18.dp)) { Text(answer, Modifier.padding(16.dp), color = Color.White) }
        }
        Text("The tutor becomes live after a compatible HTTPS AI proxy is configured. Without that endpoint, the app does not pretend to generate AI answers.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

private fun callTutor(endpoint: String, question: String, onResult: (String) -> Unit) {
    if (endpoint.isBlank() || question.isBlank()) { onResult("Add a valid HTTPS AI proxy URL and enter your question."); return }
    Thread {
        var result: String
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 15000; readTimeout = 30000; doOutput = true
                setRequestProperty("Content-Type", "application/json"); setRequestProperty("Accept", "application/json")
            }
            val payload = JSONObject().put("model", "studyverse-tutor").put("messages", JSONArray()
                .put(JSONObject().put("role", "system").put("content", "You are StudyVerse, a patient teacher. Explain at the student's class level, show steps, and check the final answer."))
                .put(JSONObject().put("role", "user").put("content", question)))
            connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            result = if (code !in 200..299) "AI service returned HTTP $code. Check the server URL and server logs.\n$raw"
            else JSONObject(raw).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content")
                ?.takeIf { it.isNotBlank() } ?: "The AI service responded, but its payload did not match the OpenAI-compatible chat format."
        } catch (e: Exception) {
            result = "Could not reach the AI service: ${e.message ?: "network error"}. Check your connection and HTTPS endpoint."
        } finally { connection?.disconnect() }
        Handler(Looper.getMainLooper()).post { onResult(result) }
    }.start()
}

@Composable
private fun LabScreen() {
    var selected by remember { mutableStateOf("Circuits") }
    PageColumn {
        PageHeader("Science Lab", "Interactive experiments with live values")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Circuits", "Solar System", "Pendulum").forEach { FilterChip(selected = selected == it, onClick = { selected = it }, label = { Text(it) }) }
        }
        Spacer(Modifier.height(12.dp))
        when (selected) {
            "Circuits" -> CircuitExperiment()
            "Solar System" -> SolarSystemExperiment()
            else -> PendulumExperiment()
        }
        Spacer(Modifier.height(10.dp))
        Text("These are interactive educational simulations, not physical lab equipment. This release uses 2D/3D-style rendering; a full real-time 3D engine scene remains a separate integration milestone.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CircuitExperiment() {
    var voltage by remember { mutableFloatStateOf(6f) }
    var resistance by remember { mutableFloatStateOf(12f) }
    val current = voltage / resistance
    Card(colors = CardDefaults.cardColors(containerColor = SurfaceDark), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Ohm's Law · V = I × R", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Metric("Voltage", "%.1f V".format(voltage)); Metric("Resistance", "%.0f Ω".format(resistance)); Metric("Current", "%.3f A".format(current))
            }
            Spacer(Modifier.height(12.dp)); Text("Adjust voltage", color = Color.White)
            Slider(voltage, { voltage = it }, valueRange = 1f..12f)
            Text("Adjust resistance", color = Color.White)
            Slider(resistance, { resistance = it }, valueRange = 1f..100f)
            Canvas(Modifier.fillMaxWidth().height(130.dp).padding(8.dp)) {
                val y = size.height / 2
                drawLine(Aqua, Offset(24f, y), Offset(size.width - 24f, y), strokeWidth = 7f)
                drawCircle(Violet, radius = 22f, center = Offset(size.width / 2, y))
                drawCircle(Color.White, radius = 7f, center = Offset(24f, y))
                drawCircle(Color.White, radius = 7f, center = Offset(size.width - 24f, y))
            }
            Text("Current = %.3f amperes. Increasing resistance lowers current when voltage stays constant.".format(current), color = Muted)
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Aqua, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SolarSystemExperiment() {
    var rotation by remember { mutableFloatStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    Column {
        Text("Solar System Explorer", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Drag the scene or adjust orbital phase to explore a simplified orbital model.", color = Muted)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(245.dp).background(SurfaceDark, RoundedCornerShape(20.dp)).pointerInput(Unit) {
            detectDragGestures { _, drag -> rotation = (rotation + drag.x * 0.5f) % 360f }
        }) {
            val center = Offset(size.width / 2, size.height / 2)
            rotate(rotation, center) {
                val maxRadius = size.minDimension * 0.43f
                listOf(0.22f, 0.34f, 0.46f, 0.60f, 0.77f).forEach { factor ->
                    drawCircle(Color.White.copy(alpha = 0.18f), radius = maxRadius * factor, center = center, style = Stroke(width = 1.5f))
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3B0), Color(0xFFFFA12B), Color(0xFFB74416)), center, maxRadius * 0.17f), radius = maxRadius * 0.17f, center = center)
                val colors = listOf(Color(0xFF7CC6FF), Color(0xFFDFB47A), Color(0xFFDE7777), Color(0xFFB5A7E8), Color(0xFF8BC6A2))
                val factors = listOf(0.22f, 0.34f, 0.46f, 0.60f, 0.77f)
                factors.forEachIndexed { index, factor ->
                    val angle = (rotation * speed + index * 69f) * (PI.toFloat() / 180f)
                    val radius = maxRadius * factor
                    val p = Offset(center.x + kotlin.math.cos(angle) * radius, center.y + kotlin.math.sin(angle) * radius * 0.72f)
                    drawCircle(Brush.radialGradient(listOf(Color.White, colors[index], colors[index].copy(alpha = 0.25f)), p - Offset(5f, 6f), 18f), 9f + index * 1.6f, p)
                }
            }
        }
        Spacer(Modifier.height(10.dp)); Text("Orbital phase", color = Color.White)
        Slider(rotation, { rotation = it }, valueRange = 0f..360f)
        Text("Time scale", color = Color.White)
        Slider(speed, { speed = it }, valueRange = 0.2f..3f)
        Text("Planet sizes and distances are illustrative, not to scale.", color = Muted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PendulumExperiment() {
    var length by remember { mutableFloatStateOf(0.8f) }
    var angle by remember { mutableFloatStateOf(25f) }
    val period = 2.0 * PI * sqrt(length.toDouble() / 9.81)
    Column {
        Text("Simple Pendulum", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Explore how length and starting angle affect a pendulum.", color = Muted)
        Spacer(Modifier.height(10.dp))
        Canvas(Modifier.fillMaxWidth().height(220.dp).background(SurfaceDark, RoundedCornerShape(20.dp))) {
            val pivot = Offset(size.width / 2, 26f)
            val radians = angle * PI.toFloat() / 180f
            val rod = 120f * length
            val bob = Offset(pivot.x + kotlin.math.sin(radians) * rod, pivot.y + kotlin.math.cos(radians) * rod)
            drawCircle(Aqua, 8f, pivot); drawLine(Color.White, pivot, bob, strokeWidth = 4f)
            drawCircle(Brush.radialGradient(listOf(Color.White, Violet, Color(0xFF5442A0)), bob - Offset(5f, 5f), 26f), 18f, bob)
        }
        Spacer(Modifier.height(8.dp)); Text("Length: %.1f m".format(length), color = Color.White)
        Slider(length, { length = it }, valueRange = 0.3f..1.8f)
        Text("Starting angle: %.0f°".format(angle), color = Color.White)
        Slider(angle, { angle = it }, valueRange = 5f..60f)
        FeatureCard("Calculated time period", "%.2f seconds (T = 2π√(L/g))".format(period), "LIVE RESULT")
    }
}

@Composable
private fun ProfileDialog(initialName: String, initialClass: String, required: Boolean, onSave: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(initialName) }
    var className by remember { mutableStateOf(initialClass) }
    AlertDialog(
        onDismissRequest = { if (!required) onDismiss() },
        title = { Text(if (required) "Welcome to StudyVerse" else "Your student profile") },
        text = {
            Column {
                Text("Set up your local learner profile.", color = Muted); Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it }, label = { Text("Your display name") }, singleLine = true)
                Spacer(Modifier.height(8.dp)); Text("Your class", color = Color.White, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Class 9", "Class 10", "Class 11", "Class 12").forEach { FilterChip(selected = className == it, onClick = { className = it }, label = { Text(it) }) }
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(name.trim(), className) }, enabled = name.isNotBlank()) { Text("Save profile") } },
        dismissButton = { if (!required) TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
