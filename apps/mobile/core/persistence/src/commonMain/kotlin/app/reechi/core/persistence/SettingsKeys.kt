package app.reechi.core.persistence

/**
 * Centralised DataStore keys. Adding a new key here documents what we
 * persist, and prevents string typos at the read site.
 */
object SettingsKeys {
    const val LANGUAGE         = "settings.language"
    const val THEME            = "settings.theme"
    const val LOW_DATA_MODE    = "settings.low_data_mode"
    const val ACCESS_TOKEN     = "auth.access_token"
    const val REFRESH_TOKEN    = "auth.refresh_token"
    const val FIREBASE_UID     = "auth.firebase_uid"
    const val USER_ID          = "auth.user_id"
    const val FCM_TOKEN        = "device.fcm_token"
    const val DEVICE_ID        = "device.id"
    const val LAST_DAILY_CLAIM = "rewards.last_daily_claim"
}
