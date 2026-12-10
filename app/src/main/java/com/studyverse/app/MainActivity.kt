package com.studyverse.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val Void = Color(0xFF070914)
private val Panel = Color(0xFF11182A)
private val Panel2 = Color(0xFF18233A)
private val Mint = Color(0xFF65F0D0)
private val Cyan = Color(0xFF66C7FF)
private val Purple = Color(0xFF9B83FF)
private val TextMain = Color(0xFFF5F6FF)
private val TextMuted = Color(0xFFA6B0C8)
private val Pink = Color(0xFFFF89B8)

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

private enum class StudyTab(val label: String) {
    HOME("Home"), LEARN("Learn"), LAB("Science Lab"), CHAT("Friends"), NOTES("Notes")
}

@Composable
private fun StudyVerseApp(database: StudyVerseDatabase) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("studyverse_profile", Context.MODE_PRIVATE) }
    val secureSession = remember { StudyVerseSessionStore(context) }
    remember { StudyVerseBackend.loadConfiguration(context) }
    var cloudConfigRevision by remember { mutableIntStateOf(0) }
    val cloudConfigured = remember(cloudConfigRevision) { StudyVerseBackend.isConfigured }
    val legacyAccessToken = prefs.getString("access_token", "").orEmpty()
    val savedAccessToken = remember { secureSession.get("access_token") ?: legacyAccessToken }
    val savedRefreshToken = remember { secureSession.get("refresh_token").orEmpty() }
    var signedIn by remember { mutableStateOf(prefs.getBoolean("signed_in", false)) }
    var profileReady by remember { mutableStateOf(prefs.getBoolean("profile_ready", false)) }
    var isDemo by remember { mutableStateOf(prefs.getBoolean("demo_mode", false)) }
    var accessToken by remember { mutableStateOf(savedAccessToken) }
    var refreshToken by remember { mutableStateOf(savedRefreshToken) }
    var userId by remember { mutableStateOf(prefs.getString("user_id", "") ?: "") }
    var loginIdentifier by remember { mutableStateOf(prefs.getString("login_identifier", "") ?: "") }
    var loginIsPhone by remember { mutableStateOf(prefs.getBoolean("login_is_phone", false)) }
    var displayName by remember { mutableStateOf(prefs.getString("display_name", "") ?: "") }
    var username by remember { mutableStateOf(prefs.getString("username", "") ?: "") }
    var age by remember { mutableIntStateOf(prefs.getInt("age", 15)) }
    var grade by remember { mutableStateOf(prefs.getString("class_level", "Class 10") ?: "Class 10") }
    var otpSent by remember { mutableStateOf(false) }
    var authBusy by remember { mutableStateOf(false) }
    var authMessage by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (signedIn && !isDemo) {
            if (refreshToken.isBlank()) {
                secureSession.clear()
                prefs.edit().remove("access_token").putBoolean("signed_in", false).putBoolean("profile_ready", false).apply()
                signedIn = false
                profileReady = false
            } else {
                performAsync(
                    work = { StudyVerseBackend.refreshSession(refreshToken) },
                    onResult = { result ->
                        result.onSuccess { session ->
                            accessToken = session.accessToken
                            refreshToken = session.refreshToken
                            secureSession.save(session.accessToken, session.refreshToken)
                            userId = session.userId
                        }.onFailure {
                            secureSession.clear()
                            prefs.edit().putBoolean("signed_in", false).putBoolean("profile_ready", false).apply()
                            signedIn = false
                            profileReady = false
                            accessToken = ""
                            refreshToken = ""
                        }
                    }
                )
            }
        }
        if (legacyAccessToken.isNotBlank()) prefs.edit().remove("access_token").apply()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mint, secondary = Purple, tertiary = Cyan,
            background = Void, surface = Panel, onPrimary = Void,
            onBackground = TextMain, onSurface = TextMain
        )
    ) {
        when {
            !signedIn -> LoginScreen(
                configured = cloudConfigured,
                otpSent = otpSent, busy = authBusy, message = authMessage, error = authError,
                onSaveConfig = { url, key ->
                    StudyVerseBackend.saveConfiguration(context, url, key)
                    cloudConfigRevision++
                    authMessage = "Cloud project connected on this device."
                    authError = false
                },
                onResetOtp = { otpSent = false; authMessage = ""; authError = false },
                onSendOtp = { identifier, isPhone ->
                    authBusy = true; authMessage = ""; authError = false
                    performAsync(
                        work = { StudyVerseBackend.sendOtp(identifier, isPhone) },
                        onResult = { result ->
                            authBusy = false
                            result.onSuccess {
                                loginIdentifier = identifier.trim(); loginIsPhone = isPhone
                                prefs.edit().putString("login_identifier", loginIdentifier).putBoolean("login_is_phone", isPhone).apply()
                                otpSent = true
                                authMessage = "Verification code sent. Check your inbox or SMS."
                            }.onFailure { authError = true; authMessage = it.message ?: "Could not send the code." }
                        }
                    )
                },
                onVerify = { code ->
                    authBusy = true; authMessage = ""; authError = false
                    performAsync(
                        work = {
                            val session = StudyVerseBackend.verifyOtp(loginIdentifier, code, loginIsPhone)
                            val profile = StudyVerseBackend.getMyProfile(session.userId, session.accessToken)
                            session to profile
                        },
                        onResult = { result ->
                            authBusy = false
                            result.onSuccess { (session, profile) ->
                                accessToken = session.accessToken
                                refreshToken = session.refreshToken
                                secureSession.save(session.accessToken, session.refreshToken)
                                userId = session.userId
                                isDemo = false
                                signedIn = true
                                val existing = profile != null && profile.optString("username").isNotBlank()
                                profileReady = existing
                                if (existing) {
                                    displayName = profile!!.optString("display_name", "Student")
                                    username = profile.optString("username")
                                    age = profile.optInt("age", 15)
                                    grade = profile.optString("class_level", "Class 10")
                                }
                                prefs.edit()
                                    .putBoolean("signed_in", true).putBoolean("profile_ready", existing).putBoolean("demo_mode", false)
                                    .remove("access_token").putString("user_id", userId)
                                    .putString("display_name", displayName).putString("username", username)
                                    .putInt("age", age).putString("class_level", grade).apply()
                            }.onFailure { authError = true; authMessage = it.message ?: "Verification failed." }
                        }
                    )
                },
                onDemo = {
                    isDemo = true; signedIn = true; profileReady = false
                    accessToken = ""; userId = "local-demo"
                    prefs.edit().putBoolean("signed_in", true).putBoolean("profile_ready", false).putBoolean("demo_mode", true)
                        .remove("access_token").putString("user_id", userId).apply()
                }
            )
            !profileReady -> ProfileSetupScreen(
                initialName = displayName, initialAge = age, initialGrade = grade, initialUsername = username,
                onSave = { name, newAge, newGrade, newUsername ->
                    authBusy = true; authMessage = ""; authError = false
                    val session = StudyVerseSession(userId, accessToken, refreshToken, if (!loginIsPhone) loginIdentifier else null, if (loginIsPhone) loginIdentifier else null)
                    if (isDemo) {
                        saveLocalProfile(prefs, name, newAge, newGrade, newUsername)
                        displayName = name; age = newAge; grade = newGrade; username = newUsername
                        profileReady = true; authBusy = false
                    } else {
                        performAsync(
                            work = { StudyVerseBackend.saveProfile(session, name, newAge, newGrade, newUsername) },
                            onResult = { result ->
                                authBusy = false
                                result.onSuccess {
                                    saveLocalProfile(prefs, name, newAge, newGrade, newUsername)
                                    displayName = name; age = newAge; grade = newGrade; username = newUsername
                                    profileReady = true
                                }.onFailure { authError = true; authMessage = it.message ?: "Could not save your profile. Username may already be taken." }
                            }
                        )
                    }
                },
                busy = authBusy, message = authMessage, error = authError
            )
            else -> MainStudyApp(
                database = database, prefs = prefs, displayName = displayName, username = username,
                grade = grade, isDemo = isDemo, userId = userId, token = accessToken,
                onSignOut = {
                    val tokenToRevoke = accessToken
                    performAsync(work={StudyVerseBackend.signOut(tokenToRevoke)},onResult={})
                    secureSession.clear()
                    prefs.edit().clear().apply()
                    signedIn = false; profileReady = false; isDemo = false; accessToken = ""; refreshToken = ""; userId = ""
                    otpSent = false; authMessage = ""; displayName = ""; username = ""
                }
            )
        }
    }
}

