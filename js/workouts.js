/**
 * Catálogo, Gestor de Rutinas y Parser de Entrenamientos
 * Ciclo rotativo 8D 100% sobre la bici, calibrado al nivel actual (sin fases):
 * Bloque A: Día 1 SS Dinámico (60m) -> Día 2 Fondo Z2 (75m) -> Día 3 Torque 75 RPM (58m) -> Día 4 OFF
 * Bloque B: Día 5 Potencia VO2 (55m) -> Día 6 Fondo Z2 (75m) -> Día 7 Z2 + Sprints (55m) -> Día 8 OFF
 */

import { getZoneBpmRange } from './constants.js';

export { getZoneBpmRange };

export function getZoneFromRpe(rpe) {
  if (rpe === null || rpe === undefined) return 2;
  if (rpe <= 3.0) return 1;
  if (rpe <= 5.0) return 2;
  if (rpe <= 6.8) return 3;
  if (rpe <= 7.8) return 'SS';
  if (rpe <= 8.8) return 4;
  return 5;
}

function detectPosture(text) {
  const lower = (text || '').toLowerCase();
  if (lower.includes('aero')) return 'aero';
  if (lower.includes('de pie')) return 'de pie';
  return 'sentado';
}

function detectZone(text, rpe) {
  const lower = (text || '').toLowerCase();
  if (lower.includes('sprint') || lower.includes('z5')) return 5;
  if (lower.includes('sweet spot') || lower.includes('sweetspot')) return 'SS';
  if (lower.includes('umbral') || lower.includes('potencia z4') || lower.includes('z4')) return 4;
  if (lower.includes('recuperaci') || lower.includes('regenerativo') || lower.includes('z1')) return 1;
  if (lower.includes('tempo') || lower.includes('torque') || lower.includes('z3')) return 3;
  if (lower.includes('fondo') || lower.includes('z2')) return 2;
  return getZoneFromRpe(rpe);
}

function buildInstruction(zone, posture) {
  let text = 'Pedaleo fluido sentado';
  if (zone === 5) text = 'Sprint máximo: fuerza explosiva';
  else if (zone === 'SS') text = 'Sweet Spot: busca 157-166 BPM';
  else if (zone === 4) text = 'Umbral: 161-178 BPM';
  else if (zone === 3) text = 'Tempo / Torque: 142-161 BPM';
  else if (zone === 2) text = 'Zona 2: ritmo fluido (113-140 BPM)';
  else if (zone === 1) text = 'Recuperación suave (< 113 BPM)';
  if (posture === 'aero') return `${text} · Aero`;
  if (posture === 'de pie') return `${text} · De pie`;
  return text;
}

export function parseStep(step) {
  if (typeof step === 'object' && step.phase) {
    const rpe = step.rpe !== undefined ? step.rpe : null;
    const cadence = step.cadence !== undefined ? step.cadence : null;
    const posture = step.posture || detectPosture(step.phase);
    const zone = step.zone || detectZone(step.phase, rpe);
    return {
      phase: step.phase,
      desc: step.desc || `${step.phase}${cadence ? ` · ${cadence} RPM` : ''}`,
      t: step.t,
      cadence,
      rpe,
      posture,
      zone,
      instruction: buildInstruction(zone, posture)
    };
  }

  const desc = typeof step === 'string' ? step : (step.desc || '');
  const phase = desc.split('[')[0].split('(')[0].trim();
  const zm = desc.match(/Zona (\d)/) || desc.match(/\[(SS|Sweet Spot)\]/i);
  const rm = desc.match(/RPE ([\d.]+)/);
  const cm = desc.match(/Cadencia (\d+)/) || desc.match(/(\d+)\s*RPM/i);

  const rpe = rm ? parseFloat(rm[1]) : (typeof step === 'object' && step.rpe !== undefined ? step.rpe : null);
  const cadence = cm ? parseInt(cm[1], 10) : (typeof step === 'object' && step.cadence !== undefined ? step.cadence : null);
  const posture = detectPosture(`${desc} ${phase}`);
  const zone = zm
    ? (zm[1].toUpperCase() === 'SS' || zm[1].toLowerCase() === 'sweet spot' ? 'SS' : parseInt(zm[1], 10))
    : detectZone(`${desc} ${phase}`, rpe);

  return {
    phase: phase || 'Fase activa',
    desc,
    t: typeof step === 'object' ? step.t : 60,
    cadence,
    rpe,
    posture,
    zone,
    instruction: buildInstruction(zone, posture)
  };
}

