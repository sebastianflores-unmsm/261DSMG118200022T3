# Configuracion Firebase + GitHub

1. Crea un proyecto en Firebase Console y agrega una app Android con paquete `com.example.firebase_dsm`.
2. Descarga `google-services.json` y colocalo en `app/google-services.json`.
3. En Firebase Authentication:
   - Habilita `Anonymous`.
   - Habilita `GitHub`.
4. En GitHub:
   - Crea una OAuth App.
   - Usa como callback URL la URL que Firebase te muestra para GitHub provider.
   - Copia Client ID y Client Secret en Firebase Authentication -> GitHub.
5. Sincroniza Gradle y ejecuta la app.

## Notas de uso

- La app guarda habitos por fecha en Firestore: `users/{uid}/habitEntries/{yyyy-MM-dd}`.
- El campo de token GitHub vincula la cuenta anonima con un credential de GitHub en Firebase Auth.
- Para produccion, reemplaza la captura manual de token por flujo OAuth nativo o web seguro.
