package com.nexo.family

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Rational
import android.view.ViewGroup
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.nexo.family.ui.screens.CallOverlay
import org.jitsi.meet.sdk.BroadcastIntentHelper
import org.jitsi.meet.sdk.JitsiMeetActivity

/**
 * Окно разговора: картинку и звук ведёт Jitsi, а интерфейс (имя, таймер, кнопки)
 * нарисован поверх него в стиле Telegram и цветах NEXO.
 */
class CallActivity : JitsiMeetActivity() {

    companion object {
        const val EXTRA_TITLE = "nexo_call_title"
        const val EXTRA_VIDEO = "nexo_call_video"
        const val EXTRA_CALLER = "nexo_call_is_caller"
        private const val ACTION_JOINED = "org.jitsi.meet.CONFERENCE_JOINED"
        private const val ACTION_PARTICIPANT_JOINED = "org.jitsi.meet.PARTICIPANT_JOINED"
        private const val ACTION_PARTICIPANT_LEFT = "org.jitsi.meet.PARTICIPANT_LEFT"
        private const val ACTION_PIP_HANGUP = "com.nexo.family.PIP_HANGUP"
    }

    private var joined by mutableStateOf(false)
    private var participants by mutableIntStateOf(0)
    private var connectedAt by mutableLongStateOf(0L)
    private var micMuted by mutableStateOf(false)
    private var videoOff by mutableStateOf(false)
    private var speakerOn by mutableStateOf(false)
    private var startedAt = 0L
    private var isCaller = true
    private var isVideoCall = false
    private var inPip by mutableStateOf(false)

