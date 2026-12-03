# CruzContigo · Android

Versión de CruzContigo para Android con Kotlin y Jetpack Compose. Usa la misma API que la app de iOS.

## Requisitos

- Android Studio con **Android SDK Platform 37.0**, **Build-Tools 36 o 37**, **Platform-Tools** y **Emulator**.
- Una imagen de emulador ARM64, por ejemplo API 36 con Google APIs. La app funciona desde Android 8.0 (API 26).
- JDK 21 (el que incluye Android Studio también sirve).

## Ejecutar

1. Inicia `CruzContigo_Backend` con `npm run dev`.
2. Abre la carpeta `Android/` en Android Studio y ejecuta `app`.
3. En Debug, la app usa `http://10.0.2.2:3000`, que es el `localhost` de la computadora visto desde el emulador.
   Para usar otra URL, agrégala a `Android/local.properties`:

   ```properties
   CRUZ_API_URL=http://192.168.1.10:3000
   ```

HTTP solo se permite en Debug. Release necesita una URL HTTPS en `CRUZ_API_URL`.

## Pruebas

```bash
./gradlew :app:testDebugUnitTest
```

## Estructura

- `model/`: datos, validaciones y reglas de texto de Frida.
- `service/`: API, cifrado, avisos, bloqueo, dictado, recetas y QR.
- `viewmodel/`: estado de las pantallas y conversación con Frida.
- `ui/tema/` y `ui/componentes/`: colores, tipografía, preferencias y componentes compartidos.
- `ui/pantallas/`: pantallas y navegación.

## Diferencias con iOS

| Función | iOS | Android |
| --- | --- | --- |
| Iconos | SF Symbols | Material (la licencia de SF Symbols no permite usarlos en Android) |
| Letra | San Francisco u OpenDyslexic | La del sistema u OpenDyslexic |
| Frida | Foundation Models, con reglas de respaldo | Gemini Nano (ML Kit GenAI, beta) en los teléfonos compatibles, con las mismas reglas de respaldo |
| Dictado | Reconocimiento en el dispositivo | Reconocimiento en el dispositivo, desde Android 12 y si hay español disponible |
| Recetas | Apple Intelligence o Vision | ML Kit en el dispositivo y reglas locales. El escáner necesita los servicios de Google Play |
| Categoría de recordatorios | `NLEmbedding` | Parecido entre textos, sin IA |
| Siri y Atajos | Abrir Frida, hacer una pregunta y leer los recordatorios de hoy | Accesos directos del ícono para abrir Frida o ver los recordatorios de hoy |
| Contactos del teléfono | Nombre, teléfono y cumpleaños | Nombre y teléfono, sin pedir permiso para leer la agenda |
| Orden de los contactos de emergencia | Arrastrar | Menú con Subir y Bajar |
| Datos guardados | Keychain y protección de archivos | Archivos y token cifrados con Android Keystore, sin respaldo en la nube |

## IA de Frida

En los teléfonos compatibles, Frida usa Gemini Nano para interpretar mensajes y para elegir qué partes del relato van en la nota del diario. El modelo funciona dentro del teléfono: los mensajes no se envían a un servidor para interpretarlos.

- Solo devuelve códigos. La app los valida con las mismas reglas que en iOS, así que el modelo nunca decide qué datos se muestran ni de quién.
- La detección de riesgo y las respuestas de apoyo no dependen del modelo.
- Si el modelo no está disponible, tarda más de 12 segundos, Android limita su uso o la respuesta no es válida, Frida usa sus reglas.
- Si el teléfono necesita descargar el modelo, Frida lo ofrece y solo empieza si la persona acepta.
- Android solo permite usarlo con la app en primer plano y limita cuántas solicitudes hace cada app.
- Como las demás bibliotecas de ML Kit, registra métricas de uso (`FIREBASE_ML_SDK`) para enviarlas a Google. Google indica que las solicitudes y respuestas de la IA se procesan en el teléfono; conviene revisarlo en sus términos antes de publicar la app.

Las instrucciones del modelo están en `model/RespuestaModeloFrida.kt`; la conexión con ML Kit, en `service/GeminiNanoFrida.kt`. Para desactivarlo, quita `FridaDiario.modelo = GeminiNanoFrida` de `CruzContigoApp.kt`.

Los avisos usan alarmas exactas (`USE_EXACT_ALARM`). Antes de publicar en Google Play hay que declarar ese uso.
