package com.example.tasks

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.example.ui.screens.TaskModel
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.client.util.DateTime
import com.google.api.services.tasks.Tasks
import com.google.api.services.tasks.model.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections

/**
 * Manages Google Sign-In and Google Tasks API synchronization with Optimistic UI updates.
 */
class GoogleTasksManager(private val context: Context) {

    companion object {
        const val WEB_CLIENT_ID = "242296057900-vuvqdi328nnm8hvagi50dfb7q1j763pa.apps.googleusercontent.com"
        const val TASKS_SCOPE = "https://www.googleapis.com/auth/tasks"
        private const val PREFS_NAME = "google_tasks_prefs"
        private const val KEY_IS_SIGNED_IN = "is_signed_in"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_AVATAR = "user_avatar"
        private const val KEY_CACHED_TASKS = "cached_tasks"
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val coroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _isSignedIn = MutableStateFlow(false)
    val isSignedIn: StateFlow<Boolean> = _isSignedIn.asStateFlow()

    private val _userAvatarUrl = MutableStateFlow<String?>(null)
    val userAvatarUrl: StateFlow<String?> = _userAvatarUrl.asStateFlow()

    private val _userEmail = MutableStateFlow<String?>(null)
    val userEmail: StateFlow<String?> = _userEmail.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskModel>>(emptyList())
    val tasks: StateFlow<List<TaskModel>> = _tasks.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val pendingTitleUpdates = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val pendingStatusUpdates = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
    private val pendingDeleteJobs = java.util.concurrent.ConcurrentHashMap<String, kotlinx.coroutines.Job>()

    private var tasksService: Tasks? = null

    init {
        // Load cached auth and tasks state from local preferences
        loadInitialState()
    }

    private fun loadInitialState() {
        val savedEmail = prefs.getString(KEY_USER_EMAIL, null)
        val savedAvatar = prefs.getString(KEY_USER_AVATAR, null)
        val savedSignedIn = prefs.getBoolean(KEY_IS_SIGNED_IN, false)
        val cachedTasksJson = prefs.getString(KEY_CACHED_TASKS, null)

        _userEmail.value = savedEmail
        _userAvatarUrl.value = savedAvatar
        _isSignedIn.value = savedSignedIn

        // Load tasks from cache, or initialize default tasks if empty
        if (!cachedTasksJson.isNullOrBlank()) {
            _tasks.value = parseTasksJson(cachedTasksJson)
        } else {
            _tasks.value = getDefaultTasks()
            saveCachedTasks(_tasks.value)
        }

        // Check if there is an active Google Sign-In account
        try {
            val lastAccount = GoogleSignIn.getLastSignedInAccount(context)
            if (lastAccount != null) {
                onAccountSignedIn(lastAccount)
            }
        } catch (e: Exception) {
            Log.e("GoogleTasksManager", "Failed to check last signed-in account", e)
        }
    }

    /**
     * Creates a GoogleSignInClient configured with the requested Web Client ID and Tasks OAuth scope.
     */
    fun getGoogleSignInClient(context: Context): GoogleSignInClient {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestIdToken(WEB_CLIENT_ID)
            .requestScopes(Scope(TASKS_SCOPE))
            .build()
        return GoogleSignIn.getClient(context, gso)
    }

    /**
     * Called when Google Sign-In successfully completes.
     */
    fun onAccountSignedIn(account: GoogleSignInAccount) {
        _isSignedIn.value = true
        _userEmail.value = account.email
        _userAvatarUrl.value = account.photoUrl?.toString()

        prefs.edit()
            .putBoolean(KEY_IS_SIGNED_IN, true)
            .putString(KEY_USER_EMAIL, account.email)
            .putString(KEY_USER_AVATAR, account.photoUrl?.toString())
            .apply()

        // Build Google Tasks API client using GoogleAccountCredential
        try {
            val credential = GoogleAccountCredential.usingOAuth2(
                context,
                Collections.singleton(TASKS_SCOPE)
            ).apply {
                selectedAccount = account.account ?: android.accounts.Account(account.email ?: "", "com.google")
            }

            tasksService = Tasks.Builder(
                NetHttpTransport(),
                GsonFactory.getDefaultInstance(),
                credential
            )
                .setApplicationName("MinimalPomodoro")
                .build()

            // Fetch tasks immediately on sign-in
            fetchTasks()
        } catch (e: Exception) {
            Log.e("GoogleTasksManager", "Error initializing Tasks service", e)
        }
    }

    /**
     * Signs out of Google account and resets local auth state.
     */
    fun signOut() {
        _isSignedIn.value = false
        _userEmail.value = null
        _userAvatarUrl.value = null
        tasksService = null

        prefs.edit()
            .putBoolean(KEY_IS_SIGNED_IN, false)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_AVATAR)
            .apply()

        try {
            val client = getGoogleSignInClient(context)
            client.signOut()
        } catch (e: Exception) {
            Log.e("GoogleTasksManager", "Error during sign out", e)
        }
    }

