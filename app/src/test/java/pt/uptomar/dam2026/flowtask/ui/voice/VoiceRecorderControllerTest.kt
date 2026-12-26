package pt.uptomar.dam2026.flowtask.ui.voice

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import pt.uptomar.dam2026.flowtask.R

/** Issue 5.4 (#37): gravação, paragem automática aos 30 segundos e limpeza do ficheiro na cache. */
class VoiceRecorderControllerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `auto stops at 30 seconds and deletes cached audio after sending`() {
        val fake = FakeVoiceAudioRecorder(tempFolder.newFolder())
        val controller = VoiceRecorderController(fake, maxDurationSeconds = 30)

        controller.startRecording()
        assertEquals(VoiceRecordingState.Recording(0, 30), controller.state.value)

        repeat(29) { controller.onTickSecond() }
        assertEquals(VoiceRecordingState.Recording(29, 30), controller.state.value)

        controller.onTickSecond()
        val recorded = controller.state.value as VoiceRecordingState.Recorded
        assertEquals(30, recorded.durationSeconds)
        assertTrue(recorded.reachedMaxDuration)
        assertTrue(recorded.audioFile.exists())

        controller.onAudioSent(recorded.audioFile)
        assertFalse(recorded.audioFile.exists())
        assertEquals(VoiceRecordingState.Idle, controller.state.value)
    }

    @Test
    fun `handles empty audio file and start failure without crashing`() {
        val emptyFake = FakeVoiceAudioRecorder(tempFolder.newFolder(), writeBytes = false)
        val controller = VoiceRecorderController(emptyFake)

        controller.startRecording()
        controller.stopRecording()
        assertEquals(VoiceRecordingState.Error(R.string.voice_recorder_error_empty), controller.state.value)

        val failingFake = FakeVoiceAudioRecorder(tempFolder.newFolder(), failOnStart = true)
        val failingController = VoiceRecorderController(failingFake)
        failingController.startRecording()
        assertEquals(VoiceRecordingState.Error(R.string.voice_recorder_error_start), failingController.state.value)
    }

    @Test
    fun `formats recording timer as MM-SS`() {
        assertEquals("00:00", formatRecordingDuration(0))
        assertEquals("00:09", formatRecordingDuration(9))
        assertEquals("00:30", formatRecordingDuration(30))
    }

    private class FakeVoiceAudioRecorder(
        private val dir: File,
        private val writeBytes: Boolean = true,
        private val failOnStart: Boolean = false,
    ) : VoiceAudioRecorder {
        private var currentFile: File? = null

        override fun start(maxDurationMs: Int, onMaxDurationReached: () -> Unit): File {
            if (failOnStart) throw IOException("Sem microfone")
            val file = File(dir, "cmd_${System.nanoTime()}.m4a")
            if (writeBytes) file.writeBytes(byteArrayOf(1, 2, 3, 4)) else file.createNewFile()
            currentFile = file
            return file
        }

        override fun stop(): File? = currentFile.also { currentFile = null }

        override fun cancel() {
            deleteCachedAudio(currentFile)
            currentFile = null
        }

        override fun deleteCachedAudio(file: File?) {
            file?.delete()
        }
    }
}
