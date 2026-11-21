/**
 * Sistema de Gamificación, Perfil Fisiológico y Estadísticas (LocalStorage)
 */

import { RANKS, LEVEL_XP_MULTIPLIERS, DEFAULT_MAX_HR, ACHIEVEMENTS, formatLocalDateISO } from './constants.js';

class GamificationManager {
  constructor() {
    this.storageKey = 'painCaveStats';
    this.hrKey = 'painCaveMaxHR';
  }

  getStats() {
    try {
      const raw = localStorage.getItem(this.storageKey);
      if (!raw) {
        const initial = {
          workouts: [],
          streak: 0,
          lastWorkoutDate: null,
          totalMinutes: 0,
          totalXP: 0
        };
        localStorage.setItem(this.storageKey, JSON.stringify(initial));
        return initial;
      }
      return JSON.parse(raw);
    } catch (e) {
      return { workouts: [], streak: 0, lastWorkoutDate: null, totalMinutes: 0, totalXP: 0 };
    }
  }

  saveStats(stats) {
    localStorage.setItem(this.storageKey, JSON.stringify(stats));
  }

  getMaxHR() {
    const raw = localStorage.getItem(this.hrKey);
    const num = parseInt(raw, 10);
    return (!isNaN(num) && num >= 100 && num <= 240) ? num : DEFAULT_MAX_HR;
  }

  setMaxHR(val) {
    const num = parseInt(val, 10);
    if (isNaN(num) || num < 100 || num > 240) {
      throw new Error("La Frecuencia Cardíaca Máxima debe estar entre 100 y 240 BPM.");
    }
    localStorage.setItem(this.hrKey, num);
    return num;
  }

  calculateRank(xp = 0) {
    let rank = RANKS[0];
    let prev = 0;
    for (let i = 0; i < RANKS.length; i++) {
      if (xp < RANKS[i].max) {
        rank = RANKS[i];
        break;
      }
      prev = RANKS[i].max;
    }
    const pct = rank.max === Infinity ? 100 : ((xp - prev) / (rank.max - prev)) * 100;
    return {
      title: rank.title,
      next: rank.max,
      progress: Math.min(Math.max(pct, 0), 100)
    };
  }

  getWeekStart(dateInput) {
    const d = typeof dateInput === 'string' ? new Date(dateInput + 'T12:00:00') : new Date(dateInput);
    d.setHours(0, 0, 0, 0);
    const day = d.getDay();
    d.setDate(d.getDate() - day + (day === 0 ? -6 : 1));
    return d.getTime();
  }

  recordWorkout(elapsedSeconds, sessionTitle, level, hrStats = null, extraMeta = {}) {
    if (elapsedSeconds < 15) return null;

    const stats = this.getStats();
    const today = new Date();
    const todayStr = formatLocalDateISO(today);

    // Racha semanal usando fechas locales consistentes
    if (stats.lastWorkoutDate) {
      const weeksDiff = Math.round((this.getWeekStart(todayStr) - this.getWeekStart(stats.lastWorkoutDate)) / 604800000);
      stats.streak = weeksDiff === 1 ? (stats.streak || 0) + 1 : (weeksDiff > 1 ? 1 : (stats.streak || 1));
    } else {
      stats.streak = 1;
    }

    stats.lastWorkoutDate = todayStr;
    const minutes = Math.floor(elapsedSeconds / 60);
    stats.totalMinutes = (stats.totalMinutes || 0) + minutes;

    // Cálculo de XP
    const mult = LEVEL_XP_MULTIPLIERS[level] || 0.10;
    const earnedXP = Math.floor(elapsedSeconds * mult);
    stats.totalXP = (stats.totalXP || 0) + earnedXP;

    const workoutRecord = {
      date: todayStr,
      timestamp: Date.now(),
      session: sessionTitle,
      level,
      durationMinutes: minutes,
      earnedXP,
      avgBpm: hrStats ? hrStats.avg : null,
      maxBpm: hrStats ? hrStats.max : null,
      zoneSeconds: hrStats ? hrStats.zoneSeconds : null,
      targetCompliancePct: hrStats ? hrStats.targetCompliancePct : null,
      routineId: extraMeta.routineId || null,
      category: extraMeta.category || null,
      dayName: extraMeta.day || null,
      phaseId: extraMeta.phaseId || level,
      phaseName: extraMeta.phaseName || null,
      weekNumber: extraMeta.weekNumber || null
    };

    stats.workouts.push(workoutRecord);

    this.saveStats(stats);
    return { earnedXP, totalXP: stats.totalXP, streak: stats.streak, workout: workoutRecord };
  }

  /**
   * Evalúa logros reales basados en consistencia, volumen y datos BLE.
   */
  getAchievements(planCurrentWeek = 1) {
    const stats = this.getStats();
    const workouts = stats.workouts || [];

    // Agrupar sesiones por semana calendario
    const weekCounts = {};
    let fondoMinutes = 0;
    let ssCount = 0;
    let bleCount = 0;

    workouts.forEach(w => {
      if (w.date) {
        const wk = String(this.getWeekStart(w.date));
        weekCounts[wk] = (weekCounts[wk] || 0) + 1;
      }
      const rid = (w.routineId || '').toLowerCase();
      const title = (w.session || '').toLowerCase();
      if (rid.includes('fondo') || rid.includes('z2') || w.category === 'fondo' || title.includes('z2') || title.includes('fondo')) {
        fondoMinutes += (w.durationMinutes || 0);
      }
      if (rid.includes('sweet_spot') || title.includes('sweet spot')) {
        ssCount++;
      }
      if (w.avgBpm) {
        bleCount++;
      }
    });

    const maxWeekSessions = Object.values(weekCounts).reduce((m, c) => Math.max(m, c), 0);

    const unlockedMap = {
      first_ride: workouts.length >= 1,
      week_3: maxWeekSessions >= 3,
      z2_5h: fondoMinutes >= 300,
      ss_3: ssCount >= 3,
      ble_5: bleCount >= 5,
      streak_4: (stats.streak || 0) >= 4,
      phase1_done: planCurrentWeek >= 5 || workouts.length >= 12,
      plan_12w: planCurrentWeek >= 12 || workouts.length >= 36
    };

    return ACHIEVEMENTS.map(a => ({
      ...a,
      unlocked: Boolean(unlockedMap[a.id])
    }));
  }

  importData(jsonString) {
    const data = JSON.parse(jsonString);
    if (!data || !Array.isArray(data.workouts)) {
      throw new Error("El archivo no tiene el formato válido de Pain Cave.");
    }
    this.saveStats(data);
    return data;
  }
}

export const gamification = new GamificationManager();