    /**
     * Fetches user's tasks from the default task list (@default) off the main thread.
     */
    fun fetchTasks() {
        coroutineScope.launch {
            syncTasks()
        }
    }

    /**
     * Executes a full two-way sync operation against Google Tasks API (@default):
     * 1. Pushes any locally pending tasks (created or modified offline).
     * 2. Pushes any pending title or status edits.
     * 3. Fetches latest tasks from Google's servers.
     * 4. Reconciles server state with local state without flickering or jumping.
     */
    suspend fun syncTasks() {
        _isRefreshing.value = true
        val service = tasksService
        if (service == null) {
            withContext(Dispatchers.IO) {
                kotlinx.coroutines.delay(400)
            }
            _isRefreshing.value = false
            return
        }

        withContext(Dispatchers.IO) {
            try {
                // 1. Push any pending local additions (tasks with temp ID)
                val currentLocalTasks = _tasks.value
                val pendingInsertions = currentLocalTasks.filter { it.id.startsWith("temp_") }
                for (pending in pendingInsertions) {
                    try {
                        val googleTask = Task().apply {
                            this.title = pending.title
                            this.status = if (pending.completed) "completed" else "needsAction"
                        }
                        val inserted = service.tasks().insert("@default", googleTask).execute()
                        val realId = inserted.id
                        if (!realId.isNullOrEmpty()) {
                            _tasks.value = _tasks.value.map {
                                if (it.id == pending.id) it.copy(id = realId) else it
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("GoogleTasksManager", "Failed to sync pending insertion: ${pending.title}", e)
                    }
                }

                // 2. Push any pending title edits
                for ((taskId, title) in pendingTitleUpdates.toMap()) {
                    if (!taskId.startsWith("temp_")) {
                        try {
                            val patchPayload = Task().apply { this.title = title }
                            service.tasks().patch("@default", taskId, patchPayload).execute()
                            pendingTitleUpdates.remove(taskId)
                        } catch (e: Exception) {
                            try {
                                val existing = service.tasks().get("@default", taskId).execute()
                                if (existing != null) {
                                    existing.title = title
                                    service.tasks().update("@default", taskId, existing).execute()
                                    pendingTitleUpdates.remove(taskId)
                                }
                            } catch (e2: Exception) {
                                Log.e("GoogleTasksManager", "Failed to flush pending title for $taskId", e2)
                            }
                        }
                    }
                }

                // 3. Push any pending status toggles
                for ((taskId, completed) in pendingStatusUpdates.toMap()) {
                    if (!taskId.startsWith("temp_")) {
                        try {
                            val patchPayload = Task().apply {
                                this.status = if (completed) "completed" else "needsAction"
                                if (completed) {
                                    this.completed = DateTime(System.currentTimeMillis()).toStringRfc3339()
                                } else {
                                    this.set("completed", null)
                                }
                            }
                            service.tasks().patch("@default", taskId, patchPayload).execute()
                            pendingStatusUpdates.remove(taskId)
                        } catch (e: Exception) {
                            try {
                                val existing = service.tasks().get("@default", taskId).execute()
                                if (existing != null) {
                                    existing.status = if (completed) "completed" else "needsAction"
                                    if (completed) {
                                        existing.completed = DateTime(System.currentTimeMillis()).toStringRfc3339()
                                    } else {
                                        existing.set("completed", null)
                                    }
                                    service.tasks().update("@default", taskId, existing).execute()
                                    pendingStatusUpdates.remove(taskId)
                                }
                            } catch (e2: Exception) {
                                Log.e("GoogleTasksManager", "Failed to flush pending status for $taskId", e2)
                            }
                        }
                    }
                }

                // 4. Fetch all tasks from Google's servers
                val response = service.tasks().list("@default")
                    .setShowCompleted(true)
                    .setShowHidden(true)
                    .execute()

                val serverTasks = response.items?.map { task ->
                    val taskId = task.id ?: System.currentTimeMillis().toString()
                    val title = pendingTitleUpdates[taskId] ?: (task.title ?: "(Untitled)")
                    val completed = pendingStatusUpdates[taskId] ?: (task.status == "completed")
                    TaskModel(
                        id = taskId,
                        title = title,
                        completed = completed
                    )
                } ?: emptyList()

                // 5. Reconcile: keep any local temp items that haven't synced yet + server tasks
                val remainingTempItems = _tasks.value.filter { it.id.startsWith("temp_") }
                val reconciled = remainingTempItems + serverTasks

                _tasks.value = reconciled
                saveCachedTasks(reconciled)
            } catch (e: Exception) {
                Log.e("GoogleTasksManager", "Two-way sync failed", e)
            } finally {
                _isRefreshing.value = false
                _isLoading.value = false
            }
        }
    }

    /**
     * Inserts a new task with Optimistic UI:
     * Appends to local Compose state immediately, then pushes to Google Tasks in background.
     */
    fun addTask(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return

        val tempId = "temp_${System.currentTimeMillis()}"
        val optimisticTask = TaskModel(id = tempId, title = trimmed, completed = false)

        // Optimistic UI update
        val updated = listOf(optimisticTask) + _tasks.value
        _tasks.value = updated
        saveCachedTasks(updated)

        val service = tasksService
        if (service != null) {
            coroutineScope.launch {
                try {
                    val googleTask = Task().apply {
                        this.title = trimmed
                        this.status = "needsAction"
                    }
                    val inserted = withContext(Dispatchers.IO) {
                        service.tasks().insert("@default", googleTask).execute()
                    }
                    val realId = inserted.id
                    if (!realId.isNullOrEmpty()) {
                        // Replace temp ID with server ID
                        _tasks.value = _tasks.value.map {
                            if (it.id == tempId) it.copy(id = realId) else it
                        }
                        saveCachedTasks(_tasks.value)
                    }
                } catch (e: Exception) {
                    Log.e("GoogleTasksManager", "Error inserting task to Google Tasks", e)
                }
            }
        }
    }

    /**
     * Toggles task completion state with Optimistic UI:
     * Instantly updates local state, then pushes to Google Tasks.
     */
    fun toggleTask(taskId: String) {
        val current = _tasks.value
        val task = current.find { it.id == taskId } ?: return
        val newCompleted = !task.completed

        // Optimistic update
        val updated = current.map {
            if (it.id == taskId) it.copy(completed = newCompleted) else it
        }
        _tasks.value = updated
        saveCachedTasks(updated)

        if (!taskId.startsWith("temp_")) {
            pendingStatusUpdates[taskId] = newCompleted
        }

        val service = tasksService
        if (service != null && !taskId.startsWith("temp_")) {
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    try {
                        val patchPayload = Task().apply {
                            this.status = if (newCompleted) "completed" else "needsAction"
                            if (newCompleted) {
                                this.completed = DateTime(System.currentTimeMillis()).toStringRfc3339()
                            } else {
                                this.set("completed", null)
                            }
                        }
                        service.tasks().patch("@default", taskId, patchPayload).execute()
                        pendingStatusUpdates.remove(taskId)
                    } catch (e: Exception) {
                        Log.w("GoogleTasksManager", "Toggle patch failed, falling back to update", e)
                        try {
                            val existing = service.tasks().get("@default", taskId).execute()
                            if (existing != null) {
                                existing.status = if (newCompleted) "completed" else "needsAction"
                                if (newCompleted) {
                                    existing.completed = DateTime(System.currentTimeMillis()).toStringRfc3339()
                                } else {
                                    existing.set("completed", null)
                                }
                                service.tasks().update("@default", taskId, existing).execute()
                                pendingStatusUpdates.remove(taskId)
                            }
                        } catch (e2: Exception) {
                            Log.e("GoogleTasksManager", "Error updating task status", e2)
                        }
                    }
                }
            }
        }
    }

