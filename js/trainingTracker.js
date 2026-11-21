/**
 * Gestor, Tracker Automático y Analítica de Progresión del Plan
 * Soporta fases configurables, avance semanal automático, microciclo 4D y métricas BLE.
 */

import { gamification } from './gamification.js';
import { formatLocalDateISO } from './constants.js';

export const DEFAULT_PLAN_CONFIG = {
  id: 'plan_spinning_rotativo_4d',
  schemaVersion: 2,
  name: 'Plan Rotativo 4D Spinning (SS -> Z2 -> Z2 -> OFF)',
  startDate: null,
  weekAnchorDate: null,
  weekAnchorNumber: 1,
  cycleAnchorDate: '2026-10-29',
  cycleAnchorDay: 1,
  currentWeek: 1,
  currentPhaseId: 'fase1',
  cycleNumber: 1,
  phases: [
    {
      id: 'fase1',
      name: 'Fase 1',
      subtitle: 'Adaptación y Frescura SS (S1-4)',
      weeks: 4,
      description: 'Día 1: SS 3x10m (60m). Día 2: Z2 Largo 60m. Día 3: Z2 Técnico 45m. Día 4: Descanso.',
      colorClass: 'blue'
    },
    {
      id: 'fase2',
      name: 'Fase 2',
      subtitle: 'Densidad y Progresión Aero (S5-8)',
      weeks: 4,
      description: 'Día 1: SS 3x12m (65m). Día 2: Z2 Largo 70m. Día 3: Z2 Técnico 50m. Día 4: Descanso.',
      colorClass: 'amber'
    },
    {
      id: 'fase3',
      name: 'Fase 3',
      subtitle: 'Saturación y Fondo 80m (S9-12)',
      weeks: 4,
      description: 'Día 1: SS 3x14m (70m). Día 2: Z2 Largo 80m. Día 3: Z2 Técnico 55m. Día 4: Descanso.',
      colorClass: 'rose'
    }
  ]
};

export const ROTATING_CYCLE_DAYS = [
  {
    cycleDay: 1,
    cycleIndex: 0,
    routineId: 'dia1_sweet_spot',
    name: 'Día 1 · Sweet Spot (3x10m)',
    shortName: 'Día 1: Sweet Spot',
    category: 'calidad',
    description: 'Frescura total tras descanso · 30m-42m netos en 157-166 BPM @ 92-95 RPM',
    isRest: false
  },
  {
    cycleDay: 2,
    cycleIndex: 1,
    routineId: 'dia2_fondo_z2_largo',
    name: 'Día 2 · Fondo Z2 Extendido',
    shortName: 'Día 2: Fondo Z2',
    category: 'fondo',
    description: '60m-80m (113-140 BPM) · Cadencia 90+ RPM con bloques aero progresivos',
    isRest: false
  },
  {
    cycleDay: 3,
    cycleIndex: 2,
    routineId: 'dia3_fondo_z2_tecnico',
    name: 'Día 3 · Z2 Técnico y Descarga',
    shortName: 'Día 3: Z2 Técnico',
    category: 'fondo',
    description: '45m-55m (113-132 BPM) · Cadencia alta 92-95 RPM (Cero tensión cervical)',
    isRest: false
  },
  {
    cycleDay: 4,
    cycleIndex: 3,
    routineId: null,
    name: 'Día 4 · Descanso Total',
    shortName: 'Día 4: Descanso',
    category: 'descanso',
    description: 'Cero pedaleo. Asimilación y regeneración neuromuscular',
    isRest: true
  }
];

export const WEEK_DAYS_ROUTINES = ROTATING_CYCLE_DAYS;

export function getCycleDayForDate(dateStr, anchorDate = '2026-10-29', anchorCycleDay = 1) {
  try {
    const [y1, m1, d1] = anchorDate.split('-').map(Number);
    const [y2, m2, d2] = dateStr.split('-').map(Number);
    const t1 = Date.UTC(y1, m1 - 1, d1);
    const t2 = Date.UTC(y2, m2 - 1, d2);
    const diffDays = Math.round((t2 - t1) / (1000 * 60 * 60 * 24));
    const offset = ((anchorCycleDay - 1 + diffDays) % 4 + 4) % 4;
    return ROTATING_CYCLE_DAYS[offset];
  } catch (e) {
    return ROTATING_CYCLE_DAYS[0];
  }
}

