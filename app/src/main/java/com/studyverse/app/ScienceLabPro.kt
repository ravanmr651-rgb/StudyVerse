package com.studyverse.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.PI
import kotlin.math.sin

private val LabBg = Color(0xFF060916)
private val LabCard = Color(0xFF111A30)
private val LabCard2 = Color(0xFF172541)
private val LabMint = Color(0xFF62F0D0)
private val LabBlue = Color(0xFF62C8FF)
private val LabPurple = Color(0xFFAA8CFF)
private val LabGold = Color(0xFFFFD27B)
private val LabText = Color(0xFFF6F7FF)
private val LabMuted = Color(0xFFA7B3CD)

private enum class LabPhase { BUILD, EXPERIMENT, OBSERVE }

@Composable
fun ScienceLabProScreen() {
    var selectedGrade by remember { mutableIntStateOf(10) }
    var selectedSubject by remember { mutableStateOf("Science") }
    var chosen by remember { mutableStateOf<StudyExperiment?>(null) }
    val subjects = ExperimentCatalog.subjectsFor(selectedGrade)
    val experiments = ExperimentCatalog.forGrade(selectedGrade).filter { it.subject == selectedSubject }
    Crossfade(targetState=chosen,label="scienceLabNavigation") { item ->
        if (item == null) {
            LabDiscoveryScreen(
                selectedGrade, selectedSubject, subjects, experiments,
                onGrade = { g -> selectedGrade=g; selectedSubject=ExperimentCatalog.subjectsFor(g).first() },
                onSubject = { selectedSubject=it },
                onOpen = { chosen=it }
            )
        } else {
            LabExperimentStudio(item) { chosen=null }
        }
    }
}

