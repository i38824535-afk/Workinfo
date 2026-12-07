package com.locolog.app

import android.app.DatePickerDialog
import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

private val Blue = Color(0xFF1769AA)
private val Pale = Color(0xFFEAF3FC)

data class Work(
    val id: Long,
    val loco: String,
    val date: String,
    val section: String,
    val tech: String,
    val photos: String
)

class WorkDB(c: Context) : SQLiteOpenHelper(c, "locolog.db", null, 1) {
    override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL("CREATE TABLE work(id INTEGER PRIMARY KEY AUTOINCREMENT,loco TEXT,date TEXT,section TEXT,tech TEXT,photos TEXT)")
    }
    override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, old: Int, new: Int) {}

    fun getAll(): List<Work> {
        val list = mutableListOf<Work>()
        readableDatabase.rawQuery("SELECT * FROM work ORDER BY date DESC", null).use {
            while (it.moveToNext()) {
                list.add(Work(it.getLong(0),it.getString(1),it.getString(2),
                    it.getString(3),it.getString(4),it.getString(5)))
            }
        }
        return list
    }

    fun save(w: Work) {
        val v = ContentValues().apply {
            put("loco",w.loco)
            put("date",w.date)
            put("section",w.section)
            put("tech",w.tech)
            put("photos",w.photos)
        }
        if(w.id == 0L) writableDatabase.insert("work",null,v)
        else writableDatabase.update("work",v,"id=?",arrayOf(w.id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("work","id=?",arrayOf(id.toString()))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(13,79,139)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Blue)) {
                LocoLog()
            }
        }
    }
}

@Composable
fun LocoLog() {
    val context = LocalContext.current
    val db = remember { WorkDB(context) }
    var records by remember { mutableStateOf(db.getAll()) }
    var page by remember { mutableStateOf("Home") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Work?>(null) }
    var search by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            Column(Modifier.fillMaxWidth().background(Color(0xFF0D4F8B)).padding(18.dp)) {
                Text("LocoLog 2.0",color=Color.White,fontSize=25.sp)
                Text("LOCOMOTIVE MAINTENANCE MANAGER",color=Color.White,fontSize=10.sp)
            }
        },
        bottomBar = {
            NavigationBar {
                listOf("Home","Records","Calendar").forEach {
                    NavigationBarItem(
                        selected=page==it,
                        onClick={page=it},
                        icon={Text(when(it){"Home"->"⌂";"Records"->"▤";else->"▦"})},
                        label={Text(it)}
                    )
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick={
                editing=null
                showForm=true
            },containerColor=Blue) { Text("+",color=Color.White,fontSize=25.sp) }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().background(Color(0xFFF5F8FC)).padding(15.dp)) {
            when(page) {
                "Home" -> {
                    Text("Welcome to LocoLog 👋",fontSize=22.sp,color=Blue)
                    Spacer(Modifier.height(15.dp))
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Text("TOTAL MAINTENANCE RECORDS")
                            Text(records.size.toString(),fontSize=34.sp,color=Blue)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Text("TODAY'S RECORDS")
                            Text(records.count{it.date==today()}.toString(),fontSize=30.sp,color=Blue)
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(onClick={editing=null;showForm=true},Modifier.fillMaxWidth()) {
                        Text("+ New Maintenance Record")
                    }
                    Text("Recent Activities",fontSize=19.sp,color=Blue)
                    records.take(5).forEach { WorkCard(it,{}, {}) }
                }

                "Records" -> {
                    Text("Maintenance History",fontSize=22.sp,color=Blue)
                    OutlinedTextField(search,{search=it},
                        Modifier.fillMaxWidth(),label={Text("Search records")})
                    LazyColumn {
                        items(records.filter {
                            it.loco.contains(search,true) ||
                            it.section.contains(search,true) ||
                            it.date.contains(search) ||
                            it.tech.contains(search,true)
                        }) { w ->
                            WorkCard(w,{editing=w;showForm=true},{
                                db.delete(w.id)
                                records=db.getAll()
                            })
                        }
                    }
                }

                "Calendar" -> {
                    var month by remember { mutableIntStateOf(0) }
                    val cal=Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_MONTH,1)
                        add(Calendar.MONTH,month)
                    }
                    Text("Maintenance Calendar",fontSize=22.sp,color=Blue)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        TextButton(onClick={month--}) { Text("Previous") }
                        Text(SimpleDateFormat("MMMM yyyy",Locale.ENGLISH).format(cal.time))
                        TextButton(onClick={month++}) { Text("Next") }
                    }
                    val first=cal.get(Calendar.DAY_OF_WEEK)-1
                    val days=cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    (0 until 6).forEach { row ->
                        Row(Modifier.fillMaxWidth()) {
                            (0..6).forEach { col ->
                                val day=row*7+col-first+1
                                Box(Modifier.weight(1f).padding(2.dp)
                                    .background(Pale,RoundedCornerShape(8.dp))
                                    .clickable(enabled=day in 1..days) {
                                        editing=null
                                        showForm=true
                                    }.padding(vertical=12.dp)) {
                                    Text(if(day in 1..days) day.toString() else "",
                                        color=Blue)
                                }
                            }
                        }
                    }
                    Text("Select a date in the new record form to save work.")
                }
            }
        }
    }

    if(showForm) {
        WorkForm(context,editing,onClose={showForm=false}) {
            db.save(it)
            records=db.getAll()
            showForm=false
        }
    }
}

