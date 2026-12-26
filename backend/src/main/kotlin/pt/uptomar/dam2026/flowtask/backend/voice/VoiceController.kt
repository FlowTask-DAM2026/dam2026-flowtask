package pt.uptomar.dam2026.flowtask.backend.voice

import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

/**
 * API REST de transcrição de comandos de voz (ADR-0005, issue #35).
 *
 * `POST /api/voice/transcribe` (autenticado): recebe `multipart/form-data` com o campo `audio` e
 * devolve `{ "texto": "..." }`.
 */
@RestController
@RequestMapping("/api/voice")
class VoiceController(
    private val voiceService: VoiceService,
) {

    @PostMapping("/transcribe", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun transcribe(@RequestPart("audio") audio: MultipartFile): VoiceTranscriptionResponse =
        voiceService.transcribe(audio)
}
