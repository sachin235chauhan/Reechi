package com.reechi.domain.model

import kotlinx.serialization.Serializable

/**
 * ISO-639-1 with one custom code: "hien" for Hinglish (Hindi script + English
 * words / English script + Hindi words). Treating it as a first-class language
 * is a deliberate UX bet for the Indian audience.
 */
@Serializable
@JvmInline
value class LanguageCode(val value: String) {
    companion object {
        val EN = LanguageCode("en")
        val HI = LanguageCode("hi")
        val HINGLISH = LanguageCode("hien")
    }
}

data class SupportedLanguage(
    val code: LanguageCode,
    val nativeName: String,   // shown to user in their script
    val englishName: String,
    val isLaunchSupported: Boolean,
) {
    companion object {
        // Phase 3 decision: launch with English, Hindi, Hinglish.
        // Remaining 9 are listed but flagged and surface in v1.1.
        val all: List<SupportedLanguage> = listOf(
            SupportedLanguage(LanguageCode.EN,        "English",   "English",   true),
            SupportedLanguage(LanguageCode.HI,        "हिन्दी",     "Hindi",     true),
            SupportedLanguage(LanguageCode.HINGLISH,  "Hinglish",  "Hinglish",  true),
            SupportedLanguage(LanguageCode("ta"),     "தமிழ்",      "Tamil",     false),
            SupportedLanguage(LanguageCode("te"),     "తెలుగు",     "Telugu",    false),
            SupportedLanguage(LanguageCode("kn"),     "ಕನ್ನಡ",      "Kannada",   false),
            SupportedLanguage(LanguageCode("ml"),     "മലയാളം",     "Malayalam", false),
            SupportedLanguage(LanguageCode("bn"),     "বাংলা",       "Bengali",   false),
            SupportedLanguage(LanguageCode("mr"),     "मराठी",       "Marathi",   false),
            SupportedLanguage(LanguageCode("gu"),     "ગુજરાતી",     "Gujarati",  false),
            SupportedLanguage(LanguageCode("pa"),     "ਪੰਜਾਬੀ",      "Punjabi",   false),
            SupportedLanguage(LanguageCode("or"),     "ଓଡ଼ିଆ",       "Odia",      false),
        )
    }
}