    private val pipHangupReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            hangUp()
        }
    }

    private fun hangUp() {
        sendToJitsi(BroadcastIntentHelper.buildHangUpIntent())
        Handler(Looper.getMainLooper()).postDelayed({
            if (!isFinishing) finish()
        }, 700)
    }

    /** Мини-окно поверх других приложений (картинка в картинке). */
    private fun enterPip() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || isFinishing || isInPictureInPictureMode) return
        try {
            val hangup = PendingIntent.getBroadcast(
                this, 71,
                Intent(ACTION_PIP_HANGUP).setPackage(packageName),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val action = RemoteAction(
                Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel),
                "Завершить", "Завершить звонок", hangup
            )
            val ratio = if (isVideoCall) Rational(9, 16) else Rational(3, 4)
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(ratio)
                    .setActions(listOf(action))
                    .build()
            )
        } catch (_: Throwable) {
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        enterPip()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    private val callEvents = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            try {
                when (intent?.action) {
                    ACTION_JOINED -> {
                        joined = true
                        if (isCaller) startRingback()
                        // Принявший звонок заходит, когда звонящий уже в комнате: считаем соединение установленным
                        if (!isCaller && connectedAt == 0L) connectedAt = SystemClock.elapsedRealtime()
                    }
                    ACTION_PARTICIPANT_JOINED -> {
                        stopRingback()
                        joined = true
                        participants += 1
                        if (connectedAt == 0L) connectedAt = SystemClock.elapsedRealtime()
                    }
                    ACTION_PARTICIPANT_LEFT -> participants = maxOf(0, participants - 1)
                }
            } catch (_: Throwable) {
            }
        }
    }

    private var tone: ToneGenerator? = null
    private val ringbackHandler = Handler(Looper.getMainLooper())

    /** Гудки у звонящего, пока собеседник не ответил (не дольше 45 секунд). */
    private fun startRingback() {
        if (tone != null || !isCaller) return
        try {
            tone = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 70).also {
                it.startTone(ToneGenerator.TONE_SUP_RINGTONE)
            }
            ringbackHandler.postDelayed({ stopRingback() }, 45_000)
        } catch (_: Throwable) {
            tone = null
        }
    }

    private fun stopRingback() {
        ringbackHandler.removeCallbacksAndMessages(null)
        try {
            tone?.stopTone()
            tone?.release()
        } catch (_: Throwable) {
        }
        tone = null
    }

    /**
     * Переключает аудиомаршрут звонка, используя системный API маршрутизации Android.
     * На Android 12+ применяем CommunicationDevice API, на старых версиях — SCO fallback.
     */
    @Suppress("DEPRECATION")
    private fun setCallAudioRoute(useSpeaker: Boolean) {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = audioManager.availableCommunicationDevices
            val bluetoothDevice = devices.firstOrNull {
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET
            }
            val earpiece = devices.firstOrNull {
                it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            }
            val speaker = devices.firstOrNull {
                it.type == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            }
            val target = if (useSpeaker) speaker else bluetoothDevice ?: earpiece ?: speaker

            if (target != null && audioManager.setCommunicationDevice(target)) {
                return
            }
        }

        // Android 8–11: выключаем предыдущий маршрут перед включением нового.
        if (useSpeaker) {
            audioManager.stopBluetoothSco()
            audioManager.isBluetoothScoOn = false
            audioManager.isSpeakerphoneOn = true
        } else {
            audioManager.isSpeakerphoneOn = false
            val hasBluetoothHeadset = audioManager
                .getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .any { it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO }
            if (hasBluetoothHeadset) {
                audioManager.startBluetoothSco()
                audioManager.isBluetoothScoOn = true
            } else {
                audioManager.stopBluetoothSco()
                audioManager.isBluetoothScoOn = false
            }
        }
    }

    private fun sendToJitsi(intent: Intent) {
        try {
            LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
        } catch (_: Throwable) {
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startedAt = SystemClock.elapsedRealtime()

        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Звонок"
        val isVideo = intent.getBooleanExtra(EXTRA_VIDEO, false)
        isCaller = intent.getBooleanExtra(EXTRA_CALLER, true)
        isVideoCall = isVideo
        ContextCompat.registerReceiver(
            this, pipHangupReceiver, IntentFilter(ACTION_PIP_HANGUP), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        speakerOn = isVideo

        val filter = IntentFilter().apply {
            addAction(ACTION_JOINED)
            addAction(ACTION_PARTICIPANT_JOINED)
            addAction(ACTION_PARTICIPANT_LEFT)
        }
        LocalBroadcastManager.getInstance(this).registerReceiver(callEvents, filter)

        val overlay = ComposeView(this).apply {
            setContent {
                CallOverlay(
                    title = title,
                    isVideo = isVideo,
                    joined = joined,
                    participants = participants,
                    connectedAt = connectedAt,
                    startedAt = startedAt,
                    micMuted = micMuted,
                    videoOff = videoOff,
                    speakerOn = speakerOn,
                    onMic = {
                        micMuted = !micMuted
                        sendToJitsi(BroadcastIntentHelper.buildSetAudioMutedIntent(micMuted))
                    },
                    onVideo = {
                        videoOff = !videoOff
                        sendToJitsi(BroadcastIntentHelper.buildSetVideoMutedIntent(videoOff))
                    },
                    onFlip = { sendToJitsi(BroadcastIntentHelper.buildToggleCameraIntent()) },
                    onSpeaker = {
                        speakerOn = !speakerOn
                        try {
                            setCallAudioRoute(speakerOn)
                        } catch (_: Throwable) {
                        }
                    },
                    onShown = { com.nexo.family.ui.theme.ChatPrefs.markCallShown(applicationContext) },
                    inPip = inPip,
                    onMinimize = { enterPip() },
                    onEnd = { hangUp() }
                )
            }
        }
        addContentView(
            overlay,
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
    }

    override fun onDestroy() {
        stopRingback()
        try {
            unregisterReceiver(pipHangupReceiver)
        } catch (_: Throwable) {
        }
        try {
            LocalBroadcastManager.getInstance(this).unregisterReceiver(callEvents)
        } catch (_: Throwable) {
        }
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                audioManager.stopBluetoothSco()
                audioManager.isBluetoothScoOn = false
                audioManager.isSpeakerphoneOn = false
            }
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }
}