@Composable
private fun LabDiscoveryScreen(
    selectedGrade:Int,
    selectedSubject:String,
    subjects:List<String>,
    experiments:List<StudyExperiment>,
    onGrade:(Int)->Unit,
    onSubject:(String)->Unit,
    onOpen:(StudyExperiment)->Unit
) {
    val pulse by rememberInfiniteTransition(label="labPulse").animateFloat(
        .25f,.75f,infiniteRepeatable(tween(2300,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="pulse"
    )
    Column(Modifier.fillMaxSize().background(LabBg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=17.dp,vertical=16.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("STUDYVERSE  /  SCIENCE",color=LabMint,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=1.6.sp)
                    Text("The Discovery Lab",color=LabText,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Black)
                    Text("Build real understanding through virtual experiments.",color=LabMuted,style=MaterialTheme.typography.bodySmall)
                }
                Box(Modifier.size(46.dp).clip(CircleShape).background(LabCard2),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.Science,null,tint=LabMint,modifier=Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.height(17.dp))
            Box(
                Modifier.fillMaxWidth().height(205.dp).shadow(18.dp,RoundedCornerShape(27.dp))
                    .clip(RoundedCornerShape(27.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2C1C63),Color(0xFF103D60),Color(0xFF0C263B))))
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(LabBlue.copy(alpha=pulse*.25f),radius=size.width*.36f,center=Offset(size.width*.87f,size.height*.15f))
                    drawCircle(LabPurple.copy(alpha=pulse*.20f),radius=size.width*.25f,center=Offset(size.width*.12f,size.height*.96f))
                    for(i in 0..5) {
                        val x=size.width*(.58f+i*.065f)
                        val y=size.height*(.24f+(i%2)*.10f)
                        drawCircle(LabMint.copy(alpha=.65f),3f,Offset(x,y))
                        drawLine(LabMint.copy(alpha=.25f),Offset(x,y),Offset(x+38f,y-30f),strokeWidth=1f)
                    }
                }
                Column(Modifier.align(Alignment.CenterStart).padding(19.dp).fillMaxWidth(.76f)) {
                    Surface(color=LabMint.copy(alpha=.17f),shape=RoundedCornerShape(50.dp)) {
                        Text("INTERACTIVE 3D WORKBENCH",Modifier.padding(horizontal=10.dp,vertical=6.dp),color=LabMint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                    }
                    Spacer(Modifier.height(11.dp))
                    Text("Don't just read science.\nMake it happen.",color=LabText,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Black,lineHeight=29.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Choose apparatus • Run a simulation • Read the result",color=Color.White.copy(alpha=.72f),style=MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Choose your class",color=LabText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Text("9 — 12",color=LabMint,fontWeight=FontWeight.Bold)
            }
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                (9..12).forEach { grade ->
                    val selected=selectedGrade==grade
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                            .background(if(selected) Brush.linearGradient(listOf(LabMint,LabBlue)) else Brush.linearGradient(listOf(LabCard,LabCard)))
                            .border(1.dp,if(selected) LabMint.copy(alpha=.7f) else Color.White.copy(alpha=.07f),RoundedCornerShape(15.dp))
                            .clickable { onGrade(grade) }.padding(vertical=13.dp),
                        contentAlignment=Alignment.Center
                    ) { Text("Class $grade",color=if(selected) LabBg else LabMuted,fontWeight=FontWeight.ExtraBold,fontSize=12.sp) }
                }
            }
            Spacer(Modifier.height(17.dp))
            Text("Subject",color=LabText,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                subjects.forEach { subject ->
                    FilterChip(
                        selected=selectedSubject==subject,
                        onClick={onSubject(subject)},
                        label={Text(subject)},
                        colors=FilterChipDefaults.filterChipColors(
                            selectedContainerColor=LabMint.copy(alpha=.17f),
                            selectedLabelColor=LabMint,
                            labelColor=LabMuted
                        )
                    )
                }
            }
            Spacer(Modifier.height(15.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Experiment catalogue",color=LabText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                    Text("Chapter-linked practicals and activities",color=LabMuted,style=MaterialTheme.typography.bodySmall)
                }
                Text("${experiments.size} LABS",color=LabMint,fontSize=10.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
            }
            Spacer(Modifier.height(10.dp))
            experiments.forEachIndexed { index, experiment ->
                LabExperimentCard(index+1,experiment,onOpen)
            }
            Spacer(Modifier.height(12.dp))
            Surface(color=LabCard,shape=RoundedCornerShape(17.dp)) {
                Row(Modifier.padding(13.dp),verticalAlignment=Alignment.Top) {
                    Icon(Icons.Default.Info,null,tint=LabGold,modifier=Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("These are educational simulations. Physical lab work must follow your teacher's instructions and the safety rules of your school.",color=LabMuted,style=MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(25.dp))
        }
    }
}

@Composable
private fun LabExperimentCard(index:Int,experiment:StudyExperiment,onOpen:(StudyExperiment)->Unit) {
    val tint=labTint(experiment.simulation)
    Card(
        Modifier.fillMaxWidth().padding(bottom=10.dp).clickable { onOpen(experiment) },
        shape=RoundedCornerShape(21.dp),
        colors=CardDefaults.cardColors(containerColor=LabCard),
        border=androidx.compose.foundation.BorderStroke(1.dp,tint.copy(alpha=.17f))
    ) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(tint.copy(alpha=.28f),LabCard2))),contentAlignment=Alignment.Center) {
                Icon(labIcon(experiment.simulation),null,tint=tint,modifier=Modifier.size(29.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(experiment.title,color=LabText,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(3.dp))
                Text(experiment.chapter,color=LabMuted,style=MaterialTheme.typography.bodySmall,maxLines=2)
                Spacer(Modifier.height(7.dp))
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("EXPERIMENT ${index.toString().padStart(2,'0')}",color=tint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
                    Spacer(Modifier.width(10.dp))
                    Text("3D  •  HANDS-ON",color=LabMuted,fontSize=9.sp,fontWeight=FontWeight.Bold)
                }
            }
            Icon(Icons.Default.ArrowForwardIos,null,tint=LabMuted,modifier=Modifier.size(16.dp))
        }
    }
}