    /**
     * Edits task title with Optimistic UI:
     * Instantly updates local state, then pushes to Google Tasks.
     */
    fun editTask(taskId: String, newTitle: String) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return

        val current = _tasks.value
        val task = current.find { it.id == taskId } ?: return
        if (task.title == trimmed) return

        // Optimistic update
        val updated = current.map {
            if (it.id == taskId) it.copy(title = trimmed) else it
        }
        _tasks.value = updated
        saveCachedTasks(updated)

        if (!taskId.startsWith("temp_")) {
            pendingTitleUpdates[taskId] = trimmed
        }

        val service = tasksService
        if (service != null && !taskId.startsWith("temp_")) {
            coroutineScope.launch {
                withContext(Dispatchers.IO) {
                    try {
                        val patchPayload = Task().apply {
                            this.title = trimmed
                        }
                        service.tasks().patch("@default", taskId, patchPayload).execute()
                        pendingTitleUpdates.remove(taskId)
                    } catch (e: Exception) {
                        Log.w("GoogleTasksManager", "Patch title failed, falling back to update", e)
                        try {
                            val existing = service.tasks().get("@default", taskId).execute()
                            if (existing != null) {
                                existing.title = trimmed
                                service.tasks().update("@default", taskId, existing).execute()
                                pendingTitleUpdates.remove(taskId)
                            }
                        } catch (e2: Exception) {
                            Log.e("GoogleTasksManager", "Error updating task title", e2)
                        }
                    }
                }
            }
        }
    }

    /**
     * Deletes a task with Optimistic UI. Defers the remote deletion briefly so an Undo
     * action can restore the task without losing its Google Tasks server ID.
     */
    fun deleteTask(taskId: String) {
        val current = _tasks.value
        val updated = current.filter { it.id != taskId }
        _tasks.value = updated
        saveCachedTasks(updated)

        pendingDeleteJobs.remove(taskId)?.cancel()

        val service = tasksService
        if (service != null && !taskId.startsWith("temp_")) {
            val job = coroutineScope.launch {
                kotlinx.coroutines.delay(5000L)
                try {
                    withContext(Dispatchers.IO) {
                        service.tasks().delete("@default", taskId).execute()
                    }
                } catch (e: Exception) {
                    Log.e("GoogleTasksManager", "Error deleting task", e)
                } finally {
                    pendingDeleteJobs.remove(taskId)
                }
            }
            pendingDeleteJobs[taskId] = job
        }
    }

    /**
     * Restores a recently deleted task in memory and local cache, canceling its pending
     * remote deletion if it has not yet executed.
     */
    fun restoreTask(task: TaskModel, index: Int = 0) {
        val hadPendingJob = pendingDeleteJobs.remove(task.id) != null
        val current = _tasks.value.toMutableList()
        if (current.none { it.id == task.id }) {
            val insertAt = index.coerceIn(0, current.size)
            current.add(insertAt, task)
            _tasks.value = current
            saveCachedTasks(current)
        }
        val service = tasksService
        if (!hadPendingJob && service != null && !task.id.startsWith("temp_")) {
            coroutineScope.launch {
                try {
                    val googleTask = Task().apply {
                        this.title = task.title
                        this.status = if (task.completed) "completed" else "needsAction"
                    }
                    val inserted = withContext(Dispatchers.IO) {
                        service.tasks().insert("@default", googleTask).execute()
                    }
                    val realId = inserted.id
                    if (!realId.isNullOrEmpty()) {
                        _tasks.value = _tasks.value.map {
                            if (it.id == task.id) it.copy(id = realId) else it
                        }
                        saveCachedTasks(_tasks.value)
                    }
                } catch (e: Exception) {
                    Log.e("GoogleTasksManager", "Error restoring task remotely", e)
                }
            }
        }
    }

    private fun saveCachedTasks(list: List<TaskModel>) {
        try {
            val jsonArray = JSONArray()
            list.forEach { item ->
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("completed", item.completed)
                }
                jsonArray.put(obj)
            }
            prefs.edit().putString(KEY_CACHED_TASKS, jsonArray.toString()).apply()
        } catch (e: Exception) {
            Log.e("GoogleTasksManager", "Error caching tasks", e)
        }
    }

    private fun parseTasksJson(jsonStr: String): List<TaskModel> {
        return try {
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<TaskModel>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    TaskModel(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        completed = obj.optBoolean("completed", false)
                    )
                )
            }
            list
        } catch (e: Exception) {
            Log.e("GoogleTasksManager", "Error parsing cached tasks", e)
            getDefaultTasks()
        }
    }

    private fun getDefaultTasks(): List<TaskModel> {
        return listOf(
            TaskModel("1", "Deep Focus Session", false),
            TaskModel("2", "Review Project Specs", false),
            TaskModel("3", "Read Architecture Docs", false),
            TaskModel("4", "Evening Wind Down", false),
            TaskModel("c1", "Morning routine & tea", true),
            TaskModel("c2", "Clear priority inbox", true),
            TaskModel("c3", "Team standup sync", true)
        )
    }
}
