/**
 * Constantes, Zonas Fisiológicas y Configuraciones Globales de Pain Cave
 */

export const DEFAULT_MAX_HR = 189;

export const RANKS = [
  { max: 2500, title: "Novato" },
  { max: 8000, title: "Principiante" },
  { max: 20000, title: "Intermedio" },
  { max: 45000, title: "Avanzado" },
  { max: 90000, title: "Élite" },
  { max: Infinity, title: "Pro" }
];

export const LEVEL_XP_MULTIPLIERS = {
  fase1: 0.10,
  fase2: 0.12,
  fase3: 0.14,
  principiante: 0.10,
  amateur: 0.11,
  elite: 0.12,
  pro: 0.13
};

export const LEVEL_NAMES = {
  fase1: "Fase 1",
  fase2: "Fase 2",
  fase3: "Fase 3",
  principiante: "Principiante",
  amateur: "Amateur",
  elite: "Élite",
  pro: "Pro"
};

export const ZONE_COLORS = {
  1: "#3b82f6",   // Azul (Z1 Recuperación < 60%)
  2: "#10b981",   // Verde (Z2 Fondo 60-74%)
  3: "#eab308",   // Amarillo (Z3 Tempo 75-85%)
  SS: "#f59e0b",  // Ámbar (Sweet Spot 83-88%)
  ss: "#f59e0b",
  4: "#f97316",   // Naranja (Z4 Umbral 85-94%)
  5: "#ef4444"    // Rojo (Z5 VO2 Max 94-100%)
};

export const ZONE_LABELS = {
  1: "Z1 Recup.",
  2: "Z2 Fondo",
  3: "Z3 Tempo",
  SS: "Sweet Spot",
  4: "Z4 Umbral",
  5: "Z5 VO2"
};

/**
 * Límites en BPM para una zona dada y FC Máx.
 */
export function getZoneBpmBounds(zone, maxHr = DEFAULT_MAX_HR) {
  const hr = maxHr || DEFAULT_MAX_HR;
  const z = typeof zone === 'string' ? zone.trim().toUpperCase() : String(zone);
  if (z === 'SS' || z === 'SWEETSPOT' || z === 'SWEET SPOT') {
    return { min: Math.round(hr * 0.83), max: Math.round(hr * 0.88) };
  }
  switch (parseInt(z, 10)) {
    case 1: return { min: 0, max: Math.round(hr * 0.60) - 1 };
    case 2: return { min: Math.round(hr * 0.60), max: Math.round(hr * 0.74) };
    case 3: return { min: Math.round(hr * 0.75), max: Math.round(hr * 0.85) };
    case 4: return { min: Math.round(hr * 0.85), max: Math.round(hr * 0.94) };
    case 5: return { min: Math.round(hr * 0.94), max: hr };
    default: return { min: 0, max: hr };
  }
}

/**
 * Texto legible del rango BPM para mostrar en el cockpit y tablas.
 */
export function getZoneBpmRange(zone, maxHr = DEFAULT_MAX_HR) {
  const hr = maxHr || DEFAULT_MAX_HR;
  const z = typeof zone === 'string' ? zone.trim().toUpperCase() : String(zone);
  if (z === 'SS' || z === 'SWEETSPOT' || z === 'SWEET SPOT') {
    const b = getZoneBpmBounds('SS', hr);
    return `${b.min} - ${b.max}`;
  }
  const num = parseInt(z, 10);
  if (num === 1) return `<${Math.round(hr * 0.60)}`;
  if (num >= 2 && num <= 5) {
    const b = getZoneBpmBounds(num, hr);
    return `${b.min} - ${b.max}`;
  }
  return '—';
}

/**
 * Clasifica una lectura de BPM en una zona fisiológica.
 * Si el bloque objetivo es Sweet Spot y el pulso está en 83-88%, prioriza 'SS'.
 */
export function classifyBpmZone(bpm, maxHr = DEFAULT_MAX_HR, targetZone = null) {
  const hr = maxHr || DEFAULT_MAX_HR;
  const pct = bpm / hr;
  const targetStr = targetZone ? String(targetZone).trim().toUpperCase() : '';
  if (targetStr === 'SS' && pct >= 0.83 && pct <= 0.88) {
    return 'SS';
  }
  if (pct < 0.60) return '1';
  if (pct < 0.75) return '2';
  if (pct < 0.85) return '3';
  if (pct < 0.94) return '4';
  return '5';
}

/**
 * Formatea una fecha local como YYYY-MM-DD sin desfase UTC.
 */
export function formatLocalDateISO(date = new Date()) {
  const d = new Date(date);
  const year = d.getFullYear();
  const month = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export const ACHIEVEMENTS = [
  { id: 'first_ride', title: 'Primer Rodaje', desc: 'Completa tu primera sesión', icon: 'ti-bike' },
  { id: 'week_3', title: 'Ciclo Activo', desc: '3+ sesiones en una semana', icon: 'ti-calendar-check' },
  { id: 'z2_5h', title: 'Base Aeróbica', desc: '5h+ acumuladas en Zona 2 / Fondo', icon: 'ti-wind' },
  { id: 'ss_3', title: 'Motor Sweet Spot', desc: '3+ sesiones de Sweet Spot', icon: 'ti-flame' },
  { id: 'ble_5', title: 'Datos Reales', desc: '5+ sesiones con pulsómetro BLE', icon: 'ti-heart-rate-monitor' },
  { id: 'streak_4', title: 'Racha de Hierro', desc: '4+ semanas seguidas entrenando', icon: 'ti-award' },
  { id: 'phase1_done', title: 'Fase 1 Superada', desc: 'Alcanza la Semana 5 del plan', icon: 'ti-flag' },
  { id: 'plan_12w', title: 'Bloque 12 Semanas', desc: 'Alcanza la Semana 12 del plan', icon: 'ti-trophy' }
];
