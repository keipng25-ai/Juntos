# Juntos

App de Android (Kotlin) para dos personas: cada una ve en su celular el nombre de la app que la otra está usando en ese momento.

- Ambos instalan la app, ambos aceptan el permiso y ambos pueden dejar de compartir cuando quieran.
- Mientras se comparte hay una notificación fija visible ("Juntos está activo").
- Solo se envía el **nombre de la app** en uso. Nada de contenido, mensajes ni ubicación.

## Paso 1 · Crear la base de datos gratis (5 min)

1. Entra a https://console.firebase.google.com con tu cuenta de Google → **Agregar proyecto** (desactiva Analytics).
2. En el menú: **Compilación → Realtime Database → Crear base de datos** (cualquier región).
3. Elige **Modo de prueba**. Luego en la pestaña **Reglas** deja:
   ```json
   { "rules": { ".read": true, ".write": true } }
   ```
   y publica. (La "seguridad" es el código secreto que ustedes eligen; usen uno largo e imposible de adivinar.)
4. Copia la URL de la base (arriba, algo como `https://juntos-12345-default-rtdb.firebaseio.com`).
5. Pégala en `app/src/main/java/com/juntos/app/Config.kt`.

## Paso 2 · Obtener el APK (sin instalar nada)

1. Crea un repositorio nuevo en https://github.com (puede ser privado) y sube todo el contenido de esta carpeta.
2. Ve a la pestaña **Actions**. El flujo "Compilar APK" corre solo (tarda ~5 min). Si no, pulsa **Run workflow**.
3. Al terminar, abre la ejecución y descarga **juntos-apk** (un .zip con `app-debug.apk` dentro).

Alternativa: abre la carpeta con Android Studio y usa **Build → Build APK(s)**.

## Paso 3 · Instalar y usar (en ambos celulares)

1. Pasa el `app-debug.apk` a tu novia (WhatsApp, Drive, etc.) y ábranlo en los dos celulares. Android pedirá permitir "instalar apps desconocidas"; si Play Protect avisa, elige "Instalar de todos modos".
2. Abran Juntos, escriban cada uno su nombre y **el mismo código secreto**.
3. Pulsen **Dar acceso a datos de uso**, busquen Juntos y activen el permiso.
4. Permitan las notificaciones y pulsen **Empezar a compartir**.

## Notas

- En algunas marcas (Xiaomi, Samsung, Huawei…) hay que quitar la optimización de batería para Juntos, o el sistema cierra el servicio en segundo plano.
- La app no se reinicia sola tras reiniciar el teléfono: hay que abrirla y pulsar Empezar a compartir.
- Si un día pasan de uso personal a algo más serio, conviene cambiar las reglas de Firebase por autenticación.
