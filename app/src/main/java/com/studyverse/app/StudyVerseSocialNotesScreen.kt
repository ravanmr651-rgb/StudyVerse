package com.studyverse.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.ByteArrayOutputStream
import kotlin.math.max

private val NotesBg = Color(0xFF070A16)
private val NotesPanel = Color(0xFF121A2C)
private val NotesMint = Color(0xFF65F0D0)
private val NotesBlue = Color(0xFF66C7FF)
private val NotesPurple = Color(0xFF9B83FF)
private val NotesText = Color(0xFFF5F6FF)
private val NotesMuted = Color(0xFFA6B0C8)
private val NotesPink = Color(0xFFFF89B8)

@Composable
fun StudyVerseSocialNotesScreen(
    displayName:String,
    username:String,
    userId:String,
    token:String,
    isDemo:Boolean
) {
    val context=LocalContext.current
    var feed by remember { mutableStateOf<List<StudyFeedPost>>(emptyList()) }
    var body by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var success by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }

    val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        photo=uri
        error=""
    }

    LaunchedEffect(userId,token,isDemo,reload) {
        if(!isDemo && token.isNotBlank()) {
            refreshing=true
            runSocialAsync(
                work={StudyVerseSocialBackend.getFeed(userId,token)},
                onResult={result->
                    refreshing=false
                    result.onSuccess { feed=it; error="" }
                        .onFailure { error=it.message ?: "Could not load shared notes." }
                }
            )
        }
    }

    Column(Modifier.fillMaxSize().background(NotesBg)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=15.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("STUDYVERSE COMMUNITY",color=NotesMint,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.5.sp)
                Text("Notes Feed",color=NotesText,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Black)
                Text("Share what you learn. Learn from everyone.",color=NotesMuted,style=MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick={reload++},enabled=!refreshing && !isDemo) {
                Icon(Icons.Default.Refresh,null,tint=if(refreshing) NotesMuted else NotesMint)
            }
        }

        if(isDemo || token.isBlank()) {
            Column(Modifier.fillMaxSize().padding(18.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                Box(Modifier.size(88.dp).clip(RoundedCornerShape(27.dp)).background(Brush.linearGradient(listOf(NotesPurple,NotesBlue))),contentAlignment=Alignment.Center) {
                    Icon(Icons.Default.AutoStories,null,tint=NotesBg,modifier=Modifier.size(42.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text("Your class notes deserve a community.",color=NotesText,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text("Sign in with a connected StudyVerse account to post handwritten note photos, share text notes, like posts and comment with classmates.",color=NotesMuted,style=MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(
                modifier=Modifier.fillMaxSize(),
                contentPadding=PaddingValues(start=15.dp,end=15.dp,top=2.dp,bottom=22.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)
            ) {
                item {
                    NotesComposer(
                        displayName=displayName,username=username,body=body,photo=photo,busy=loading,
                        onBody={body=it},
                        onPickPhoto={photoPicker.launch("image/*")},
                        onRemovePhoto={photo=null},
                        onPublish={
                            if(body.isBlank() && photo==null) {
                                error="Write a note or choose a photo first."
                            } else {
                                loading=true; error=""; success=""
                                val pendingText=body.trim()
                                val pendingPhoto=photo
                                runSocialAsync(
                                    work={
                                        val imagePath=if(pendingPhoto!=null) {
                                            val bytes=compressStudyPhoto(context,pendingPhoto)
                                            StudyVerseSocialBackend.uploadImage(userId,bytes,"image/jpeg",token)
                                        } else null
                                        StudyVerseSocialBackend.createPost(userId,pendingText,imagePath,token)
                                        StudyVerseSocialBackend.getFeed(userId,token)
                                    },
                                    onResult={ result ->
                                        loading=false
                                        result.onSuccess {
                                            feed=it; body=""; photo=null; success="Your notes were shared with the community."; error=""
                                        }.onFailure { error=it.message ?: "Could not publish your note." }
                                    }
                                )
                            }
                        }
                    )
                    if(error.isNotBlank()) Text(error,Modifier.padding(horizontal=8.dp),color=NotesPink,style=MaterialTheme.typography.bodySmall)
                    if(success.isNotBlank()) Text(success,Modifier.padding(horizontal=8.dp),color=NotesMint,style=MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Text("CLASSMATE SHARES",color=NotesMuted,fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.2.sp)
                        Spacer(Modifier.weight(1f))
                        Text("${feed.size} POSTS",color=NotesMint,fontSize=9.sp,fontWeight=FontWeight.Black)
                    }
                }
                if(feed.isEmpty()) {
                    item {
                        Surface(color=NotesPanel,shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(19.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                Icon(Icons.Default.School,null,tint=NotesBlue,modifier=Modifier.size(32.dp))
                                Spacer(Modifier.height(9.dp))
                                Text("Your feed starts here",color=NotesText,fontWeight=FontWeight.Bold)
                                Text("Share a solved question, a formula sheet or a clear photo of your notebook.",color=NotesMuted,style=MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                items(feed,key={it.id}) { post ->
                    StudyPostCard(
                        post=post,userId=userId,token=token,
                        onLike={ current ->
                            val index=feed.indexOfFirst{it.id==current.id}
                            if(index>=0) {
                                val updated=feed.toMutableList()
                                updated[index]=current.copy(likedByMe=!current.likedByMe,likes=(current.likes+if(current.likedByMe) -1 else 1).coerceAtLeast(0))
                                feed=updated
                            }
                            runSocialAsync(
                                work={StudyVerseSocialBackend.toggleLike(current.id,userId,current.likedByMe,token);StudyVerseSocialBackend.getFeed(userId,token)},
                                onResult={ result->result.onSuccess{feed=it}.onFailure{error=it.message ?: "Like could not be saved."} }
                            )
                        },
                        onView={ postId ->
                            runSocialAsync(
                                work={StudyVerseSocialBackend.recordView(postId,userId,token);StudyVerseSocialBackend.getFeed(userId,token)},
                                onResult={ result->result.onSuccess{feed=it} }
                            )
                        },
                        onCommentAdded={ reload++ }
                    )
                }
            }
        }
    }
}

@Composable
private fun NotesComposer(
    displayName:String,username:String,body:String,photo:Uri?,busy:Boolean,
    onBody:(String)->Unit,onPickPhoto:()->Unit,onRemovePhoto:()->Unit,onPublish:()->Unit
) {
    Surface(color=NotesPanel,shape=RoundedCornerShape(23.dp),modifier=Modifier.fillMaxWidth(),border=androidx.compose.foundation.BorderStroke(1.dp,NotesBlue.copy(alpha=.16f))) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(39.dp).clip(CircleShape).background(Brush.linearGradient(listOf(NotesPurple,NotesBlue))),contentAlignment=Alignment.Center) {
                    Text(displayName.take(1).uppercase(),color=NotesBg,fontWeight=FontWeight.Black,fontSize=16.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(displayName,color=NotesText,fontWeight=FontWeight.Bold)
                    Text("@$username  ·  Share with the community",color=NotesMuted,style=MaterialTheme.typography.labelSmall)
                }
                Icon(Icons.Default.EditNote,null,tint=NotesMint,modifier=Modifier.size(27.dp))
            }
            Spacer(Modifier.height(13.dp))
            OutlinedTextField(
                value=body,onValueChange=onBody,
                modifier=Modifier.fillMaxWidth(),
                placeholder={Text("Write your notes, solution, formula or explanation…")},
                minLines=3,maxLines=7,
                shape=RoundedCornerShape(16.dp),
                colors=OutlinedTextFieldDefaults.colors(
                    focusedBorderColor=NotesMint,unfocusedBorderColor=Color.White.copy(alpha=.11f),
                    focusedTextColor=NotesText,unfocusedTextColor=NotesText,cursorColor=NotesMint
                )
            )
            if(photo!=null) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().heightIn(max=230.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF080D1A))) {
                    AsyncImage(model=photo,contentDescription="Selected handwritten notes photo",modifier=Modifier.fillMaxWidth().heightIn(max=230.dp),contentScale=ContentScale.Fit)
                    IconButton(onClick=onRemovePhoto,modifier=Modifier.align(Alignment.TopEnd).padding(7.dp).background(Color.Black.copy(alpha=.68f),CircleShape)) {
                        Icon(Icons.Default.Close,null,tint=Color.White)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                OutlinedButton(
                    onClick=onPickPhoto,shape=RoundedCornerShape(13.dp),
                    border=androidx.compose.foundation.BorderStroke(1.dp,NotesBlue.copy(alpha=.4f)),
                    contentPadding=PaddingValues(horizontal=12.dp,vertical=9.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate,null,tint=NotesBlue)
                    Spacer(Modifier.width(7.dp))
                    Text(if(photo==null) "Add note photo" else "Change photo",color=NotesBlue,fontWeight=FontWeight.Bold,fontSize=11.sp)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick=onPublish,enabled=!busy && (body.isNotBlank() || photo!=null),
                    shape=RoundedCornerShape(13.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=NotesMint,contentColor=NotesBg),
                    contentPadding=PaddingValues(horizontal=17.dp,vertical=10.dp)
                ) {
                    Icon(Icons.Default.Send,null,modifier=Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(if(busy) "Sharing…" else "Share notes",fontWeight=FontWeight.ExtraBold,fontSize=12.sp)
                }
            }
            Text("Clear photos work best. Avoid including personal phone numbers or passwords in note images.",color=NotesMuted,style=MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun StudyPostCard(
    post:StudyFeedPost,userId:String,token:String,
    onLike:(StudyFeedPost)->Unit,onView:(String)->Unit,onCommentAdded:()->Unit
) {
    var showComments by remember(post.id) { mutableStateOf(false) }
    LaunchedEffect(post.id) { if(post.authorId!=userId) onView(post.id) }
    Surface(color=NotesPanel,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth(),border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.055f))) {
        Column {
            Row(Modifier.padding(start=14.dp,end=14.dp,top=14.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(39.dp).clip(CircleShape).background(Brush.linearGradient(listOf(NotesPurple,NotesBlue))),contentAlignment=Alignment.Center) {
                    Text(post.authorName.take(1).uppercase(),color=NotesBg,fontWeight=FontWeight.Black,fontSize=16.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName,color=NotesText,fontWeight=FontWeight.ExtraBold)
                    Text("@${post.username}  ·  ${post.createdAt.take(10)}",color=NotesMuted,style=MaterialTheme.typography.labelSmall)
                }
                Surface(color=NotesMint.copy(alpha=.13f),shape=RoundedCornerShape(50.dp)) {
                    Text("STUDY NOTE",Modifier.padding(horizontal=9.dp,vertical=6.dp),color=NotesMint,fontSize=8.sp,fontWeight=FontWeight.Black,letterSpacing=.6.sp)
                }
            }
            if(post.body.isNotBlank()) Text(post.body,Modifier.padding(horizontal=15.dp,vertical=12.dp),color=NotesText,style=MaterialTheme.typography.bodyMedium)
            if(post.imagePath!=null) {
                if(post.imageUrl!=null) {
                    AsyncImage(
                        model=post.imageUrl,
                        contentDescription="Shared handwritten study notes by ${post.authorName}",
                        modifier=Modifier.fillMaxWidth().heightIn(max=460.dp).background(Color(0xFF0A1020)),
                        contentScale=ContentScale.FillWidth
                    )
                } else {
                    Surface(color=Color(0xFF1F273C),modifier=Modifier.fillMaxWidth().height(145.dp)) {
                        Box(contentAlignment=Alignment.Center) { Text("Photo could not load. Refresh the feed.",color=NotesMuted) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=9.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Favorite,null,tint=NotesPink,modifier=Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp)); Text("${post.likes} likes",color=NotesMuted,fontSize=10.sp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.ChatBubbleOutline,null,tint=NotesBlue,modifier=Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp)); Text("${post.comments} comments",color=NotesMuted,fontSize=10.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Visibility,null,tint=NotesMuted,modifier=Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp)); Text("${post.views} views",color=NotesMuted,fontSize=10.sp)
            }
            HorizontalDivider(color=Color.White.copy(alpha=.06f))
            Row(Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick={onLike(post)},modifier=Modifier.weight(1f)) {
                    Icon(if(post.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=if(post.likedByMe) NotesPink else NotesMuted)
                    Spacer(Modifier.width(6.dp)); Text(if(post.likedByMe) "Liked" else "Like",color=if(post.likedByMe) NotesPink else NotesMuted,fontWeight=FontWeight.Bold)
                }
                TextButton(onClick={showComments=true},modifier=Modifier.weight(1f)) {
                    Icon(Icons.Default.ChatBubbleOutline,null,tint=NotesBlue)
                    Spacer(Modifier.width(6.dp)); Text("Comment",color=NotesBlue,fontWeight=FontWeight.Bold)
                }
            }
        }
    }
    if(showComments) StudyPostCommentsDialog(post,userId,token,onDismiss={showComments=false},onCommentAdded=onCommentAdded)
}

@Composable
private fun StudyPostCommentsDialog(post:StudyFeedPost,userId:String,token:String,onDismiss:()->Unit,onCommentAdded:()->Unit) {
    var comments by remember(post.id) { mutableStateOf<List<StudyPostComment>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    LaunchedEffect(post.id) {
        runSocialAsync(
            work={StudyVerseSocialBackend.getComments(post.id,token)},
            onResult={result->result.onSuccess{comments=it}.onFailure{error=it.message ?: "Could not load comments."}}
        )
    }
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text("Comments · ${post.authorName}",color=NotesText,fontWeight=FontWeight.ExtraBold)},
        text={
            Column(Modifier.fillMaxWidth().heightIn(max=460.dp)) {
                Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())) {
                    if(comments.isEmpty() && error.isBlank()) Text("No comments yet. Start the discussion.",color=NotesMuted,style=MaterialTheme.typography.bodySmall)
                    comments.forEach { comment ->
                        Column(Modifier.fillMaxWidth().padding(bottom=11.dp)) {
                            Text("@${comment.username} · ${comment.authorName}",color=NotesMint,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.height(3.dp))
                            Text(comment.body,color=NotesText,style=MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if(error.isNotBlank()) Text(error,color=NotesPink,style=MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value=draft,onValueChange={draft=it},modifier=Modifier.fillMaxWidth(),placeholder={Text("Write a helpful comment…")},maxLines=3,colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=NotesMint,unfocusedBorderColor=Color.Gray))
            }
        },
        confirmButton={
            TextButton(
                onClick={
                    val content=draft.trim()
                    if(content.isNotEmpty()) {
                        busy=true
                        runSocialAsync(
                            work={StudyVerseSocialBackend.addComment(post.id,userId,content,token)},
                            onResult={result->
                                busy=false
                                result.onSuccess{onCommentAdded();onDismiss()}
                                    .onFailure{error=it.message ?: "Comment could not be posted."}
                            }
                        )
                    }
                },
                enabled=draft.isNotBlank()&&!busy
            ){Text(if(busy) "Sending…" else "Post comment",color=NotesMint)}
        },
        dismissButton={TextButton(onClick=onDismiss){Text("Close",color=NotesMuted)}}
    )
}

private fun compressStudyPhoto(context:Context,uri:Uri):ByteArray {
    val resolver=context.contentResolver
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    val boundsStream=resolver.openInputStream(uri)
        ?: throw IllegalStateException("The selected photo could not be opened.")
    boundsStream.use { BitmapFactory.decodeStream(it,null,bounds) }
    if(bounds.outWidth<=0 || bounds.outHeight<=0) throw IllegalStateException("The selected photo format is not supported.")
    val maxDimension=max(bounds.outWidth,bounds.outHeight)
    var sample=1
    while(maxDimension/sample>1800) sample*=2
    val bitmap=resolver.openInputStream(uri)?.use{
        BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample})
    } ?: throw IllegalStateException("The selected photo could not be decoded.")
    val scaled=if(maxOf(bitmap.width,bitmap.height)>1800) {
        val ratio=1800f/maxOf(bitmap.width,bitmap.height)
        Bitmap.createScaledBitmap(bitmap,(bitmap.width*ratio).toInt().coerceAtLeast(1),(bitmap.height*ratio).toInt().coerceAtLeast(1),true)
    } else bitmap
    val output=ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG,84,output)
    if(scaled!==bitmap) scaled.recycle()
    bitmap.recycle()
    val result=output.toByteArray()
    require(result.size<=5*1024*1024){"Image is still too large after compression. Choose a smaller photo."}
    return result
}

private fun <T> runSocialAsync(work:()->T,onResult:(Result<T>)->Unit) {
    Thread {
        val result=runCatching(work)
        android.os.Handler(android.os.Looper.getMainLooper()).post{onResult(result)}
    }.start()
}