export function parseCSV(content) {
  const lines = content.split('\n').map(l => l.trim()).filter(l => l.length > 0);
  if (lines.length === 0) {
    throw new Error("El contenido CSV está vacío.");
  }

  // Ignorar línea 1 si es un encabezado legacy tipo "Fase 1" o "Amateur"
  const firstClean = lines[0].toLowerCase().replace('é', 'e').replace(/\s+/g, '');
  const startIdx = ['fase1', 'fase2', 'fase3', 'principiante', 'amateur', 'elite', 'pro'].includes(firstClean) ? 1 : 0;

  const steps = [];
  for (let i = startIdx; i < lines.length; i++) {
    const parts = lines[i].split(lines[i].includes(';') ? ';' : ',').map(x => x.trim());
    if (parts.length < 4) continue;
    const phase = parts[0];
    const cadence = parseInt(parts[1], 10) || null;
    const rpe = parseFloat(parts[2]) || null;
    const t = parseInt(parts[3], 10) || 60;
    steps.push(parseStep({ phase, cadence, rpe, t }));
  }

  if (steps.length === 0) {
    throw new Error("No se encontraron bloques válidos en el archivo CSV.");
  }
  return { steps };
}

// ==============================================================================
// POOL CALIBRADO A TU NIVEL ACTUAL (100% BICI · SIN FASES · CERO MONOTONÍA)
// ==============================================================================

