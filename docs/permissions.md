# Permissions

| Permission | Purpose |
| --- | --- |
| `android.permission.health.WRITE_STEPS` | Write generated step totals to Health Connect after user consent. |
| `android.permission.ACTIVITY_RECOGNITION` | Android prerequisite for the health foreground service. It is not used to read hardware step events. |
| `android.permission.FOREGROUND_SERVICE` | Run the user-started foreground service. |
| `android.permission.FOREGROUND_SERVICE_HEALTH` | Declare the Android 14+ health foreground-service type. |
| `android.permission.POST_NOTIFICATIONS` | Show the persistent tracking notification on Android 13+. |

The app does not request `INTERNET`, location, body-sensor, or Health Connect read permissions.

Health Connect access can be revoked at any time. The app must check the write permission before starting a session and handle write failures if access is revoked while a session is active.

On Android 10–13, install or update the Health Connect provider app. On Android 14 and later, Health Connect is provided by the system module.
