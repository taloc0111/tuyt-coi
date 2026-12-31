package com.tuytcoi.tv

import android.content.Context
import android.media.*
import android.os.*
import android.util.Log
import android.view.KeyEvent

@Suppress("DEPRECATION")
class PauseAudio(private val context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var requested = false
    private val listener = AudioManager.OnAudioFocusChangeListener { }
    private val request = if (Build.VERSION.SDK_INT >= 26) {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
            .setOnAudioFocusChangeListener(listener).build()
    } else null

    fun pause() {
        restore(context)
        runCatching {
            val granted = if (Build.VERSION.SDK_INT >= 26) audio.requestAudioFocus(request!!)
                else audio.requestAudioFocus(listener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
            requested = granted == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (BuildConfig.DEBUG) Log.i(TAG, "audioFocus=$granted")
        }.onFailure { Log.w(TAG, "Không lấy được quyền âm thanh", it) }
        send(KeyEvent.KEYCODE_MEDIA_PAUSE)
        handler.postDelayed({
            if (playing()) send(KeyEvent.KEYCODE_MEDIA_STOP)
        }, 300)
        handler.postDelayed({
            if (playing()) muteIfNeeded()
            else if (BuildConfig.DEBUG) Log.i(TAG, "musicActive=false at 600ms")
        }, 600)
    }

    private fun playing() = runCatching { audio.isMusicActive }.getOrDefault(false)

    private fun send(code: Int) {
        val down = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            runCatching {
                audio.dispatchMediaKeyEvent(KeyEvent(down, SystemClock.uptimeMillis(), action, code, 0))
            }.onFailure { Log.w(TAG, "Không thể gửi phím dừng phát", it) }
        }
        if (BuildConfig.DEBUG) Log.i(TAG, KeyEvent.keyCodeToString(code))
    }

    private fun muteIfNeeded() {
        runCatching {
            if (audio.isStreamMute(STREAM) || audio.getStreamVolume(STREAM) == 0 || audio.isVolumeFixed) return
            // Persist ownership before muting so a restarted process can restore sound.
            if (!prefs(context).edit().putBoolean(OWNED, true).commit()) return
            audio.adjustStreamVolume(STREAM, AudioManager.ADJUST_MUTE, 0)
            val muted = audio.isStreamMute(STREAM)
            if (!muted) prefs(context).edit().remove(OWNED).apply()
            if (BuildConfig.DEBUG) Log.i(TAG, "mutedByLock=$muted")
        }.onFailure {
            Log.w(TAG, "Không thể tắt tiếng", it)
            restore(context)
        }
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        restore(context)
        if (!requested) return
        requested = false
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) audio.abandonAudioFocusRequest(request!!)
            else audio.abandonAudioFocus(listener)
        }.onFailure { Log.w(TAG, "Không thể trả quyền âm thanh", it) }
    }

    companion object {
        private const val STREAM = AudioManager.STREAM_MUSIC
        private const val OWNED = "mutedByLock"
        private fun prefs(c: Context) = c.getSharedPreferences("audio", Context.MODE_PRIVATE)

        fun restore(c: Context) {
            val p = prefs(c)
            if (!p.getBoolean(OWNED, false)) return
            runCatching {
                val audio = c.getSystemService(AudioManager::class.java)
                if (audio.isStreamMute(STREAM)) audio.adjustStreamVolume(STREAM, AudioManager.ADJUST_UNMUTE, 0)
                if (!audio.isStreamMute(STREAM)) p.edit().remove(OWNED).apply()
                else Log.w(TAG, "TV chưa cho phép bật lại âm thanh")
            }.onFailure { Log.w(TAG, "Không thể bật lại âm thanh", it) }
        }
    }
}