export function getMondayOfDate(d) {
  const date = new Date(d);
  const day = date.getDay();
  const diff = date.getDate() - day + (day === 0 ? -6 : 1);
  date.setDate(diff);
  date.setHours(0, 0, 0, 0);
  return date;
}

export function formatDateISO(date) {
  return formatLocalDateISO(date);
}

class TrainingTracker {
  constructor() {
    this.storageKey = 'painCaveTrainingPlan';
    this.plan = this.loadPlan();
    this.syncAutoWeek();
  }

  loadPlan() {
    try {
      const todayStr = formatDateISO(new Date());
      if (typeof localStorage === 'undefined') {
        const fallback = JSON.parse(JSON.stringify(DEFAULT_PLAN_CONFIG));
        fallback.startDate = todayStr;
        fallback.weekAnchorDate = todayStr;
        return fallback;
      }
      const raw = localStorage.getItem(this.storageKey);
      if (!raw) {
        const initial = JSON.parse(JSON.stringify(DEFAULT_PLAN_CONFIG));
        initial.startDate = todayStr;
        initial.weekAnchorDate = todayStr;
        initial.weekAnchorNumber = 1;
        localStorage.setItem(this.storageKey, JSON.stringify(initial));
        return initial;
      }

      const parsed = JSON.parse(raw);
      let needsSave = false;

      if (!parsed.phases || !Array.isArray(parsed.phases) || parsed.phases.length === 0) {
        parsed.phases = JSON.parse(JSON.stringify(DEFAULT_PLAN_CONFIG.phases));
        needsSave = true;
      }
      if (!parsed.startDate) {
        parsed.startDate = todayStr;
        needsSave = true;
      }
      if (!parsed.cycleAnchorDate) {
        parsed.cycleAnchorDate = DEFAULT_PLAN_CONFIG.cycleAnchorDate;
        parsed.cycleAnchorDay = DEFAULT_PLAN_CONFIG.cycleAnchorDay;
        needsSave = true;
      }
      // Migración única por versión de esquema (sin sobrescribir el progreso en cada carga)
      if (!parsed.schemaVersion || parsed.schemaVersion < DEFAULT_PLAN_CONFIG.schemaVersion) {
        parsed.schemaVersion = DEFAULT_PLAN_CONFIG.schemaVersion;
        parsed.phases = JSON.parse(JSON.stringify(DEFAULT_PLAN_CONFIG.phases));
        parsed.name = DEFAULT_PLAN_CONFIG.name;
        if (!parsed.weekAnchorDate) {
          parsed.weekAnchorDate = todayStr;
          parsed.weekAnchorNumber = parsed.currentWeek || 1;
        }
        needsSave = true;
      }
      if (!parsed.weekAnchorDate) {
        parsed.weekAnchorDate = parsed.startDate || todayStr;
        parsed.weekAnchorNumber = parsed.currentWeek || 1;
        needsSave = true;
      }

      if (needsSave) {
        this.savePlan(parsed);
      }
      return parsed;
    } catch (e) {
      console.error("Error loading training plan:", e);
      return JSON.parse(JSON.stringify(DEFAULT_PLAN_CONFIG));
    }
  }

