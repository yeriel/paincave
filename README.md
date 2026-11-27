# Pain Cave

**Pain Cave** es una aplicación web ligera y 100% local diseñada para entrenar ciclismo indoor (rodillo o bicicleta estacionaria de gimnasio) desde un smartphone montado en el manillar.

Funciona completamente en el navegador, sin backend, sin pasos de compilación ni librerías externas pesadas, con soporte nativo para pulsómetros Bluetooth (BLE), guía por voz y seguimiento fisiológico diseñado para mejorar tu relación peso/potencia (W/kg) incluso sin potenciómetro.

---

## Experiencia de Uso (3 Vistas + Modo Manillar)

* **Entrenar:** Resumen visual de tu semana (`L–D`), tarjeta recomendada del día según tu microciclo rotativo, filtros por tipo de sesión (`Calidad`, `Fondo Z2`, `Fuerza / SFR`) y catálogo completo.
* **Modo Cockpit (Manillar):** Al iniciar una sesión, la navegación desaparece para dejar una pantalla limpia y sudor-friendly con temporizador circular, barra de perfil de bloques, metrónomo de cadencia, 4 métricas clave, botón de tiempo transcurrido/restante en 1 toque y controles rápidos (`-15s`, `Pausar`, `+15s`, `Saltar`, `Detener`).
* **Progreso:** Racha semanal, adherencia, selector interactivo del ciclo de 8 días, calendario mensual de actividad, gráfico de volumen semanal, distribución real por zonas cardíacas (BLE), eficiencia cardíaca, evolución de peso corporal y registro reciente de cargas/sensación.
* **Perfil:** Rango ciclista por XP, 8 logros de constancia, configuración de FC Máxima con tabla de zonas en vivo, selector de voz guía y respaldo local en JSON.
* **Modo Claro y Oscuro + Pantalla Completa Segura:** Selector rápido de tema (claro/oscuro) en la barra superior y márgenes automáticos en pantalla completa para que la cámara frontal del teléfono no tape la interfaz.

---

## Microciclo Rotativo de 8 Días (100% Bici)

Estructura continua desacoplada de los días fijos de la semana (dos bloques `3+1` que equilibran base aeróbica, fuerza muscular sobre la bici y potencia):

| Día | Sesión | Duración | Enfoque |
| :--- | :--- | :--- | :--- |
| **Día 1** | **Sweet Spot 3x11m** | 60 min | Sub-umbral segmentado (`157–166 BPM`) con cambios de cadencia y postura |
| **Día 2** | **Fondo Aeróbico Z2** | 75 min *(opc. 90 min)* | Resistencia base (`113–140 BPM`) con bloques dinámicos y acople aero |
| **Día 3** | **Fuerza Específica (SFR)** | 58 min | `5x4m` de torque sentado a `75 RPM` con carga alta + soltura en Z2 |
| **Día 4** | **Descanso Total** | OFF | Asimilación muscular y control de peso corporal |
| **Día 5** | **Umbral / VO2 Máx** | 55 min | `4x4m` en Z4 (`161–178 BPM`) combinando cadencia alta y torque |
| **Día 6** | **Fondo Aeróbico Z2** | 75 min *(opc. 90 min)* | Consolidación aeróbica y eficiencia metabólica |
| **Día 7** | **Cadencia y Neuromuscular** | 55 min | Rodaje ágil Z2 (`92–95 RPM`) + `6x20s` arrancadas máximas de pie |
| **Día 8** | **Descanso Total** | OFF | Supercompensación completa y control de peso corporal |

*(Incluye además **Descarga · Rodaje Z2 + Tempo (40m)** disponible para días con fatiga acumulada).*

---

## Zonas Cardíacas

Las zonas se calculan automáticamente a partir de tu **Frecuencia Cardíaca Máxima** (editable en *Perfil*, por defecto `189 BPM`):