export const ROUTINES_POOL = [
  {
    "id": "dia1_sweet_spot",
    "day": "Día 1",
    "category": "calidad",
    "title": "Día 1 · Sweet Spot 3x11m",
    "subtitle": "Sub-umbral segmentado (157-166 BPM) · Cadencia y postura variables",
    "icon": "ti-flame",
    "colorClass": "amber",
    // 60 min (3600s) · 33m netos SS/Z3 con cambios de cadencia y carga 76 RPM
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 3.5, "zone": 2, "posture": "sentado", "t": 360 },
      { "phase": "Activación Z3", "cadence": 92, "rpe": 6.0, "zone": 3, "posture": "sentado", "t": 120 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      // Bloque 1 (11m)
      { "phase": "Rampa Z3", "cadence": 90, "rpe": 6.5, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Sweet Spot", "cadence": 92, "rpe": 7.5, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "SS Carga", "cadence": 76, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 120 },
      { "phase": "SS De pie", "cadence": 75, "rpe": 7.8, "zone": "SS", "posture": "de pie", "t": 60 },
      { "phase": "SS Ágil", "cadence": 95, "rpe": 7.6, "zone": "SS", "posture": "sentado", "t": 180 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 240 },
      // Bloque 2 (11m)
      { "phase": "Rampa Z3", "cadence": 90, "rpe": 6.5, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Sweet Spot", "cadence": 92, "rpe": 7.6, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "SS Carga", "cadence": 76, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 120 },
      { "phase": "SS De pie", "cadence": 75, "rpe": 7.8, "zone": "SS", "posture": "de pie", "t": 60 },
      { "phase": "SS Ágil", "cadence": 95, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 180 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 240 },
      // Bloque 3 (11m)
      { "phase": "Rampa Z3", "cadence": 90, "rpe": 6.5, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Sweet Spot", "cadence": 92, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "SS Carga", "cadence": 76, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 120 },
      { "phase": "SS De pie", "cadence": 75, "rpe": 7.8, "zone": "SS", "posture": "de pie", "t": 60 },
      { "phase": "SS Ágil", "cadence": 95, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 180 },
      { "phase": "Enfriamiento", "cadence": 78, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 540 }
    ]
  },
  {
    "id": "dia2_fondo_z2_largo",
    "day": "Días 2 y 6",
    "category": "fondo",
    "title": "Días 2 y 6 · Fondo Aeróbico Z2",
    "subtitle": "75m base aeróbica (113-140 BPM) · Opción 90m extendido",
    "icon": "ti-wind",
    "colorClass": "cyan",
    // Por defecto: 75 min (4500s) · Opción extendida: 90 min (5400s)
    "extra15mSteps": [
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Aero Z2", "cadence": 92, "rpe": 4.8, "zone": 2, "posture": "aero", "t": 240 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 95, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 180 }
    ],
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 3.0, "zone": 1, "posture": "sentado", "t": 360 },
      // Bloque 1 (16m)
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.2, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Aero Z2", "cadence": 92, "rpe": 4.6, "zone": 2, "posture": "aero", "t": 240 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 95, "rpe": 4.4, "zone": 2, "posture": "sentado", "t": 240 },
      // Bloque 2 (16m)
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.4, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Aero Z2", "cadence": 92, "rpe": 4.8, "zone": 2, "posture": "aero", "t": 240 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 95, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 240 },
      // Bloque 3 (16m)
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Aero Z2", "cadence": 92, "rpe": 4.8, "zone": 2, "posture": "aero", "t": 240 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 95, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 240 },
      // Bloque 4 (15m)
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Aero Z2", "cadence": 92, "rpe": 4.8, "zone": 2, "posture": "aero", "t": 240 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 95, "rpe": 4.5, "zone": 2, "posture": "sentado", "t": 180 },
      { "phase": "Enfriamiento", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 360 }
    ]
  },
  {
    "id": "dia3_fuerza_torque",
    "day": "Día 3",
    "category": "fuerza",
    "title": "Día 3 · Fuerza Específica (SFR)",
    "subtitle": "5x4m torque sentado a 75 RPM · Tensión muscular y transferencia de par",
    "icon": "ti-barbell",
    "colorClass": "teal",
    // 58 min (3480s) · 5x4m Torque 75 RPM con carga alta + 13m Z2
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 3.0, "zone": 2, "posture": "sentado", "t": 360 },
      { "phase": "Activación Z3", "cadence": 90, "rpe": 5.8, "zone": 3, "posture": "sentado", "t": 120 },
      { "phase": "Recuperación", "cadence": 82, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Torque Fuerza", "cadence": 75, "rpe": 7.2, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "Recuperación", "cadence": 90, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Torque Fuerza", "cadence": 75, "rpe": 7.4, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "Recuperación", "cadence": 90, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Torque Fuerza", "cadence": 75, "rpe": 7.5, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "Recuperación", "cadence": 90, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Torque Fuerza", "cadence": 75, "rpe": 7.6, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "Recuperación", "cadence": 90, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Torque Fuerza", "cadence": 75, "rpe": 7.8, "zone": "SS", "posture": "sentado", "t": 240 },
      { "phase": "Recuperación", "cadence": 90, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Fondo Z2", "cadence": 92, "rpe": 4.2, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "De pie", "cadence": 75, "rpe": 4.0, "zone": 2, "posture": "de pie", "t": 60 },
      { "phase": "Z2 Ágil", "cadence": 94, "rpe": 4.2, "zone": 2, "posture": "sentado", "t": 300 },
      { "phase": "Enfriamiento", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 300 }
    ]
  },
  {
    "id": "dia5_potencia_vo2",
    "day": "Día 5",
    "category": "calidad",
    "title": "Día 5 · Umbral / VO2 Máx",
    "subtitle": "4x4m en Z4 (161-178 BPM) · Potencia aeróbica y tolerancia al lactato",
    "icon": "ti-bolt",
    "colorClass": "rose",
    // 55 min (3300s) · 4x4m (2m30s ágil + 1m30s torque 75 RPM) + Z2 final
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 3.5, "zone": 2, "posture": "sentado", "t": 360 },
      { "phase": "Activación Z3", "cadence": 92, "rpe": 6.2, "zone": 3, "posture": "sentado", "t": 120 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 120 },
      { "phase": "Potencia Z4", "cadence": 94, "rpe": 8.5, "zone": 4, "posture": "sentado", "t": 150 },
      { "phase": "Torque Z4", "cadence": 75, "rpe": 8.6, "zone": 4, "posture": "sentado", "t": 90 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 210 },
      { "phase": "Potencia Z4", "cadence": 94, "rpe": 8.6, "zone": 4, "posture": "sentado", "t": 150 },
      { "phase": "Torque Z4", "cadence": 75, "rpe": 8.7, "zone": 4, "posture": "sentado", "t": 90 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 210 },
      { "phase": "Potencia Z4", "cadence": 94, "rpe": 8.7, "zone": 4, "posture": "sentado", "t": 150 },
      { "phase": "Torque Z4", "cadence": 75, "rpe": 8.8, "zone": 4, "posture": "sentado", "t": 90 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 210 },
      { "phase": "Potencia Z4", "cadence": 94, "rpe": 8.8, "zone": 4, "posture": "sentado", "t": 150 },
      { "phase": "Torque Z4", "cadence": 75, "rpe": 8.8, "zone": 4, "posture": "sentado", "t": 90 },
      { "phase": "Recuperación", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 180 },
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.2, "zone": 2, "posture": "sentado", "t": 510 },
      { "phase": "Enfriamiento", "cadence": 78, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 420 }
    ]
  },
  {
    "id": "dia7_z2_sprints",
    "day": "Día 7",
    "category": "fuerza",
    "title": "Día 7 · Cadencia y Neuromuscular",
    "subtitle": "55m rodaje Z2 (92-95 RPM) + 6x20s arrancadas máximas",
    "icon": "ti-activity",
    "colorClass": "teal",
    // 55 min (3300s) · Base Z2 + 6x20s Sprints neuromusculares
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 360 },
      { "phase": "Z2 Ágil", "cadence": 93, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Sprint 20s", "cadence": 105, "rpe": 9.2, "zone": 5, "posture": "de pie", "t": 20 },
      { "phase": "Z2 Ágil", "cadence": 92, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 280 },
      { "phase": "Z2 Ágil", "cadence": 94, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Enfriamiento", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 300 }
    ]
  },
  {
    "id": "opcional_descarga_z2",
    "day": "Opcional",
    "category": "fondo",
    "title": "Descarga · Rodaje Z2 + Tempo",
    "subtitle": "40m descarga aeróbica con 3x1m de activación en Z3",
    "icon": "ti-leaf",
    "colorClass": "cyan",
    // 40 min (2400s)
    "steps": [
      { "phase": "Calentamiento", "cadence": 88, "rpe": 2.5, "zone": 1, "posture": "sentado", "t": 360 },
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 540 },
      { "phase": "Chispa Z3", "cadence": 95, "rpe": 6.2, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Chispa Z3", "cadence": 95, "rpe": 6.2, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 4.0, "zone": 2, "posture": "sentado", "t": 420 },
      { "phase": "Chispa Z3", "cadence": 95, "rpe": 6.2, "zone": 3, "posture": "sentado", "t": 60 },
      { "phase": "Fondo Z2", "cadence": 90, "rpe": 3.8, "zone": 2, "posture": "sentado", "t": 180 },
      { "phase": "Enfriamiento", "cadence": 80, "rpe": 2.0, "zone": 1, "posture": "sentado", "t": 300 }
    ]
  }
];

