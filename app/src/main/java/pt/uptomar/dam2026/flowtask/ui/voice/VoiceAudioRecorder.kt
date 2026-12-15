package pt.uptomar.dam2026.flowtask.ui.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.io.IOException

/**
 * Contrato de gravação de áudio em AAC/m4a para ficheiro temporário na cache (ADR-0005, issue #37).
 *
 * Isolar o [MediaRecorder] atrás desta interface permite testar a lógica de 30 segundos, limpeza de
 * ficheiros e tratamento de erros em testes unitários JVM.
 */
interface VoiceAudioRecorder {

    /** Inicia a gravação para um ficheiro `.m4a` na cache e devolve o ficheiro de destino. */
    fun start(maxDurationMs: Int = MAX_DURATION_MS, onMaxDurationReached: () -> Unit = {}): File

    /** Termina a gravação ativa e devolve o ficheiro gravado (ou `null` se não houver gravação). */
    fun stop(): File?

    /** Cancela a gravação em curso e apaga o ficheiro temporário. */
    fun cancel()

    /** Apaga um ficheiro de áudio temporário depois de enviado ou descartado (issue #37). */
    fun deleteCachedAudio(file: File?)

    companion object {
        const val MAX_DURATION_SECONDS = 30
        const val MAX_DURATION_MS = MAX_DURATION_SECONDS * 1000
    }
}

/**
 * Implementação Android sobre [MediaRecorder] em formato MPEG-4/AAC (`.m4a`), 16 kHz / 64 kbps,
 * adequado ao Whisper da Groq e sem bibliotecas externas (ADR-0005, ADR-0013, issue #37).
 */
class AndroidVoiceAudioRecorder(
    private val context: Context,
) : VoiceAudioRecorder {

    private var recorder: MediaRecorder? = null
    private var activeFile: File? = null

    override fun start(maxDurationMs: Int, onMaxDurationReached: () -> Unit): File {
        cancel()
        val outputFile = File(context.cacheDir, "voice_command_${System.currentTimeMillis()}.m4a")
        val mediaRecorder = createMediaRecorder(context)
        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setAudioSamplingRate(SAMPLE_RATE_HZ)
            mediaRecorder.setAudioEncodingBitRate(BIT_RATE_BPS)
            mediaRecorder.setMaxDuration(maxDurationMs)
            mediaRecorder.setOutputFile(outputFile.absolutePath)
            mediaRecorder.setOnInfoListener { _, what, _ ->
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) {
                    onMaxDurationReached()
                }
            }
            mediaRecorder.prepare()
            mediaRecorder.start()
            recorder = mediaRecorder
            activeFile = outputFile
            return outputFile
        } catch (ex: RuntimeException) {
            mediaRecorder.release()
            deleteCachedAudio(outputFile)
            throw IOException("Falha ao iniciar o MediaRecorder.", ex)
        } catch (ex: IOException) {
            mediaRecorder.release()
            deleteCachedAudio(outputFile)
            throw ex
        }
    }

    override fun stop(): File? {
        val current = recorder ?: return null
        val file = activeFile
        recorder = null
        activeFile = null
        return try {
            current.stop()
            file
        } catch (_: RuntimeException) {
            // Gravações demasiado curtas podem lançar RuntimeException no stop().
            deleteCachedAudio(file)
            null
        } finally {
            current.release()
        }
    }

    override fun cancel() {
        val current = recorder
        val file = activeFile
        recorder = null
        activeFile = null
        if (current != null) {
            runCatching { current.stop() }
            current.release()
        }
        deleteCachedAudio(file)
    }

    override fun deleteCachedAudio(file: File?) {
        if (file != null && file.exists()) {
            file.delete()
        }
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(context: Context): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            MediaRecorder()
        }

    companion object {
        private const val SAMPLE_RATE_HZ = 16_000
        private const val BIT_RATE_BPS = 64_000
    }
}