private fun saveLocalProfile(prefs: android.content.SharedPreferences, name: String, age: Int, grade: String, username: String) {
    prefs.edit().putBoolean("signed_in", true).putBoolean("profile_ready", true)
        .putString("display_name", name).putInt("age", age).putString("class_level", grade)
        .putString("username", username).apply()
}

private fun <T> performAsync(work: () -> T, onResult: (Result<T>) -> Unit) {
    Thread {
        val result = runCatching(work)
        Handler(Looper.getMainLooper()).post { onResult(result) }
    }.start()
}

@Composable
private fun Starfield(modifier: Modifier = Modifier) {
    val twinkle by rememberInfiniteTransition(label = "starfield").animateFloat(
        initialValue = 0.2f, targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "twinkle"
    )
    Canvas(modifier) {
        val points = listOf(
            Offset(size.width*.10f,size.height*.10f),Offset(size.width*.80f,size.height*.12f),
            Offset(size.width*.90f,size.height*.35f),Offset(size.width*.15f,size.height*.58f),
            Offset(size.width*.73f,size.height*.72f),Offset(size.width*.35f,size.height*.84f),
            Offset(size.width*.55f,size.height*.28f),Offset(size.width*.05f,size.height*.42f)
        )
        points.forEachIndexed { i, p ->
            drawCircle(if (i % 2 == 0) Mint.copy(alpha=twinkle) else Purple.copy(alpha=twinkle), radius=if(i%3==0) 2.5.dp.toPx() else 1.4.dp.toPx(), center=p)
        }
    }
}

@Composable
private fun LoginScreen(
    configured: Boolean, otpSent: Boolean, busy: Boolean, message: String, error: Boolean,
    onSaveConfig: (String, String) -> Unit, onResetOtp: () -> Unit,
    onSendOtp: (String, Boolean) -> Unit, onVerify: (String) -> Unit, onDemo: () -> Unit
) {
    var usePhone by remember { mutableStateOf(false) }
    var showCloudSetup by remember { mutableStateOf(false) }
    var cloudUrl by remember { mutableStateOf("") }
    var cloudKey by remember { mutableStateOf("") }
    var cloudSetupError by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    val pulse by rememberInfiniteTransition(label = "loginPulse").animateFloat(
        initialValue = 0.92f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "pulse"
    )
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF080A18), Color(0xFF17133C), Color(0xFF061B31))))) {
        Starfield(Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.TopEnd).offset(x=65.dp,y=(-55).dp).size(250.dp).scaleSafe(pulse).background(Brush.radialGradient(listOf(Purple.copy(alpha=.22f), Color.Transparent)), CircleShape))
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(70.dp))
            Box(Modifier.size(88.dp).shadow(30.dp, RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Purple, Cyan, Mint)), RoundedCornerShape(28.dp)), contentAlignment=Alignment.Center) {
                Icon(Icons.Default.AutoStories, null, tint=Void, modifier=Modifier.size(48.dp))
            }
            Spacer(Modifier.height(20.dp))
            Text("StudyVerse", color=TextMain, fontSize=34.sp, fontWeight=FontWeight.Black, letterSpacing=(-1).sp)
            Text("LEARN • EXPERIMENT • CONNECT", color=Mint, fontSize=11.sp, fontWeight=FontWeight.Bold, letterSpacing=2.sp)
            Spacer(Modifier.height(36.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Text(if (otpSent) "Verify it's you" else "Your next chapter starts here", color=TextMain, style=MaterialTheme.typography.headlineSmall, fontWeight=FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text(if (otpSent) "Enter the one-time code we sent you." else "Sign in with your mobile number or Gmail address.", color=TextMuted)
                if (!otpSent) {
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Void.copy(alpha=.7f)).padding(4.dp)) {
                        ModePill("Email", !usePhone, Modifier.weight(1f)) { usePhone=false }
                        ModePill("Phone", usePhone, Modifier.weight(1f)) { usePhone=true }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value=identifier, onValueChange={ identifier=it },
                        modifier=Modifier.fillMaxWidth(), singleLine=true,
                        label={ Text(if(usePhone) "Mobile number with country code" else "Email address") },
                        placeholder={ Text(if(usePhone) "+91 98XXXXXXXX" else "you@gmail.com") },
                        keyboardOptions=KeyboardOptions(keyboardType=if(usePhone) KeyboardType.Phone else KeyboardType.Email),
                        leadingIcon={ Icon(if(usePhone) Icons.Default.PhoneAndroid else Icons.Default.MailOutline, null) },
                        shape=RoundedCornerShape(16.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick={ onSendOtp(identifier.trim(),usePhone) },
                        modifier=Modifier.fillMaxWidth().height(54.dp),
                        enabled=!busy && configured && identifier.isNotBlank(),
                        shape=RoundedCornerShape(17.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=Mint, contentColor=Void)
                    ) { Text(if(busy) "Sending code…" else "Continue securely", fontWeight=FontWeight.ExtraBold) }
                } else {
                    Spacer(Modifier.height(18.dp))
                    OutlinedTextField(code,{code=it.filter(Char::isDigit).take(8)},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("One-time verification code")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),shape=RoundedCornerShape(16.dp))
                    Spacer(Modifier.height(14.dp))
                    Button(onClick={onVerify(code)},modifier=Modifier.fillMaxWidth().height(54.dp),enabled=!busy && code.length>=4,shape=RoundedCornerShape(17.dp),colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Void)) {
                        Text(if(busy) "Verifying…" else "Verify & sign in",fontWeight=FontWeight.ExtraBold)
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        TextButton(onClick={code="";onResetOtp()}) { Text("Change email / phone") }
                        TextButton(onClick={onSendOtp(identifier,usePhone); code=""},enabled=!busy) { Text("Resend code") }
                    }
                }
                if(message.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(message,color=if(error) Pink else Mint,style=MaterialTheme.typography.bodySmall)
                }
                if(!configured) {
                    Spacer(Modifier.height(14.dp))
                    Text("Connect your StudyVerse cloud project to enable verified accounts, student search, shared notes and online chat.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
                } else {
                    Text("Email OTP and SMS OTP are verified by Supabase Auth. Your session is encrypted and refreshed automatically.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
                }
            }
            if(!configured) {
                Spacer(Modifier.height(13.dp))
                OutlinedButton(onClick={showCloudSetup=true},modifier=Modifier.fillMaxWidth().height(48.dp),shape=RoundedCornerShape(15.dp),border=androidx.compose.foundation.BorderStroke(1.dp,NotesBlueCompat)) {
                    Icon(Icons.Default.CloudSync,null,tint=Cyan); Spacer(Modifier.width(8.dp)); Text("Connect StudyVerse cloud",color=Color.White,fontWeight=FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(18.dp))
            OutlinedButton(onClick=onDemo,modifier=Modifier.fillMaxWidth().height(52.dp),shape=RoundedCornerShape(16.dp),border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.2f))) {
                Icon(Icons.Default.Explore,null,tint=Cyan); Spacer(Modifier.width(8.dp)); Text("Explore in Demo Mode",color=TextMain,fontWeight=FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text("Your study space. Your pace. Your people.",color=TextMuted,style=MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(32.dp))
        }
    }
    if(showCloudSetup) {
        AlertDialog(
            onDismissRequest={showCloudSetup=false},
            title={Text("Connect your Supabase project")},
            text={
                Column {
                    Text("Paste the Project URL and the public publishable key from your StudyVerse Supabase project.",color=TextMuted)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(cloudUrl,{cloudUrl=it},modifier=Modifier.fillMaxWidth(),label={Text("Project URL")},placeholder={Text("https://your-project.supabase.co")},singleLine=true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(cloudKey,{cloudKey=it},modifier=Modifier.fillMaxWidth(),label={Text("Publishable / anon key")},singleLine=true)
                    if(cloudSetupError.isNotBlank()) Text(cloudSetupError,color=Pink,style=MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text("Never paste a service-role or secret key here.",color=TextMuted,style=MaterialTheme.typography.labelSmall)
                }
            },
            confirmButton={
                TextButton(onClick={
                    runCatching { onSaveConfig(cloudUrl,cloudKey); showCloudSetup=false }
                        .onFailure { cloudSetupError=it.message ?: "Could not save this project." }
                }) { Text("Connect",color=Mint) }
            },
            dismissButton={TextButton(onClick={showCloudSetup=false}){Text("Cancel")}}
        )
    }
}

private val NotesBlueCompat = Color(0xFF66C7FF)

private fun Modifier.scaleSafe(scale: Float): Modifier = this.then(Modifier.graphicsLayerCompat(scale))

private fun Modifier.graphicsLayerCompat(scale: Float): Modifier = this.graphicsLayer(scaleX=scale, scaleY=scale)

@Composable
private fun ModePill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(if(selected) Panel2 else Color.Transparent).clickable(onClick=onClick).padding(vertical=12.dp),contentAlignment=Alignment.Center) {
        Text(label,color=if(selected) Mint else TextMuted,fontWeight=FontWeight.Bold)
    }
}