* **Z1 (Recuperación activa):** `< 60%` (`< 113 BPM`)
* **Z2 (Fondo aeróbico):** `60% – 74%` (`113 – 140 BPM`)
* **Z3 (Tempo):** `75% – 85%` (`142 – 161 BPM`)
* **Sweet Spot (Sub-umbral):** `83% – 88%` (`157 – 166 BPM`)
* **Z4 (Umbral anaeróbico):** `85% – 94%` (`161 – 178 BPM`)
* **Z5 (VO2 Máx / Sprint):** `94% – 100%` (`178 – 189 BPM`)

---

## Funciones Inteligentes para Entrenar sin Potenciómetro

* **Pulsómetro BLE (Web Bluetooth):** Compatible con bandas pectorales y sensores ópticos estándar (`Heart Rate Service 0x180D`).
* **Guía por Voz Inteligente:** Anuncia el cambio de bloque 10s antes, avisa si llevas 45s fuera de tu zona objetivo (con *cooldown* para no interrumpir de más) y recuerda hidratarte cada 20 min en sesiones largas.
* **Deriva Cardíaca (*Cardiac Drift*):** Calcula automáticamente el desacoplamiento de pulso entre la primera y segunda mitad de la sesión para medir la madurez de tu base aeróbica.
* **Sensación y Nivel de Resistencia:** Al terminar cada sesión puedes marcar cómo se sintió (`Fácil`, `Justa`, `Dura`, `Límite`) y el nivel de resistencia usado en la bici; la próxima vez que abras esa rutina te recordará tu referencia anterior.
* **Peso Corporal en Días de Descanso:** Registro rápido los días de descanso total con curva de tendencia en *Progreso* para acompañar tu evolución de W/kg.

---

## Estructura del Proyecto

Arquitectura modular en JavaScript nativo (ES Modules), sin empaquetadores ni frameworks:

```text
paincave/
├── assets/
│   ├── css/
│   │   ├── tailwind.min.css       # Utilidades base precompiladas
│   │   └── tabler-icons.min.css   # Iconografía local Tabler
│   └── icons/                     # Favicons e iconos de app
├── js/
│   ├── app.js                     # Orquestador principal y eventos
│   ├── audio.js                   # Síntesis de voz (Web Speech) y tonos (Web Audio)
│   ├── bluetooth.js               # Conexión BLE HRM, zonas y deriva cardíaca
│   ├── constants.js               # Zonas fisiológicas, colores, rangos y logros
│   ├── engine.js                  # Motor del cronómetro, alertas de zona y WakeLock
│   ├── gamification.js            # Historial, XP, rachas, feedback y peso corporal
│   ├── trainingTracker.js         # Microciclo rotativo 8D y analítica semanal
│   ├── ui.js                      # Renderizado del DOM, vistas, gráficos SVG y tema
│   └── workouts.js                # Catálogo de rutinas y parser CSV
├── index.html                     # Estructura HTML y estilos de tema claro/oscuro
├── README.md                      # Documentación del proyecto
└── AGENTS.md                      # Directrices técnicas del repositorio
```

---

## Cómo Ejecutarlo en Local

Al utilizar ES Modules nativos, sirve la carpeta con cualquier servidor HTTP local:

```bash
# Con Python 3
python3 -m http.server 8080

# O con Node.js
npx serve -l 8080
```

Luego abre `http://localhost:8080` en **Chrome**, **Edge** o **Brave** (recomendados para soporte de Web Bluetooth).

---

## Importar Rutinas Personalizadas (CSV)

Desde la vista *Entrenar* puedes pegar texto o subir un `.csv` con el formato `Bloque, Cadencia, RPE, Segundos`:

```csv
Calentamiento, 88, 3.5, 360
Sweet Spot, 92, 7.5, 600
Recuperación, 80, 2.5, 240
Enfriamiento, 78, 2.0, 360
```

---

## Privacidad

Pain Cave no usa servidores, cuentas ni rastreadores. Todos tus entrenamientos, zonas, sensaciones y registros de peso se guardan exclusivamente en el `localStorage` de tu navegador, con exportación e importación manual en formato JSON desde *Perfil*.
