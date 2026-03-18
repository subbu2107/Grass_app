package com.example.grass.todo

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.widget.CalendarView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.People
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.*
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.KeyboardDoubleArrowDown
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.*
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.location.Location

fun openWhatsApp(context: Context, phone: String) {
    if (phone.isBlank()) {
        android.widget.Toast.makeText(context, "Phone number is empty", android.widget.Toast.LENGTH_SHORT).show()
        return
    }

    // Comprehensive number cleaning
    val digits = phone.filter { it.isDigit() }
    
    // Determine the proper international format (no leading zeros, just country code + number)
    val formattedPhone = when {
        phone.trim().startsWith("+") -> digits 
        digits.length == 10 -> "91$digits" // Default to India (+91) for 10-digit numbers
        digits.length == 11 && digits.startsWith("0") -> "91${digits.substring(1)}" // India (+91) if 11 digits starting with 0
        else -> digits // Trust digits as-is if none of the above (could be international already)
    }
    
    if (formattedPhone.length < 7) {
        android.widget.Toast.makeText(context, "Invalid phone number format", android.widget.Toast.LENGTH_SHORT).show()
        return
    }

    val uri = Uri.parse("https://wa.me/$formattedPhone")
    val intent = Intent(Intent.ACTION_VIEW, uri)
    
    // Attempt specific package targeting for smoother UX
    val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
    var success = false

    for (pkg in packages) {
        try {
            val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(targetedIntent)
            success = true
            break
        } catch (e: Exception) {
            // Package not found or failed, try next
        }
    }

    if (!success) {
        try {
            // Final fallback: Use system chooser/browser for the universal link
            val universalIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(universalIntent)
        } catch (e: Exception) {
            android.widget.Toast.makeText(context, "WhatsApp is not installed and no browser found", android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

enum class Tab { Leads, Calls, Tasks, Payments }

sealed class TimelineItem {
    data class Header(val millis: Long) : TimelineItem()
    data class Day(val millis: Long) : TimelineItem()
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TodoScreen(vm: TodoViewModel = viewModel()) {
    val ctx = LocalContext.current
    val tasks by vm.tasks.collectAsState()
    val calls by vm.calls.collectAsState()
    val payments by vm.payments.collectAsState()
    val leads by vm.leads.collectAsState()
    val phoneContacts by vm.phoneContacts.collectAsState()

    var selectedDate by remember { mutableStateOf(Calendar.getInstance().timeInMillis) }
    var showAddTask by remember { mutableStateOf(false) }
    var showAddCall by remember { mutableStateOf(false) }
    var showAddPayment by remember { mutableStateOf(false) }
    var editTask by remember { mutableStateOf<Task?>(null) }
    var editCall by remember { mutableStateOf<CallItem?>(null) }
    var editPayment by remember { mutableStateOf<PaymentItem?>(null) }
    var selectedTask by remember { mutableStateOf<Task?>(null) }
    var selectedCall by remember { mutableStateOf<CallItem?>(null) }
    var selectedPayment by remember { mutableStateOf<PaymentItem?>(null) }
    var selectedLeadDetails by remember { mutableStateOf<Lead?>(null) }
    var autoStartRecordingTask by remember { mutableStateOf(false) }
    var autoStartRecordingCall by remember { mutableStateOf(false) }

    val pendingItem by vm.pendingSelectedItem.collectAsState()

    LaunchedEffect(pendingItem, tasks, calls, payments) {
        pendingItem?.let { (type, id) ->
            when (type) {
                "task" -> {
                    val task = tasks.find { it.id == id }
                    if (task != null) {
                        selectedTask = task
                        vm.clearPendingSelection()
                    }
                }
                "call" -> {
                    val call = calls.find { it.id == id }
                    if (call != null) {
                        selectedCall = call
                        vm.clearPendingSelection()
                    }
                }
                "payment" -> {
                    val payment = payments.find { it.id == id }
                    if (payment != null) {
                        selectedPayment = payment
                        vm.clearPendingSelection()
                    }
                }
            }
        }
    }

    var currentTab by remember { mutableStateOf(Tab.Leads) }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var sourceFilter by remember { mutableStateOf("All") }
    var scrollToTimeMillis by remember { mutableStateOf<Long?>(null) }

    // Request notification permission for Android 13+
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {}
    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // shared months range and list state so header can reflect visible month while scrolling
    val monthsRange = (-6..6).toList()
    val todayMillis = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val timelineItems = remember(todayMillis) {
        val list = ArrayList<TimelineItem>(400) // Pre-allocate approximate size
        val cal = Calendar.getInstance().apply { 
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        
        val baseYear = cal.get(Calendar.YEAR)
        val baseMonth = cal.get(Calendar.MONTH)

        for (offset in -6..6) {
            cal.set(Calendar.YEAR, baseYear)
            cal.set(Calendar.MONTH, baseMonth)
            cal.add(Calendar.MONTH, offset)
            cal.set(Calendar.DAY_OF_MONTH, 1)
            
            val mStart = cal.timeInMillis
            list.add(TimelineItem.Header(mStart))
            
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val y = cal.get(Calendar.YEAR)
            val m = cal.get(Calendar.MONTH)
            
            for (day in 1..daysInMonth) {
                cal.set(y, m, day)
                list.add(TimelineItem.Day(cal.timeInMillis))
            }
            // Reset to month start for next iteration's safety though add(MONTH, offset) handles it
        }
        list
    }

    val listState = rememberLazyListState()

    val tasksByDay = remember(tasks, searchQuery) {
        val filtered = if (searchQuery.isBlank()) tasks else tasks.filter { matchesSearchTask(it, searchQuery) }
        filtered.groupBy { getDayIndex(it.timeMillis) }
    }
    val callsByDay = remember(calls, searchQuery) {
        val filtered = if (searchQuery.isBlank()) calls else calls.filter { matchesSearchCall(it, searchQuery) }
        filtered.groupBy { getDayIndex(it.timeMillis) }
    }
    val paymentsByDay = remember(payments, searchQuery) {
        val filtered = if (searchQuery.isBlank()) payments else payments.filter { matchesSearchPayment(it, searchQuery) }
        filtered.groupBy { getDayIndex(it.timeMillis) }
    }

    val visibleMonthText by remember {
        derivedStateOf {
            if (timelineItems.isEmpty()) ""
            else {
                val idx = listState.firstVisibleItemIndex.coerceIn(0, timelineItems.size - 1)
                val itemMillis = when (val item = timelineItems[idx]) {
                    is TimelineItem.Header -> item.millis
                    is TimelineItem.Day -> item.millis
                }
                java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(itemMillis))
            }
        }
    }

    Scaffold(
        topBar = {
            Column(modifier = Modifier.background(Color.White)) {
                // Top Search Bar
                Box(modifier = Modifier.padding(16.dp)) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        color = Color(0xFFF0F0F0),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search leads, calls, tasks and payments", color = Color.Gray, style = MaterialTheme.typography.bodyMedium) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                )
                            )
                        }
                    }
                }

                // Filter Row
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(40.dp).background(Color(0xFFE0E0E0), CircleShape).border(1.dp, Color.LightGray, CircleShape)
                    )
                    Spacer(Modifier.width(12.dp))
                    
                    FilterChip(
                        label = "Team Member",
                        icon = Icons.Default.Person
                    )
                    Spacer(Modifier.width(8.dp))
                    
                    FilterChip(
                        label = "Project",
                        icon = Icons.Default.Bookmark
                    )
                    
                    if (currentTab == Tab.Tasks) {
                        Spacer(Modifier.width(8.dp))
                        FilterChip(
                            label = "Show All",
                            icon = Icons.Default.GridView
                        )
                    }
                }
            }
        },
        bottomBar = {
            Surface(
                color = Color.White,
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth().height(84.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        Triple(Tab.Leads, Icons.Default.People, "Grass"),
                        Triple(Tab.Calls, Icons.Default.Call, "Calls"),
                        Triple(Tab.Tasks, Icons.Default.CheckCircle, "Tasks"),
                        Triple(Tab.Payments, Icons.Default.MonetizationOn, "Payme...")
                    )
                    
                    tabs.forEach { (tab, icon, label) ->
                        val isSelected = currentTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) Color(0xFF2196F3) else Color.Transparent)
                                .clickable { currentTab = tab }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (isSelected) Color.White else Color(0xFF757575),
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    color = if (isSelected) Color.White else Color(0xFF757575),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // common month scroller
            val scope = rememberCoroutineScope()

            // scroll to 4 days before today on launch or tab change
            LaunchedEffect(currentTab) {
                if (searchQuery.isBlank() && currentTab != Tab.Leads) {
                    val idx = timelineItems.indexOfFirst { it is TimelineItem.Day && isSameDay(it.millis, todayMillis) }
                    if (idx != -1) {
                        // Scroll to 4 items before today to show some context/history
                        listState.scrollToItem((idx - 4).coerceAtLeast(0))
                    }
                }
            }

            // when a search query is entered, find first matching item and scroll to its month/day
            LaunchedEffect(searchQuery, currentTab) {
                if (searchQuery.isBlank()) return@LaunchedEffect
                
                var foundDate: Long? = null
                when (currentTab) {
                    Tab.Tasks -> {
                        val f = tasks.filter { matchesSearchTask(it, searchQuery) }.minByOrNull { it.timeMillis }
                        if (f != null) foundDate = f.timeMillis
                    }
                    Tab.Calls -> {
                        val f = calls.filter { matchesSearchCall(it, searchQuery) }.minByOrNull { it.timeMillis }
                        if (f != null) foundDate = f.timeMillis
                    }
                    Tab.Payments -> {
                        val f = payments.filter { matchesSearchPayment(it, searchQuery) }.minByOrNull { it.timeMillis }
                        if (f != null) foundDate = f.timeMillis
                    }
                    Tab.Leads -> {}
                }

                if (foundDate != null) {
                    val idx = timelineItems.indexOfFirst { it is TimelineItem.Day && isSameDay(it.millis, foundDate) }
                    if (idx != -1) {
                        selectedDate = foundDate
                        scope.launch { listState.animateScrollToItem(idx) }
                        scrollToTimeMillis = foundDate
                    }
                }
            }

            if (currentTab != Tab.Leads) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(state = listState, modifier = Modifier.fillMaxWidth()) {
                        items(timelineItems) { item ->
                            when (item) {
                                is TimelineItem.Header -> AgendaMonthHeader(item.millis)
                                is TimelineItem.Day -> {
                                    when (currentTab) {
                                        Tab.Tasks -> DayTimelineTasks(
                                            dayMillis = item.millis,
                                            tasks = tasksByDay[getDayIndex(item.millis)] ?: emptyList(),
                                            selectedDate = selectedDate,
                                            searchQuery = "",
                                            onTaskClick = { selectedTask = it },
                                            onAddClick = { date ->
                                                selectedDate = date
                                                // Reset edit task to null so it's a new task
                                                editTask = null
                                                showAddTask = true
                                            }
                                        )
                                        Tab.Calls -> DayTimelineCalls(
                                            dayMillis = item.millis,
                                            calls = callsByDay[getDayIndex(item.millis)] ?: emptyList(),
                                            selectedDate = selectedDate,
                                            searchQuery = "",
                                            onCallClick = { selectedCall = it },
                                            onAddClick = { date ->
                                                selectedDate = date
                                                editCall = null
                                                showAddCall = true
                                            }
                                        )
                                        Tab.Payments -> DayTimelinePayments(
                                            dayMillis = item.millis,
                                            payments = paymentsByDay[getDayIndex(item.millis)] ?: emptyList(),
                                            selectedDate = selectedDate,
                                            searchQuery = "",
                                            onPaymentClick = { selectedPayment = it },
                                            onAddClick = { date ->
                                                selectedDate = date
                                                editPayment = null
                                                showAddPayment = true
                                            }
                                        )
                                        else -> {}
                                    }
                                }
                            }
                        }
                    }

                    // Floating Action Button
                    val activeColor = when(currentTab) {
                        Tab.Calls -> Color(0xFF4CAF50)
                        Tab.Tasks -> Color(0xFF2196F3)
                        Tab.Payments -> Color(0xFF2196F3)
                        else -> Color(0xFF4CAF50)
                    }
                    
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (currentTab == Tab.Tasks || currentTab == Tab.Calls) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .background(Color(0xFFE91E63), CircleShape)
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onLongPress = {
                                                if (currentTab == Tab.Tasks) {
                                                    autoStartRecordingTask = true
                                                    showAddTask = true
                                                } else {
                                                    autoStartRecordingCall = true
                                                    showAddCall = true
                                                }
                                            },
                                            onTap = {
                                                if (currentTab == Tab.Tasks) {
                                                    showAddTask = true
                                                } else {
                                                    showAddCall = true
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Voice", tint = Color.White)
                            }
                            Spacer(Modifier.height(16.dp))
                        }
                        
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .background(activeColor, CircleShape)
                                .clickable {
                                    when (currentTab) {
                                        Tab.Tasks -> showAddTask = true
                                        Tab.Calls -> showAddCall = true
                                        Tab.Payments -> showAddPayment = true
                                        else -> {}
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Add", tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                }
            } else {
                LeadsContent(
                    leads = leads,
                    searchQuery = searchQuery,
                    sourceFilter = sourceFilter,
                    onSourceFilterChange = { sourceFilter = it },
                    onSearchQueryChange = { searchQuery = it },
                    onLeadClick = { selectedLeadDetails = it }
                )
            }
        }
    }

    if (showAddTask) {
        AddTaskDialog(onDismiss = { showAddTask = false; editTask = null }, onSave = { title, desc, time, category, type, reminderMinutes, audio ->
            if (editTask != null) {
                val t = Task(id = editTask!!.id, title = title, description = desc, timeMillis = time, category = category, type = type, completed = editTask!!.completed, reminderMinutesBefore = reminderMinutes, audioPath = audio)
                vm.updateTask(t)
                editTask = null
            } else {
                val id = (System.currentTimeMillis() % Int.MAX_VALUE).toLong()
                val task = Task(id = id, title = title, description = desc, timeMillis = time, category = category, type = type, reminderMinutesBefore = reminderMinutes, audioPath = audio)
                vm.addTask(task)
            }
            showAddTask = false
            autoStartRecordingTask = false
        }, initialDate = selectedDate, initialTask = editTask, autoStartRecording = autoStartRecordingTask)
    }

    if (showAddCall) {
        AddCallDialog(leads = leads, onDismiss = { showAddCall = false; editCall = null }, onSave = { name, phone, notes, type, time, reminderMinutes, audioPath ->
            if (editCall != null) {
                val c = CallItem(id = editCall!!.id, name = name, phone = phone, notes = notes, type = type, timeMillis = time, completed = editCall!!.completed, reminderMinutesBefore = reminderMinutes, audioPath = audioPath)
                vm.updateCall(c)
                editCall = null
            } else {
                val id = (System.currentTimeMillis() % Int.MAX_VALUE).toLong()
                val call = CallItem(id = id, name = name, phone = phone, notes = notes, type = type, timeMillis = time, reminderMinutesBefore = reminderMinutes, audioPath = audioPath)
                vm.addCall(call)
            }
            showAddCall = false
            autoStartRecordingCall = false
        }, initialDate = selectedDate, initialCall = editCall, phoneContacts = phoneContacts, onRefreshContacts = { vm.refreshContacts() }, autoStartRecording = autoStartRecordingCall)
    }

    if (showAddPayment) {
        AddPaymentDialog(leads = leads, onDismiss = { showAddPayment = false; editPayment = null }, onSave = { amount, notes, recurring, category, time, reminderMinutes ->
            if (editPayment != null) {
                val p = PaymentItem(id = editPayment!!.id, amount = amount, notes = notes, recurring = recurring, category = category, timeMillis = time, completed = editPayment!!.completed, reminderMinutesBefore = reminderMinutes)
                vm.updatePayment(p)
                editPayment = null
            } else {
                val id = (System.currentTimeMillis() % Int.MAX_VALUE).toLong()
                val p = PaymentItem(id = id, amount = amount, notes = notes, recurring = recurring, category = category, timeMillis = time, reminderMinutesBefore = reminderMinutes)
                vm.addPayment(p)
            }
            showAddPayment = false
        }, initialDate = selectedDate, initialPayment = editPayment, phoneContacts = phoneContacts, onRefreshContacts = { vm.refreshContacts() })
    }

    val currentLead = selectedLeadDetails?.let { sl -> leads.find { it.id == sl.id } }
    if (currentLead != null) {
        LeadDetailsDialog(
            lead = currentLead,
            calls = calls,
            tasks = tasks,
            payments = payments,
            onDismiss = { selectedLeadDetails = null },
            onEditNotes = { updatedLead -> 
                vm.updateLead(updatedLead)
                selectedLeadDetails = updatedLead
                vm.logActivity(CallItem(
                    id = System.currentTimeMillis() % Int.MAX_VALUE,
                    name = updatedLead.name,
                    phone = updatedLead.phone,
                    notes = "Notes updated: ${updatedLead.notes.take(50)}${if(updatedLead.notes.length > 50) "..." else ""}",
                    type = "Activity",
                    timeMillis = System.currentTimeMillis()
                ))
            },
            onAddReminder = { l ->
                editCall = CallItem(id = 0, name = l.name, phone = l.phone, notes = "", type = "Manual", timeMillis = System.currentTimeMillis())
                showAddCall = true
            },
            onCallPerformed = { l ->
                vm.logActivity(CallItem(
                    id = System.currentTimeMillis() % Int.MAX_VALUE,
                    name = l.name, phone = l.phone,
                    notes = "Direct call performed",
                    type = "Manual",
                    timeMillis = System.currentTimeMillis()
                ))
            },
            onMessagePerformed = { l ->
                vm.logActivity(CallItem(
                    id = System.currentTimeMillis() % Int.MAX_VALUE,
                    name = l.name, phone = l.phone,
                    notes = "WhatsApp chat initiated",
                    type = "WhatsApp",
                    timeMillis = System.currentTimeMillis()
                ))
            },
            onAddPayment = { l ->
                editPayment = PaymentItem(id = 0, amount = 0.0, notes = "${l.name} - ", recurring = false, category = "Leads", timeMillis = System.currentTimeMillis())
                showAddPayment = true
            },
            onAddTask = { l ->
                editTask = Task(id = 0, title = "Follow up with ${l.name}", description = "Mobile: ${l.phone}", timeMillis = System.currentTimeMillis())
                showAddTask = true
            }
        )
    }

    // Detail dialogs for viewing/editing/deleting items
    if (selectedTask != null) {
        val t = selectedTask!!
        DetailBottomSheetLayout(onDismiss = { selectedTask = null }) {
            TaskDetailContent(
                task = t,
                onEdit = {
                    editTask = t
                    showAddTask = true
                    selectedTask = null
                },
                onDelete = {
                    vm.removeTask(t)
                    selectedTask = null
                },
                onToggleComplete = { completed ->
                    vm.updateTask(t.copy(completed = completed))
                    selectedTask = t.copy(completed = completed)
                },
                onShare = { /* Share logic */ }
            )
        }
    }

    if (selectedCall != null) {
        val c = selectedCall!!
        val context = LocalContext.current
        DetailBottomSheetLayout(onDismiss = { selectedCall = null }) {
            CallDetailContent(
                call = c,
                onCall = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone}"))
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                },
                onSchedule = {
                    editCall = c
                    showAddCall = true
                    selectedCall = null
                },
                onToggleComplete = { completed ->
                    vm.updateCall(c.copy(completed = completed))
                    selectedCall = c.copy(completed = completed)
                },
                onUpdateNotes = {
                    editCall = c
                    showAddCall = true
                    selectedCall = null
                },
                onDelete = {
                    vm.removeCall(c)
                    selectedCall = null
                },
                onShare = { /* Share */ },
                onAttachment = { /* Attachment */ },
                onShareContact = { /* Share contact */ }
            )
        }
    }

    if (selectedPayment != null) {
        val p = selectedPayment!!
        DetailBottomSheetLayout(onDismiss = { selectedPayment = null }) {
            PaymentDetailContent(
                payment = p,
                onEdit = {
                    editPayment = p
                    showAddPayment = true
                    selectedPayment = null
                },
                onDelete = {
                    vm.removePayment(p)
                    selectedPayment = null
                },
                onToggleComplete = { completed ->
                    vm.updatePayment(p.copy(completed = completed))
                    selectedPayment = p.copy(completed = completed)
                },
                onShare = { /* Share */ }
            )
        }
    }
}