@Composable
private fun GlassPanel(modifier: Modifier=Modifier, content: @Composable ColumnScope.()->Unit) {
    Card(modifier,shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=Color(0xD9161D33)),border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.10f))) {
        Column(Modifier.padding(20.dp),content=content)
    }
}

@Composable
private fun ProfileSetupScreen(
    initialName:String, initialAge:Int, initialGrade:String, initialUsername:String,
    onSave:(String,Int,String,String)->Unit, busy:Boolean, message:String, error:Boolean
) {
    var name by remember { mutableStateOf(initialName) }
    var ageText by remember { mutableStateOf(initialAge.toString()) }
    var grade by remember { mutableStateOf(initialGrade) }
    var username by remember { mutableStateOf(initialUsername) }
    val cleanUser = username.lowercase().replace(" ","")
    val valid = name.isNotBlank() && (ageText.toIntOrNull()?.let { it in 10..25 } == true) && cleanUser.matches(Regex("[a-z0-9_]{3,20}"))
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Void,Color(0xFF17143B),Color(0xFF062B3A))))) {
        Starfield(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp)) {
            Spacer(Modifier.height(40.dp))
            Text("Let's build your\nstudent profile.",color=TextMain,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Black)
            Spacer(Modifier.height(8.dp))
            Text("This is how classmates will find you.",color=TextMuted)
            Spacer(Modifier.height(24.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                OutlinedTextField(name,{name=it},modifier=Modifier.fillMaxWidth(),label={Text("Your name")},singleLine=true)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(ageText,{ageText=it.filter(Char::isDigit).take(2)},modifier=Modifier.fillMaxWidth(),label={Text("Age")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                Spacer(Modifier.height(14.dp))
                Text("Choose your class",color=TextMain,fontWeight=FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf("Class 9","Class 10").forEach { FilterChip(selected=grade==it,onClick={grade=it},label={Text(it)}) }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    listOf("Class 11","Class 12").forEach { FilterChip(selected=grade==it,onClick={grade=it},label={Text(it)}) }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(username,{username=it.lowercase().filter { c -> c.isLetterOrDigit() || c=='_' }.take(20)},modifier=Modifier.fillMaxWidth(),label={Text("Unique username")},placeholder={Text("e.g. luv_science")},singleLine=true,leadingIcon={Text("@",color=Mint,fontWeight=FontWeight.Black)})
                Text("3–20 characters • letters, numbers and underscore",color=TextMuted,style=MaterialTheme.typography.labelSmall)
                if(message.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(message,color=if(error) Pink else Mint,style=MaterialTheme.typography.bodySmall) }
                Spacer(Modifier.height(18.dp))
                Button(onClick={onSave(name.trim(),ageText.toInt(),grade,cleanUser)},modifier=Modifier.fillMaxWidth().height(54.dp),enabled=valid && !busy,shape=RoundedCornerShape(17.dp),colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Void)) {
                    Text(if(busy) "Saving profile…" else "Create my StudyVerse profile",fontWeight=FontWeight.ExtraBold)
                }
            }
            Spacer(Modifier.height(22.dp))
            Text("A username is public inside the student directory. Don't use passwords or sensitive information as your username.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MainStudyApp(
    database:StudyVerseDatabase, prefs:android.content.SharedPreferences,
    displayName:String, username:String, grade:String, isDemo:Boolean, userId:String, token:String, onSignOut:()->Unit
) {
    var tab by remember { mutableStateOf(StudyTab.HOME) }
    var showProfile by remember { mutableStateOf(false) }
    Scaffold(
        containerColor=Void,
        bottomBar={
            NavigationBar(containerColor=Color(0xFF0F1729),tonalElevation=0.dp) {
                StudyTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected=tab==item,onClick={tab=item},
                        icon={
                            Icon(when(item){
                                StudyTab.HOME->Icons.Default.Home
                                StudyTab.LEARN->Icons.Default.MenuBook
                                StudyTab.LAB->Icons.Default.Science
                                StudyTab.CHAT->Icons.Default.Groups
                                StudyTab.NOTES->Icons.Default.EditNote
                            },contentDescription=item.label)
                        },
                        label={Text(item.label,maxLines=1)},
                        colors=NavigationBarItemDefaults.colors(selectedIconColor=Mint,selectedTextColor=Mint,indicatorColor=Purple.copy(alpha=.18f),unselectedIconColor=TextMuted,unselectedTextColor=TextMuted)
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(Void)) {
            AnimatedContent(targetState=tab,label="tabContent") { active ->
                when(active) {
                    StudyTab.HOME -> HomeScreen(displayName,username,grade,isDemo,{tab=it},{showProfile=true})
                    StudyTab.LEARN -> LibraryScreen(grade)
                    StudyTab.LAB -> ScienceLabProScreen()
                    StudyTab.CHAT -> FriendsScreen(database,displayName,userId,token,isDemo)
                    StudyTab.NOTES -> StudyVerseSocialNotesScreen(displayName,username,userId,token,isDemo)
                }
            }
            if(showProfile) ProfileSheet(displayName,username,grade,isDemo,onSignOut){showProfile=false}
        }
    }
}

@Composable
private fun PageFrame(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxSize().background(Void).verticalScroll(rememberScrollState()).padding(start=18.dp,end=18.dp,top=18.dp,bottom=22.dp),content=content)
}

@Composable
private fun PageHeading(title:String,subtitle:String, action:(@Composable ()->Unit)?=null) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title,color=TextMain,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Black)
            Spacer(Modifier.height(3.dp))
            Text(subtitle,color=TextMuted,style=MaterialTheme.typography.bodyMedium)
        }
        action?.invoke()
    }
}

