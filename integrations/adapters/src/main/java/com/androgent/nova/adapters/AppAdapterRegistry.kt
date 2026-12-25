package com.androgent.nova.adapters

data class AppAdapterSpec(
    val id: String,
    val appName: String,
    val packageName: String,
    val supportedActions: List<String>,
    val integrationMethod: String,
    val permissionsRequired: List<String>,
    val limitations: String
)

object AppAdapterRegistry {
    val defaultAdapters: List<AppAdapterSpec> = listOf(
        AppAdapterSpec(
            id = "whatsapp",
            appName = "WhatsApp",
            packageName = "com.whatsapp",
            supportedActions = listOf("prepare_whatsapp_message", "open_app"),
            integrationMethod = "Android ACTION_SEND intent (user confirms send)",
            permissionsRequired = listOf("None (uses package visibility <queries>)"),
            limitations = "No silent background sending; user manually picks contact if needed and taps Send."
        ),
        AppAdapterSpec(
            id = "youtube",
            appName = "YouTube",
            packageName = "com.google.android.youtube",
            supportedActions = listOf("open_app", "open_deep_link"),
            integrationMethod = "Launcher intent / ACTION_VIEW deep links",
            permissionsRequired = listOf("None"),
            limitations = "Offline playback depends on locally downloaded videos inside YouTube."
        ),
        AppAdapterSpec(
            id = "sms",
            appName = "Default SMS App",
            packageName = "system.sms",
            supportedActions = listOf("prepare_sms_message"),
            integrationMethod = "ACTION_SENDTO smsto: composer intent",
            permissionsRequired = listOf("None (no SEND_SMS required)"),
            limitations = "User confirms sending inside the default SMS app."
        ),
        AppAdapterSpec(
            id = "3d_viewer",
            appName = "3D Modeling / Viewer Apps",
            packageName = "any.gltf.obj.viewer",
            supportedActions = listOf("generate_3d_asset"),
            integrationMethod = "Local procedural OBJ / GLB generation + Android share sheet",
            permissionsRequired = listOf("None (app-private export folder + FileProvider)"),
            limitations = "ANDROGENT generates geometry locally rather than automating internal UI of third-party CAD apps."
        ),
        AppAdapterSpec(
            id = "clock",
            appName = "Clock",
            packageName = "com.google.android.deskclock",
            supportedActions = listOf("create_alarm", "create_timer"),
            integrationMethod = "AlarmClock standard intents",
            permissionsRequired = listOf("com.android.alarm.permission.SET_ALARM"),
            limitations = "Confirmation screen depends on OEM Clock app."
        ),
        AppAdapterSpec(
            id = "calendar",
            appName = "Calendar",
            packageName = "com.google.android.calendar",
            supportedActions = listOf("create_calendar_event"),
            integrationMethod = "CalendarContract ACTION_INSERT intent",
            permissionsRequired = listOf("None (hands off to Calendar editor)"),
            limitations = "User saves the event in the Calendar app."
        )
    )
}
