package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlarmChain
import com.example.data.AlarmPreferences
import com.example.data.AlarmRepository
import com.example.data.AppDatabase
import com.example.service.AlarmScheduler
import com.example.service.AlarmService
import com.example.ui.mission.AlarmMissionActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class StopwatchLap(
    val lapNumber: Int,
    val lapDurationMs: Long,
    val totalTimeMs: Long
)

class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AlarmRepository
    val allChains: StateFlow<List<AlarmChain>>

    private val _canScheduleExact = MutableStateFlow(true)
    val canScheduleExact: StateFlow<Boolean> = _canScheduleExact.asStateFlow()

    val isRinging: StateFlow<Boolean> = AlarmService.isRinging

    // --- Settings / Alarm Tone State ---
    private val _alarmToneTitle = MutableStateFlow(AlarmPreferences.getAlarmToneTitle(application))
    val alarmToneTitle: StateFlow<String> = _alarmToneTitle.asStateFlow()

    private val _alarmToneUri = MutableStateFlow(AlarmPreferences.getAlarmToneUri(application))
    val alarmToneUri: StateFlow<Uri?> = _alarmToneUri.asStateFlow()

    private val _isPreviewingTone = MutableStateFlow(false)
    val isPreviewingTone: StateFlow<Boolean> = _isPreviewingTone.asStateFlow()

    private var previewMediaPlayer: MediaPlayer? = null

    // --- Stopwatch State ---
    private val _stopwatchElapsedMs = MutableStateFlow(0L)
    val stopwatchElapsedMs: StateFlow<Long> = _stopwatchElapsedMs.asStateFlow()

    private val _stopwatchRunning = MutableStateFlow(false)
    val stopwatchRunning: StateFlow<Boolean> = _stopwatchRunning.asStateFlow()

    private val _stopwatchLaps = MutableStateFlow<List<StopwatchLap>>(emptyList())
    val stopwatchLaps: StateFlow<List<StopwatchLap>> = _stopwatchLaps.asStateFlow()

    private var stopwatchJob: Job? = null
    private var stopwatchBaseTimeMs = 0L
    private var stopwatchAccumulatedMs = 0L
    private var lastLapTotalMs = 0L

    // --- Timer State ---
    private val _timerTotalMs = MutableStateFlow(5 * 60 * 1000L)
    val timerTotalMs: StateFlow<Long> = _timerTotalMs.asStateFlow()

    private val _timerRemainingMs = MutableStateFlow(5 * 60 * 1000L)
    val timerRemainingMs: StateFlow<Long> = _timerRemainingMs.asStateFlow()

    private val _timerRunning = MutableStateFlow(false)
    val timerRunning: StateFlow<Boolean> = _timerRunning.asStateFlow()

    private val _timerFinished = MutableStateFlow(false)
    val timerFinished: StateFlow<Boolean> = _timerFinished.asStateFlow()

    private var timerJob: Job? = null
    private var timerEndTimeMs = 0L
    private var timerMediaPlayer: MediaPlayer? = null
    private var timerVibrator: Vibrator? = null

    init {
        val db = AppDatabase.getDatabase(application)
        repository = AlarmRepository(db.alarmDao())
        allChains = repository.allChains.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        checkExactAlarmPermission()

        // Seed one starter alarm only on the very first launch, then sync OS AlarmManager
        viewModelScope.launch(Dispatchers.IO) {
            if (!AlarmPreferences.hasSeededDefault(application) && repository.getChainCount() == 0) {
                val defaultChain = AlarmChain(
                    label = "Alarm",
                    startHour = 7,
                    startMinute = 0,
                    intervalMinutes = 5,
                    alarmCount = 5,
                    isEnabled = true,
                    repeatDays = "SAT,SUN,MON,TUE,WED,THU,FRI",
                    isMathDismissalEnabled = true,
                    mathProblemCount = 3,
                    mathDifficulty = "MEDIUM"
                )
                repository.insertChain(defaultChain)
                AlarmPreferences.markSeededDefault(application)
            }
            val enabledChains = repository.getEnabledChains()
            AlarmScheduler.syncAllChains(getApplication(), enabledChains)
        }
    }

    fun checkExactAlarmPermission() {
        _canScheduleExact.value = AlarmScheduler.canScheduleExact(getApplication())
    }

    fun toggleChain(chain: AlarmChain) {
        val updated = chain.copy(isEnabled = !chain.isEnabled)
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateChain(updated)
            if (updated.isEnabled) {
                AlarmScheduler.scheduleChain(getApplication(), updated)
            } else {
                AlarmScheduler.cancelChain(getApplication(), chain)
                AlarmService.dismissTurnOffNotification(getApplication())
            }
        }
    }

    fun saveChain(chain: AlarmChain, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmService.dismissTurnOffNotification(getApplication())
            if (chain.id == 0L) {
                val newId = repository.insertChain(chain)
                val saved = chain.copy(id = newId)
                if (saved.isEnabled) {
                    AlarmScheduler.scheduleChain(getApplication(), saved)
                }
            } else {
                repository.updateChain(chain)
                AlarmScheduler.cancelChain(getApplication(), chain)
                if (chain.isEnabled) {
                    AlarmScheduler.scheduleChain(getApplication(), chain)
                }
            }
            withContext(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun deleteChain(chain: AlarmChain, onComplete: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            AlarmScheduler.cancelChain(getApplication(), chain)
            AlarmService.dismissTurnOffNotification(getApplication())
            repository.deleteChain(chain)
            withContext(Dispatchers.Main) {
                onComplete()
            }
        }
    }

    fun openActiveAlarmMission(context: Context, chain: AlarmChain?) {
        val mathCount = chain?.mathProblemCount ?: 3
        val mathDiff = chain?.mathDifficulty ?: "MEDIUM"
        val startH = chain?.startHour ?: 7
        val startM = chain?.startMinute ?: 0
        val subs = chain?.calculateSubAlarms().orEmpty()

        val intent = Intent(context, AlarmMissionActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_CHAIN_ID, chain?.id ?: -1L)
            putExtra(AlarmScheduler.EXTRA_CHAIN_LABEL, "IZ Onek Alarm")
            putExtra(AlarmScheduler.EXTRA_SUB_INDEX, 1)
            putExtra(AlarmScheduler.EXTRA_TOTAL_COUNT, subs.size.coerceAtLeast(1))
            putExtra(AlarmScheduler.EXTRA_HOUR, startH)
            putExtra(AlarmScheduler.EXTRA_MINUTE, startM)
            putExtra(AlarmScheduler.EXTRA_MATH_ENABLED, true)
            putExtra(AlarmScheduler.EXTRA_MATH_COUNT, mathCount)
            putExtra(AlarmScheduler.EXTRA_MATH_DIFFICULTY, mathDiff)
            putExtra(AlarmScheduler.EXTRA_REMINDER_NOTE, chain?.reminderNote ?: "")
            putExtra(AlarmScheduler.EXTRA_NEXT_ALARM_TIME, subs.getOrNull(1)?.timeFormatted ?: "")
        }
        context.startActivity(intent)
    }

    // --- Settings / Alarm Tone Actions ---

    fun updateAlarmTone(uri: Uri?) {
        val context: Context = getApplication()
        stopPreviewTone()
        val resolvedTitle = if (uri != null) {
            try {
                RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Custom Alarm Tone"
            } catch (_: Exception) {
                "Custom Alarm Tone"
            }
        } else {
            null
        }
        AlarmPreferences.setAlarmTone(context, uri, resolvedTitle)
        _alarmToneUri.value = AlarmPreferences.getAlarmToneUri(context)
        _alarmToneTitle.value = AlarmPreferences.getAlarmToneTitle(context)
    }

    fun togglePreviewTone() {
        if (_isPreviewingTone.value) {
            stopPreviewTone()
            return
        }
        val context: Context = getApplication()
        val uri = _alarmToneUri.value ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (uri == null) return

        try {
            previewMediaPlayer?.release()
            previewMediaPlayer = MediaPlayer().apply {
                setDataSource(context, uri)
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                isLooping = false
                setOnCompletionListener {
                    _isPreviewingTone.value = false
                }
                prepare()
                start()
            }
            _isPreviewingTone.value = true
        } catch (_: Exception) {
            _isPreviewingTone.value = false
        }
    }

    fun stopPreviewTone() {
        try {
            previewMediaPlayer?.stop()
            previewMediaPlayer?.release()
            previewMediaPlayer = null
        } catch (_: Exception) {
        }
        _isPreviewingTone.value = false
    }

    // --- Stopwatch Actions ---

    fun toggleStopwatch() {
        if (_stopwatchRunning.value) {
            stopwatchAccumulatedMs = _stopwatchElapsedMs.value
            _stopwatchRunning.value = false
            stopwatchJob?.cancel()
        } else {
            stopwatchBaseTimeMs = System.currentTimeMillis()
            _stopwatchRunning.value = true
            stopwatchJob?.cancel()
            stopwatchJob = viewModelScope.launch {
                while (_stopwatchRunning.value) {
                    val now = System.currentTimeMillis()
                    _stopwatchElapsedMs.value = stopwatchAccumulatedMs + (now - stopwatchBaseTimeMs)
                    delay(25L)
                }
            }
        }
    }

    fun lapStopwatch() {
        if (!_stopwatchRunning.value) return
        val total = _stopwatchElapsedMs.value
        val lapDelta = (total - lastLapTotalMs).coerceAtLeast(0L)
        lastLapTotalMs = total
        val nextNum = _stopwatchLaps.value.size + 1
        val newLap = StopwatchLap(
            lapNumber = nextNum,
            lapDurationMs = lapDelta,
            totalTimeMs = total
        )
        _stopwatchLaps.value = listOf(newLap) + _stopwatchLaps.value
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        _stopwatchRunning.value = false
        stopwatchAccumulatedMs = 0L
        lastLapTotalMs = 0L
        _stopwatchElapsedMs.value = 0L
        _stopwatchLaps.value = emptyList()
    }

    // --- Timer Actions ---

    fun setTimerDuration(minutes: Int, seconds: Int = 0) {
        if (_timerRunning.value) return
        stopTimerAlert()
        _timerFinished.value = false
        val totalMs = ((minutes * 60L) + seconds) * 1000L
        val safeTotal = totalMs.coerceAtLeast(1000L)
        _timerTotalMs.value = safeTotal
        _timerRemainingMs.value = safeTotal
    }

    fun adjustTimerSeconds(deltaSeconds: Int) {
        if (_timerRunning.value) return
        stopTimerAlert()
        _timerFinished.value = false
        val updated = (_timerRemainingMs.value + deltaSeconds * 1000L)
            .coerceIn(5_000L, 99 * 60 * 1000L)
        _timerTotalMs.value = updated
        _timerRemainingMs.value = updated
    }

    fun toggleTimer() {
        if (_timerFinished.value) {
            dismissFinishedTimer()
            return
        }
        if (_timerRunning.value) {
            _timerRunning.value = false
            timerJob?.cancel()
        } else {
            if (_timerRemainingMs.value <= 0L) {
                _timerRemainingMs.value = _timerTotalMs.value
            }
            timerEndTimeMs = System.currentTimeMillis() + _timerRemainingMs.value
            _timerRunning.value = true
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_timerRunning.value) {
                    val remaining = timerEndTimeMs - System.currentTimeMillis()
                    if (remaining <= 0L) {
                        _timerRemainingMs.value = 0L
                        _timerRunning.value = false
                        _timerFinished.value = true
                        startTimerAlert()
                        break
                    } else {
                        _timerRemainingMs.value = remaining
                    }
                    delay(100L)
                }
            }
        }
    }

    fun addOneMinuteToTimer() {
        val extra = 60_000L
        _timerTotalMs.value += extra
        _timerRemainingMs.value += extra
        if (_timerRunning.value) {
            timerEndTimeMs += extra
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        stopTimerAlert()
        _timerRunning.value = false
        _timerFinished.value = false
        _timerRemainingMs.value = _timerTotalMs.value
    }

    fun dismissFinishedTimer() {
        stopTimerAlert()
        _timerFinished.value = false
        _timerRemainingMs.value = _timerTotalMs.value
    }

    private fun startTimerAlert() {
        val context: Context = getApplication()
        try {
            val uri = AlarmPreferences.getAlarmToneUri(context)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            if (uri != null) {
                timerMediaPlayer?.release()
                timerMediaPlayer = MediaPlayer().apply {
                    setDataSource(context, uri)
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    isLooping = true
                    prepare()
                    start()
                }
            }
        } catch (_: Exception) {
        }

        try {
            val pattern = longArrayOf(0, 500, 300, 500, 300)
            @Suppress("DEPRECATION")
            timerVibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                timerVibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                timerVibrator?.vibrate(pattern, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopTimerAlert() {
        try {
            timerMediaPlayer?.stop()
            timerMediaPlayer?.release()
            timerMediaPlayer = null
        } catch (_: Exception) {
        }
        try {
            timerVibrator?.cancel()
            timerVibrator = null
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        stopwatchJob?.cancel()
        timerJob?.cancel()
        stopTimerAlert()
        stopPreviewTone()
        super.onCleared()
    }
}