@Composable
fun FilterChip(label: String, icon: ImageVector) {
    Surface(
        onClick = { /* Handle filter */ },
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF0F0F0),
        modifier = Modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
        }
    }
}


@Composable
fun NavPillIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, tab: Tab = Tab.Leads) {
    // This function is now deprecated in favor of the inline custom implementation in TodoScreen bottomBar
    // but kept for compatibility if used elsewhere.
    val bg = if (selected) Color(0xFF4CAF50) else Color.Transparent
    val tint = if (selected) Color.White else Color.Gray
    
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String, Int, String?) -> Unit,
    initialDate: Long,
    initialTask: Task? = null,
    autoStartRecording: Boolean = false
) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf(initialTask?.title ?: "") }
    var desc by remember { mutableStateOf(initialTask?.description ?: "") }
    var category by remember { mutableStateOf(initialTask?.category ?: "General") }
    var type by remember { mutableStateOf(initialTask?.type ?: "Personal") }
    var dateMillis by remember { mutableStateOf(initialTask?.timeMillis ?: initialDate) }
    var selectedTime by remember { mutableStateOf<Pair<Int,Int>?>(null) }
    var reminderMinutesBefore by remember { mutableStateOf(initialTask?.reminderMinutesBefore ?: 0) }
    
    // Audio State
    var audioPath by remember { mutableStateOf(initialTask?.audioPath) }
    var isRecording by remember { mutableStateOf(false) }
    val recorder = remember { AudioRecorder(ctx) }
    val player = remember { AudioPlayer(ctx) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopRecording()
            player.stop()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val path = recorder.startRecording()
            if (path != null) {
                audioPath = path
                isRecording = true
            }
        }
    }

    LaunchedEffect(autoStartRecording) {
        if (autoStartRecording && !isRecording) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val path = recorder.startRecording()
                if (path != null) {
                    audioPath = path
                    isRecording = true
                }
            } else {
                permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    fun withTime(baseMillis: Long, hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply { timeInMillis = baseMillis }
        c.set(Calendar.HOUR_OF_DAY, hour)
        c.set(Calendar.MINUTE, minute)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(16.dp)
        ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Add Task", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                            .padding(16.dp)
                    ) {
                        // Notes Section
                        Text("Notes *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        
                        if (isRecording) {
                            // Recording UI (Waveform + Stop Button)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(100.dp)) {
                                AudioWaveform(isRecording = true, modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp))
                                
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(Color(0xFF2196F3), CircleShape) // Blue when recording
                                        .clickable { 
                                            recorder.stopRecording()
                                            isRecording = false
                                            // audioPath is set in recorder? No, recorder returns path on start.
                                            // Need to handle getting the path.
                                            // Wait, startRecording returns path.
                                            // Ideally we need to capture it.
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        } else if (audioPath != null) {
                            // Audio Recorded UI
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(100.dp)) {
                                Surface(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE3F2FD), // Light Blue
                                    border = BorderStroke(1.dp, Color(0xFF2196F3))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically, 
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF2196F3))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Audio Note", style = MaterialTheme.typography.titleMedium, color = Color(0xFF2196F3), fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(8.dp))
                                            if (isPlaying) {
                                                Text("Playing...", style = MaterialTheme.typography.bodySmall, color = Color(0xFF2196F3))
                                            }
                                        }
                                        
                                        Row {
                                             IconButton(onClick = { 
                                                 if (isPlaying) {
                                                     player.stop()
                                                     isPlaying = false
                                                 } else {
                                                     isPlaying = true
                                                     player.play(audioPath!!) { isPlaying = false }
                                                 }
                                             }) {
                                                 Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Play", tint = Color(0xFF2196F3))
                                             }
                                             IconButton(onClick = { 
                                                 player.stop()
                                                 isPlaying = false
                                                 audioPath = null 
                                             }) {
                                                 Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                                             }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Default Text Input UI
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = desc,
                                    onValueChange = { desc = it },
                                    placeholder = { Text("What's the reminder about?", color = Color.Gray) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(100.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = {
                                        Icon(Icons.Default.List, contentDescription = null, tint = Color.Gray)
                                    }
                                )
                                Spacer(Modifier.width(16.dp))
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(Color(0xFFF48FB1).copy(alpha = 0.8f), CircleShape)
                                        .pointerInput(ctx) {
                                            detectTapGestures(
                                                onTap = {
                                                    if (!isRecording) {
                                                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                            val path = recorder.startRecording()
                                                            if (path != null) {
                                                                audioPath = path
                                                                isRecording = true
                                                            }
                                                        } else {
                                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                        }
                                                    }
                                                },
                                                onLongPress = {
                                                    if (!isRecording) {
                                                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                            val path = recorder.startRecording()
                                                            if (path != null) {
                                                                audioPath = path
                                                                isRecording = true
                                                            }
                                                        } else {
                                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                        }
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Task Priority Section
                        Text("Task Priority *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        val priorities = listOf(
                            Color(0xFF2196F3), // Blue
                            Color(0xFFFF5252), // Red
                            Color(0xFFFFA000), // Orange
                            Color(0xFF4DB6AC)  // Teal
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            priorities.forEach { color ->
                                val isSelected = category == color.toArgb().toString()
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .background(color, CircleShape)
                                        .clickable { category = color.toArgb().toString() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Date Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Date *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showDateTimePicker(ctx, dateMillis) { dateMillis = it } }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Calender", color = Color(0xFF78909C))
                                }
                            }
                        }
                        
                        // Date chips grid
                        val daysToShow = 8
                        // Use initialDate as the fixed base for the grid to prevent shifting
                        val baseCal = remember { Calendar.getInstance().apply { timeInMillis = initialDate } }
                        
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chunkedDays = (0 until daysToShow).chunked(2)
                            chunkedDays.forEach { rowIndices ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowIndices.forEach { offset ->
                                        // Calculate date for this cell: base (fixed) + offset
                                        val c = Calendar.getInstance().apply { 
                                            timeInMillis = baseCal.timeInMillis
                                            add(Calendar.DAY_OF_YEAR, offset) 
                                        }
                                        val dayMillis = c.timeInMillis
                                        val isSelected = isSameDay(dayMillis, dateMillis)
                                        
                                        // Check real-time today/tomorrow for labels
                                        val realToday = Calendar.getInstance()
                                        val realTomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                                        val isToday = isSameDay(dayMillis, realToday.timeInMillis)
                                        val isTomorrow = isSameDay(dayMillis, realTomorrow.timeInMillis)
                                        
                                        Surface(
                                            onClick = { 
                                                // Keep the time from previous dateMillis, update YMD from dayMillis
                                                val oldCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                                                val newCal = Calendar.getInstance().apply { timeInMillis = dayMillis }
                                                newCal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                                                newCal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                                                newCal.set(Calendar.SECOND, 0)
                                                dateMillis = newCal.timeInMillis
                                            },
                                            modifier = Modifier.weight(1f).height(56.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) Color.Transparent else Color.LightGray.copy(alpha = 0.5f)
                                            ),
                                            color = if (isSelected) Color(0xFF2196F3) else Color.White
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = java.text.SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(dayMillis)),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) Color.White else Color.Black,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (isToday) {
                                                    Surface(color = if (isSelected) Color.White.copy(alpha = 0.2f) else Color(0xFF4CAF50).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp)) {
                                                        Text("Today", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = if (isSelected) Color.White else Color(0xFF4CAF50), fontSize = 10.sp)
                                                    }
                                                } else if (isTomorrow) {
                                                    Surface(color = if (isSelected) Color.White.copy(alpha = 0.2f) else Color(0xFF009688).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp)) {
                                                        Text("Tomorrow", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = if (isSelected) Color.White else Color(0xFF009688), fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rowIndices.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Time Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Time *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { 
                                TimePickerDialog(ctx, { _, h, m ->
                                    dateMillis = withTime(dateMillis, h, m)
                                }, Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.HOUR_OF_DAY),
                                   Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.MINUTE), false).show()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Custom time", color = Color(0xFF78909C))
                                }
                            }
                        }

                        val timeOptions = listOf("09:30 PM", "09:45 PM", "10:00 PM", "10:15 PM")
                        // Check which time is selected
                        val currentCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                        val currentFormatted = java.text.SimpleDateFormat("hh:mm aa", Locale.US).format(currentCal.time)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            timeOptions.chunked(2).forEach { rowTimes ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowTimes.forEach { timeStr ->
                                        // Normalize strings for comparison (prevent issues with AM/PM spacing if any)
                                        // But exact match usually works for generated logic
                                        val isTimeSelected = currentFormatted == timeStr
                                        
                                        Surface(
                                            onClick = { 
                                                val cal = Calendar.getInstance()
                                                val parsed = java.text.SimpleDateFormat("hh:mm aa", Locale.US).parse(timeStr)
                                                if (parsed != null) {
                                                    cal.time = parsed
                                                    dateMillis = withTime(dateMillis, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp, 
                                                if (isTimeSelected) Color(0xFF2196F3) else Color.LightGray.copy(alpha = 0.5f)
                                            ),
                                            color = if (isTimeSelected) Color(0xFF2196F3) else Color.White
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.Cloud, 
                                                    contentDescription = null, 
                                                    modifier = Modifier.size(20.dp), 
                                                    tint = if (isTimeSelected) Color.White else Color(0xFF7986CB)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    timeStr, 
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isTimeSelected) Color.White else Color.Black,
                                                    fontWeight = if (isTimeSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                    if (rowTimes.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        // Reminder Mode Section
                        Spacer(Modifier.height(24.dp))
                        Text("Reminder Mode *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        ReminderSelector(
                            selectedMinutes = reminderMinutesBefore,
                            onMinutesSelected = { reminderMinutesBefore = it }
                        )
                    }

                    // Save Button
                    Box(modifier = Modifier.padding(16.dp)) {
                        Button(
                            onClick = {
                                if (desc.isNotBlank() || audioPath != null) onSave("Task", desc, dateMillis, category, type, reminderMinutesBefore, audioPath)
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save Task", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DropdownSelector(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Text(selected, modifier = Modifier
            .clickable { expanded = true }
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp))
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(option); expanded = false })
            }
        }
    }
}

fun showDateTimePicker(ctx: Context, initialMillis: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance().apply { timeInMillis = initialMillis }
    DatePickerDialog(ctx, { _, y, m, d ->
        cal.set(Calendar.YEAR, y)
        cal.set(Calendar.MONTH, m)
        cal.set(Calendar.DAY_OF_MONTH, d)
        TimePickerDialog(ctx, { _, hour, minute ->
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            onPicked(cal.timeInMillis)
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

fun getDayIndex(millis: Long): Long {
    val zone = TimeZone.getDefault()
    return (millis + zone.getOffset(millis)) / 86400000L
}

fun isSameDay(a: Long, b: Long): Boolean {
    return getDayIndex(a) == getDayIndex(b)
}

fun matchesSearchTask(task: Task, q: String): Boolean {
    if (q.isBlank()) return true
    val s = q.lowercase(Locale.getDefault())
    return task.title.lowercase(Locale.getDefault()).contains(s) || task.description.lowercase(Locale.getDefault()).contains(s) || task.category.lowercase(Locale.getDefault()).contains(s) || task.type.lowercase(Locale.getDefault()).contains(s)
}

fun matchesSearchCall(call: CallItem, q: String): Boolean {
    if (q.isBlank()) return true
    val s = q.lowercase(Locale.getDefault())
    return call.name.lowercase(Locale.getDefault()).contains(s) || call.phone.lowercase(Locale.getDefault()).contains(s) || call.notes.lowercase(Locale.getDefault()).contains(s) || call.type.lowercase(Locale.getDefault()).contains(s)
}

fun matchesSearchPayment(p: PaymentItem, q: String): Boolean {
    if (q.isBlank()) return true
    val s = q.lowercase(Locale.getDefault())
    if (p.notes.lowercase(Locale.getDefault()).contains(s)) return true
    if (p.category.lowercase(Locale.getDefault()).contains(s)) return true
    // check numeric amount match
    return try {
        val num = s.toDouble()
        p.amount == num
    } catch (e: Exception) {
        p.amount.toString().contains(s)
    }
}

@Composable
fun AgendaMonthHeader(monthStart: Long) {
    Surface(
        color = Color(0xFFECEFF1),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            val format = java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            Text(
                text = format.format(Date(monthStart)),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF546E7A)
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color(0xFF546E7A), modifier = Modifier.size(20.dp))
        }
    }
}


@Composable
fun AgendaDayRow(
    day: Int,
    dayName: String,
    dayMillis: Long,
    isSelected: Boolean,
    isSunday: Boolean,
    activeColor: Color,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val leftBg = if (isSelected) activeColor else if (isSunday) Color(0xFF78909C) else Color.Transparent
    val leftTextColor = if (isSelected || isSunday) Color.White else Color.Black

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(0.2.dp, Color.LightGray.copy(alpha = 0.5f))
    ) {
        // Date Column
        Box(
            modifier = Modifier
                .width(68.dp)
                .fillMaxHeight()
                .background(leftBg)
                .clickable { onClick() }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Text(
                text = "$day, $dayName",
                color = leftTextColor,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            )
        }

        // Divider line
        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(Color.LightGray.copy(alpha = 0.5f)))

        // Content Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable { onClick() }
                .padding(8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            content()
        }
    }
}

@Composable

fun DayTimelineTasks(
    dayMillis: Long,
    tasks: List<Task>,
    selectedDate: Long,
    searchQuery: String = "",
    onTaskClick: (Task) -> Unit = {},
    onAddClick: (Long) -> Unit = {}
) {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val dayName = java.text.SimpleDateFormat("EEE", Locale.getDefault()).format(Date(dayMillis))
    val isSelected = isSameDay(dayMillis, selectedDate)
    val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    val dayTasks = tasks

    AgendaDayRow(
        day = day,
        dayName = dayName,
        dayMillis = dayMillis,
        isSelected = isSelected,
        isSunday = isSunday,
        activeColor = Color(0xFF2196F3),
        onClick = { onAddClick(dayMillis) }
    ) {
        if (dayTasks.isEmpty()) {
            Text("Tap any cell to add Tasks", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayTasks.forEach { task ->
                    if (task.audioPath != null) {
                        Surface(
                            onClick = { onTaskClick(task) },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFBBDEFB) // Light Blue
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), 
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF1976D2), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Audio Note",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF1976D2),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .background(Color(0xFF2196F3), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text("New", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        val chipBg = when {
                            task.completed -> Color(0xFFF5F5F5)
                            task.title.contains("meeting", ignoreCase = true) -> Color(0xFFFFEBEE)
                            else -> Color(0xFFECEFF1)
                        }
                        val chipBorder = if (task.completed) null else BorderStroke(1.dp, if (task.title.contains("meeting", ignoreCase = true)) Color(0xFFFFCDD2) else Color(0xFFCFD8DC))
                        
                        Surface(
                            onClick = { onTaskClick(task) },
                            shape = RoundedCornerShape(8.dp),
                            color = chipBg,
                            border = chipBorder
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (task.description.isNotBlank()) task.description else task.title, // Use description if available since title is often just "Task"
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (task.completed) Color.Gray else Color.Black,
                                    textDecoration = if (task.completed) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineDay(tasks: List<Task>, modifier: Modifier = Modifier, onDelete: (Task) -> Unit = {}, scrollToTimeMillis: Long? = null, onItemClick: (Task) -> Unit = {}) {
    val minuteHeight = 0.6.dp // each minute equals this many dp
    val dayHeight: Dp = minuteHeight * (24 * 60)
    val ctx = LocalContext.current

    Row(modifier = modifier
        .fillMaxWidth()
        .padding(8.dp)) {
        // Left: time labels
        Column(modifier = Modifier.width(60.dp)) {
            for (hour in 0..23) {
                Box(modifier = Modifier.height(minuteHeight * 60)) {
                    Text(text = String.format("%02d:00", hour), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Right: timeline container
        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        LaunchedEffect(scrollToTimeMillis) {
            val target = scrollToTimeMillis
            if (target != null && tasks.isNotEmpty()) {
                if (isSameDay(target, tasks.first().timeMillis) || tasks.any { isSameDay(it.timeMillis, target) }) {
                    val startOfDay = Calendar.getInstance().apply {
                        timeInMillis = target
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                    val minutesFromStart = ((target - startOfDay) / 60000).toInt().coerceAtLeast(0)
                    val scrollDp = minuteHeight * minutesFromStart
                    val px = with(density) { scrollDp.toPx().toInt() }
                    scrollState.animateScrollTo(px)
                }
            }
        }
        Box(modifier = Modifier
            .fillMaxWidth()
            .height(dayHeight)
            .verticalScroll(scrollState)
            .padding(start = 8.dp)) {

            // hour separators (optional subtle lines)
            for (hour in 0..24) {
                val top = minuteHeight * (hour * 60)
                HorizontalDivider(modifier = Modifier
                    .offset(y = top)
                    .fillMaxWidth(), thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            }

            // Draw active tasks positioned by time, then completed tasks stacked at bottom
            val activeTasks = tasks.filterNot { it.completed }
            val completedTasks = tasks.filter { it.completed }

            activeTasks.forEach { task ->
                val startOfDay = Calendar.getInstance().apply {
                    timeInMillis = task.timeMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val minutesFromStart = ((task.timeMillis - startOfDay) / 60000).toInt().coerceAtLeast(0)
                val topDp = minuteHeight * minutesFromStart
                val durationMinutes = 60 // default duration: 60 minutes (can be extended later)
                val heightDp = minuteHeight * durationMinutes

                val color = categoryColor(task.category)

                Box(modifier = Modifier
                    .offset(y = topDp)
                    .padding(end = 8.dp)
                    .fillMaxWidth()
                ) {
                    Card(modifier = Modifier
                        .height(heightDp)
                        .fillMaxWidth(0.98f)
                        .clickable { onItemClick(task) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = color)) {
                        Row(modifier = Modifier
                            .padding(8.dp)
                            .fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${task.category} • ${task.type}", style = MaterialTheme.typography.bodySmall)
                                Text(Date(task.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            if (task.completed) {
                                Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onDelete(task) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }

            // render completed tasks stacked at the bottom, newest first
            completedTasks.forEachIndexed { idx, task ->
                val durationMinutes = 60
                val heightDp = minuteHeight * durationMinutes
                val bottomOffset = (heightDp + 8.dp) * (idx)
                val topDp = dayHeight - heightDp - bottomOffset

                Box(modifier = Modifier
                    .offset(y = topDp)
                    .padding(end = 8.dp)
                    .fillMaxWidth()
                ) {
                    Card(modifier = Modifier
                        .height(heightDp)
                        .fillMaxWidth(0.98f)
                        .clickable { onItemClick(task) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = categoryColor(task.category))) {
                        Row(modifier = Modifier
                            .padding(8.dp)
                            .fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${task.category} • ${task.type}", style = MaterialTheme.typography.bodySmall)
                                Text(Date(task.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                            IconButton(onClick = { onDelete(task) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}

fun categoryColor(category: String): Color {
    val argb = category.toIntOrNull()
    if (argb != null) return Color(argb)
    
    return when (category.lowercase(Locale.getDefault())) {
        "work" -> Color(0xFFBBDEFB)
        "home" -> Color(0xFFC8E6C9)
        "health" -> Color(0xFFFFCDD2)
        else -> Color(0xFFE1BEE7) // general / purple
    }
}

// --- Calls / Payments UI ---
@Composable
fun DayTimelineCalls(
    dayMillis: Long,
    calls: List<CallItem>,
    selectedDate: Long,
    searchQuery: String = "",
    onCallClick: (CallItem) -> Unit = {},
    onAddClick: (Long) -> Unit = {}
) {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val dayName = java.text.SimpleDateFormat("EEE", Locale.getDefault()).format(Date(dayMillis))
    val isSelected = isSameDay(dayMillis, selectedDate)
    val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    val dayCalls = calls

    AgendaDayRow(
        day = day,
        dayName = dayName,
        dayMillis = dayMillis,
        isSelected = isSelected,
        isSunday = isSunday,
        activeColor = Color(0xFF4CAF50),
        onClick = { onAddClick(dayMillis) }
    ) {
        if (dayCalls.isEmpty()) {
            Text("Tap any cell to add Calls", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayCalls.forEach { call ->
                    Surface(
                        onClick = { onCallClick(call) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (call.completed) Color(0xFFF5F5F5) else Color(0xFFE3F2FD),
                        border = if (call.completed) null else BorderStroke(1.dp, Color(0xFFBBDEFB))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                call.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (call.completed) Color.Gray else Color.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DayTimelinePayments(
    dayMillis: Long,
    payments: List<PaymentItem>,
    selectedDate: Long,
    searchQuery: String = "",
    onPaymentClick: (PaymentItem) -> Unit = {},
    onAddClick: (Long) -> Unit = {}
) {
    val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
    val day = cal.get(Calendar.DAY_OF_MONTH)
    val dayName = java.text.SimpleDateFormat("EEE", Locale.getDefault()).format(Date(dayMillis))
    val isSelected = isSameDay(dayMillis, selectedDate)
    val isSunday = cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    val dayPayments = payments

    AgendaDayRow(
        day = day,
        dayName = dayName,
        dayMillis = dayMillis,
        isSelected = isSelected,
        isSunday = isSunday,
        activeColor = Color(0xFF2196F3),
        onClick = { onAddClick(dayMillis) }
    ) {
        if (dayPayments.isEmpty()) {
            Text("Tap any cell to add Payments", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        } else {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                dayPayments.forEach { p ->
                    Surface(
                        onClick = { onPaymentClick(p) },
                        shape = RoundedCornerShape(8.dp),
                        color = if (p.completed) Color(0xFFF5F5F5) else Color(0xFFE8F5E9),
                        border = if (p.completed) null else BorderStroke(1.dp, Color(0xFFC8E6C9))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "₹${p.amount}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (p.completed) Color.Gray else Color.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineDayCalls(calls: List<CallItem>, modifier: Modifier = Modifier, onDelete: (CallItem) -> Unit = {}, scrollToTimeMillis: Long? = null, onItemClick: (CallItem) -> Unit = {}) {
    val minuteHeight = 0.6.dp
    val dayHeight: Dp = minuteHeight * (24 * 60)

    Row(modifier = modifier.fillMaxWidth().padding(8.dp)) {
        Column(modifier = Modifier.width(60.dp)) {
            for (hour in 0..23) {
                Box(modifier = Modifier.height(minuteHeight * 60)) {
                    Text(text = String.format("%02d:00", hour), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        LaunchedEffect(scrollToTimeMillis) {
            val target = scrollToTimeMillis
            if (target != null && calls.isNotEmpty()) {
                if (isSameDay(target, calls.first().timeMillis) || calls.any { isSameDay(it.timeMillis, target) }) {
                    val startOfDay = Calendar.getInstance().apply { timeInMillis = target; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    val minutesFromStart = ((target - startOfDay) / 60000).toInt().coerceAtLeast(0)
                    val scrollDp = minuteHeight * minutesFromStart
                    val px = with(density) { scrollDp.toPx().toInt() }
                    scrollState.animateScrollTo(px)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(dayHeight).verticalScroll(scrollState).padding(start = 8.dp)) {
            for (hour in 0..24) {
                val top = minuteHeight * (hour * 60)
                Divider(modifier = Modifier.offset(y = top).fillMaxWidth(), thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            }

            // Separate active and completed calls. Active items render at their time positions; completed items stack at bottom.
            val activeCalls = calls.filter { !it.completed }
            val completedCalls = calls.filter { it.completed }
            val itemHeightDp = minuteHeight * 30

            activeCalls.forEach { call ->
                val startOfDay = Calendar.getInstance().apply { timeInMillis = call.timeMillis; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                val minutesFromStart = ((call.timeMillis - startOfDay) / 60000).toInt().coerceAtLeast(0)
                val topDp = minuteHeight * minutesFromStart

                Box(modifier = Modifier.offset(y = topDp).padding(end = 8.dp).fillMaxWidth()) {
                    Card(modifier = Modifier.height(itemHeightDp).fillMaxWidth(0.98f).clickable { onItemClick(call) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFBBDEFB))) {
                        Row(modifier = Modifier.padding(8.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(call.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(call.phone, style = MaterialTheme.typography.bodySmall)
                                Text(Date(call.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDelete(call) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                        }
                    }
                }
            }

            if (completedCalls.isNotEmpty()) {
                // Stack completed items at the bottom of the day view
                val spacingDp = 6.dp
                val totalHeightDp = itemHeightDp * completedCalls.size + spacingDp * (completedCalls.size - 1)
                val bottomStartDp = dayHeight - totalHeightDp - 8.dp

                completedCalls.forEachIndexed { idx, call ->
                    val yOffset = bottomStartDp + (itemHeightDp + spacingDp) * idx
                    Box(modifier = Modifier.offset(y = yOffset).padding(end = 8.dp).fillMaxWidth()) {
                        Card(modifier = Modifier.height(itemHeightDp).fillMaxWidth(0.98f).clickable { onItemClick(call) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFBBDEFB))) {
                            Row(modifier = Modifier.padding(8.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(call.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(call.phone, style = MaterialTheme.typography.bodySmall)
                                    Text(Date(call.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                                IconButton(onClick = { onDelete(call) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            }


        }
    }
}

@Composable
fun TimelineDayPayments(payments: List<PaymentItem>, modifier: Modifier = Modifier, onDelete: (PaymentItem) -> Unit = {}, scrollToTimeMillis: Long? = null, onItemClick: (PaymentItem) -> Unit = {}) {
    val minuteHeight = 0.6.dp
    val dayHeight: Dp = minuteHeight * (24 * 60)

    Row(modifier = modifier.fillMaxWidth().padding(8.dp)) {
        Column(modifier = Modifier.width(60.dp)) {
            for (hour in 0..23) {
                Box(modifier = Modifier.height(minuteHeight * 60)) {
                    Text(text = String.format("%02d:00", hour), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val scrollState = rememberScrollState()
        val density = LocalDensity.current
        LaunchedEffect(scrollToTimeMillis) {
            val target = scrollToTimeMillis
            if (target != null && payments.isNotEmpty()) {
                if (isSameDay(target, payments.first().timeMillis) || payments.any { isSameDay(it.timeMillis, target) }) {
                    val startOfDay = Calendar.getInstance().apply { timeInMillis = target; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                    val minutesFromStart = ((target - startOfDay) / 60000).toInt().coerceAtLeast(0)
                    val scrollDp = minuteHeight * minutesFromStart
                    val px = with(density) { scrollDp.toPx().toInt() }
                    scrollState.animateScrollTo(px)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(dayHeight).verticalScroll(scrollState).padding(start = 8.dp)) {
            for (hour in 0..24) {
                val top = minuteHeight * (hour * 60)
                Divider(modifier = Modifier.offset(y = top).fillMaxWidth(), thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            }

            // Separate active and completed payments. Active items render at their time positions; completed items stack at bottom.
            val activePayments = payments.filter { !it.completed }
            val completedPayments = payments.filter { it.completed }
            val itemHeightDp = minuteHeight * 30

            activePayments.forEach { p ->
                val startOfDay = Calendar.getInstance().apply { timeInMillis = p.timeMillis; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
                val minutesFromStart = ((p.timeMillis - startOfDay) / 60000).toInt().coerceAtLeast(0)
                val topDp = minuteHeight * minutesFromStart

                Box(modifier = Modifier.offset(y = topDp).padding(end = 8.dp).fillMaxWidth()) {
                    Card(modifier = Modifier.height(itemHeightDp).fillMaxWidth(0.98f).clickable { onItemClick(p) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFC8E6C9))) {
                        Row(modifier = Modifier.padding(8.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("₹${p.amount}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (p.recurring) "Recurring" else "Single", style = MaterialTheme.typography.bodySmall)
                                Text(Date(p.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDelete(p) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                        }
                    }
                }
            }

            if (completedPayments.isNotEmpty()) {
                val spacingDp = 6.dp
                val totalHeightDp = itemHeightDp * completedPayments.size + spacingDp * (completedPayments.size - 1)
                val bottomStartDp = dayHeight - totalHeightDp - 8.dp

                completedPayments.forEachIndexed { idx, p ->
                    val yOffset = bottomStartDp + (itemHeightDp + spacingDp) * idx
                    Box(modifier = Modifier.offset(y = yOffset).padding(end = 8.dp).fillMaxWidth()) {
                        Card(modifier = Modifier.height(itemHeightDp).fillMaxWidth(0.98f).clickable { onItemClick(p) }, shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFC8E6C9))) {
                            Row(modifier = Modifier.padding(8.dp).fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("₹${p.amount}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(if (p.recurring) "Recurring" else "Single", style = MaterialTheme.typography.bodySmall)
                                    Text(Date(p.timeMillis).toString(), style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Default.Check, contentDescription = "Completed", tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                                IconButton(onClick = { onDelete(p) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            }
        }


    }
}

@Composable
fun ReminderSelector(selectedMinutes: Int, onMinutesSelected: (Int) -> Unit) {
    val options = listOf(
        "At time" to 0,
        "5 min before" to 5,
        "10 min before" to 10,
        "30 min before" to 30,
        "1 hour before" to 60
    )
    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (label, mins) ->
            val isSelected = selectedMinutes == mins
            Surface(
                onClick = { onMinutesSelected(mins) },
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) Color(0xFF2196F3) else Color(0xFFF0F0F0),
                border = if (isSelected) null else BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.5f))
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = if (isSelected) Color.White else Color.Black,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddCallDialog(
    leads: List<Lead>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Int, String?) -> Unit,
    initialDate: Long,
    initialCall: CallItem? = null,
    phoneContacts: List<PhoneContact> = emptyList(),
    onRefreshContacts: () -> Unit = {},
    autoStartRecording: Boolean = false
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initialCall?.name ?: "") }
    var phone by remember { mutableStateOf(initialCall?.phone ?: "") }
    var notes by remember { mutableStateOf(initialCall?.notes ?: "") }
    var callType by remember { mutableStateOf(initialCall?.type ?: "Manual") }
    var dateMillis by remember { mutableStateOf(initialCall?.timeMillis ?: initialDate) }
    var reminderMinutesBefore by remember { mutableStateOf(initialCall?.reminderMinutesBefore ?: 0) }
    var showContactPicker by remember { mutableStateOf(false) }
    var showCountryPicker by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf(countryList.find { it.code == "+91" } ?: countryList[0]) }
    val scrollState = rememberScrollState()

    // Audio State
    var audioPath by remember { mutableStateOf(initialCall?.audioPath) }
    var isRecording by remember { mutableStateOf(false) }
    val recorder = remember { AudioRecorder(ctx) }
    val player = remember { AudioPlayer(ctx) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopRecording()
            player.stop()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val path = recorder.startRecording()
            if (path != null) {
                audioPath = path
                isRecording = true
            }
        }
    }

    LaunchedEffect(autoStartRecording) {
        if (autoStartRecording && !isRecording) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val path = recorder.startRecording()
                if (path != null) {
                    audioPath = path
                    isRecording = true
                }
            } else {
                permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    if (showContactPicker) {
        ContactPickerDialog(
            leads = leads,
            phoneContacts = phoneContacts,
            onRefreshContacts = onRefreshContacts,
            onDismiss = { showContactPicker = false },
            onContactSelected = { n, p ->
                name = n
                phone = p
                showContactPicker = false
            }
        )
    }

    if (showCountryPicker) {
        CountryPickerDialog(
            onDismiss = { showCountryPicker = false },
            onCountrySelected = {
                selectedCountry = it
                showCountryPicker = false
            }
        )
    }

    fun withTime(baseMillis: Long, hour: Int, minute: Int): Long {
        val c = Calendar.getInstance().apply { timeInMillis = baseMillis }
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .padding(16.dp)
        ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Add Call Reminder", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(scrollState)
                            .padding(16.dp)
                    ) {
                        // Mobile Number
                        Text("Mobile Number *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            placeholder = { Text("Enter / Copy & paste client mobile number", color = Color.Gray, fontSize = 14.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            leadingIcon = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically, 
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .clickable { showCountryPicker = true }
                                ) {
                                    Text(selectedCountry.flag, fontSize = 20.sp)
                                    Spacer(Modifier.width(4.dp))
                                    Text(selectedCountry.code, style = MaterialTheme.typography.bodyMedium)
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Box(modifier = Modifier.width(1.dp).height(24.dp).background(Color.LightGray))
                                }
                            },
                            trailingIcon = {
                                IconButton(onClick = { showContactPicker = true }) {
                                    Icon(Icons.Default.People, contentDescription = "Contacts", tint = Color(0xFF78909C))
                                }
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Selected country code (${selectedCountry.code}) will be added if not entered manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        Spacer(Modifier.height(24.dp))

                        // Name
                        Text("Name *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = { Text("Enter your customer / lead name", color = Color.Gray, fontSize = 14.sp) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Spacer(Modifier.height(24.dp))

                        // Lead Source
                        Text("Lead Source (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        var expandedSource by remember { mutableStateOf(false) }
                        Box {
                            OutlinedTextField(
                                value = callType,
                                onValueChange = {},
                                readOnly = true,
                                trailingIcon = {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.clickable { expandedSource = true })
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = if (callType == "Manual") Color.Gray else Color.Black)
                            )
                            DropdownMenu(expanded = expandedSource, onDismissRequest = { expandedSource = false }) {
                                listOf("Manual", "Calls", "Imported", "Campaign").forEach { src ->
                                    DropdownMenuItem(text = { Text(src) }, onClick = { callType = src; expandedSource = false })
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Notes
                        Text("Notes *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        
                        if (isRecording) {
                            // Recording UI (Waveform + Stop Button)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(100.dp)) {
                                AudioWaveform(isRecording = true, modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 16.dp))
                                
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(Color(0xFF2196F3), CircleShape)
                                        .clickable { 
                                            recorder.stopRecording()
                                            isRecording = false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Stop, contentDescription = "Stop", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        } else if (audioPath != null) {
                             // Audio Recorded UI
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(100.dp)) {
                                Surface(
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFE3F2FD),
                                    border = BorderStroke(1.dp, Color(0xFF2196F3))
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically, 
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(16.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color(0xFF2196F3))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Audio Note", style = MaterialTheme.typography.titleMedium, color = Color(0xFF2196F3), fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(8.dp))
                                            if (isPlaying) {
                                                Text("Playing...", style = MaterialTheme.typography.bodySmall, color = Color(0xFF2196F3))
                                            }
                                        }
                                        
                                        Row {
                                             IconButton(onClick = { 
                                                 if (isPlaying) {
                                                     player.stop()
                                                     isPlaying = false
                                                 } else {
                                                     isPlaying = true
                                                     player.play(audioPath!!) { isPlaying = false }
                                                 }
                                             }) {
                                                 Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Play", tint = Color(0xFF2196F3))
                                             }
                                             IconButton(onClick = { 
                                                 player.stop()
                                                 isPlaying = false
                                                 audioPath = null 
                                             }) {
                                                 Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color.Red)
                                             }
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    placeholder = { Text("(Eg.) Interested in our product, budget ₹5,000", color = Color.Gray, fontSize = 14.sp) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(100.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = {
                                        Icon(Icons.Default.List, contentDescription = null, tint = Color.Gray)
                                    }
                                )
                                Spacer(Modifier.width(16.dp))
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .background(Color(0xFFF48FB1).copy(alpha = 0.8f), CircleShape)
                                        .pointerInput(ctx) {
                                            detectTapGestures(
                                                onTap = {
                                                    if (!isRecording) {
                                                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                            val path = recorder.startRecording()
                                                            if (path != null) {
                                                                audioPath = path
                                                                isRecording = true
                                                            }
                                                        } else {
                                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                        }
                                                    }
                                                },
                                                onLongPress = {
                                                    if (!isRecording) {
                                                        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                            val path = recorder.startRecording()
                                                            if (path != null) {
                                                                audioPath = path
                                                                isRecording = true
                                                            }
                                                        } else {
                                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                                        }
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        }

                        Spacer(Modifier.height(32.dp))

                        // Remind section header
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Remind me on", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        
                        Spacer(Modifier.height(24.dp))

                        // Date Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Date *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showDateTimePicker(ctx, dateMillis) { dateMillis = it } }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Calender", color = Color(0xFF78909C))
                                }
                            }
                        }
                        
                        // Date chips grid
                        val daysToShow = 8
                        val baseCal = remember { Calendar.getInstance().apply { timeInMillis = initialDate } }
                        
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val chunkedDays = (0 until daysToShow).chunked(2)
                            chunkedDays.forEach { rowIndices ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowIndices.forEach { offset ->
                                        val c = Calendar.getInstance().apply { 
                                            timeInMillis = baseCal.timeInMillis
                                            add(Calendar.DAY_OF_YEAR, offset) 
                                        }
                                        val dayMillis = c.timeInMillis
                                        val isSelected = isSameDay(dayMillis, dateMillis)
                                        
                                        val realToday = Calendar.getInstance()
                                        val realTomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                                        val isToday = isSameDay(dayMillis, realToday.timeInMillis)
                                        val isTomorrow = isSameDay(dayMillis, realTomorrow.timeInMillis)
                                        
                                        Surface(
                                            onClick = { 
                                                val oldCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                                                val newCal = Calendar.getInstance().apply { timeInMillis = dayMillis }
                                                newCal.set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                                                newCal.set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                                                newCal.set(Calendar.SECOND, 0)
                                                dateMillis = newCal.timeInMillis
                                            },
                                            modifier = Modifier.weight(1f).height(56.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (isSelected) Color.Transparent else Color.LightGray.copy(alpha = 0.5f)
                                            ),
                                            color = if (isSelected) Color(0xFF2196F3) else Color.White
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = java.text.SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(dayMillis)),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isSelected) Color.White else Color.Black,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (isToday) {
                                                    Surface(color = if (isSelected) Color.White.copy(alpha = 0.2f) else Color(0xFF4CAF50).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp)) {
                                                        Text("Today", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = if (isSelected) Color.White else Color(0xFF4CAF50), fontSize = 10.sp)
                                                    }
                                                } else if (isTomorrow) {
                                                    Surface(color = if (isSelected) Color.White.copy(alpha = 0.2f) else Color(0xFF009688).copy(alpha = 0.1f), shape = RoundedCornerShape(4.dp)) {
                                                        Text("Tomorrow", modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = if (isSelected) Color.White else Color(0xFF009688), fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (rowIndices.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Time Section
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Time *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { 
                                TimePickerDialog(ctx, { _, h, m ->
                                    dateMillis = withTime(dateMillis, h, m)
                                }, Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.HOUR_OF_DAY), 
                                   Calendar.getInstance().apply { timeInMillis = dateMillis }.get(Calendar.MINUTE), false).show()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Custom time", color = Color(0xFF78909C))
                                }
                            }
                        }

                        val timeOptions = listOf("09:45 PM", "10:00 PM", "10:15 PM", "10:30 PM", "10:45 PM", "11:00 PM", "11:15 PM", "11:30 PM")
                        val currentCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                        val currentFormatted = java.text.SimpleDateFormat("hh:mm aa", Locale.US).format(currentCal.time)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            timeOptions.chunked(2).forEach { rowTimes ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    rowTimes.forEach { timeStr ->
                                        val isTimeSelected = currentFormatted == timeStr
                                        Surface(
                                            onClick = { 
                                                val cal = Calendar.getInstance()
                                                val parsed = java.text.SimpleDateFormat("hh:mm aa", Locale.US).parse(timeStr)
                                                if (parsed != null) {
                                                    cal.time = parsed
                                                    dateMillis = withTime(dateMillis, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isTimeSelected) Color(0xFF2196F3) else Color.LightGray.copy(alpha = 0.5f)),
                                            color = if (isTimeSelected) Color(0xFF2196F3) else Color.White
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(Icons.Default.Cloud, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (isTimeSelected) Color.White else Color(0xFF7986CB))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    timeStr, 
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = if (isTimeSelected) Color.White else Color.Black,
                                                    fontWeight = if (isTimeSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }
                                    if (rowTimes.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        // Reminder Mode Section
                        Spacer(Modifier.height(24.dp))
                        Text("Reminder Mode *", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        ReminderSelector(
                            selectedMinutes = reminderMinutesBefore,
                            onMinutesSelected = { reminderMinutesBefore = it }
                        )
                    }

                    // Save Button
                    Box(modifier = Modifier.padding(16.dp)) {
                        Button(
                            onClick = {
                                if (name.isNotBlank() && phone.isNotBlank()) {
                                    val finalPhone = if (phone.startsWith("+")) phone else "${selectedCountry.code}$phone"
                                    onSave(name, finalPhone, notes, callType, dateMillis, reminderMinutesBefore, audioPath)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Reminder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPaymentDialog(
    onDismiss: () -> Unit,
    onSave: (Double, String, Boolean, String, Long, Int) -> Unit,
    initialDate: Long,
    initialPayment: PaymentItem? = null,
    leads: List<Lead> = emptyList(),
    phoneContacts: List<PhoneContact> = emptyList(),
    onRefreshContacts: () -> Unit = {}
) {
    val ctx = LocalContext.current
    var amountText by remember { mutableStateOf(initialPayment?.amount?.toString() ?: "") }
    var notes by remember { mutableStateOf(initialPayment?.notes ?: "") }
    var recurring by remember { mutableStateOf(initialPayment?.recurring ?: false) }
    var transactionType by remember { mutableStateOf(initialPayment?.category ?: "Income") } // Income or Expense
    var dateMillis by remember { mutableStateOf(initialPayment?.timeMillis ?: initialDate) }
    var reminderMinutesBefore by remember { mutableStateOf(initialPayment?.reminderMinutesBefore ?: 0) }
    var selectedLeadName by remember { mutableStateOf("") }
    var showContactPicker by remember { mutableStateOf(false) }

    if (showContactPicker) {
        ContactPickerDialog(
            leads = leads,
            phoneContacts = phoneContacts,
            onRefreshContacts = onRefreshContacts,
            onDismiss = { showContactPicker = false },
            onContactSelected = { name, _ -> 
                selectedLeadName = name
                showContactPicker = false
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Add Payment", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))

                LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 20.dp)) {
                    item {
                        Spacer(Modifier.height(24.dp))

                        // Link to client
                        Text("Link this payment to a client (if needed)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Text("Note: This is optional", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        Spacer(Modifier.height(16.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .border(1.dp, Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .clickable { showContactPicker = true }
                                .padding(12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(56.dp).background(Color(0xFFE0E0E0), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(32.dp))
                                }
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text(if(selectedLeadName.isEmpty()) "Tap to select client" else selectedLeadName, fontWeight = FontWeight.Bold)
                                    Text("(Optional)", color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Notes
                        Text("Notes *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Box(contentAlignment = Alignment.CenterEnd) {
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                placeholder = { Text("What's the reminder about?", color = Color.Gray) },
                                modifier = Modifier.fillMaxWidth().height(100.dp),
                                shape = RoundedCornerShape(8.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .padding(end = 12.dp)
                                    .size(64.dp)
                                    .background(Color(0xFFF06292), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.MicOff, contentDescription = "Voice", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            Icon(Icons.Default.ListAlt, contentDescription = null, tint = Color(0xFF607D8B), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Note Templates", style = MaterialTheme.typography.bodySmall, color = Color.Black)
                        }

                        Spacer(Modifier.height(24.dp))

                        // Payment Type
                        Text("Payment Type *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        
                        // Option One Time
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { recurring = false }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = !recurring, onClick = { recurring = false })
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("One Time", fontWeight = FontWeight.Bold)
                                Text("Single one-time payment", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            Icon(Icons.Default.CreditCard, contentDescription = null, tint = Color.Gray)
                        }

                        // Option Recurring
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { recurring = true }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = recurring, onClick = { recurring = true })
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Recurring", fontWeight = FontWeight.Bold)
                                Text("Repeating payments on a schedule", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            }
                            Icon(Icons.Default.Sync, contentDescription = null, tint = Color.Gray)
                        }

                        Spacer(Modifier.height(24.dp))

                        // Total Amount
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Total Amount *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Icon(Icons.Default.HelpOutline, contentDescription = null, tint = Color(0xFF2196F3), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("What's this?", style = MaterialTheme.typography.bodySmall, color = Color(0xFF2196F3))
                        }
                        
                        Spacer(Modifier.height(16.dp))

                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            placeholder = { Text("0.00", color = Color.Gray) },
                            modifier = Modifier.fillMaxWidth(),
                            prefix = { Text("₹ ") },
                            shape = RoundedCornerShape(8.dp),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Surface(
                                onClick = { transactionType = "Income" },
                                modifier = Modifier.weight(1f).height(50.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if(transactionType == "Income") Color(0xFFE0F2F1) else Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if(transactionType == "Income") Color(0xFF009688) else Color.LightGray.copy(alpha = 0.5f))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Payments, contentDescription = null, tint = Color(0xFF009688))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Income", color = Color.Black, fontWeight = FontWeight.Medium)
                                }
                            }
                            Surface(
                                onClick = { transactionType = "Expense" },
                                modifier = Modifier.weight(1f).height(50.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if(transactionType == "Expense") Color(0xFFFFEBEE) else Color.White,
                                border = androidx.compose.foundation.BorderStroke(1.dp, if(transactionType == "Expense") Color(0xFFE91E63) else Color.LightGray.copy(alpha = 0.5f))
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                    Icon(Icons.Default.Wallet, contentDescription = null, tint = Color(0xFFE91E63))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Expense", color = Color.Black, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Spacer(Modifier.height(32.dp))

                        // Reminder Details
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Reminder details", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }

                        Spacer(Modifier.height(24.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Date *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { showDateTimePicker(ctx, dateMillis) { dateMillis = it } }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open Calender", color = Color(0xFF607D8B))
                                }
                            }
                        }

                        // Date chips
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                            val daysToShow = 14
                             // Use initialDate as base, wrapped in remember to keep it fixed
                            val baseCal = Calendar.getInstance().apply { timeInMillis = initialDate }
                            
                            items(daysToShow) { offset ->
                                val c = Calendar.getInstance().apply { 
                                    timeInMillis = baseCal.timeInMillis
                                    add(Calendar.DAY_OF_YEAR, offset) 
                                }
                                val dayMillis = c.timeInMillis
                                val isSelected = isSameDay(dayMillis, dateMillis)
                                
                                val realToday = Calendar.getInstance()
                                val isToday = isSameDay(dayMillis, realToday.timeInMillis)
                                
                                Surface(
                                    onClick = { 
                                        val currentCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                                        val newCal = Calendar.getInstance().apply { 
                                            timeInMillis = dayMillis
                                            set(Calendar.HOUR_OF_DAY, currentCal.get(Calendar.HOUR_OF_DAY))
                                            set(Calendar.MINUTE, currentCal.get(Calendar.MINUTE))
                                             // Reset seconds to 0 to be clean
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }
                                        dateMillis = newCal.timeInMillis
                                    },
                                    modifier = Modifier.height(44.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    color = if(isSelected) Color(0xFF2196F3) else Color.White,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, if(isSelected) Color(0xFF2196F3) else Color.LightGray.copy(alpha = 0.5f))
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp)) {
                                        Text(
                                            java.text.SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(dayMillis)),
                                            color = if(isSelected) Color.White else Color.Black,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        if (isToday) {
                                            Spacer(Modifier.width(6.dp))
                                            Box(modifier = Modifier.background(if(isSelected) Color(0xFF4CAF50) else Color(0xFFE0E0E0), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 2.dp)) {
                                                Text("Today", color = if(isSelected) Color.White else Color.Gray, fontSize = 10.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Time *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                            val timeCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                            TextButton(onClick = { 
                                TimePickerDialog(ctx, { _, h, m ->
                                    val newCal = Calendar.getInstance().apply {
                                        timeInMillis = dateMillis
                                        set(Calendar.HOUR_OF_DAY, h)
                                        set(Calendar.MINUTE, m)
                                        set(Calendar.SECOND, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    dateMillis = newCal.timeInMillis
                                }, timeCal.get(Calendar.HOUR_OF_DAY), timeCal.get(Calendar.MINUTE), false).show()
                            }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Custom time", color = Color(0xFF607D8B))
                                }
                            }
                        }

                        // Time chips grid
                        val timeOptions = listOf("08:00 AM", "09:00 AM", "10:00 AM", "11:00 AM", "12:00 PM", "01:00 PM", "02:00 PM", "03:00 PM", "04:00 PM", "05:00 PM", "06:00 PM")
                        
                        val currentCal = Calendar.getInstance().apply { timeInMillis = dateMillis }
                        val currentFormatted = java.text.SimpleDateFormat("hh:mm aa", Locale.US).format(currentCal.time)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            timeOptions.chunked(2).forEach { row ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    row.forEach { t ->
                                        val isTimeSelected = currentFormatted == t
                                        Surface(
                                            onClick = {
                                                val cal = Calendar.getInstance()
                                                val parsed = java.text.SimpleDateFormat("hh:mm aa", Locale.US).parse(t)
                                                if (parsed != null) {
                                                    cal.time = parsed
                                                    
                                                    val newDateWithTime = Calendar.getInstance().apply {
                                                        timeInMillis = dateMillis
                                                        set(Calendar.HOUR_OF_DAY, cal.get(Calendar.HOUR_OF_DAY))
                                                        set(Calendar.MINUTE, cal.get(Calendar.MINUTE))
                                                        set(Calendar.SECOND, 0)
                                                        set(Calendar.MILLISECOND, 0)
                                                    }
                                                    dateMillis = newDateWithTime.timeInMillis
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isTimeSelected) Color(0xFF2196F3) else Color.White,
                                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isTimeSelected) Color(0xFF2196F3) else Color.LightGray.copy(alpha = 0.5f))
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                                Icon(Icons.Default.Schedule, contentDescription = null, tint = if (isTimeSelected) Color.White else Color(0xFF90A4AE), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(t, style = MaterialTheme.typography.bodyMedium, color = if (isTimeSelected) Color.White else Color.Black)
                                            }
                                        }
                                    }
                                    if (row.size < 2) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        Spacer(Modifier.height(24.dp))
                        Text("Reminder Mode *", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        ReminderSelector(
                            selectedMinutes = reminderMinutesBefore,
                            onMinutesSelected = { reminderMinutesBefore = it }
                        )

                        Spacer(Modifier.height(40.dp))
                    }
                }

                // Add Payment Button
                Box(modifier = Modifier.padding(16.dp).background(Color.White)) {
                    Button(
                        onClick = {
                            val amt = amountText.toDoubleOrNull() ?: 0.0
                            if (amt > 0.0) onSave(amt, notes, recurring, transactionType, dateMillis, reminderMinutesBefore)
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AddCircle, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add Payment", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadsContent(
    leads: List<Lead>,
    searchQuery: String,
    sourceFilter: String,
    onSourceFilterChange: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onLeadClick: (Lead) -> Unit
) {
    val filteredLeads = leads.filter { lead ->
        val matchesSearch = lead.name.contains(searchQuery, ignoreCase = true) || 
                          lead.phone.contains(searchQuery, ignoreCase = true)
        val matchesSource = sourceFilter == "All" || lead.source == sourceFilter
        matchesSearch && matchesSource
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        ) {
            var expanded by remember { mutableStateOf(false) }
            Box {
                Surface(
                    onClick = { expanded = true },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(sourceFilter, style = MaterialTheme.typography.bodyMedium)
                        Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                    }
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    listOf("All", "Calls", "Manual", "Imported").forEach { opt ->
                        DropdownMenuItem(
                            text = { Text(opt) },
                            onClick = { onSourceFilterChange(opt); expanded = false }
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search by lead name / mobile", style = MaterialTheme.typography.bodyMedium) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                singleLine = true
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(filteredLeads) { lead ->
                LeadItemRow(lead = lead, onClick = { onLeadClick(lead) })
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f), modifier = Modifier.padding(start = 72.dp))
            }
        }
    }
}

@Composable
fun LeadItemRow(lead: Lead, onClick: () -> Unit) {
    val ctx = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(Color.LightGray.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.People,
                contentDescription = null,
                tint = Color.Gray,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = lead.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (lead.notes.isNotBlank()) lead.notes else lead.phone,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(onClick = {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${lead.phone}"))
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ctx.startActivity(intent)
        }) {
            Icon(
                Icons.Default.Call,
                contentDescription = "Call",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerDialog(
    leads: List<Lead>,
    phoneContacts: List<PhoneContact>,
    onRefreshContacts: () -> Unit,
    onDismiss: () -> Unit,
    onContactSelected: (String, String) -> Unit
) {
    val ctx = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 for Contacts, 1 for Existing Leads
    // use passed phoneContacts directly
    var hasPermission by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            onRefreshContacts()
        }
    }

    LaunchedEffect(Unit) {
        // Just check/request permission. If already granted, vm should have loaded contacts.
        // If not granted, we request.
        permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    // Determine loading state: if permission is granted but list is empty, maybe it's loading?
    // Or we simply trust the VM. For better UX, we can assume if empty and permission granted, we might be loading or just have 0 contacts.
    // But since VM loads on init, it should be fast.
    
    // We can use a derived state or just use the updated list.
    // If the list is empty and we have permission, we might want to trigger a refresh just in case.
    LaunchedEffect(hasPermission) {
        if (hasPermission && phoneContacts.isEmpty()) {
            onRefreshContacts()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                    Text("Select the client / lead", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }

                // Tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = Color(0xFF2196F3),
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = Color(0xFF2196F3)
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.Contacts, contentDescription = null, tint = if(selectedTab == 0) Color(0xFF2196F3) else Color.Gray) },
                        text = { Text("Contacts", color = if(selectedTab == 0) Color(0xFF2196F3) else Color.Gray) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.Default.People, contentDescription = null, tint = if(selectedTab == 1) Color(0xFF2196F3) else Color.Gray) },
                        text = { Text("Existing Leads", color = if(selectedTab == 1) Color(0xFF2196F3) else Color.Gray) }
                    )
                }

                // Search
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Type the name or mobile number", style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF5F5F5),
                        unfocusedContainerColor = Color(0xFFF5F5F5),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )

                Text(
                    "Note: Tap the mobile number to select",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.DarkGray
                )

                Spacer(Modifier.height(8.dp))

                val filteredContacts = phoneContacts.filter {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.phoneNumbers.any { num -> num.contains(searchQuery) }
                }
                val filteredLeads = leads.filter {
                    it.name.contains(searchQuery, ignoreCase = true) ||
                    it.phone.contains(searchQuery)
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF2196F3))
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                    if (selectedTab == 0) {
                        items(filteredContacts) { item ->
                            ContactItemRow(name = item.name, numbers = item.phoneNumbers, onSelect = onContactSelected)
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.LightGray.copy(alpha = 0.3f))
                        }
                    } else {
                        items(filteredLeads) { item ->
                            ContactItemRow(name = item.name, numbers = listOf(item.phone), onSelect = onContactSelected)
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.LightGray.copy(alpha = 0.3f))
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
fun ContactItemRow(name: String, numbers: List<String>, onSelect: (String, String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier.size(44.dp).background(Color(0xFF1E88E5), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                name.take(2).uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }

        Spacer(Modifier.width(16.dp))

        Column {
            Text(name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                numbers.forEach { num ->
                    Surface(
                        onClick = { onSelect(name, num) },
                        color = Color(0xFFF0F0F0),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text(num, style = MaterialTheme.typography.bodyMedium, color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountryPickerDialog(
    onDismiss: () -> Unit,
    onCountrySelected: (Country) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filteredCountries = countryList.filter { 
        it.name.contains(searchQuery, ignoreCase = true) || it.code.contains(searchQuery)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                    Text("Select Country", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }

                // Search
                TextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search country or code", style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF5F5F5),
                        unfocusedContainerColor = Color(0xFFF5F5F5),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    singleLine = true
                )

                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))

                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filteredCountries) { country ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onCountrySelected(country) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(country.flag, fontSize = 24.sp)
                            Spacer(Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(country.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(country.code, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = Color.LightGray.copy(alpha = 0.2f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeadDetailsDialog(
    lead: Lead,
    calls: List<CallItem>,
    tasks: List<Task>,
    payments: List<PaymentItem>,
    onDismiss: () -> Unit,
    onEditNotes: (Lead) -> Unit,
    onAddReminder: (Lead) -> Unit,
    onCallPerformed: (Lead) -> Unit,
    onMessagePerformed: (Lead) -> Unit,
    onAddPayment: (Lead) -> Unit,
    onAddTask: (Lead) -> Unit
) {
    fun normalize(phone: String) = phone.filter { it.isDigit() }.takeLast(10)
    val leadNorm = normalize(lead.phone)

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditNotes by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf(lead.notes) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showAddNote by remember { mutableStateOf(false) }
    var showAddRecord by remember { mutableStateOf(false) }
    var showAddAudio by remember { mutableStateOf(false) }
    var showAddDocument by remember { mutableStateOf(false) }
    var showAddLocation by remember { mutableStateOf(false) }
    var showImageOptions by remember { mutableStateOf(false) }
    var pendingAudioUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImageUri by remember { mutableStateOf<Uri?>(null) }
    
    val sheetState = rememberModalBottomSheetState()
    
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { 
            pendingImageUri = it
        }
    }
    
    val audioPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            pendingAudioUri = it
        }
    }
    
    val tabs = listOf("Details", "Projects", "Payments", "Reminders", "Timeline")
    val clipboardManager = LocalClipboardManager.current
    val ctx = LocalContext.current
    val scrollState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val relevantPayments = payments.filter { 
        it.notes.contains(lead.name, ignoreCase = true) || normalize(it.notes).contains(leadNorm) 
    }
    val relevantTasks = tasks.filter { 
        it.description.contains(lead.name, ignoreCase = true) || normalize(it.description).contains(leadNorm) || 
        it.title.contains(lead.name, ignoreCase = true) 
    }
    val leadCalls = calls.filter { normalize(it.phone) == leadNorm }

    if (showEditNotes) {
        AlertDialog(
            onDismissRequest = { showEditNotes = false },
            title = { Text("Edit Notes") },
            text = {
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    placeholder = { Text("Enter notes here...") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onEditNotes(lead.copy(notes = noteText))
                    showEditNotes = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNotes = false }) { Text("Cancel") }
            }
        )
    }

    if (showAttachmentSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachmentSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            AttachmentSheetContent(onOptionClick = { type ->
                showAttachmentSheet = false
                when(type) {
                    AttachmentType.NOTE -> showAddNote = true
                    AttachmentType.RECORD -> showAddRecord = true
                    AttachmentType.AUDIO -> showAddAudio = true
                    AttachmentType.IMAGE -> showImageOptions = true
                    AttachmentType.DOCUMENT -> showAddDocument = true
                    AttachmentType.LOCATION -> showAddLocation = true
                }
            })
        }
    }

    if (showAddNote) {
        AddNoteDialog(
            onDismiss = { showAddNote = false },
            onSave = { text ->
                onEditNotes(lead.copy(attachments = (lead.attachments ?: emptyList()) + LeadAttachment(System.currentTimeMillis(), AttachmentType.NOTE, text)))
                showAddNote = false
            }
        )
    }

    if (showAddRecord) {
        AudioNoteDialog(
            onDismiss = { showAddRecord = false },
            onSave = { path ->
                onEditNotes(lead.copy(attachments = (lead.attachments ?: emptyList()) + LeadAttachment(System.currentTimeMillis(), AttachmentType.RECORD, path)))
                showAddRecord = false
            }
        )
    }

    if (showAddAudio) {
        AudioUploadDialog(
            pendingUri = pendingAudioUri,
            onDismiss = { showAddAudio = false; pendingAudioUri = null },
            onPickFile = { audioPickerLauncher.launch("audio/*") },
            onUpdate = { 
                pendingAudioUri?.let { uri ->
                    onEditNotes(lead.copy(attachments = (lead.attachments ?: emptyList()) + LeadAttachment(System.currentTimeMillis(), AttachmentType.AUDIO, uri.toString())))
                }
                showAddAudio = false
                pendingAudioUri = null
            }
        )
    }

    if (showImageOptions) {
        ImagePickerDialog(
            onDismiss = { showImageOptions = false },
            onCamera = { /* Handle Camera */ showImageOptions = false },
            onGallery = { imagePickerLauncher.launch("image/*"); showImageOptions = false }
        )
    }

    if (showAddDocument) {
        DocumentUploadDialog(
            onDismiss = { showAddDocument = false },
            onPickFile = { /* launcher */ },
            onUpdate = { showAddDocument = false }
        )
    }

    if (showAddLocation) {
        LocationSelectionDialog(
            leadName = lead.name,
            onDismiss = { showAddLocation = false },
            onLocationSelected = { lat, lng, details ->
                val content = "Location: $lat, $lng | $details"
                onEditNotes(lead.copy(attachments = (lead.attachments ?: emptyList()) + LeadAttachment(System.currentTimeMillis(), AttachmentType.LOCATION, content)))
                showAddLocation = false
            }
        )
    }

    if (pendingImageUri != null) {
        ImageReviewDialog(
            uri = pendingImageUri!!,
            onDismiss = { pendingImageUri = null },
            onConfirm = {
                onEditNotes(lead.copy(attachments = (lead.attachments ?: emptyList()) + LeadAttachment(System.currentTimeMillis(), AttachmentType.IMAGE, pendingImageUri!!.toString())))
                pendingImageUri = null
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFFF0F2F5)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top Bar
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Swipe down to close", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                            Icon(Icons.Default.KeyboardDoubleArrowDown, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                        }
                        IconButton(onClick = { /* more options */ }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                        }
                    }

                    LazyColumn(
                        state = scrollState,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Background Header Info
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(contentAlignment = Alignment.BottomEnd) {
                                        Box(
                                            modifier = Modifier
                                                .size(100.dp)
                                                .background(Color(0xFFE0E0E0), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.White)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .background(Color(0xFF2196F3), CircleShape)
                                                .padding(6.dp)
                                                .clickable { /* change photo */ },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.AddAPhoto, contentDescription = "Camera", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(12.dp))
                                    Text(lead.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("+91 ${lead.phone}", style = MaterialTheme.typography.bodyLarge, color = Color.Gray)
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copy",
                                            modifier = Modifier.size(16.dp).clickable {
                                                clipboardManager.setText(AnnotatedString(lead.phone))
                                            },
                                            tint = Color.Gray
                                        )
                                    }
                                }

                                // Absolute Positioned Social Icons on the right
                                Column(
                                    modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(40.dp).clickable {
                                            onMessagePerformed(lead)
                                            openWhatsApp(ctx, lead.phone)
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.ChatBubble, contentDescription = "WhatsApp", tint = Color(0xFF25D366), modifier = Modifier.size(38.dp))
                                        Icon(Icons.Default.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                    Box(
                                        modifier = Modifier.size(40.dp).background(Color.White, CircleShape).clickable {
                                            val shareIntent = Intent().apply {
                                                action = Intent.ACTION_SEND
                                                putExtra(Intent.EXTRA_TEXT, "${lead.name}: ${lead.phone}")
                                                type = "text/plain"
                                            }
                                            ctx.startActivity(Intent.createChooser(shareIntent, "Share Lead Info"))
                                        },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share", tint = Color(0xFF607D8B), modifier = Modifier.size(24.dp))
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onCallPerformed(lead)
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${lead.phone}"))
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        ctx.startActivity(intent)
                                    },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF5CB85C))
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Call now")
                                }
                                Button(
                                    onClick = { onAddReminder(lead) },
                                    modifier = Modifier.weight(1f).height(50.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE91E63))
                                ) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Reminder")
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Static Tab UI (Optional, can be used for scrolling to items)
                            ScrollableTabRow(
                                selectedTabIndex = selectedTab,
                                containerColor = Color.White,
                                contentColor = Color(0xFF2196F3),
                                edgePadding = 16.dp,
                                indicator = { tabPositions ->
                                    TabRowDefaults.SecondaryIndicator(
                                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                        color = Color(0xFF2196F3)
                                    )
                                }
                            ) {
                                tabs.forEachIndexed { index, title ->
                                    Tab(
                                        selected = selectedTab == index,
                                        onClick = {
                                            selectedTab = index
                                            scope.launch {
                                                // Item indices: Header is 0, Tabs is 1, Sections start at 2
                                                scrollState.animateScrollToItem(index + 2)
                                            }
                                        },
                                        text = { Text(title, fontSize = 12.sp, color = if(selectedTab == index) Color(0xFF2196F3) else Color.Gray) },
                                        icon = {
                                            val icon = when(index) {
                                                0 -> Icons.Default.Description
                                                1 -> Icons.Default.Folder
                                                2 -> Icons.Default.Payments
                                                3 -> Icons.Default.AccessTime
                                                else -> Icons.Default.Timeline
                                            }
                                            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = if(selectedTab == index) Color(0xFF2196F3) else Color.Gray)
                                        }
                                    )
                                }
                            }
                        }

                        // One by one sections
                        item { DetailsTabContent(lead, onEditClick = { showEditNotes = true }, onAddAttachmentClick = { showAttachmentSheet = true }) }
                        item { ProjectsTabContent() }
                        item { PaymentsTabContent(relevantPayments, onAdd = { onAddPayment(lead) }) }
                        item { RemindersTabContent(relevantTasks, onAdd = { onAddTask(lead) }) }
                        item { TimelineTabContent(lead, leadCalls, relevantPayments, relevantTasks, onAddAttachmentClick = { showAttachmentSheet = true }) }
                    }

                    // Update selected tab index based on scroll position
                    LaunchedEffect(scrollState.firstVisibleItemIndex) {
                        val idx = scrollState.firstVisibleItemIndex
                        if (idx >= 2) {
                            selectedTab = (idx - 2).coerceIn(0, tabs.size - 1)
                        } else {
                            selectedTab = 0
                        }
                    }
                }
            }
    }
}

@Composable
fun DetailsTabContent(lead: Lead, onEditClick: () -> Unit, onAddAttachmentClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        // Notes Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onEditClick) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(lead.notes.ifBlank { "No notes added." }, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Attachments Card
        Card(
            modifier = Modifier.fillMaxWidth().clickable { onAddAttachmentClick() },
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F7FA))
        ) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(48.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color.Gray)
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add Attachments", fontWeight = FontWeight.Bold)
                    Text("Note, Record, Audio, Image, Document, Location", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                }
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = Color.Gray)
            }
        }

        if (lead.attachments?.isNotEmpty() == true) {
            Spacer(Modifier.height(16.dp))
            AttachmentList(lead.attachments ?: emptyList())
        }

        Spacer(Modifier.height(16.dp))

        // Projects Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                        Spacer(Modifier.width(8.dp))
                        Text("Projects", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = { }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF2196F3))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", color = Color(0xFF2196F3))
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(60.dp), tint = Color.LightGray.copy(alpha = 0.5f))
                    Spacer(Modifier.height(16.dp))
                    Text("No products/services assigned", color = Color.Gray)
                }
            }
        }
    }
}

@Composable
fun ProjectsTabContent() {
    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(80.dp), tint = Color.LightGray.copy(alpha = 0.5f))
            Spacer(Modifier.height(16.dp))
            Text("No projects found", color = Color.Gray)
        }
    }
}

@Composable
fun PaymentsTabContent(relevantPayments: List<PaymentItem>, onAdd: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                Spacer(Modifier.width(8.dp))
                Text("Payments (${relevantPayments.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onAdd) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF2196F3))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", color = Color(0xFF2196F3))
                }
            }
        }
        
        if (relevantPayments.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(80.dp), tint = Color.LightGray.copy(alpha = 0.5f))
                    Spacer(Modifier.height(16.dp))
                    Text("No payments found", color = Color.Gray)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                relevantPayments.forEach { p ->
                    PaymentItemRow(item = p, onClick = {})
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.2f))
                }
            }
        }
    }
}

@Composable
fun RemindersTabContent(relevantTasks: List<Task>, onAdd: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                Spacer(Modifier.width(8.dp))
                Text("Reminders", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onAdd) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF2196F3))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", color = Color(0xFF2196F3))
                }
            }
        }
        
        Spacer(Modifier.height(16.dp))

        if (relevantTasks.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Text("No reminders for this lead", color = Color.Gray)
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                relevantTasks.forEach { task ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(60.dp)
                                    .background(Color(0xFF2196F3)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(java.text.SimpleDateFormat("MMM", Locale.getDefault()).format(Date(task.timeMillis)), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    Text(java.text.SimpleDateFormat("d", Locale.getDefault()).format(Date(task.timeMillis)), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                                    Spacer(Modifier.width(8.dp))
                                    Text(task.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.Gray)
                                    Spacer(Modifier.width(8.dp))
                                    Text(java.text.SimpleDateFormat("EEE, hh:mm aa", Locale.getDefault()).format(Date(task.timeMillis)), color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineTabContent(lead: Lead, leadCalls: List<CallItem>, relevantPayments: List<PaymentItem>, relevantTasks: List<Task>, onAddAttachmentClick: () -> Unit = {}) {
    val ctx = LocalContext.current
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(20.dp), tint = Color.Gray)
                Spacer(Modifier.width(8.dp))
                Text("Timeline History", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF2196F3))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh", color = Color(0xFF2196F3))
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AssistChip(
                onClick = { },
                label = { Text("Sort by") },
                trailingIcon = { Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { }) { Icon(Icons.Default.FilterList, contentDescription = "Filter") }
        }

        Spacer(Modifier.height(16.dp))

        Box(modifier = Modifier.fillMaxWidth().height(48.dp).background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp).clickable { onAddAttachmentClick() }, contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF2196F3))
                Spacer(Modifier.width(8.dp))
                Text("Add Attachment", color = Color(0xFF2196F3), fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(16.dp))

        val timelineItems = mutableListOf<Triple<Long, String, Any?>>()
        leadCalls.forEach { timelineItems.add(Triple(it.timeMillis, "Call", it)) }
        relevantPayments.forEach { timelineItems.add(Triple(it.timeMillis, "Payment", it)) }
        relevantTasks.forEach { timelineItems.add(Triple(it.timeMillis, "Task", it)) }
        lead.attachments?.forEach { timelineItems.add(Triple(it.timestamp, "Attachment", it)) }
        timelineItems.add(Triple(0L, "Initial", null))

        Column(modifier = Modifier.fillMaxWidth()) {
            timelineItems.sortedByDescending { it.first }.forEach { item ->
                when(item.second) {
                    "Call" -> {
                        val call = item.third as CallItem
                        val (title, icon) = when(call.type) {
                            "Activity" -> "Operation: ${call.notes}" to Icons.Default.Info
                            "WhatsApp" -> "WhatsApp Message" to Icons.Default.Chat
                            else -> "Call made to ${lead.name}" to Icons.Default.Call
                        }
                        TimelineItemRow(
                            title = title,
                            description = if(call.type == "Manual") "Direct dial performing from profile." else call.notes,
                            time = java.text.SimpleDateFormat("EEE, d MMM • hh:mm aa", Locale.getDefault()).format(Date(call.timeMillis)),
                            icon = icon
                        )
                    }
                    "Payment" -> {
                        val p = item.third as PaymentItem
                        TimelineItemRow(
                            title = "Payment recorded: ₹${p.amount}",
                            description = p.notes,
                            time = java.text.SimpleDateFormat("EEE, d MMM • hh:mm aa", Locale.getDefault()).format(Date(p.timeMillis)),
                            icon = Icons.Default.Payments
                        )
                    }
                    "Task" -> {
                        val t = item.third as Task
                        TimelineItemRow(
                            title = "Task scheduled: ${t.title}",
                            description = t.description,
                            time = java.text.SimpleDateFormat("EEE, d MMM • hh:mm aa", Locale.getDefault()).format(Date(t.timeMillis)),
                            icon = Icons.Default.Notifications
                        )
                    }
                    "Attachment" -> {
                        val att = item.third as LeadAttachment
                        val (title, icon, color) = when(att.type) {
                            AttachmentType.LOCATION -> Triple("Location", Icons.Default.LocationOn, Color(0xFF00897B))
                            AttachmentType.NOTE -> Triple("Note Added", Icons.AutoMirrored.Filled.SpeakerNotes, Color(0xFF2196F3))
                            AttachmentType.IMAGE -> Triple("Image Attached", Icons.Default.Image, Color(0xFF9575CD))
                            AttachmentType.AUDIO -> Triple("Audio Attachment", Icons.Default.MusicNote, Color(0xFFFFA726))
                            AttachmentType.RECORD -> Triple("Call Recording", Icons.Default.Mic, Color(0xFFEF5350))
                            else -> Triple("Attachment", Icons.Default.AttachFile, Color.Gray)
                        }
                        
                        var latLng: LatLng? = null
                        var extraDetails: String? = null
                        if (att.type == AttachmentType.LOCATION) {
                            try {
                                val parts = att.content.split("|")
                                val locPart = parts[0].replace("Location:", "").trim()
                                val coords = locPart.split(",")
                                latLng = LatLng(coords[0].trim().toDouble(), coords[1].trim().toDouble())
                                if (parts.size > 1) extraDetails = parts[1].trim()
                            } catch (e: Exception) { }
                        }

                        TimelineItemRow(
                            title = title,
                            description = if (att.type == AttachmentType.LOCATION) extraDetails else if (att.type == AttachmentType.NOTE) att.content else null,
                            time = java.text.SimpleDateFormat("EEE, d MMM • hh:mm aa", Locale.getDefault()).format(Date(att.timestamp)),
                            icon = icon,
                            iconColor = color,
                            content = when {
                                att.type == AttachmentType.LOCATION && latLng != null -> {
                                    {
                                        Spacer(Modifier.height(8.dp))
                                        Card(
                                            modifier = Modifier.fillMaxWidth().height(160.dp).clickable {
                                                val uri = "geo:${latLng.latitude},${latLng.longitude}?q=${latLng.latitude},${latLng.longitude}(Pinned+Location)"
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
                                                intent.setPackage("com.google.android.apps.maps")
                                                ctx.startActivity(intent)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                                        ) {
                                            GoogleMap(
                                                modifier = Modifier.fillMaxSize(),
                                                cameraPositionState = rememberCameraPositionState {
                                                    position = CameraPosition.fromLatLngZoom(latLng!!, 15f)
                                                },
                                                uiSettings = MapUiSettings(
                                                    zoomControlsEnabled = false,
                                                    scrollGesturesEnabled = true,
                                                    zoomGesturesEnabled = true,
                                                    tiltGesturesEnabled = false,
                                                    rotationGesturesEnabled = false,
                                                    myLocationButtonEnabled = false,
                                                    compassEnabled = false
                                                )
                                            ) {
                                                Marker(state = MarkerState(position = latLng!!))
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text("Tap map to view in full screen", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2196F3))
                                    }
                                }
                                att.type == AttachmentType.AUDIO || att.type == AttachmentType.RECORD -> {
                                    {
                                        Spacer(Modifier.height(8.dp))
                                        TimelineAudioPlayer(att.content)
                                    }
                                }
                                att.type == AttachmentType.IMAGE -> {
                                    {
                                        Spacer(Modifier.height(8.dp))
                                        TimelineImagePreview(att.content)
                                    }
                                }
                                else -> null
                            }
                        )
                    }
                    "Initial" -> {
                        TimelineItemRow(
                            title = "Lead Profile Initialized",
                            description = "Initial notes: ${lead.notes}",
                            time = "Activation",
                            icon = Icons.Default.PersonAdd
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TimelineAudioPlayer(audioPath: String) {
    val ctx = LocalContext.current
    val player = remember { AudioPlayer(ctx) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableStateOf(0f) }
    var duration by remember { mutableStateOf(0) }
    var isInitialized by remember { mutableStateOf(false) }
    var isSeeking by remember { mutableStateOf(false) }
    
    // Update progress while playing (but not while seeking)
    LaunchedEffect(isPlaying, isSeeking) {
        while (isPlaying && !isSeeking) {
            currentPosition = player.getCurrentPosition().toFloat()
            if (duration == 0) {
                duration = player.getDuration()
            }
            kotlinx.coroutines.delay(100) // Update every 100ms
        }
    }
    
    DisposableEffect(audioPath) {
        onDispose { 
            player.stop()
            isPlaying = false
        }
    }
    
    Surface(
        color = Color(0xFFF5F5F5),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = {
                    if (isPlaying) {
                        player.pause()
                        isPlaying = false
                    } else {
                        if (!isInitialized) {
                            player.play(audioPath) { 
                                isPlaying = false
                                currentPosition = 0f
                                isInitialized = false
                            }
                            isInitialized = true
                        } else {
                            player.resume()
                        }
                        isPlaying = true
                    }
                }) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color(0xFF2196F3)
                    )
                }
                
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (isPlaying) "Playing..." else "Tap to play",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            formatTime(currentPosition.toInt()),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                            modifier = Modifier.width(40.dp)
                        )
                        
                        Slider(
                            value = currentPosition,
                            onValueChange = { newValue ->
                                isSeeking = true
                                currentPosition = newValue
                            },
                            onValueChangeFinished = {
                                player.seekTo(currentPosition.toInt())
                                isSeeking = false
                            },
                            valueRange = 0f..(duration.toFloat().coerceAtLeast(1f)),
                            modifier = Modifier.weight(1f),
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = Color(0xFF2196F3),
                                activeTrackColor = Color(0xFF2196F3),
                                inactiveTrackColor = Color.LightGray.copy(alpha = 0.3f)
                            )
                        )
                        
                        Text(
                            formatTime(duration),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }
            }
        }
    }
}

fun formatTime(milliseconds: Int): String {
    val seconds = (milliseconds / 1000) % 60
    val minutes = (milliseconds / (1000 * 60)) % 60
    return String.format("%d:%02d", minutes, seconds)
}

@Composable
fun TimelineImagePreview(imageUri: String) {
    val ctx = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clickable {
                try {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(imageUri), "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(intent)
                } catch (e: Exception) {
                    // Fallback if no app can handle it or URI is invalid
                }
            },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFEEEEEE)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color.Gray)
                Spacer(Modifier.height(8.dp))
                Text("Tap to view full image", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
            }
        }
    }
}

@Composable
fun TimelineItemRow(
    title: String,
    description: String? = null,
    time: String,
    icon: ImageVector,
    iconColor: Color = Color(0xFF00897B),
    content: @Composable (() -> Unit)? = null
) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(32.dp)) {
            Box(modifier = Modifier.size(10.dp).background(Color(0xFF2196F3), CircleShape))
            Box(modifier = Modifier.width(1.dp).weight(1f).background(Color.LightGray.copy(alpha = 0.5f)))
        }
        Column(modifier = Modifier.padding(bottom = 24.dp).padding(start = 12.dp).weight(1f)) {
            Text(time, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.2f)),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = iconColor)
                        Spacer(Modifier.width(8.dp))
                        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = iconColor)
                    }
                    
                    if (!description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(description, style = MaterialTheme.typography.bodyMedium, color = Color.DarkGray)
                    }
                    
                    content?.invoke()
                }
            }
        }
    }
}
@Composable
fun PaymentItemRow(item: PaymentItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(Color(0xFFE8F5E9), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Payments, contentDescription = null, tint = Color(0xFF4CAF50))
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("₹${item.amount}", fontWeight = FontWeight.Bold)
                Text(item.notes.ifBlank { "Payment" }, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(java.text.SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(item.timeMillis)), style = MaterialTheme.typography.bodySmall)
                if (item.completed) {
                    Text("Paid", color = Color(0xFF4CAF50), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun DetailBottomSheetLayout(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Scrim
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f))
                    .clickable { onDismiss() }
            )
            
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = Color.White,
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .padding(bottom = 24.dp)
                        .padding(horizontal = 4.dp)
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Pull handles
                    Spacer(Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .background(Color.LightGray.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.height(8.dp))
                    content()
                }
            }
        }
    }
}

@Composable
fun TaskDetailContent(
    task: Task,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleComplete: (Boolean) -> Unit,
    onShare: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (task.completed) {
                Surface(
                    color = Color(0xFFE8F5E9),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(top = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Completed", style = MaterialTheme.typography.labelSmall, color = Color(0xFF4CAF50), fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // To-Do Notepad Icon
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(70.dp).offset(y = 5.dp)) {
                        val path = Path().apply {
                            moveTo(10f, 0f)
                            lineTo(size.width - 10f, 0f)
                            quadraticBezierTo(size.width, 0f, size.width, 10f)
                            lineTo(size.width, size.height - 10f)
                            quadraticBezierTo(size.width, size.height, size.width - 10f, size.height)
                            lineTo(10f, size.height)
                            quadraticBezierTo(0f, size.height, 0f, size.height - 10f)
                            lineTo(0f, 10f)
                            quadraticBezierTo(0f, 0f, 10f, 0f)
                        }
                        drawPath(path, Color(0xFFFFF9C4)) // Pale Yellow
                        drawPath(path, Color.Black, style = Stroke(width = 2.dp.toPx()))
                        
                        // "TO DO" lines
                        drawLine(Color.Black.copy(alpha = 0.8f), Offset(15f, 25f), Offset(size.width - 15f, 25f), strokeWidth = 2.dp.toPx())
                        drawLine(Color.Black.copy(alpha = 0.8f), Offset(15f, 40f), Offset(size.width - 25f, 40f), strokeWidth = 2.dp.toPx())
                        drawLine(Color.Black.copy(alpha = 0.8f), Offset(15f, 55f), Offset(size.width - 20f, 55f), strokeWidth = 2.dp.toPx())
                    }
                    // Pin
                    Box(modifier = Modifier.size(14.dp).background(Color(0xFF673AB7), CircleShape).align(Alignment.TopCenter).offset(y = 20.dp))
                    
                    // "TO DO" text overlay
                    Text("TO DO", 
                        style = MaterialTheme.typography.labelSmall, 
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center).offset(y = (-5).dp),
                        fontSize = 10.sp
                    )
                }
            }
            
            Column(modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp)) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color.White, RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Delete reminder", color = Color(0xFFE57373)) },
                            onClick = { 
                                showMenu = false
                                onDelete() 
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE57373)) }
                        )
                    }
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.Gray)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = task.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        
        Spacer(Modifier.height(16.dp))
        Surface(
            color = Color(0xFFF5F5F5).copy(alpha = 0.7f),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Gray)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = java.text.SimpleDateFormat("EEE, d MMM, hh:mm aa", Locale.getDefault()).format(Date(task.timeMillis)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
        }
        
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            val colors = listOf(Color(0xFF2196F3), Color(0xFFFF5252), Color(0xFFFFAB40), Color(0xFF4DB6AC))
            colors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(color, CircleShape)
                        .clickable { /* Select category color */ },
                    contentAlignment = Alignment.Center
                ) {
                    if (color == Color(0xFF2196F3)) { // Use blue checked if that was from image
                         Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        
        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DetailActionButton(
                icon = Icons.Default.CalendarToday,
                label = "Edit",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = onEdit
            )
            DetailActionButton(
                icon = if (task.completed) Icons.Default.Undo else Icons.Default.CheckCircle,
                label = if (task.completed) "Undo" else "Done",
                backgroundColor = if (task.completed) Color(0xFFF0F4F8) else Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = { onToggleComplete(!task.completed) }
            )
        }
    }
}

@Composable
fun CallDetailContent(
    call: CallItem,
    onCall: () -> Unit,
    onSchedule: () -> Unit,
    onToggleComplete: (Boolean) -> Unit,
    onUpdateNotes: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onAttachment: () -> Unit,
    onShareContact: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                Text("Swipe up for more details", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Row(modifier = Modifier.padding(top = 8.dp)) {
                IconButton(onClick = onAttachment) {
                    Icon(Icons.Default.AttachFile, contentDescription = null, tint = Color.Gray)
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color.White, RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Share Contact") },
                            onClick = { showMenu = false; onShareContact() },
                            leadingIcon = { Icon(Icons.Default.ContactPage, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit details") },
                            onClick = { showMenu = false; onUpdateNotes() },
                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete lead", color = Color(0xFFE57373)) },
                            onClick = { showMenu = false; onDelete() },
                            leadingIcon = { Icon(Icons.Default.PersonRemove, contentDescription = null, tint = Color(0xFFE57373)) }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete reminder", color = Color(0xFFE57373)) },
                            onClick = { showMenu = false; onDelete() },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE57373)) }
                        )
                    }
                }
            }
        }
        
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
             // Profile Circle
             Surface(
                modifier = Modifier.size(108.dp),
                shape = CircleShape,
                color = Color(0xFFEEEEEE),
                border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.5f))
            ) {
                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.padding(24.dp), tint = Color.Gray)
            }
             
             Column(modifier = Modifier.align(Alignment.CenterEnd)) {
                 val ctx = LocalContext.current
                 Surface(
                    onClick = { openWhatsApp(ctx, call.phone) },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE0E0E0)),
                    shadowElevation = 2.dp
                 ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Chat, contentDescription = "WhatsApp", tint = Color(0xFF4CAF50), modifier = Modifier.size(24.dp))
                    }
                 }
                 Spacer(Modifier.height(16.dp))
                 IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.Gray)
                 }
             }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = call.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
             Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Gray)
             Spacer(Modifier.width(8.dp))
             Text(
                text = java.text.SimpleDateFormat("EEE, d MMM, hh:mm aa", Locale.getDefault()).format(Date(call.timeMillis)),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
        }

        Spacer(Modifier.height(24.dp))
        Surface(
            onClick = onUpdateNotes,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF9F9F9),
            border = BorderStroke(1.dp, Color(0xFFE0E0E0).copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier.padding(vertical = 14.dp, horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text("Tap here to update notes", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailActionButton(
                icon = Icons.Default.Call,
                label = "Call",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = onCall
            )
            DetailActionButton(
                icon = Icons.Default.CalendarToday,
                label = "Schedule",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = onSchedule
            )
            DetailActionButton(
                icon = if (call.completed) Icons.Default.Undo else Icons.Default.CheckCircle,
                label = if (call.completed) "Undo" else "Done",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = { onToggleComplete(!call.completed) }
            )
        }
    }
}

@Composable
fun PaymentDetailContent(
    payment: PaymentItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleComplete: (Boolean) -> Unit,
    onShare: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Payment Wallet Icon
                Box(
                    modifier = Modifier.size(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.size(70.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFEEEEEE),
                        border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.padding(16.dp), tint = Color.Gray)
                        }
                    }
                }
            }
            
            Column(modifier = Modifier.align(Alignment.TopEnd).padding(top = 8.dp)) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = null, tint = Color.Gray)
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        modifier = Modifier.background(Color.White, RoundedCornerShape(12.dp))
                    ) {
                        DropdownMenuItem(
                            text = { Text("Delete reminder", color = Color(0xFFE57373)) },
                            onClick = { showMenu = false; onDelete() },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color(0xFFE57373)) }
                        )
                    }
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = Color.Gray)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = "Sample client 1", // Should ideally be lead name
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
             Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp), tint = Color.Gray)
             Spacer(Modifier.width(8.dp))
             Text(
                text = java.text.SimpleDateFormat("EEE, d MMM, hh:mm aa", Locale.getDefault()).format(Date(payment.timeMillis)),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Gray
            )
        }

        Spacer(Modifier.height(16.dp))
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            color = Color(0xFFF5F5F5),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = payment.notes,
                modifier = Modifier.padding(16.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(Modifier.height(24.dp))
        // Payment Details Box
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            color = Color(0xFFF0F9F9),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFFB2DFDB).copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CreditCard, contentDescription = null, tint = Color(0xFF009688), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Payment details (Income)", color = Color(0xFF009688), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = "View History", 
                        color = Color(0xFF1976D2), 
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.clickable { /* View History */ }
                    )
                }
                Spacer(Modifier.height(16.dp))
                PaymentDetailRow("Total Amount:", "₹${payment.amount}")
                PaymentDetailRow("Amount Received:", "₹0")
                PaymentDetailRow("Amount Pending:", "₹${payment.amount}")
            }
        }
        
        Spacer(Modifier.height(40.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DetailActionButton(
                icon = Icons.Default.Call,
                label = "Call",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = { /* Call */ }
            )
            DetailActionButton(
                icon = Icons.Default.CalendarToday,
                label = "Schedule",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = onEdit
            )
            DetailActionButton(
                icon = if (payment.completed) Icons.Default.Undo else Icons.Default.CheckCircle,
                label = if (payment.completed) "Undo" else "Done",
                backgroundColor = Color(0xFFF0F4F8),
                contentColor = Color(0xFF546E7A),
                modifier = Modifier.weight(1f),
                onClick = { onToggleComplete(!payment.completed) }
            )
        }
    }
}

@Composable
fun PaymentDetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DetailActionButton(
    icon: ImageVector,
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(84.dp),
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, color = contentColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AttachmentSheetContent(onOptionClick: (AttachmentType) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.AttachFile, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text("Add an attachment", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(32.dp))
        
        val options = listOf(
            AttachmentOption(AttachmentType.NOTE, "Note", Icons.AutoMirrored.Filled.SpeakerNotes, Color(0xFF2196F3)),
            AttachmentOption(AttachmentType.RECORD, "Record", Icons.Default.Mic, Color(0xFFEF5350)),
            AttachmentOption(AttachmentType.AUDIO, "Audio", Icons.Default.MusicNote, Color(0xFFFFA726)),
            AttachmentOption(AttachmentType.IMAGE, "Image", Icons.Default.Image, Color(0xFF9575CD)),
            AttachmentOption(AttachmentType.DOCUMENT, "Document", Icons.Default.Description, Color(0xFFD48C70)),
            AttachmentOption(AttachmentType.LOCATION, "Location", Icons.Default.LocationOn, Color(0xFF009688))
        )
        
        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
            options.chunked(3).forEach { row ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { opt ->
                        AttachmentItem(
                            option = opt, 
                            onClick = { onOptionClick(opt.type) },
                            onLongClick = { onOptionClick(opt.type) }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(40.dp))
    }
}

data class AttachmentOption(val type: AttachmentType, val label: String, val icon: ImageVector, val color: Color)

@Composable
fun AttachmentItem(option: AttachmentOption, onClick: () -> Unit, onLongClick: () -> Unit = {}) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally, 
        modifier = Modifier
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongClick() }
                )
            }
    ) {
        Box(modifier = Modifier.size(64.dp).background(option.color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(option.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(option.label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun AddNoteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Filled.SpeakerNotes, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Notes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if(it.length <= 3000) text = it },
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                    placeholder = { Text("Add notes about this lead") },
                    shape = RoundedCornerShape(12.dp),
                    colors = TextFieldDefaults.colors(unfocusedContainerColor = Color(0xFFF9F9F9), focusedContainerColor = Color(0xFFF9F9F9))
                )
                Text("${text.length}/3000", modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = { onSave(text) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Update")
                }
            }
        }
    }
}

@Composable
fun AudioNoteDialog(onDismiss: () -> Unit, onSave: (String) -> Unit, autoStart: Boolean = false) {
    val ctx = LocalContext.current
    val recorder = remember { AudioRecorder(ctx) }
    val player = remember { AudioPlayer(ctx) }
    var isRecording by remember { mutableStateOf(false) }
    var audioPath by remember { mutableStateOf<String?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    
    LaunchedEffect(autoStart) {
        if (autoStart) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                 audioPath = recorder.startRecording()
                 if (audioPath != null) isRecording = true
            }
        }
    }
    
    DisposableEffect(Unit) {
        onDispose {
            recorder.stopRecording()
            player.stop()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Mic, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Audio Note", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                Spacer(Modifier.height(32.dp))
                
                if (audioPath != null && !isRecording) {
                    // Preview UI
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(80.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFE3F2FD),
                        border = BorderStroke(1.dp, Color(0xFF2196F3))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically, 
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(40.dp).background(Color(0xFF2196F3), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Recorded Note", fontWeight = FontWeight.Bold, color = Color(0xFF2196F3))
                                    if (isPlaying) Text("Playing...", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2196F3))
                                    else Text("Ready to preview", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                }
                            }
                            
                            Row {
                                IconButton(onClick = {
                                    if (isPlaying) {
                                        player.stop()
                                        isPlaying = false
                                    } else {
                                        isPlaying = true
                                        player.play(audioPath!!) { isPlaying = false }
                                    }
                                }) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, 
                                        contentDescription = null, 
                                        tint = Color(0xFF2196F3)
                                    )
                                }
                                IconButton(onClick = { 
                                    player.stop()
                                    isPlaying = false
                                    audioPath = null 
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red)
                                }
                            }
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Tap & Hold ", style = MaterialTheme.typography.bodyLarge)
                                Icon(Icons.Default.Mic, contentDescription = null, tint = Color.Red, modifier = Modifier.size(20.dp))
                                Text(" to record", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                        
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(if(isRecording) Color.Red else Color(0xFF2196F3), CircleShape)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            // Start recording
                                            audioPath = recorder.startRecording()
                                            if (audioPath != null) isRecording = true
                                            tryAwaitRelease()
                                            // Stop recording
                                            recorder.stopRecording()
                                            isRecording = false
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
                        }
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = { audioPath?.let { onSave(it) } },
                    enabled = audioPath != null && !isRecording,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if(audioPath != null) Color(0xFF2196F3) else Color.LightGray)
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Update")
                }
            }
        }
    }
}

@Composable
fun AudioUploadDialog(pendingUri: Uri?, onDismiss: () -> Unit, onPickFile: () -> Unit, onUpdate: () -> Unit) {
    val ctx = LocalContext.current
    val player = remember { AudioPlayer(ctx) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            player.stop()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Upload audio conversation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                Spacer(Modifier.height(32.dp))
                
                if (pendingUri != null) {
                    // Preview UI for picked file
                    Surface(
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF5F5F5),
                        border = BorderStroke(1.dp, Color.LightGray)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically, 
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.size(48.dp).background(Color(0xFF2196F3), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White)
                                }
                                Spacer(Modifier.width(16.dp))
                                Column {
                                    Text("Selected Audio", fontWeight = FontWeight.Bold)
                                    Text(
                                        if (isPlaying) "Playing..." else "Ready to upload", 
                                        style = MaterialTheme.typography.bodySmall, 
                                        color = if (isPlaying) Color(0xFF2196F3) else Color.Gray
                                    )
                                }
                            }
                            
                            Row {
                                IconButton(onClick = {
                                    if (isPlaying) {
                                        player.stop()
                                        isPlaying = false
                                    } else {
                                        isPlaying = true
                                        player.play(pendingUri.toString()) { isPlaying = false }
                                    }
                                }) {
                                    Icon(if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF2196F3))
                                }
                                IconButton(onClick = onPickFile) {
                                    Icon(Icons.Default.Edit, contentDescription = "Change", tint = Color.Gray)
                                }
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clickable { onPickFile() }
                            .border(1.dp, Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                             Box(modifier = Modifier.size(56.dp).background(Color(0xFF2196F3), CircleShape), contentAlignment = Alignment.Center) {
                                 Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White)
                             }
                             Spacer(Modifier.width(16.dp))
                             Column {
                                 Text("Tap to pick audio file", fontWeight = FontWeight.Bold)
                                 Text("File size must be less than 10 MB", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                             }
                        }
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = onUpdate,
                    enabled = pendingUri != null,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if(pendingUri != null) Color(0xFF2196F3) else Color.LightGray)
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Update")
                }
            }
        }
    }
}

@Composable
fun ImagePickerDialog(onDismiss: () -> Unit, onCamera: () -> Unit, onGallery: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Image, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Pick image from", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                Spacer(Modifier.height(40.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onCamera() }) {
                        Box(modifier = Modifier.size(72.dp).background(Color(0xFF2196F3), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Camera")
                    }
                    Box(modifier = Modifier.height(72.dp).width(1.dp).background(Color.LightGray))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onGallery() }) {
                        Box(modifier = Modifier.size(72.dp).background(Color(0xFF2196F3), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Collections, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Gallery")
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun AttachmentList(attachments: List<LeadAttachment>) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        attachments.forEach { att ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color.LightGray.copy(alpha = 0.3f))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val icon = when(att.type) {
                        AttachmentType.NOTE -> Icons.AutoMirrored.Filled.SpeakerNotes
                        AttachmentType.RECORD -> Icons.Default.Mic
                        AttachmentType.AUDIO -> Icons.Default.MusicNote
                        AttachmentType.IMAGE -> Icons.Default.Image
                        AttachmentType.DOCUMENT -> Icons.Default.Description
                        AttachmentType.LOCATION -> Icons.Default.LocationOn
                    }
                    Box(modifier = Modifier.size(40.dp).background(Color(0xFFF0F4F8), CircleShape), contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = Color(0xFF2196F3), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when(att.type) {
                                AttachmentType.NOTE -> att.content
                                AttachmentType.LOCATION -> {
                                    val parts = att.content.split("|")
                                    if (parts.size > 1 && parts[1].trim().isNotBlank()) parts[1].trim() else "Location Pin"
                                }
                                else -> att.type.name.lowercase().replaceFirstChar { it.uppercase() }
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = java.text.SimpleDateFormat("dd MMM, hh:mm aa", Locale.getDefault()).format(Date(att.timestamp)),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DocumentUploadDialog(onDismiss: () -> Unit, onPickFile: () -> Unit, onUpdate: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text("Upload the document", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                
                Spacer(Modifier.height(16.dp))
                Divider(color = Color.LightGray.copy(alpha = 0.3f))
                Spacer(Modifier.height(24.dp))
                
                Text("Note", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text("• ", fontWeight = FontWeight.Bold)
                        Text("Allowed formats are pdf, jpeg, jpg, png only.", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row {
                        Text("• ", fontWeight = FontWeight.Bold)
                        Text("Document file size must be less than 5MB.", color = Color.Gray, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clickable { onPickFile() }
                        .border(1.dp, Color.Gray.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                        Spacer(Modifier.height(16.dp))
                        Text("Tap to select document", color = Color.Gray)
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                Button(
                    onClick = onUpdate,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Update")
                }
            }
        }
    }
}

@Composable
fun ImageReviewDialog(uri: Uri, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(modifier = Modifier.padding(24.dp).fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Preview Image", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = null) }
                }
                Spacer(Modifier.height(16.dp))
                
                // Since Coil might not be setup or we want to avoid complex dependencies 
                // We'll show an Image placeholder or attempt to use LocalContent to show the image
                // In a real project, we'd use AsyncImage(model = uri, ...)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.LightGray.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(64.dp), tint = Color.Gray)
                        Spacer(Modifier.height(8.dp))
                        Text("Image Selected", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        Text(uri.toString().takeLast(30), style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    }
                }
                
                Spacer(Modifier.height(32.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                    ) {
                        Text("Update")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationSelectionDialog(
    leadName: String,
    onDismiss: () -> Unit,
    onLocationSelected: (Double, Double, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedLocation by remember { mutableStateOf<LatLng?>(null) }
    var locationDetails by remember { mutableStateOf("") }
    var isFetchingLocation by remember { mutableStateOf(false) }
    var isFetchingAddress by remember { mutableStateOf(false) }
    var fetchedAddress by remember { mutableStateOf<String?>(null) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(20.5937, 78.9629), 5f) // India center
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            isFetchingLocation = true
            scope.launch {
                val helper = LocationHelper(context)
                val loc = helper.getCurrentLocation()
                loc?.let {
                    val latLng = LatLng(it.latitude, it.longitude)
                    selectedLocation = latLng
                    cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f)
                    
                    // Fetch address
                    isFetchingAddress = true
                    val address = helper.getAddressFromLocation(it.latitude, it.longitude)
                    fetchedAddress = address
                    if (address != null) {
                        locationDetails = address
                    }
                    isFetchingAddress = false
                }
                isFetchingLocation = false
            }
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            isFetchingLocation = true
            val helper = LocationHelper(context)
            val loc = helper.getCurrentLocation()
            loc?.let {
                val latLng = LatLng(it.latitude, it.longitude)
                selectedLocation = latLng
                cameraPositionState.position = CameraPosition.fromLatLngZoom(latLng, 15f)
                
                // Fetch address
                isFetchingAddress = true
                val address = helper.getAddressFromLocation(it.latitude, it.longitude)
                fetchedAddress = address
                if (address != null) {
                    locationDetails = address
                }
                isFetchingAddress = false
            }
            isFetchingLocation = false
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        "Select location for $leadName",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        onMapClick = { latLng ->
                            selectedLocation = latLng
                            // Fetch address for the selected location
                            scope.launch {
                                isFetchingAddress = true
                                val helper = LocationHelper(context)
                                val address = helper.getAddressFromLocation(latLng.latitude, latLng.longitude)
                                fetchedAddress = address
                                if (address != null) {
                                    locationDetails = address
                                }
                                isFetchingAddress = false
                            }
                        },
                        uiSettings = MapUiSettings(
                            myLocationButtonEnabled = true,
                            zoomControlsEnabled = true,
                            scrollGesturesEnabled = true,
                            zoomGesturesEnabled = true,
                            tiltGesturesEnabled = true,
                            rotationGesturesEnabled = true
                        ),
                        properties = MapProperties(
                            isMyLocationEnabled = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED,
                            mapType = MapType.NORMAL
                        )
                    ) {
                        selectedLocation?.let {
                            Marker(
                                state = MarkerState(position = it),
                                title = "Selected Location"
                            )
                        }
                    }

                    if (isFetchingLocation || isFetchingAddress) {
                        Box(
                            modifier = Modifier.align(Alignment.Center).background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp)).padding(16.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    if (isFetchingLocation) "Getting your location..." else "Fetching address...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    
                    selectedLocation?.let { loc ->
                        Surface(
                            color = Color.White,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth(0.9f),
                            shape = RoundedCornerShape(16.dp),
                            shadowElevation = 8.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(48.dp).background(Color(0xFFE0F2F1), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF009688))
                                }
                                Spacer(Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pinned Location", fontWeight = FontWeight.Bold)
                                    if (fetchedAddress != null) {
                                        Text(
                                            fetchedAddress!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF009688),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        Text(
                                            String.format("Lat: %.6f, Lng: %.6f", loc.latitude, loc.longitude),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.Gray
                                        )
                                    }
                                }
                            }
                        }
                    } ?: run {
                        Surface(
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                "Tap on the map to select a location",
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1976D2),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Column(modifier = Modifier.padding(16.dp)) {
                    OutlinedTextField(
                        value = locationDetails,
                        onValueChange = { locationDetails = it },
                        modifier = Modifier.fillMaxWidth().height(100.dp),
                        placeholder = { Text("Address will appear here or add custom details...") },
                        shape = RoundedCornerShape(12.dp),
                        colors = TextFieldDefaults.colors(
                            unfocusedContainerColor = Color(0xFFF9F9F9),
                            focusedContainerColor = Color(0xFFF9F9F9)
                        ),
                        leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF009688)) }
                    )

                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = {
                            selectedLocation?.let {
                                onLocationSelected(it.latitude, it.longitude, locationDetails)
                            }
                        },
                        enabled = selectedLocation != null && !isFetchingAddress,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Confirm Location")
                    }
                }
            }
        }
    }
}