@Composable
fun WorkCard(w: Work,onEdit:()->Unit,onDelete:()->Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical=5.dp)) {
        Column(Modifier.padding(13.dp)) {
            Text("Loco ${w.loco}",fontSize=18.sp,color=Blue)
            Text("Date: ${w.date}")
            Text("Section: ${w.section}")
            Text("Technicians: ${w.tech}")
            Text("Photos: ${w.photos.split("|").count{it.isNotBlank()}}")
            Row {
                TextButton(onClick=onEdit){Text("Edit")}
                TextButton(onClick=onDelete){Text("Delete",color=Color.Red)}
            }
        }
    }
}

@Composable
fun WorkForm(context:Context,old:Work?,onClose:()->Unit,onSave:(Work)->Unit) {
    var loco by remember { mutableStateOf(old?.loco?:"") }
    var date by remember { mutableStateOf(old?.date?:today()) }
    var section by remember { mutableStateOf(old?.section?:"") }
    var tech by remember { mutableStateOf(old?.tech?:"") }
    var photos by remember { mutableStateOf(old?.photos?.split("|")?.filter{it.isNotBlank()}?: emptyList()) }
    var error by remember { mutableStateOf("") }

    val picker=rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris:List<Uri> ->
        val saved=uris.mapNotNull { uri ->
            try {
                val folder=File(context.filesDir,"photos").apply{mkdirs()}
                val file=File(folder,"photo_${System.currentTimeMillis()}_${(0..999).random()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output->input.copyTo(output) }
                }
                file.absolutePath
            } catch(e:Exception) { null }
        }
        photos=photos+saved
    }

    AlertDialog(
        onDismissRequest=onClose,
        title={Text(if(old==null)"New Maintenance Record" else "Edit Record")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
                OutlinedTextField(loco,{loco=it},label={Text("Locomotive Number")})
                OutlinedButton(onClick={
                    val c=Calendar.getInstance()
                    DatePickerDialog(context,{_,y,m,d->
                        date="%04d-%02d-%02d".format(y,m+1,d)
                    },c.get(Calendar.YEAR),c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH)).show()
                }) { Text("Choose Date: $date") }
                OutlinedTextField(section,{section=it},label={Text("Section")})
                OutlinedTextField(tech,{tech=it},label={Text("Technician names")})
                OutlinedButton(onClick={picker.launch("image/*")}) {
                    Text("Add Multiple Photos (${photos.size})")
                }
                photos.forEachIndexed { index,path ->
                    TextButton(onClick={photos=photos.filterIndexed{ i,_->i!=index}}) {
                        Text("Remove Photo ${index+1}")
                    }
                }
                if(error.isNotEmpty()) Text(error,color=Color.Red)
            }
        },
        confirmButton={
            Button(onClick={
                if(loco.isBlank()||section.isBlank()||tech.isBlank()) {
                    error="Please fill all required fields"
                } else {
                    onSave(Work(old?.id?:0,loco,date,section,tech,photos.joinToString("|")))
                }
            }) { Text("Save") }
        },
        dismissButton={TextButton(onClick=onClose){Text("Cancel")}}
    )
}

fun today()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