@Composable
private fun HomeScreen(
    name:String, username:String, grade:String, isDemo:Boolean,
    onNavigate:(StudyTab)->Unit, onProfile:()->Unit
) {
    val glow by rememberInfiniteTransition(label="homeAurora").animateFloat(
        .12f,.42f,infiniteRepeatable(tween(2600, easing=FastOutSlowInEasing),RepeatMode.Reverse),label="auroraGlow"
    )
    PageFrame {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("STUDYVERSE",color=Mint,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=2.sp)
                Text("Your world of learning.",color=TextMain,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Black)
                Text("Discover more. Build your future.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
            }
            Box(
                Modifier.size(49.dp).shadow(12.dp,CircleShape)
                    .clip(CircleShape).background(Brush.linearGradient(listOf(Purple,Cyan,Mint)))
                    .clickable(onClick=onProfile),
                contentAlignment=Alignment.Center
            ) {
                Text(name.take(1).uppercase(),color=Void,fontWeight=FontWeight.Black,fontSize=21.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min=220.dp)
                .shadow(22.dp,RoundedCornerShape(29.dp))
                .clip(RoundedCornerShape(29.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF34206D),Color(0xFF123F60),Color(0xFF0B253A))))
                .padding(20.dp)
        ) {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Cyan.copy(alpha=glow),radius=size.width*.40f,center=Offset(size.width*.94f,size.height*.10f))
                drawCircle(Purple.copy(alpha=glow*.75f),radius=size.width*.31f,center=Offset(size.width*.08f,size.height*.96f))
                drawCircle(Mint.copy(alpha=glow*.23f),radius=size.width*.18f,center=Offset(size.width*.78f,size.height*.87f),style=Stroke(2.dp.toPx()))
            }
            Column {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Surface(color=Mint.copy(alpha=.16f),shape=RoundedCornerShape(50.dp)) {
                        Text(if(isDemo) "EXPLORER MODE" else "STUDENT SPACE",Modifier.padding(horizontal=10.dp,vertical=6.dp),color=Mint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.AutoAwesome,null,tint=Color(0xFFFFD88A),modifier=Modifier.size(25.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text("Welcome back,",color=Color.White.copy(alpha=.78f),fontSize=13.sp,fontWeight=FontWeight.Medium)
                Text(name.ifBlank { "Explorer" },color=TextMain,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.Black)
                Text(grade+"   •   @"+username.ifBlank { "student" },color=Color.White.copy(alpha=.75f),fontWeight=FontWeight.Medium)
                Spacer(Modifier.height(15.dp))
                Text("Curiosity is your superpower.",color=Color.White,fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.height(17.dp))
                Button(
                    onClick={onNavigate(StudyTab.LAB)},
                    shape=RoundedCornerShape(15.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Void)
                ) {
                    Icon(Icons.Default.Science,null)
                    Spacer(Modifier.width(8.dp))
                    Text("Enter the Discovery Lab",fontWeight=FontWeight.ExtraBold)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.ArrowForward,null,modifier=Modifier.size(17.dp))
                }
            }
        }
        Spacer(Modifier.height(23.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Explore your universe",color=TextMain,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Text("5 SPACES",color=Mint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
        }
        Spacer(Modifier.height(11.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            QuickTile("NCERT Library","Class 9–12 chapters",Icons.Default.MenuBook,Color(0xFF67C7FF),Modifier.weight(1f)){onNavigate(StudyTab.LEARN)}
            QuickTile("Discovery Lab","Interactive 3D practicals",Icons.Default.Science,Color(0xFF65F0D0),Modifier.weight(1f)){onNavigate(StudyTab.LAB)}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            QuickTile("Friends","Find your study circle",Icons.Default.Forum,Color(0xFFFF89B8),Modifier.weight(1f)){onNavigate(StudyTab.CHAT)}
            QuickTile("Notes Feed","Post notes & photos",Icons.Default.EditNote,Color(0xFFFFCF74),Modifier.weight(1f)){onNavigate(StudyTab.NOTES)}
        }
        Spacer(Modifier.height(16.dp))
        Surface(
            color=Panel,shape=RoundedCornerShape(21.dp),
            border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.06f)),
            modifier=Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Purple.copy(alpha=.35f),Cyan.copy(alpha=.22f)))),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Lightbulb,null,tint=Color(0xFFFFD27B),modifier=Modifier.size(25.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Learn by doing",color=TextMain,fontWeight=FontWeight.ExtraBold)
                    Text("Assemble, explore, observe and share your discoveries.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
                }
                Icon(Icons.Default.ChevronRight,null,tint=TextMuted)
            }
        }
        if(isDemo) {
            Spacer(Modifier.height(10.dp))
            Text("Demo mode: cloud login is needed for verified student accounts, shared notes and real friend chat.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun QuickTile(title:String,subtitle:String,icon:androidx.compose.ui.graphics.vector.ImageVector,tint:Color,modifier:Modifier=Modifier,onClick:()->Unit) {
    Card(modifier.padding(bottom=10.dp).clickable(onClick=onClick).animateContentSize(),shape=RoundedCornerShape(21.dp),colors=CardDefaults.cardColors(containerColor=Panel),border=androidx.compose.foundation.BorderStroke(1.dp,tint.copy(alpha=.20f))) {
        Column(Modifier.padding(15.dp)) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha=.14f)),contentAlignment=Alignment.Center) { Icon(icon,null,tint=tint,modifier=Modifier.size(24.dp)) }
            Spacer(Modifier.height(16.dp))
            Text(title,color=TextMain,fontWeight=FontWeight.ExtraBold)
            Text(subtitle,color=TextMuted,style=MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun LibraryScreen(profileGrade:String) {
    var selectedGrade by remember { mutableIntStateOf(profileGrade.filter(Char::isDigit).toIntOrNull() ?: 10) }
    var selectedSubject by remember { mutableStateOf(ExperimentCatalog.subjectsFor(selectedGrade).first()) }
    val subjects=ExperimentCatalog.subjectsFor(selectedGrade)
    val experiments=ExperimentCatalog.forGrade(selectedGrade).filter{it.subject==selectedSubject}
    val chapters=experiments.map{it.chapter}.distinct()
    PageFrame {
        PageHeading("NCERT Library","Explore chapters with practical connections")
        Spacer(Modifier.height(16.dp))
        Text("SELECT CLASS",color=TextMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            (9..12).forEach { g -> FilterChip(selected=selectedGrade==g,onClick={selectedGrade=g;selectedSubject=ExperimentCatalog.subjectsFor(g).first()},label={Text("Class $g")}) }
        }
        Spacer(Modifier.height(14.dp))
        Text("SUBJECT",color=TextMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            subjects.forEach { s -> FilterChip(selected=selectedSubject==s,onClick={selectedSubject=s},label={Text(s)}) }
        }
        Spacer(Modifier.height(18.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Text("Class $selectedGrade · $selectedSubject",color=TextMain,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
            Text("${chapters.size} practical-linked chapters · ${experiments.size} experiment cards",color=Mint,style=MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        chapters.forEachIndexed { index, chapter ->
            val count=experiments.count{it.chapter==chapter}
            Card(Modifier.fillMaxWidth().padding(bottom=9.dp),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=Panel)) {
                Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Purple.copy(alpha=.16f)),contentAlignment=Alignment.Center) {
                        Text("%02d".format(index+1),color=Mint,fontWeight=FontWeight.Black)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(chapter,color=TextMain,fontWeight=FontWeight.Bold)
                        Text("$count practical / activity cards",color=TextMuted,style=MaterialTheme.typography.labelSmall)
                    }
                    Icon(Icons.Default.ChevronRight,null,tint=TextMuted)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("The practical index is mapped to NCERT topics and laboratory-manual themes. Check the latest school/board edition for its exact prescribed practical list.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ScienceLabScreen() {
    var selectedGrade by remember { mutableIntStateOf(10) }
    var selectedSubject by remember { mutableStateOf("Science") }
    var selectedExperiment by remember { mutableStateOf<StudyExperiment?>(null) }
    val subjects=ExperimentCatalog.subjectsFor(selectedGrade)
    val filtered=ExperimentCatalog.forGrade(selectedGrade).filter{it.subject==selectedSubject}
    Crossfade(targetState=selectedExperiment,label="labDetail") { experiment ->
        if(experiment==null) {
            PageFrame {
                PageHeading("Science Lab","Build it. Test it. Understand it.")
                Spacer(Modifier.height(16.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp)).background(Brush.linearGradient(listOf(Color(0xFF2C2864),Color(0xFF12506A)))).padding(18.dp)) {
                    Column {
                        Text("VIRTUAL LAB  •  3D WORKBENCH",color=Mint,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=1.2.sp)
                        Spacer(Modifier.height(7.dp))
                        Text("Your experiment,\nyour decisions.",color=TextMain,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Black)
                        Text("Choose apparatus, assemble the setup and run a live simulation.",color=Color.White.copy(alpha=.75f),style=MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("CHOOSE YOUR CLASS",color=TextMuted,fontSize=11.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    (9..12).forEach { g -> FilterChip(selected=selectedGrade==g,onClick={selectedGrade=g;selectedSubject=ExperimentCatalog.subjectsFor(g).first()},label={Text("Class $g")}) }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    subjects.forEach { s -> FilterChip(selected=selectedSubject==s,onClick={selectedSubject=s},label={Text(s)}) }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("$selectedSubject experiments",color=TextMain,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                    Spacer(Modifier.weight(1f)); Text("${filtered.size} LABS",color=Mint,fontSize=10.sp,fontWeight=FontWeight.Black)
                }
                Spacer(Modifier.height(10.dp))
                filtered.forEach { item ->
                    Card(Modifier.fillMaxWidth().padding(bottom=10.dp).clickable{selectedExperiment=item},shape=RoundedCornerShape(19.dp),colors=CardDefaults.cardColors(containerColor=Panel),border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.06f))) {
                        Row(Modifier.padding(15.dp),verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(simColor(item.simulation).copy(alpha=.16f)),contentAlignment=Alignment.Center) {
                                Icon(simIcon(item.simulation),null,tint=simColor(item.simulation),modifier=Modifier.size(25.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.title,color=TextMain,fontWeight=FontWeight.Bold)
                                Text(item.chapter,color=TextMuted,style=MaterialTheme.typography.bodySmall,maxLines=2)
                                Spacer(Modifier.height(4.dp))
                                Text("3D SETUP  •  INTERACTIVE",color=Mint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=.7.sp)
                            }
                            Icon(Icons.Default.ChevronRight,null,tint=TextMuted)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("45 starter experiment cards are included in this build. They cover key NCERT chapter activities and senior-secondary practical themes; the complete textbook-by-textbook activity inventory still needs a final edition-wise audit.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
            }
        } else {
            ExperimentDetail(experiment){selectedExperiment=null}
        }
    }
}

private fun simColor(kind:String)=when(kind){
    "chemistry","titration"->Color(0xFFFFB86B)
    "biology","molecule"->Mint
    "circuit","magnetism"->Cyan
    "optics","wave"->Color(0xFFFFD66B)
    else->Purple
}
private fun simIcon(kind:String)=when(kind){
    "chemistry","titration"->Icons.Default.Science
    "biology"->Icons.Default.Biotech
    "molecule"->Icons.Default.Hub
    "circuit"->Icons.Default.Bolt
    "optics"->Icons.Default.LightMode
    "wave"->Icons.Default.GraphicEq
    "pendulum","mechanics","motion"->Icons.Default.Speed
    "measurement"->Icons.Default.Straighten
    "magnetism"->Icons.Default.Explore
    else->Icons.Default.Science
}

@Composable
private fun ExperimentDetail(experiment:StudyExperiment,onBack:()->Unit) {
    var assembled by remember(experiment.id){mutableStateOf(setOf<String>())}
    var completed by remember(experiment.id){mutableStateOf(setOf<Int>())}
    var running by remember(experiment.id){mutableStateOf(false)}
    var control by remember(experiment.id){mutableFloatStateOf(.45f)}
    var showObservation by remember(experiment.id){mutableStateOf(false)}
    Column(Modifier.fillMaxSize().background(Void)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=10.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=TextMain)}
            Column(Modifier.weight(1f)) {
                Text("CLASS ${experiment.grade}  •  ${experiment.subject.uppercase()}",color=Mint,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                Text(experiment.chapter,color=TextMuted,style=MaterialTheme.typography.labelSmall,maxLines=1)
            }
            Surface(color=Purple.copy(alpha=.18f),shape=RoundedCornerShape(50.dp)){Text("3D LAB",Modifier.padding(horizontal=10.dp,vertical=7.dp),color=Purple,fontSize=10.sp,fontWeight=FontWeight.Black)}
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=16.dp)) {
            Text(experiment.title,color=TextMain,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Black)
            Spacer(Modifier.height(6.dp))
            Text(experiment.objective,color=TextMuted)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().height(245.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF080D1A))) {
                AndroidView(factory={ StudyVerseLab3DView(it, experiment.simulation) },modifier=Modifier.fillMaxSize())
                Surface(Modifier.align(Alignment.TopStart).padding(10.dp),color=Color.Black.copy(alpha=.48f),shape=RoundedCornerShape(50.dp)) {
                    Row(Modifier.padding(horizontal=9.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(Mint,CircleShape)); Spacer(Modifier.width(6.dp)); Text("LIVE 3D SCENE  •  DRAG TO ROTATE",color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("1  ·  ASSEMBLE YOUR APPARATUS",color=Mint,fontSize=11.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
            Text("Tap each item to add it to your workbench.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(9.dp))
            experiment.equipment.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth().padding(bottom=7.dp).clip(RoundedCornerShape(13.dp)).background(if(item in assembled) Color(0xFF15352F) else Panel).clickable{assembled=if(item in assembled) assembled-item else assembled+item}.padding(11.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(if(item in assembled) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,null,tint=if(item in assembled) Mint else Cyan)
                    Spacer(Modifier.width(10.dp)); Text(item,color=TextMain,modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
                    Text(if(item in assembled) "ADDED" else "ADD",color=if(item in assembled) Mint else TextMuted,fontSize=9.sp,fontWeight=FontWeight.Black)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("2  ·  RUN THE SIMULATION",color=Mint,fontSize=11.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
            GlassPanel(Modifier.fillMaxWidth()) {
                AnimatedSimulation(experiment.simulation,control,running)
                Spacer(Modifier.height(10.dp))
                Text("Adjust the experiment control",color=TextMain,fontWeight=FontWeight.Bold)
                Slider(control,{control=it},valueRange=0f..1f)
                Text(simResult(experiment.simulation,control),color=Cyan,fontWeight=FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Button(onClick={running=!running},modifier=Modifier.fillMaxWidth(),enabled=assembled.isNotEmpty(),colors=ButtonDefaults.buttonColors(containerColor=if(running) Pink else Mint,contentColor=Void),shape=RoundedCornerShape(14.dp)) {
                    Icon(if(running) Icons.Default.Pause else Icons.Default.PlayArrow,null); Spacer(Modifier.width(7.dp)); Text(if(running) "Pause simulation" else "Run experiment",fontWeight=FontWeight.ExtraBold)
                }
                if(assembled.size<experiment.equipment.size) Text("Apparatus added: ${assembled.size}/${experiment.equipment.size}",color=TextMuted,style=MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(16.dp))
            Text("3  ·  PERFORM THE PROCEDURE",color=Mint,fontSize=11.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
            Spacer(Modifier.height(8.dp))
            experiment.steps.forEachIndexed { index, step ->
                Row(Modifier.fillMaxWidth().padding(bottom=8.dp).clip(RoundedCornerShape(14.dp)).background(Panel).clickable{completed=if(index in completed) completed-index else completed+index}.padding(12.dp),verticalAlignment=Alignment.Top) {
                    Checkbox(checked=index in completed,onCheckedChange={checked->completed=if(checked) completed+index else completed-index},colors=CheckboxDefaults.colors(checkedColor=Mint))
                    Text(step,color=if(index in completed) TextMuted else TextMain,modifier=Modifier.padding(top=10.dp),style=MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassPanel(Modifier.fillMaxWidth()) {
                Text("WHAT YOU SHOULD OBSERVE",color=Color(0xFFFFD88A),fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
                Spacer(Modifier.height(7.dp))
                Text(experiment.observation,color=TextMain)
                Spacer(Modifier.height(12.dp))
                Text("SAFETY NOTE",color=Pink,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
                Spacer(Modifier.height(5.dp))
                Text(experiment.safety,color=TextMuted,style=MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))
                Button(onClick={showObservation=true},modifier=Modifier.fillMaxWidth(),enabled=completed.size==experiment.steps.size,colors=ButtonDefaults.buttonColors(containerColor=Purple,contentColor=Color.White),shape=RoundedCornerShape(14.dp)) {
                    Icon(Icons.Default.AssignmentTurnedIn,null); Spacer(Modifier.width(7.dp)); Text("Finish & record observation")
                }
            }
            Spacer(Modifier.height(22.dp))
        }
    }
    if(showObservation) AlertDialog(onDismissRequest={showObservation=false},title={Text("Experiment completed")},text={Text("Great work!\n\n${experiment.title}\n\nObservation: ${experiment.observation}")},confirmButton={TextButton(onClick={showObservation=false}){Text("Done")}})
}

@Composable
private fun AnimatedSimulation(kind:String,control:Float,running:Boolean) {
    val phase by rememberInfiniteTransition(label="simulation").animateFloat(0f,1f,infiniteRepeatable(tween(1600),RepeatMode.Reverse),label="phase")
    val factor=if(running) phase else .35f
    Canvas(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF080E1B))) {
        val mid=size.height*.55f
        when(kind) {
            "pendulum" -> {
                val pivot=Offset(size.width*.5f,25f); val a=(control*.85f-.42f)*.8f + if(running) sin(phase*PI.toFloat())*.5f else 0f
                val end=Offset(pivot.x+sin(a)*size.height*.72f,pivot.y+cos(a)*size.height*.72f)
                drawLine(Cyan,pivot,end,strokeWidth=5.dp.toPx()); drawCircle(Purple,13.dp.toPx(),end); drawCircle(Mint,5.dp.toPx(),pivot)
            }
            "circuit","magnetism" -> {
                drawLine(Cyan,Offset(25f,mid),Offset(size.width*.78f,mid),strokeWidth=4.dp.toPx())
                drawLine(Cyan,Offset(25f,mid),Offset(25f,mid-32f),strokeWidth=4.dp.toPx())
                drawLine(Cyan,Offset(25f,mid-32f),Offset(size.width*.80f,mid-32f),strokeWidth=4.dp.toPx())
                drawLine(Cyan,Offset(size.width*.80f,mid-32f),Offset(size.width*.80f,mid),strokeWidth=4.dp.toPx())
                drawLine(Mint,Offset(17f,mid-12f),Offset(33f,mid-12f),strokeWidth=4.dp.toPx())
                drawCircle(Color(0xFFFFD66B).copy(alpha=.55f+.4f*factor),18.dp.toPx(),Offset(size.width*.5f,mid-32f),style=Stroke(4.dp.toPx()))
                repeat(5){i->val x=35f+((phase+i*.18f)%1f)*(size.width*.70f);drawCircle(Mint,3.dp.toPx(),Offset(x,mid-32f))}
            }
            "optics" -> {
                val lensX=size.width*.56f
                drawLine(Color.White,Offset(20f,mid),Offset(size.width-20f,mid),alpha=.20f,strokeWidth=1.dp.toPx())
                drawLine(Color(0xFFFFD66B),Offset(20f,mid-42f),Offset(lensX,mid-42f),strokeWidth=3.dp.toPx())
                drawLine(Color(0xFFFFD66B),Offset(lensX,mid-42f),Offset(size.width-28f,mid+48f),strokeWidth=3.dp.toPx())
                drawLine(Cyan,Offset(lensX,20f),Offset(lensX,size.height-20f),strokeWidth=4.dp.toPx())
                drawCircle(Cyan,28.dp.toPx(),Offset(lensX,mid),style=Stroke(3.dp.toPx()))
            }
            "wave" -> {
                val path=Path()
                for(x in 0..160){val px=size.width*x/160f;val py=mid+sin(x/160f*PI.toFloat()*4+phase*PI.toFloat())*size.height*.28f*control.coerceAtLeast(.15f);if(x==0)path.moveTo(px,py)else path.lineTo(px,py)}
                drawPath(path,Mint,style=Stroke(3.dp.toPx()))
                drawLine(Color.White.copy(alpha=.20f),Offset(0f,mid),Offset(size.width,mid),strokeWidth=1.dp.toPx())
            }
            "biology","molecule" -> {
                val count=if(kind=="biology") 4 else 5
                repeat(count){i->
                    val cx=size.width*(.18f+i*.16f);val cy=mid+sin(phase*PI.toFloat()+i)*18f
                    drawCircle(Mint.copy(alpha=.20f),24.dp.toPx(),Offset(cx,cy))
                    drawCircle(if(i%2==0) Purple else Cyan,15.dp.toPx(),Offset(cx,cy),style=Stroke(2.dp.toPx()))
                    drawCircle(Color(0xFFFFD88A),5.dp.toPx(),Offset(cx+4f,cy-3f))
                }
            }
            "chemistry","titration" -> {
                val bx=size.width*.5f
                drawLine(Cyan,Offset(bx-42f,25f),Offset(bx-32f,size.height-24f),strokeWidth=4.dp.toPx())
                drawLine(Cyan,Offset(bx+42f,25f),Offset(bx+32f,size.height-24f),strokeWidth=4.dp.toPx())
                drawLine(Cyan,Offset(bx-32f,size.height-24f),Offset(bx+32f,size.height-24f),strokeWidth=4.dp.toPx())
                drawRect(Color(0xFF7A52D7).copy(alpha=.65f),Offset(bx-30f,mid),androidx.compose.ui.geometry.Size(60f,size.height*.33f))
                repeat(7){i->val x=bx-23f+(i%3)*22f;val y=size.height-35f-((phase*70f+i*17f)%75f);drawCircle(Color.White.copy(alpha=.8f),3.dp.toPx(),Offset(x,y))}
            }
            "motion","measurement","mechanics","fluid" -> {
                drawLine(Color.White.copy(alpha=.4f),Offset(25f,size.height-25f),Offset(size.width-20f,size.height-25f),strokeWidth=2.dp.toPx())
                drawLine(Color.White.copy(alpha=.4f),Offset(25f,18f),Offset(25f,size.height-25f),strokeWidth=2.dp.toPx())
                val path=Path().apply{moveTo(25f,size.height-25f);lineTo(size.width*.22f,size.height*.74f);lineTo(size.width*.45f,size.height*.53f);lineTo(size.width*.72f,size.height*.31f);lineTo(size.width*.91f,size.height*.18f)}
                drawPath(path,Cyan,style=Stroke(3.dp.toPx()))
                drawCircle(Mint,6.dp.toPx(),Offset(25f+(size.width-45f)*control,size.height-25f-(size.height-50f)*control))
            }
            else -> {
                val w=size.width*.42f
                drawRoundRect(Cyan.copy(alpha=.35f),Offset(size.width/2-w,25f),androidx.compose.ui.geometry.Size(w*2,size.height-50f),cornerRadius=androidx.compose.ui.geometry.CornerRadius(18f),style=Stroke(3.dp.toPx()))
                drawCircle(Purple,19.dp.toPx(),Offset(size.width/2,mid))
            }
        }
    }
}

private fun simResult(kind:String,value:Float):String = when(kind) {
    "circuit" -> { val voltage=1f+value*11f; val current=voltage/12f; "Voltage ${"%.1f".format(voltage)} V  ·  Current ${"%.3f".format(current)} A (R = 12 Ω)" }
    "pendulum" -> { val length=.3+value*1.5; "Length ${"%.2f".format(length)} m  ·  Period ${"%.2f".format(2*PI*sqrt(length/9.81))} s" }
    "wave" -> "Frequency ${(100+value*900).toInt()} Hz  ·  Amplitude ${"%.2f".format(value)}"
    "optics" -> "Incident angle ${(10+value*70).toInt()}°  ·  Observe the refracted ray"
    "chemistry","titration" -> "Added reagent ${"%.1f".format(value*10)} mL  ·  Observe the indicator change"
    "biology","molecule" -> "Magnification ${(40+value*360).toInt()}×  ·  Inspect the model"
    else -> "Control setting: ${(value*100).toInt()}%  ·  Compare the live observation"
}

@Composable
private fun FriendsScreen(database:StudyVerseDatabase,currentName:String,userId:String,token:String,isDemo:Boolean) {
    var search by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<RemoteStudent>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<RemoteStudent?>(null) }
    var openedGroup by remember { mutableStateOf<StudyGroup?>(null) }
    if(selected!=null) {
        DirectChatScreen(selected!!,userId,token){selected=null}
        return
    }
    if(openedGroup!=null) {
        LocalGroupChat(database,openedGroup!!,currentName){openedGroup=null}
        return
    }
    PageFrame {
        PageHeading("Friends","Find classmates by their unique username")
        Spacer(Modifier.height(16.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Search,null,tint=Mint)
                Spacer(Modifier.width(8.dp))
                Text("Find a study buddy",color=TextMain,fontWeight=FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(search,{search=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search @username")},leadingIcon={Text("@",color=Mint,fontWeight=FontWeight.Black)})
            Spacer(Modifier.height(10.dp))
            Button(onClick={
                loading=true; message=""; error=false
                performAsync(
                    work={StudyVerseBackend.searchStudents(search,userId,token)},
                    onResult={r->
                        loading=false
                        r.onSuccess{results=it;if(it.isEmpty())message="No matching username found."}
                            .onFailure{error=true;message=it.message ?: "Search failed."}
                    }
                )
            },modifier=Modifier.fillMaxWidth(),enabled=!isDemo && token.isNotBlank() && search.trim().length>=3 && !loading,shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Void)) {
                Icon(Icons.Default.PersonSearch,null); Spacer(Modifier.width(8.dp)); Text(if(loading) "Searching…" else "Search students",fontWeight=FontWeight.ExtraBold)
            }
            if(isDemo || token.isBlank()) {
                Spacer(Modifier.height(8.dp))
                Text("Username search and cloud chat become available after Supabase sign-in is configured. Demo mode keeps chat on this device only.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
            }
            if(message.isNotBlank()) Text(message,color=if(error)Pink else Mint,style=MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(18.dp))
        Text("STUDENT DIRECTORY",color=TextMuted,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
        results.forEach { student ->
            Card(Modifier.fillMaxWidth().padding(top=9.dp),shape=RoundedCornerShape(17.dp),colors=CardDefaults.cardColors(containerColor=Panel)) {
                Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Purple,Cyan))),contentAlignment=Alignment.Center) {
                        Text(student.displayName.take(1).uppercase(),color=Void,fontWeight=FontWeight.Black,fontSize=18.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(student.displayName,color=TextMain,fontWeight=FontWeight.Bold)
                        Text("@${student.username}  •  ${student.classLevel}",color=TextMuted,style=MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick={
                        loading=true;message=""
                        performAsync(work={StudyVerseBackend.addFriend(userId,student.id,token)},onResult={r->
                            loading=false
                            r.onSuccess{selected=student}.onFailure{error=true;message=it.message ?: "Could not connect."}
                        })
                    }) { Icon(Icons.Default.ChatBubbleOutline,null,tint=Mint) }
                }
            }
        }
        if(results.isNotEmpty()) Text("Tap the chat icon to connect and start a direct conversation.",color=TextMuted,style=MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("Local study rooms",color=TextMain,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f)); Text("ON THIS DEVICE",color=TextMuted,fontSize=9.sp,fontWeight=FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        database.getGroups().forEach { group ->
            Card(Modifier.fillMaxWidth().padding(bottom=8.dp).clickable{openedGroup=group},shape=RoundedCornerShape(16.dp),colors=CardDefaults.cardColors(containerColor=Panel)) {
                Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Default.Groups,null,tint=Purple,modifier=Modifier.size(25.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(group.title,color=TextMain,fontWeight=FontWeight.Bold)
                        Text(group.description,color=TextMuted,style=MaterialTheme.typography.bodySmall,maxLines=2)
                    }
                    Icon(Icons.Default.ChevronRight,null,tint=TextMuted)
                }
            }
        }
    }
}

@Composable
private fun DirectChatScreen(student:RemoteStudent,userId:String,token:String,onBack:()->Unit) {
    var messages by remember { mutableStateOf<List<RemoteMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    fun refreshMessages() {
        busy=true
        performAsync(work={StudyVerseBackend.getMessages(userId,student.id,token)},onResult={r->
            busy=false;r.onSuccess{messages=it}.onFailure{status=it.message ?: "Could not load messages."}
        })
    }
    LaunchedEffect(student.id){refreshMessages()}
    Column(Modifier.fillMaxSize().background(Void).padding(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=TextMain)}
            Column(Modifier.weight(1f)) {
                Text(student.displayName,color=TextMain,fontWeight=FontWeight.Bold)
                Text("@${student.username}  •  Direct chat",color=Mint,style=MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick={refreshMessages()}){Icon(Icons.Default.Refresh,null,tint=TextMuted)}
        }
        HorizontalDivider(color=Color.White.copy(alpha=.08f))
        if(status.isNotBlank()) Text(status,color=Pink,style=MaterialTheme.typography.bodySmall)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(messages){ msg ->
                val mine=msg.senderId==userId
                Row(Modifier.fillMaxWidth(),horizontalArrangement=if(mine)Arrangement.End else Arrangement.Start) {
                    Surface(color=if(mine)Color(0xFF294C55) else Panel2,shape=RoundedCornerShape(18.dp)) {
                        Text(msg.body,Modifier.widthIn(max=280.dp).padding(12.dp),color=TextMain)
                    }
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(draft,{draft=it},modifier=Modifier.weight(1f),placeholder={Text("Write a message…")},maxLines=4,shape=RoundedCornerShape(18.dp))
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick={
                val text=draft.trim(); if(text.isNotEmpty()){
                    busy=true;draft=""
                    performAsync(work={StudyVerseBackend.sendMessage(userId,student.id,text,token);StudyVerseBackend.getMessages(userId,student.id,token)},onResult={r->
                        busy=false;r.onSuccess{messages=it}.onFailure{status=it.message ?: "Message could not be sent."}
                    })
                }
            },enabled=draft.isNotBlank()&&!busy,colors=IconButtonDefaults.filledIconButtonColors(containerColor=Mint,contentColor=Void)){Icon(Icons.Default.Send,null)}
        }
        if(busy) Text("Syncing…",color=TextMuted,style=MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun LocalGroupChat(database:StudyVerseDatabase,group:StudyGroup,currentName:String,onBack:()->Unit) {
    var draft by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val messages=remember(refresh,group.id){database.getMessages(group.id)}
    Column(Modifier.fillMaxSize().background(Void).padding(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=TextMain)}
            Column {
                Text(group.title,color=TextMain,fontWeight=FontWeight.Bold)
                Text("Local sample room · offline",color=TextMuted,style=MaterialTheme.typography.labelSmall)
            }
        }
        HorizontalDivider(color=Color.White.copy(alpha=.08f))
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical=10.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            items(messages){ msg ->
                val mine=msg.sender==currentName
                Row(Modifier.fillMaxWidth(),horizontalArrangement=if(mine)Arrangement.End else Arrangement.Start) {
                    Surface(color=if(mine)Color(0xFF294C55) else Panel2,shape=RoundedCornerShape(16.dp)) {
                        Column(Modifier.widthIn(max=280.dp).padding(12.dp)) {
                            if(!mine) Text(msg.sender,color=Mint,style=MaterialTheme.typography.labelSmall)
                            Text(msg.body,color=TextMain)
                        }
                    }
                }
            }
        }
        Row(verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(draft,{draft=it},modifier=Modifier.weight(1f),placeholder={Text("Write a message…")},maxLines=3)
            Spacer(Modifier.width(8.dp))
            FilledIconButton(onClick={if(draft.isNotBlank()){database.sendMessage(group.id,currentName,draft.trim());draft="";refresh++}},enabled=draft.isNotBlank(),colors=IconButtonDefaults.filledIconButtonColors(containerColor=Mint,contentColor=Void)){Icon(Icons.Default.Send,null)}
        }
    }
}

@Composable
private fun NotesScreen(database:StudyVerseDatabase,author:String) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var savedOnly by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val notes=remember(query,savedOnly,refresh){database.getNotes(query,savedOnly)}
    PageFrame {
        PageHeading("My Notes","Keep important ideas close") {
            IconButton(onClick={showEditor=true}) { Icon(Icons.Default.AddCircle,null,tint=Mint,modifier=Modifier.size(31.dp)) }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(query,{query=it},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Search your notes")},leadingIcon={Icon(Icons.Default.Search,null)})
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment=Alignment.CenterVertically) {
            FilterChip(selected=!savedOnly,onClick={savedOnly=false},label={Text("All")})
            Spacer(Modifier.width(8.dp)); FilterChip(selected=savedOnly,onClick={savedOnly=true},label={Text("Saved")})
            Spacer(Modifier.weight(1f)); Text("${notes.size} notes",color=TextMuted,style=MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(12.dp))
        notes.forEach { note ->
            Card(Modifier.fillMaxWidth().padding(bottom=9.dp),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=Panel)) {
                Column(Modifier.padding(14.dp)) {
                    Text(note.title,color=TextMain,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium)
                    Text("${note.subject}  •  ${note.chapter}",color=Mint,style=MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp)); Text(note.content,color=TextMuted)
                    Text("Saved by ${note.author}",color=TextMuted,style=MaterialTheme.typography.labelSmall)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        IconButton(onClick={database.setSaved(note.id,!note.saved);refresh++}){Icon(if(note.saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,null,tint=Mint)}
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick={database.deleteNote(note.id);refresh++}){Icon(Icons.Default.DeleteOutline,null,tint=Pink)}
                        IconButton(onClick={
                            val intent=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_SUBJECT,note.title);putExtra(Intent.EXTRA_TEXT,"${note.title}\n${note.content}")}
                            context.startActivity(Intent.createChooser(intent,"Share note"))
                        }){Icon(Icons.Default.Share,null,tint=TextMuted)}
                    }
                }
            }
        }
        if(notes.isEmpty()) GlassPanel(Modifier.fillMaxWidth()) { Text("Nothing here yet. Add your first study note with the + button.",color=TextMuted) }
    }
    if(showEditor) NoteEditorDialog(
        onDismiss={showEditor=false},
        onSave={title,subject,chapter,body->database.addNote(title,subject,chapter,body,author);showEditor=false;refresh++}
    )
}

@Composable
private fun NoteEditorDialog(onDismiss:()->Unit,onSave:(String,String,String,String)->Unit) {
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Science") }
    var chapter by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=onDismiss,title={Text("New study note")},text={
        Column(Modifier.heightIn(max=480.dp).verticalScroll(rememberScrollState())) {
            OutlinedTextField(title,{title=it},label={Text("Title")},singleLine=true)
            Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                listOf("Science","Physics","Chemistry","Biology","Mathematics").forEach { FilterChip(selected=subject==it,onClick={subject=it},label={Text(it)}) }
            }
            OutlinedTextField(chapter,{chapter=it},label={Text("Chapter")},singleLine=true)
            OutlinedTextField(body,{body=it},label={Text("Your notes")},minLines=4)
        }
    },confirmButton={Button(onClick={onSave(title,subject,chapter,body)},enabled=title.isNotBlank()&&chapter.isNotBlank()&&body.isNotBlank()){Text("Save note")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})
}

@Composable
private fun ProfileSheet(name:String,username:String,grade:String,isDemo:Boolean,onSignOut:()->Unit,onClose:()->Unit) {
    AlertDialog(onDismissRequest=onClose,title={Text("Your profile")},text={
        Column {
            Text(name,color=TextMain,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleLarge)
            Text("@$username",color=Mint)
            Text(grade,color=TextMuted)
            Spacer(Modifier.height(8.dp))
            Text(if(isDemo)"Demo profile · data stays on this phone" else "Connected student account",color=TextMuted,style=MaterialTheme.typography.bodySmall)
        }
    },confirmButton={TextButton(onClick=onClose){Text("Close")}},dismissButton={TextButton(onClick=onSignOut){Text("Sign out",color=Pink)}})
}