  savePlan(planData = this.plan) {
    this.plan = planData;
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(this.storageKey, JSON.stringify(this.plan));
    }
  }

  /**
   * Sincroniza automáticamente la semana y fase actuales según los días transcurridos
   * desde `weekAnchorDate`.
   */
  syncAutoWeek() {
    const anchorStr = this.plan.weekAnchorDate || this.plan.startDate;
    if (!anchorStr) return;

    const todayStr = formatDateISO(new Date());
    const [y1, m1, d1] = anchorStr.split('-').map(Number);
    const [y2, m2, d2] = todayStr.split('-').map(Number);
    const t1 = Date.UTC(y1, m1 - 1, d1);
    const t2 = Date.UTC(y2, m2 - 1, d2);
    const diffDays = Math.max(0, Math.floor((t2 - t1) / 86400000));

    const totalWeeks = this.getTotalPlanWeeks();
    const anchorNum = parseInt(this.plan.weekAnchorNumber, 10) || 1;
    const computedWeek = Math.max(1, Math.min(totalWeeks, anchorNum + Math.floor(diffDays / 7)));

    const phases = this.getPhasesWithRanges();
    const matched = phases.find(p => computedWeek >= p.startWeek && computedWeek <= p.endWeek) || phases[phases.length - 1];

    if (this.plan.currentWeek !== computedWeek || (matched && this.plan.currentPhaseId !== matched.id)) {
      this.plan.currentWeek = computedWeek;
      if (matched) this.plan.currentPhaseId = matched.id;
      this.savePlan();
    }
  }

  getPhasesWithRanges() {
    let currentStart = 1;
    return this.plan.phases.map(phase => {
      const startWeek = currentStart;
      const endWeek = startWeek + Math.max(1, phase.weeks || 4) - 1;
      currentStart = endWeek + 1;
      return { ...phase, startWeek, endWeek };
    });
  }

  getTotalPlanWeeks() {
    return this.plan.phases.reduce((sum, p) => sum + (parseInt(p.weeks, 10) || 4), 0);
  }

  getCurrentProgress() {
    this.syncAutoWeek();
    const phases = this.getPhasesWithRanges();
    const totalWeeks = this.getTotalPlanWeeks();
    let week = parseInt(this.plan.currentWeek, 10) || 1;
    if (week < 1) week = 1;

    const matchedPhase = phases.find(p => week >= p.startWeek && week <= p.endWeek) || phases[phases.length - 1];
    const weekInPhase = week - matchedPhase.startWeek + 1;
    const phaseProgressPct = Math.min(100, Math.round((weekInPhase / matchedPhase.weeks) * 100));
    const overallProgressPct = Math.min(100, Math.round((week / totalWeeks) * 100));

    const stats = gamification.getStats();
    const workoutDates = (stats.workouts || []).map(w => w.date);
    const uniqueWeeks = new Set(workoutDates.map(d => formatDateISO(getMondayOfDate(new Date(d + 'T12:00:00')))));

    return {
      planName: this.plan.name,
      cycleNumber: this.plan.cycleNumber || 1,
      currentWeek: week,
      totalWeeks,
      matchedPhase,
      weekInPhase,
      totalWeeksInPhase: matchedPhase.weeks,
      phaseProgressPct,
      overallProgressPct,
      totalActiveWeeks: uniqueWeeks.size,
      totalWorkouts: (stats.workouts || []).length,
      startDate: this.plan.startDate
    };
  }

  getWeekOverview(targetDate = new Date()) {
    const monday = getMondayOfDate(targetDate);
    const todayStr = formatDateISO(new Date());
    const stats = gamification.getStats();
    const allWorkouts = stats.workouts || [];

    const anchorDate = this.plan.cycleAnchorDate || '2026-10-29';
    const anchorDay = this.plan.cycleAnchorDay || 1;

    const dayNames = ['Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado', 'Domingo'];
    const shortNames = ['Lun', 'Mar', 'Mié', 'Jue', 'Vie', 'Sáb', 'Dom'];

    const days = [0, 1, 2, 3, 4, 5, 6].map(dayIndex => {
      const d = new Date(monday);
      d.setDate(monday.getDate() + dayIndex);
      const dateStr = formatDateISO(d);

      const cycleMeta = getCycleDayForDate(dateStr, anchorDate, anchorDay);
      const dayWorkouts = allWorkouts.filter(w => w.date === dateStr);

      return {
        dayIndex,
        dayName: dayNames[dayIndex],
        shortName: shortNames[dayIndex],
        date: dateStr,
        dayNumber: d.getDate(),
        cycleDay: cycleMeta.cycleDay,
        cycleName: cycleMeta.name,
        routineId: cycleMeta.routineId,
        expectedTitle: cycleMeta.name,
        category: cycleMeta.category,
        isRest: cycleMeta.isRest,
        isToday: dateStr === todayStr,
        isFuture: dateStr > todayStr,
        isCompleted: dayWorkouts.length > 0,
        workouts: dayWorkouts,
        totalDuration: dayWorkouts.reduce((acc, w) => acc + (w.durationMinutes || 0), 0),
        totalXp: dayWorkouts.reduce((acc, w) => acc + (w.earnedXP || 0), 0)
      };
    });

    const completedCount = days.filter(d => d.isCompleted && !d.isRest).length;
    const activeDaysCount = days.filter(d => !d.isRest).length;
    const totalMinutesThisWeek = days.reduce((acc, d) => acc + d.totalDuration, 0);

    const todayCycle = getCycleDayForDate(todayStr, anchorDate, anchorDay);
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const tomorrowCycle = getCycleDayForDate(formatDateISO(tomorrow), anchorDate, anchorDay);

    return {
      mondayDate: formatDateISO(monday),
      days,
      completedDaysCount: completedCount,
      targetDaysCount: activeDaysCount,
      totalMinutesThisWeek,
      todayCycle,
      tomorrowCycle
    };
  }

  /**
   * Analítica: Volumen semanal de las últimas N semanas (Calidad vs Fondo).
   */
  getWeeklyVolumeHistory(numWeeks = 8) {
    const stats = gamification.getStats();
    const workouts = stats.workouts || [];
    const currentMonday = getMondayOfDate(new Date());
    const weeks = [];

    for (let i = numWeeks - 1; i >= 0; i--) {
      const m = new Date(currentMonday);
      m.setDate(currentMonday.getDate() - i * 7);
      const mondayStr = formatDateISO(m);

      const sun = new Date(m);
      sun.setDate(m.getDate() + 6);
      const sundayStr = formatDateISO(sun);

      const weekWorkouts = workouts.filter(w => w.date >= mondayStr && w.date <= sundayStr);
      let calidadMinutes = 0;
      let fondoMinutes = 0;

      weekWorkouts.forEach(w => {
        const mins = w.durationMinutes || 0;
        const rid = (w.routineId || '').toLowerCase();
        const title = (w.session || '').toLowerCase();
        if (w.category === 'calidad' || rid.includes('sweet_spot') || rid.includes('umbral') || title.includes('sweet spot') || title.includes('umbral')) {
          calidadMinutes += mins;
        } else {
          fondoMinutes += mins;
        }
      });

      const label = i === 0 ? 'Actual' : `${m.getDate()}/${m.getMonth() + 1}`;
      weeks.push({
        label,
        mondayStr,
        totalMinutes: calidadMinutes + fondoMinutes,
        calidadMinutes,
        fondoMinutes,
        sessionsCount: weekWorkouts.length
      });
    }
    return weeks;
  }

  /**
   * Analítica: Distribución acumulada de tiempo en zonas cardíacas (últimos N días).
   */
  getZoneDistributionStats(days = 30) {
    const stats = gamification.getStats();
    const workouts = stats.workouts || [];
    const cutoff = new Date();
    cutoff.setDate(cutoff.getDate() - days);
    const cutoffStr = formatDateISO(cutoff);

    const totals = { '1': 0, '2': 0, '3': 0, 'SS': 0, '4': 0, '5': 0 };
    let totalSec = 0;
    let complianceSum = 0;
    let complianceCount = 0;

    workouts.forEach(w => {
      if (!w.date || w.date < cutoffStr) return;
      if (w.zoneSeconds) {
        Object.keys(totals).forEach(z => {
          const sec = w.zoneSeconds[z] || 0;
          totals[z] += sec;
          totalSec += sec;
        });
      }
      if (typeof w.targetCompliancePct === 'number') {
        complianceSum += w.targetCompliancePct;
        complianceCount++;
      }
    });

    return {
      totals,
      totalSeconds: totalSec,
      avgCompliancePct: complianceCount > 0 ? Math.round(complianceSum / complianceCount) : null
    };
  }

  /**
   * Analítica: Tendencia de FC media para Fondo Z2 y Sweet Spot.
   */
  getEfficiencyTrend() {
    const stats = gamification.getStats();
    const withHr = (stats.workouts || []).filter(w => typeof w.avgBpm === 'number' && w.avgBpm > 0);

    const calcTrend = (list) => {
      if (list.length === 0) return { count: 0, latestAvg: null, delta: null };
      const recent = list.slice(-3);
      const latestAvg = Math.round(recent.reduce((s, w) => s + w.avgBpm, 0) / recent.length);
      if (list.length < 4) return { count: list.length, latestAvg, delta: null };
      const prev = list.slice(Math.max(0, list.length - 6), list.length - 3);
      const prevAvg = Math.round(prev.reduce((s, w) => s + w.avgBpm, 0) / prev.length);
      return { count: list.length, latestAvg, delta: latestAvg - prevAvg };
    };

    const z2List = withHr.filter(w => {
      const rid = (w.routineId || '').toLowerCase();
      const title = (w.session || '').toLowerCase();
      return w.category === 'fondo' || rid.includes('fondo') || rid.includes('z2') || title.includes('z2');
    });

    const ssList = withHr.filter(w => {
      const rid = (w.routineId || '').toLowerCase();
      const title = (w.session || '').toLowerCase();
      return rid.includes('sweet_spot') || title.includes('sweet spot');
    });

    return {
      z2: calcTrend(z2List),
      ss: calcTrend(ssList)
    };
  }

  /**
   * Analítica: Adherencia al microciclo 4D en los últimos N días.
   */
  getCycleAdherence(days = 28) {
    const stats = gamification.getStats();
    const workoutDates = new Set((stats.workouts || []).map(w => w.date));
    const anchorDate = this.plan.cycleAnchorDate || '2026-10-29';
    const anchorDay = this.plan.cycleAnchorDay || 1;

    const today = new Date();
    let expectedActive = 0;
    let completedActive = 0;

    for (let i = 0; i < days; i++) {
      const d = new Date(today);
      d.setDate(today.getDate() - i);
      const ds = formatDateISO(d);
      if (this.plan.startDate && ds < this.plan.startDate) continue;
      const meta = getCycleDayForDate(ds, anchorDate, anchorDay);
      if (!meta.isRest) {
        expectedActive++;
        if (workoutDates.has(ds)) completedActive++;
      }
    }

    return {
      expectedActive,
      completedActive,
      pct: expectedActive > 0 ? Math.min(100, Math.round((completedActive / expectedActive) * 100)) : 0
    };
  }

  setCycleAnchor(dateStr, cycleDay) {
    this.plan.cycleAnchorDate = dateStr || formatDateISO(new Date());
    this.plan.cycleAnchorDay = parseInt(cycleDay, 10) || 1;
    this.savePlan();
    return this.getCurrentProgress();
  }

  getWorkoutsForDate(dateStr) {
    const stats = gamification.getStats();
    return (stats.workouts || []).filter(w => w.date === dateStr);
  }

  getDayName(dateStr) {
    const d = new Date(dateStr + 'T12:00:00');
    const days = ['Domingo', 'Lunes', 'Martes', 'Miércoles', 'Jueves', 'Viernes', 'Sábado'];
    return days[d.getDay()];
  }

  setCurrentWeek(weekNumber) {
    const total = this.getTotalPlanWeeks();
    const valid = Math.max(1, Math.min(parseInt(weekNumber, 10) || 1, total));
    this.plan.currentWeek = valid;
    this.plan.weekAnchorDate = formatDateISO(new Date());
    this.plan.weekAnchorNumber = valid;

    const phases = this.getPhasesWithRanges();
    const current = phases.find(p => valid >= p.startWeek && valid <= p.endWeek);
    if (current) {
      this.plan.currentPhaseId = current.id;
    }
    this.savePlan();
    return this.getCurrentProgress();
  }

  setCurrentPhase(phaseId) {
    const phases = this.getPhasesWithRanges();
    const phase = phases.find(p => p.id === phaseId);
    if (phase) {
      return this.setCurrentWeek(phase.startWeek);
    }
    return this.getCurrentProgress();
  }

  resetProgress() {
    const todayStr = formatDateISO(new Date());
    this.plan.currentWeek = 1;
    this.plan.weekAnchorDate = todayStr;
    this.plan.weekAnchorNumber = 1;
    this.plan.currentPhaseId = this.plan.phases[0]?.id || 'fase1';
    this.plan.startDate = todayStr;
    this.savePlan();
    return this.getCurrentProgress();
  }

  exportPlanData() {
    return JSON.parse(JSON.stringify(this.plan));
  }

  importPlanData(data) {
    if (data && Array.isArray(data.phases)) {
      this.plan = data;
      this.savePlan();
    }
  }
}

export const trainingTracker = new TrainingTracker();
