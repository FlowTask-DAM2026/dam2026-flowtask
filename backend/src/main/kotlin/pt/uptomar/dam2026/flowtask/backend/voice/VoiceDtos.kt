package pt.uptomar.dam2026.flowtask.backend.voice

/** Resposta de `POST /api/voice/transcribe` (ADR-0005, issue #35). */
data class VoiceTranscriptionResponse(
    val texto: String,
)
