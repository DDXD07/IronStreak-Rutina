# Publicar IronStreak en Google Play

Guía paso a paso y textos listos para copiar.

## 0. Antes de empezar

1. **Cuenta de desarrollador**: créala en <https://play.google.com/console> (pago único de registro y verificación de identidad).
2. **Secretos de firma en GitHub**: abre el repositorio → **Settings → Secrets and variables → Actions → New repository secret** y crea los 4 secretos del archivo `Claves-de-firma-IronStreak.txt` (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
3. Ve a **Actions → Compilar IronStreak → Run workflow**. Al terminar, en **Artifacts** aparecerá **IronStreak-GooglePlay-AAB**: ese `.aab` es el que se sube a Google Play.

> Guarda `ironstreak-upload.jks` y su contraseña en un lugar seguro (no en el repositorio). Google Play guarda la clave definitiva con *Firma de apps de Play*; esta es tu clave de subida.

## 1. Crear la app en Play Console

- **Nombre**: IronStreak: Rutina Diaria
- **Idioma predeterminado**: Español (es-ES) o Español (Latinoamérica)
- **App o juego**: App · **Gratis o de pago**: Gratis (con compras dentro de la app)

## 2. Ficha de Play Store

**Nombre (máx. 30)**
```
IronStreak: Rutina Diaria
```

**Descripción breve (máx. 80)**
```
Tu rutina de ejercicios diaria con alarma, cronómetro y animaciones de técnica.
```

**Descripción completa**
```
IronStreak te ayuda a crear el hábito de entrenar cada día, sin complicaciones.

💪 TU RUTINA, A TU MEDIDA
• Más de 200 ejercicios clasificados por músculo: pecho, espalda, hombros, brazos, abdomen, glúteos, piernas, cardio, movilidad y más.
• Elige cuántas repeticiones, segundos o minutos harás de cada uno.
• Decide qué días de la semana toca cada ejercicio.

⏰ RECORDATORIO Y ALARMA QUE NO PUEDES IGNORAR
• Recibe un aviso diario a la hora que elijas.
• Si no entrenas, suena una alarma que solo se apaga cuando marcas que hiciste un ejercicio.

▶ APRENDE CADA MOVIMIENTO
• Animación en bucle de cómo se hace cada ejercicio, con consejos de técnica.
• Cronómetro para los ejercicios por tiempo, con cuenta atrás y avisos sonoros.

🌸 SUELO PÉLVICO Y KEGEL
• Ejercicios de suelo pélvico con temporizador guiado «contrae / relaja».

🗓 TU SEMANA DE UN VISTAZO
• Progreso diario de la semana con anillos por día.
• Cada lunes la semana se guarda en tu historial y empieza una nueva.

✨ IRONSTREAK PRO (pago único, opcional)
• 7 temas de color
• Estadísticas: rachas, tiempo entrenado y músculos que más trabajas
• Historial completo de todas tus semanas
• Copia de seguridad para cambiar de móvil

🔒 PRIVADO DE VERDAD
Sin anuncios, sin cuenta y sin enviar tus datos a ningún sitio: todo se guarda en tu teléfono.

IronStreak es una app de bienestar y no sustituye el consejo médico.
```

**Gráficos** (carpeta `play/`)
- Icono: `play/icono-512.png`
- Gráfico destacado: `play/grafico-destacado-1024x500.png`
- Capturas: haz entre 4 y 8 capturas del móvil (inicio, catálogo, animación de un ejercicio, Mi semana, alarma).

**Categoría**: Salud y bienestar · **Etiquetas**: Fitness, Ejercicio en casa, Hábitos

**Política de privacidad (URL)**
```
https://github.com/DDXD07/IronStreak-Rutina/blob/main/PRIVACY.md
```

## 3. Contenido de la app (formularios obligatorios)

| Formulario | Qué responder |
|---|---|
| Política de privacidad | La URL de arriba |
| Anuncios | **No** contiene anuncios |
| Acceso a la app | Todas las funciones disponibles sin restricciones (no hace falta cuenta) |
| Clasificación de contenido | Cuestionario: categoría «Utilidad, productividad, comunicación u otra», sin violencia, sin contenido sexual, sin interacción entre usuarios |
| Público objetivo | **18 años o más** |
| Seguridad de los datos | **No se recopilan ni se comparten datos**. Los datos se guardan solo en el dispositivo. Las compras las procesa Google Play |
| Apps de salud | Marcar **Actividad física y fitness**. No es un dispositivo médico |
| Permisos de alarma exacta | Recordatorio y alarma a la hora elegida por el usuario (el usuario concede el permiso en Ajustes) |
| Intent de pantalla completa | Mostrar la alarma de entrenamiento con el teléfono bloqueado |
| Servicio en primer plano (reproducción multimedia) | Reproducir el sonido de la alarma hasta que el usuario la apague. Puede pedir un vídeo corto mostrando la alarma |

## 4. Productos de compra (Monetizar → Productos → Productos integrados)

Crea estos productos **con estos IDs exactos** (la app los busca así):

| ID del producto | Nombre | Tipo | Precio sugerido |
|---|---|---|---|
| `ironstreak_pro` | IronStreak Pro | Compra única | 3,99 USD |
| `tip_small` | Propina pequeña ☕ | Consumible | 0,99 USD |
| `tip_medium` | Propina mediana 🥤 | Consumible | 2,99 USD |
| `tip_large` | Propina grande 🍕 | Consumible | 4,99 USD |

Para cobrar necesitas configurar un **perfil de pagos** en Play Console.

## 5. Pruebas y lanzamiento

1. **Prueba interna** (opcional, inmediata): sube el `.aab`, añade tu correo como tester y prueba las compras con una **cuenta de prueba de licencias** (Configuración → Pruebas de licencias): así no se cobra de verdad.
2. **Prueba cerrada (obligatoria en cuentas personales nuevas)**: necesitas **al menos 12 testers** apuntados **durante 14 días seguidos** antes de poder pedir acceso a producción. Consejo: invita a 15–20 personas por si alguno se da de baja.
3. **Producción**: tras los 14 días, en el panel aparece *Solicitar acceso a producción*. Responde el cuestionario y publica.

## 6. Cada actualización

1. Sube `versionCode` y `versionName` en `app/build.gradle.kts`.
2. Haz push: GitHub compila el nuevo `.aab`.
3. Súbelo en Play Console → Producción → Crear nueva versión.

## Nota sobre la versión de pruebas

El APK que se instala a mano (`RutinaDiaria.apk`) es la versión de **depuración**: ahí las compras no funcionan, pero la pantalla Pro tiene un interruptor **«Modo prueba»** para activar Pro y probar todo. Ese interruptor **no existe** en la versión que se sube a Google Play.