export function getRoutine(id, durationMinutes = null) {
  const aliasMap = {
    'dia3_gym_a_z2': 'dia3_fuerza_torque',
    'dia7_gym_b_z2': 'dia7_z2_sprints',
    'dia1_fondo_z2': 'dia2_fondo_z2_largo',
    'dia2_sweet_spot': 'dia1_sweet_spot',
    'dia3_recuperacion': 'dia3_fuerza_torque',
    'dia3_fondo_z2_tecnico': 'dia7_z2_sprints',
    'opcional_umbral_z4': 'dia5_potencia_vo2'
  };
  const targetId = aliasMap[id] || id;
  const item = ROUTINES_POOL.find(r => r.id === targetId) || ROUTINES_POOL[0];
  if (!item) return null;

  let rawSteps = item.steps;
  const hasExtended90 = Array.isArray(item.extra15mSteps) && item.extra15mSteps.length > 0;
  if (hasExtended90 && durationMinutes === 90) {
    // Insertar el bloque extra de 15 min justo antes del Enfriamiento
    rawSteps = [
      ...item.steps.slice(0, -1),
      ...item.extra15mSteps,
      item.steps[item.steps.length - 1]
    ];
  }

  return {
    id: item.id,
    title: item.title,
    day: item.day,
    category: item.category,
    durationOptions: hasExtended90 ? [75, 90] : null,
    selectedDuration: hasExtended90 ? (durationMinutes === 90 ? 90 : 75) : null,
    steps: rawSteps.map(s => parseStep(s))
  };
}
