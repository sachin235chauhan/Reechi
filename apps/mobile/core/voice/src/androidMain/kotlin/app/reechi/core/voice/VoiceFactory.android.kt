package app.reechi.core.voice

actual class VoiceFactory {
    actual fun create(appId: String): Voice = StubVoice
        // Replaced by AgoraVoiceAndroid in Phase 5 once we wire the Agora SDK.
}
