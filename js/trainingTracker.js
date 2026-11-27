/**
 * Gestor del Ciclo Rotativo 8D y Analítica de Progreso (Sin Fases)
 */

import { gamification } from './gamification.js';
import { formatLocalDateISO } from './constants.js';

export const DEFAULT_PLAN_CONFIG = {
  id: 'plan_rotativo_8d_bici',
  schemaVersion: 5,
  name: 'Microciclo Rotativo 8D',
  startDate: null,
  cycleAnchorDate: '2026-11-27',
  cycleAnchorDay: 1
};

export const ROTATING_CYCLE_DAYS = [
  {
    cycleDay: 1,
    cycleIndex: 0,
    routineId: 'dia1_sweet_spot',
    name: 'Día 1 · Sweet Spot 3x11m',
    shortName: 'Día 1: Sweet Spot',
    category: 'calidad',
    isRest: false
  },
  {
    cycleDay: 2,
    cycleIndex: 1,
    routineId: 'dia2_fondo_z2_largo',
    name: 'Día 2 · Fondo Aeróbico Z2',
    shortName: 'Día 2: Fondo Z2',
    category: 'fondo',
    isRest: false
  },
  {
    cycleDay: 3,
    cycleIndex: 2,
    routineId: 'dia3_fuerza_torque',
    name: 'Día 3 · Fuerza Específica (SFR)',
    shortName: 'Día 3: Torque SFR',
    category: 'fuerza',
    isRest: false
  },
  {
    cycleDay: 4,
    cycleIndex: 3,
    routineId: null,
    name: 'Día 4 · Descanso Total',
    shortName: 'Día 4: Descanso',
    category: 'descanso',
    isRest: true
  },
  {
    cycleDay: 5,
    cycleIndex: 4,
    routineId: 'dia5_potencia_vo2',
    name: 'Día 5 · Umbral / VO2 Máx',
    shortName: 'Día 5: Umbral Z4',
    category: 'calidad',
    isRest: false
  },
  {
    cycleDay: 6,
    cycleIndex: 5,
    routineId: 'dia2_fondo_z2_largo',
    name: 'Día 6 · Fondo Aeróbico Z2',
    shortName: 'Día 6: Fondo Z2',
    category: 'fondo',
    isRest: false
  },
  {
    cycleDay: 7,
    cycleIndex: 6,
    routineId: 'dia7_z2_sprints',
    name: 'Día 7 · Cadencia y Neuromuscular',
    shortName: 'Día 7: Neuromuscular',
    category: 'fuerza',
    isRest: false
  },
  {
    cycleDay: 8,
    cycleIndex: 7,
    routineId: null,
    name: 'Día 8 · Descanso Total',
    shortName: 'Día 8: Descanso',
    category: 'descanso',
    isRest: true
  }
];

export function getCycleDayForDate(dateStr, anchorDate = '2026-11-27', anchorCycleDay = 1) {
  try {
    const cycleLen = ROTATING_CYCLE_DAYS.length;
    const [y1, m1, d1] = anchorDate.split('-').map(Number);
    const [y2, m2, d2] = dateStr.split('-').map(Number);
    const t1 = Date.UTC(y1, m1 - 1, d1);
    const t2 = Date.UTC(y2, m2 - 1, d2);
    const diffDays = Math.round((t2 - t1) / 86400000);
    const offset = ((anchorCycleDay - 1 + diffDays) % cycleLen + cycleLen) % cycleLen;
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
  }

  loadPlan() {
    try {
      const todayStr = formatDateISO(new Date());
      if (typeof localStorage === 'undefined') {
        return { ...DEFAULT_PLAN_CONFIG, startDate: todayStr };
      }
      const raw = localStorage.getItem(this.storageKey);
      if (!raw) {
        const initial = { ...DEFAULT_PLAN_CONFIG, startDate: todayStr };
        localStorage.setItem(this.storageKey, JSON.stringify(initial));
        return initial;
      }

      const parsed = JSON.parse(raw);
      if (!parsed.schemaVersion || parsed.schemaVersion < DEFAULT_PLAN_CONFIG.schemaVersion) {
        const migrated = {
          ...DEFAULT_PLAN_CONFIG,
          startDate: parsed.startDate || todayStr,
          cycleAnchorDate: parsed.cycleAnchorDate || todayStr,
          cycleAnchorDay: Math.max(1, Math.min(8, parseInt(parsed.cycleAnchorDay, 10) || 1))
        };
        this.savePlan(migrated);
        return migrated;
      }
      return parsed;
    } catch (e) {
      return { ...DEFAULT_PLAN_CONFIG, startDate: formatDateISO(new Date()) };
    }
  }

  savePlan(planData = this.plan) {
    this.plan = planData;
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem(this.storageKey, JSON.stringify(this.plan));
    }
  }

  getWeekOverview(targetDate = new Date()) {
    const monday = getMondayOfDate(targetDate);
    const todayStr = formatDateISO(new Date());
    const stats = gamification.getStats();
    const allWorkouts = stats.workouts || [];

    const anchorDate = this.plan.cycleAnchorDate || todayStr;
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
        category: cycleMeta.category,
        isRest: cycleMeta.isRest,
        isToday: dateStr === todayStr,
        isCompleted: dayWorkouts.length > 0,
        workouts: dayWorkouts,
        totalDuration: dayWorkouts.reduce((acc, w) => acc + (w.durationMinutes || 0), 0)
      };
    });

    const completedCount = days.filter(d => d.isCompleted && !d.isRest).length;
    const totalMinutesThisWeek = days.reduce((acc, d) => acc + d.totalDuration, 0);

    const todayCycle = getCycleDayForDate(todayStr, anchorDate, anchorDay);
    const tomorrow = new Date();
    tomorrow.setDate(tomorrow.getDate() + 1);
    const tomorrowCycle = getCycleDayForDate(formatDateISO(tomorrow), anchorDate, anchorDay);

    return {
      mondayDate: formatDateISO(monday),
      days,
      completedDaysCount: completedCount,
      totalMinutesThisWeek,
      todayCycle,
      tomorrowCycle
    };
  }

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
        if (w.category === 'calidad' || rid.includes('sweet_spot') || rid.includes('vo2') || title.includes('sweet spot') || title.includes('potencia')) {
          calidadMinutes += mins;
        } else {
          fondoMinutes += mins;
        }
      });

      const label = i === 0 ? 'Actual' : `${m.getDate()}/${m.getMonth() + 1}`;
      weeks.push({
        label,
        totalMinutes: calidadMinutes + fondoMinutes,
        calidadMinutes,
        fondoMinutes
      });
    }
    return weeks;
  }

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

  getCycleAdherence(days = 28) {
    const stats = gamification.getStats();
    const workoutDates = new Set((stats.workouts || []).map(w => w.date));
    const anchorDate = this.plan.cycleAnchorDate || formatDateISO(new Date());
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

  exportPlanData() {
    return JSON.parse(JSON.stringify(this.plan));
  }

  importPlanData(data) {
    if (data && typeof data === 'object') {
      this.plan = {
        ...DEFAULT_PLAN_CONFIG,
        startDate: data.startDate || formatDateISO(new Date()),
        cycleAnchorDate: data.cycleAnchorDate || formatDateISO(new Date()),
        cycleAnchorDay: Math.max(1, Math.min(8, parseInt(data.cycleAnchorDay, 10) || 1))
      };
      this.savePlan();
    }
  }
}

export const trainingTracker = new TrainingTracker();