@Composable
private fun LabExperimentStudio(experiment:StudyExperiment,onBack:()->Unit) {
    var phase by remember(experiment.id) { mutableStateOf(LabPhase.BUILD) }
    var assembled by remember(experiment.id) { mutableStateOf(setOf<String>()) }
    var doneSteps by remember(experiment.id) { mutableStateOf(setOf<Int>()) }
    var control by remember(experiment.id) { mutableFloatStateOf(.45f) }
    var running by remember(experiment.id) { mutableStateOf(false) }
    var finished by remember(experiment.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(LabBg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=LabText)}
            Column(Modifier.weight(1f)) {
                Text("CLASS ${experiment.grade}  /  ${experiment.subject.uppercase()}",color=LabMint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                Text(experiment.chapter,color=LabMuted,style=MaterialTheme.typography.labelSmall,maxLines=1)
            }
            Surface(color=LabPurple.copy(alpha=.18f),shape=RoundedCornerShape(50.dp)) {
                Text("3D LAB",Modifier.padding(horizontal=11.dp,vertical=7.dp),color=LabPurple,fontSize=10.sp,fontWeight=FontWeight.Black)
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=15.dp)) {
            Text(experiment.title,color=LabText,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Black)
            Spacer(Modifier.height(5.dp))
            Text(experiment.objective,color=LabMuted,style=MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(13.dp))
            Box(
                Modifier.fillMaxWidth().height(310.dp).clip(RoundedCornerShape(25.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0C1C38),Color(0xFF08101F),Color(0xFF1B1541))))
                    .border(1.dp,labTint(experiment.simulation).copy(alpha=.22f),RoundedCornerShape(25.dp))
            ) {
                AndroidView(
                    factory={ StudyVerseLab3DView(it,experiment.simulation) },
                    update={ it.updateExperiment(control,running) },
                    modifier=Modifier.fillMaxSize()
                )
                Row(Modifier.align(Alignment.TopStart).padding(11.dp),verticalAlignment=Alignment.CenterVertically) {
                    Surface(color=Color.Black.copy(alpha=.58f),shape=RoundedCornerShape(50.dp)) {
                        Row(Modifier.padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(7.dp).background(if(running) LabMint else LabGold,CircleShape))
                            Spacer(Modifier.width(7.dp))
                            Text(if(running) "SIMULATION LIVE" else "3D WORKBENCH READY",color=LabText,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=.5.sp)
                        }
                    }
                }
                Surface(Modifier.align(Alignment.BottomEnd).padding(10.dp),color=Color.Black.copy(alpha=.52f),shape=RoundedCornerShape(50.dp)) {
                    Text("DRAG TO ROTATE",Modifier.padding(horizontal=10.dp,vertical=6.dp),color=LabMuted,fontSize=8.sp,fontWeight=FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                LabPhase.entries.forEachIndexed { index, value ->
                    val chosen=phase==value
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if(chosen) LabMint.copy(alpha=.15f) else LabCard)
                            .border(1.dp,if(chosen) LabMint.copy(alpha=.5f) else Color.White.copy(alpha=.05f),RoundedCornerShape(14.dp))
                            .clickable { phase=value }.padding(vertical=10.dp,horizontal=5.dp),
                        horizontalAlignment=Alignment.CenterHorizontally
                    ) {
                        Text("0${index+1}",color=if(chosen) LabMint else LabMuted,fontSize=9.sp,fontWeight=FontWeight.Black)
                        Text(value.name.lowercase().replaceFirstChar { it.uppercase() },color=if(chosen) LabText else LabMuted,fontSize=10.sp,fontWeight=FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(targetState=phase,label="labPhaseContent") { selected ->
                when(selected) {
                    LabPhase.BUILD -> {
                        Column {
                            Text("Assemble the apparatus",color=LabText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                            Text("Add each component to your workbench before running the experiment.",color=LabMuted,style=MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(11.dp))
                            experiment.equipment.forEach { part ->
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom=7.dp).clip(RoundedCornerShape(14.dp))
                                        .background(if(part in assembled) Color(0xFF123A35) else LabCard)
                                        .clickable { assembled=if(part in assembled) assembled-part else assembled+part }
                                        .padding(12.dp),
                                    verticalAlignment=Alignment.CenterVertically
                                ) {
                                    Icon(if(part in assembled) Icons.Default.CheckCircle else Icons.Default.AddCircleOutline,null,tint=if(part in assembled) LabMint else labTint(experiment.simulation))
                                    Spacer(Modifier.width(10.dp))
                                    Text(part,color=LabText,modifier=Modifier.weight(1f),fontWeight=FontWeight.Medium)
                                    Text(if(part in assembled) "ON WORKBENCH" else "ADD",color=if(part in assembled) LabMint else LabMuted,fontSize=8.sp,fontWeight=FontWeight.Black)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick={phase=LabPhase.EXPERIMENT},
                                enabled=assembled.isNotEmpty(),
                                modifier=Modifier.fillMaxWidth().height(52.dp),
                                shape=RoundedCornerShape(15.dp),
                                colors=ButtonDefaults.buttonColors(containerColor=LabMint,contentColor=LabBg)
                            ) { Text("Apparatus ready · Continue",fontWeight=FontWeight.ExtraBold) }
                            Text("${assembled.size} of ${experiment.equipment.size} apparatus items added",color=LabMuted,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                    LabPhase.EXPERIMENT -> {
                        Column {
                            Text("Control the experiment",color=LabText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                            Text("Change the live parameter and watch the 3D setup respond.",color=LabMuted,style=MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            Surface(color=LabCard,shape=RoundedCornerShape(20.dp)) {
                                Column(Modifier.padding(15.dp)) {
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Text("EXPERIMENT CONTROL",color=LabMuted,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
                                        Spacer(Modifier.weight(1f))
                                        Text("${(control*100).toInt()}%",color=LabMint,fontWeight=FontWeight.Black,fontSize=17.sp)
                                    }
                                    Slider(value=control,onValueChange={control=it},valueRange=0f..1f,colors=SliderDefaults.colors(thumbColor=LabMint,activeTrackColor=LabMint,inactiveTrackColor=LabCard2))
                                    Text(labReading(experiment.simulation,control),color=LabBlue,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(12.dp))
                                    LabGraph(experiment.simulation,control,running)
                                    Spacer(Modifier.height(12.dp))
                                    Button(
                                        onClick={running=!running},
                                        modifier=Modifier.fillMaxWidth().height(52.dp),
                                        shape=RoundedCornerShape(15.dp),
                                        colors=ButtonDefaults.buttonColors(containerColor=if(running) Color(0xFFFF91B4) else LabMint,contentColor=LabBg)
                                    ) {
                                        Icon(if(running) Icons.Default.Pause else Icons.Default.PlayArrow,null)
                                        Spacer(Modifier.width(7.dp))
                                        Text(if(running) "Pause simulation" else "Run live simulation",fontWeight=FontWeight.ExtraBold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Text("Procedure checklist",color=LabText,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                            experiment.steps.forEachIndexed { index, step ->
                                Row(
                                    Modifier.fillMaxWidth().padding(bottom=7.dp).clip(RoundedCornerShape(13.dp)).background(LabCard).padding(9.dp),
                                    verticalAlignment=Alignment.Top
                                ) {
                                    Checkbox(
                                        checked=index in doneSteps,
                                        onCheckedChange={checked->doneSteps=if(checked) doneSteps+index else doneSteps-index},
                                        colors=CheckboxDefaults.colors(checkedColor=LabMint)
                                    )
                                    Text(step,color=if(index in doneSteps) LabMuted else LabText,modifier=Modifier.padding(top=10.dp),style=MaterialTheme.typography.bodySmall)
                                }
                            }
                            Button(
                                onClick={phase=LabPhase.OBSERVE},
                                modifier=Modifier.fillMaxWidth().height(51.dp),
                                enabled=doneSteps.size==experiment.steps.size,
                                shape=RoundedCornerShape(15.dp),
                                colors=ButtonDefaults.buttonColors(containerColor=LabPurple,contentColor=Color.White)
                            ) { Text("Show observation & result",fontWeight=FontWeight.ExtraBold) }
                        }
                    }
                    LabPhase.OBSERVE -> {
                        Column {
                            Text("Observation & conclusion",color=LabText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                            Spacer(Modifier.height(10.dp))
                            Surface(color=Color(0xFF12352F),shape=RoundedCornerShape(19.dp)) {
                                Column(Modifier.padding(15.dp)) {
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Icon(Icons.Default.Visibility,null,tint=LabMint)
                                        Spacer(Modifier.width(8.dp))
                                        Text("WHAT YOU SHOULD OBSERVE",color=LabMint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
                                    }
                                    Spacer(Modifier.height(9.dp))
                                    Text(experiment.observation,color=LabText,style=MaterialTheme.typography.bodyMedium)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(color=Color(0xFF392A20),shape=RoundedCornerShape(19.dp)) {
                                Column(Modifier.padding(15.dp)) {
                                    Row(verticalAlignment=Alignment.CenterVertically) {
                                        Icon(Icons.Default.HealthAndSafety,null,tint=LabGold)
                                        Spacer(Modifier.width(8.dp))
                                        Text("SAFETY FIRST",color=LabGold,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=.8.sp)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(experiment.safety,color=LabText,style=MaterialTheme.typography.bodySmall)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick={finished=true},
                                modifier=Modifier.fillMaxWidth().height(52.dp),
                                shape=RoundedCornerShape(15.dp),
                                colors=ButtonDefaults.buttonColors(containerColor=LabMint,contentColor=LabBg)
                            ) { Icon(Icons.Default.EmojiEvents,null); Spacer(Modifier.width(7.dp)); Text("Mark experiment complete",fontWeight=FontWeight.ExtraBold) }
                            AnimatedVisibility(finished) {
                                Surface(color=LabCard2,shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().padding(top=10.dp)) {
                                    Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically) {
                                        Icon(Icons.Default.Verified,null,tint=LabMint)
                                        Spacer(Modifier.width(9.dp))
                                        Text("Experiment completed. Great scientific work!",color=LabMint,fontWeight=FontWeight.Bold)
                                    }
                                }
                            }
                            TextButton(onClick={phase=LabPhase.BUILD}) { Text("Reset and rebuild apparatus",color=LabMuted) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(23.dp))
        }
    }
}

@Composable
private fun LabGraph(kind:String,value:Float,running:Boolean) {
    val phase by rememberInfiniteTransition(label="labGraph").animateFloat(0f,1f,infiniteRepeatable(tween(1800),RepeatMode.Reverse),label="phase")
    Canvas(Modifier.fillMaxWidth().height(105.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFF091123))) {
        val top=14f
        val left=18f
        val baseline=size.height*.78f
        drawLine(Color.White.copy(alpha=.15f),Offset(left,top),Offset(left,baseline),strokeWidth=1.dp.toPx())
        drawLine(Color.White.copy(alpha=.15f),Offset(left,baseline),Offset(size.width-12f,baseline),strokeWidth=1.dp.toPx())
        val path=Path()
        for(i in 0..100) {
            val x=left+(size.width-left-15f)*i/100f
            val nx=i/100f
            val y=when(kind) {
                "wave" -> baseline-sin(nx*PI.toFloat()*4+if(running) phase*PI.toFloat() else 0f)*(15f+value*30f)
                "pendulum" -> baseline-(.5f+.5f*sin(nx*PI.toFloat()*2))*(12f+value*34f)
                "circuit" -> baseline-(nx*(.30f+value)*size.height*.54f)
                else -> baseline-(nx*value*size.height*.62f + sin(nx*PI.toFloat()*5)*7f)
            }
            if(i==0) path.moveTo(x,y) else path.lineTo(x,y)
        }
        drawPath(path,LabMint,style=Stroke(2.7.dp.toPx()))
        drawCircle(LabGold,4.dp.toPx(),Offset(left+(size.width-left-15f)*value,baseline-value*size.height*.55f))
    }
}

private fun labTint(kind:String):Color=when(kind) {
    "chemistry","titration"->Color(0xFFFFB86B)
    "biology","molecule"->LabMint
    "circuit","magnetism"->LabBlue
    "optics","wave"->LabGold
    else->LabPurple
}

private fun labIcon(kind:String)=when(kind) {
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

private fun labReading(kind:String,value:Float):String=when(kind) {
    "circuit"->{
        val voltage=1+value*11
        val current=voltage/12
        "Voltage %.1f V    Current %.3f A    R = 12 Ω".format(voltage,current)
    }
    "pendulum"->{
        val length=.3+value*1.5
        "Length %.2f m    Time period %.2f s".format(length,2*PI*kotlin.math.sqrt(length/9.81))
    }
    "wave"->"Frequency ${(100+value*900).toInt()} Hz    Amplitude %.2f".format(value)
    "optics"->"Incident angle ${(10+value*70).toInt()}°    Ray refraction changes with angle"
    "chemistry","titration"->"Reagent %.1f mL    Observe indicator colour".format(value*10)
    "biology","molecule"->"Magnification ${(40+value*360).toInt()}×    Inspect the model"
    else->"Control %.0f%%    Compare the changing observation".format(value*100)
}
