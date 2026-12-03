package edu.citywalk

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.*
import java.util.Locale
import java.util.UUID

class Narration(private val context: Context) {
    var playing by mutableStateOf(false)
        private set
    var available by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var currentId: String? = null
    private var closed = false
    private var engine: TextToSpeech? = TextToSpeech(context) { result ->
        main.post {
            if (closed) return@post
            val tts = engine
            if (result == TextToSpeech.SUCCESS && tts != null) {
                val voices = tts.voices.orEmpty().filter { !it.isNetworkConnectionRequired && it.locale.language == "en" && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
                val local = voices.firstOrNull { it.locale == Locale.US } ?: voices.firstOrNull()
                available = local != null && tts.setVoice(local) == TextToSpeech.SUCCESS
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { main.post { if (id == currentId) playing = false } }
                    @Deprecated("Android callback")
                    override fun onError(id: String?) { main.post { if (id == currentId) { playing = false; error = "Narration unavailable on this device." } } }
                })
            }
        }
    }
    fun toggle(stop: Stop) {
        if (playing) { stop(); return }
        error = null
        if (stop.audio != null) {
            val mp = MediaPlayer()
            val started = runCatching {
                context.assets.openFd(stop.audio).use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                mp.setOnCompletionListener { stop() }; mp.prepare(); mp.start()
            }.isSuccess
            if (started) { player = mp; playing = true; return }
            mp.release()
        }
        if (!available) { error = "An installed English voice is needed for offline narration."; return }
        val id = UUID.randomUUID().toString()
        currentId = id
        playing = engine?.speak(stop.description, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.SUCCESS
        if (!playing) error = "Narration unavailable on this device."
    }
    fun stop() { currentId = null; playing = false; error = null; engine?.stop(); player?.release(); player = null }
    fun close() { closed = true; stop(); engine?.shutdown(); engine = null }
}
