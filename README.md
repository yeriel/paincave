# Pain Cave v2 · Android Nativo

Aplicación nativa de entrenamiento ciclista **Indoor + Exterior** construida en **Kotlin + Jetpack Compose + Material 3 + Room SQLite**, 100% offline, privada y sin suscripciones.

> La versión web original se mantiene intacta en la rama `main`. Esta rama (`android`) contiene la arquitectura nativa v2.

---

## Qué incluye Pain Cave v2

### 1. Cockpit de Manillar (Indoor + BLE Nativo)
- **Bluetooth Low Energy (`0x180D`) nativo**: Conexión directa y reconexión automática a bandas pectorales y brazaletes ópticos.
- **Servicio en primer plano (`ForegroundService`)**: El temporizador, la telemetría de pulso y las indicaciones siguen funcionando con la pantalla bloqueada o al cambiar a Spotify.
- **Coach de voz en español con *audio ducking***: Baja brevemente el volumen de tu música para anunciar cambios de bloque, postura, cadencia y tu rango real de BPM, y luego devuelve el volumen normal.
- **Cockpit minimalista de 3 métricas**: Cadencia objetivo con pacer visual, Zona objetivo con rango BPM dinámico y Pulso BLE en vivo (`↑` / `✓` / `↓`).
- **Alertas fisiológicas inteligentes**: Aviso por voz tras 45 segundos fuera de zona (cooldown 2.5 min), recordatorios configurables de hidratación, **Deriva Cardíaca** automática y memoria de última resistencia usada por rutina.

### 2. Salidas Exteriores (GPX Mi Band 10 / Mi Fitness)
- **Importación directa**: Comparte un `.gpx` desde *Mi Fitness* hacia **Pain Cave** o súbelo desde el botón **Salida GPX**.
- **Sin saturar almacenamiento**: El parser extrae en memoria únicamente el resumen compacto (distancia, desnivel, duración, velocidad media, FC y **VAM m/h**) sin guardar miles de puntos GPS crudos.
- **Soporte Mi Fitness**: Compatible tanto con GPX completos (`<trkpt>`) como con los GPX de resumen de Mi Band 10, permitiendo completar duración o FC media al vuelo y etiquetar rutas (ej. *San Cristóbal*) para comparar tus marcas.
- **Reemplazo inteligente del ciclo**: Permite marcar que la salida exterior sustituye la sesión de Calidad/SFR del día sin saltar tus fondos aeróbicos Z2.

### 3. Plan y Zonas 100% Editables (Sin tocar código)
- **Editor Visual de Rutinas y Ciclo**: Crea o modifica bloques (duración, zona, RPM, postura, indicación de voz) y ajusta la duración y orden de tu ciclo rotativo de *N* días directamente en la app.
- **Plan base calibrado (8 días · 100% bici)** precargado al iniciar:
  - Día 1: Sweet Spot 3x11m (`60 min`)
  - Días 2 y 6: Fondo Aeróbico Z2 (`75 min` por defecto, opción `90 min` con 1 toque)
  - Día 3: Fuerza Específica SFR (`58 min`, 5x4m torque a `75 RPM`)
  - Días 4 y 8: Descanso Total (con registro rápido de peso corporal matutino)
  - Día 5: Umbral / VO2 Máx (`55 min`, 4x4m Z4)
  - Día 7: Cadencia y Neuromuscular (`55 min`, Z2 + 6x20s arrancadas)
- **Zonas Cardíacas Editables**: Cambia tu FC Máxima, FC en Reposo o ajusta manualmente cada zona (Z1–Z5 y Sweet Spot). La voz y las analíticas leen siempre tus valores configurados.
- **Planes portables en JSON**: Exporta e importa tu plan completo desde **Perfil**.

### 4. Analíticas de Rendimiento (Estilo Strava Pro, 100% Offline)
- **Carga de Entrenamiento (TRIMP)** unificada entre rodillo/gym y bicicleta exterior.
- **Fitness (CTL 42d) · Fatiga (ATL 7d) · Forma (TSB)** con gráfico evolutivo.
- **Comparativa de Rutas Exteriores** (mejor VAM, mejor tiempo y velocidad media por subida, ej. *San Cristóbal*).
- **Récords Personales reales (PRs)**, **Training Log visual de 28 días**, **Volumen semanal Indoor vs Exterior**, **Distribución de zonas (30d)**, **Eficiencia aeróbica Z2/SS** y **Evolución de peso corporal**.

---

## Cómo descargar e instalar el APK (GitHub Actions)

Cada vez que se hace `push` a la rama `android`, el workflow [build-apk.yml](.github/workflows/build-apk.yml) ejecuta los tests unitarios y compila el APK automáticamente:

1. Abre tu repositorio en GitHub y entra a la pestaña **Actions**.
2. Selecciona la ejecución más reciente de **Build Pain Cave Android APK**.
3. Descarga el artefacto **`PainCave-Android-Debug-APK`**, descomprímelo e instala `app-debug.apk` en tu Android.

*(También puedes abrir el proyecto directamente en Android Studio Ladybug+ con JDK 17).*

---

## Cómo migrar tu historial desde la versión Web

1. En tu Pain Cave Web, exporta tu archivo `paincave-backup-YYYY-MM-DD.json`.
2. Abre **Pain Cave Android** → pestaña **Perfil** → **Backup Completo y Migración** → **Importar JSON**.
3. Selecciona tu archivo backup: se importarán tus sesiones, pulso, zonas, deriva cardíaca, sensaciones, pesos y alineación del ciclo.
