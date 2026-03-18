package com.example.grass.todo

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import java.util.*

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = TaskRepository(app.applicationContext)
    private val callRepo = CallRepository(app.applicationContext)
    private val paymentRepo = PaymentRepository(app.applicationContext)
    private val leadRepo = LeadRepository(app.applicationContext)

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks

    private val _calls = MutableStateFlow<List<CallItem>>(emptyList())
    val calls: StateFlow<List<CallItem>> = _calls

    private val _payments = MutableStateFlow<List<PaymentItem>>(emptyList())
    val payments: StateFlow<List<PaymentItem>> = _payments

    private val _leads = MutableStateFlow<List<Lead>>(emptyList())
    val leads: StateFlow<List<Lead>> = _leads

    private val _phoneContacts = MutableStateFlow<List<PhoneContact>>(emptyList())
    val phoneContacts: StateFlow<List<PhoneContact>> = _phoneContacts

    // State for items opened via notification
    private val _pendingSelectedItem = MutableStateFlow<Pair<String, Long>?>(null)
    val pendingSelectedItem: StateFlow<Pair<String, Long>?> = _pendingSelectedItem

    fun onNotificationClicked(type: String, id: Long) {
        _pendingSelectedItem.value = type to id
    }

    fun clearPendingSelection() {
        _pendingSelectedItem.value = null
    }

    init {
        loadAll()
        NotificationHelper.createChannel(app.applicationContext)
        refreshContacts()
    }

    fun refreshContacts() {
        viewModelScope.launch {
            try {
                // Check permission first to avoid security exception if not granted yet
                if (androidx.core.content.ContextCompat.checkSelfPermission(getApplication(), android.Manifest.permission.READ_CONTACTS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    val contacts = withContext(Dispatchers.IO) {
                        fetchPhoneContacts(getApplication())
                    }
                    _phoneContacts.value = contacts
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun loadAll() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val tasksDef = async { repo.loadTasks() }
                val callsDef = async { callRepo.loadCalls() }
                val paymentsDef = async { paymentRepo.loadPayments() }
                val leadsDef = async { leadRepo.loadLeads() }

                _tasks.value = tasksDef.await()
                _calls.value = callsDef.await()
                _payments.value = paymentsDef.await()
                _leads.value = leadsDef.await()
            }
        }
    }

    fun addTask(task: Task) {
        viewModelScope.launch {
            repo.addTask(task)
            _tasks.value = repo.loadTasks()
            scheduleAlarm(task.id.toInt(), task.title, task.description, task.timeMillis, task.reminderMinutesBefore, "task")
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            cancelAlarmById(task.id.toInt(), "task")
            repo.updateTask(task)
            _tasks.value = repo.loadTasks()
            scheduleAlarm(task.id.toInt(), task.title, task.description, task.timeMillis, task.reminderMinutesBefore, "task")
        }
    }

    fun removeTask(task: Task) {
        viewModelScope.launch {
            cancelAlarmById(task.id.toInt(), "task")
            repo.removeTask(task.id)
            _tasks.value = repo.loadTasks()
        }
    }

    fun addCall(item: CallItem) {
        viewModelScope.launch {
            callRepo.addCall(item)
            _calls.value = callRepo.loadCalls()
            
            // Sync with Leads
            if (item.phone.isNotBlank()) {
                val attachmentsList = mutableListOf<LeadAttachment>()
                item.audioPath?.let { path ->
                    attachmentsList.add(LeadAttachment(
                        id = System.currentTimeMillis() + 1,
                        type = AttachmentType.RECORD,
                        content = path
                    ))
                }
                
                val lead = Lead(
                    id = System.currentTimeMillis(),
                    name = item.name,
                    phone = item.phone,
                    notes = item.notes,
                    attachments = attachmentsList
                )
                leadRepo.addLead(lead)
                _leads.value = leadRepo.loadLeads()
            }

            scheduleAlarm(item.id.toInt(), "Call: ${item.name}", "${item.phone} • ${item.notes}", item.timeMillis, item.reminderMinutesBefore, "call")
        }
    }

    fun updateCall(item: CallItem) {
        viewModelScope.launch {
            cancelAlarmById(item.id.toInt(), "call")
            callRepo.updateCall(item)
            _calls.value = callRepo.loadCalls()
            
            // Sync with Leads
            if (item.phone.isNotBlank()) {
                val lead = Lead(
                    id = System.currentTimeMillis(),
                    name = item.name,
                    phone = item.phone,
                    notes = item.notes
                )
                leadRepo.addLead(lead)
                _leads.value = leadRepo.loadLeads()
            }

            scheduleAlarm(item.id.toInt(), "Call: ${item.name}", "${item.phone} • ${item.notes}", item.timeMillis, item.reminderMinutesBefore, "call")
        }
    }

    fun removeCall(item: CallItem) {
        viewModelScope.launch {
            cancelAlarmById(item.id.toInt(), "call")
            callRepo.removeCall(item.id)
            _calls.value = callRepo.loadCalls()
        }
    }

    fun addPayment(item: PaymentItem) {
        viewModelScope.launch {
            paymentRepo.addPayment(item)
            _payments.value = paymentRepo.loadPayments()
            scheduleAlarm(item.id.toInt(), "Payment: ₹${item.amount}", "${if (item.recurring) "Recurring" else "Single"} • ${item.notes}", item.timeMillis, item.reminderMinutesBefore, "payment")
        }
    }

    fun updatePayment(item: PaymentItem) {
        viewModelScope.launch {
            cancelAlarmById(item.id.toInt(), "payment")
            paymentRepo.updatePayment(item)
            _payments.value = paymentRepo.loadPayments()
            scheduleAlarm(item.id.toInt(), "Payment: ₹${item.amount}", "${if (item.recurring) "Recurring" else "Single"} • ${item.notes}", item.timeMillis, item.reminderMinutesBefore, "payment")
        }
    }

    fun removePayment(item: PaymentItem) {
        viewModelScope.launch {
            cancelAlarmById(item.id.toInt(), "payment")
            paymentRepo.removePayment(item.id)
            _payments.value = paymentRepo.loadPayments()
        }
    }

    fun logActivity(item: CallItem) {
        viewModelScope.launch {
            callRepo.addCall(item)
            _calls.value = callRepo.loadCalls()
            
            // Still sync lead name/phone if new, but LeadRepository now preserves notes
            if (item.phone.isNotBlank()) {
                val lead = Lead(
                    id = System.currentTimeMillis(),
                    name = item.name,
                    phone = item.phone,
                    notes = "" // Don't push log notes to lead profile
                )
                leadRepo.addLead(lead)
                _leads.value = leadRepo.loadLeads()
            }
        }
    }

    fun removeLead(lead: Lead) {
        viewModelScope.launch {
            leadRepo.removeLead(lead.id)
            _leads.value = leadRepo.loadLeads()
        }
    }

    fun updateLead(lead: Lead) {
        viewModelScope.launch {
            leadRepo.updateLead(lead)
            _leads.value = leadRepo.loadLeads()
        }
    }

    private fun scheduleAlarm(id: Int, title: String, desc: String, timeMillis: Long, reminderMinutesBefore: Int = 0, type: String = "") {
        val ctx = getApplication<Application>().applicationContext
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        // Calculate the actual alarm time by subtracting reminder minutes
        var alarmTimeMillis = timeMillis - (reminderMinutesBefore * 60 * 1000L)
        val currentTime = System.currentTimeMillis()

        // If the scheduled time is in the past, fire it almost immediately (e.g., 1s from now)
        if (alarmTimeMillis <= currentTime) {
            alarmTimeMillis = currentTime + 2000 // Give a 2s buffer
        }

        // Create a unique requestCode based on type to avoid collisions
        val requestCode = when(type) {
            "task" -> id
            "call" -> id + 1000000
            "payment" -> id + 2000000
            else -> id
        }

        println("Scheduling alarm for type=$type, id=$id, title=$title at ${Date(alarmTimeMillis)} (Current: ${Date(currentTime)})")
        
        val intent = Intent(ctx, AlarmReceiver::class.java).apply {
            putExtra("item_id", id.toLong())
            putExtra("item_type", type)
            putExtra("task_title", title)
            putExtra("task_desc", desc)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pending = PendingIntent.getBroadcast(
            ctx,
            requestCode,
            intent,
            flags
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTimeMillis, pending)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTimeMillis, pending)
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, alarmTimeMillis, pending)
            } else {
                alarmManager.setExact(AlarmManager.RTC_WAKEUP, alarmTimeMillis, pending)
            }
        } catch (e: Exception) {
            e.printStackTrace()
            alarmManager.set(AlarmManager.RTC_WAKEUP, alarmTimeMillis, pending)
        }
    }

    private fun cancelAlarmById(id: Int, type: String = "") {
        val ctx = getApplication<Application>().applicationContext
        val alarmManager = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        
        val requestCode = when(type) {
            "task" -> id
            "call" -> id + 1000000
            "payment" -> id + 2000000
            else -> id
        }

        val intent = Intent(ctx, AlarmReceiver::class.java)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val pending = PendingIntent.getBroadcast(
            ctx,
            requestCode,
            intent,
            flags
        )
        alarmManager.cancel(pending)
    }
}
