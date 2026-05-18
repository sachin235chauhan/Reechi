package app.reechi.core.voice

actual class VoiceFactory {
    actual fun create(appId: String): Voice = StubVoice
        // Replaced by AgoraVoiceIos in Phase 5.
}
