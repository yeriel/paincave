/**
 * Manejador de la Interfaz de Usuario (UI) y Visualización
 * Flujo de 3 vistas (Entrenar / Progreso / Perfil) + Modo Cockpit dedicado al manillar
 */

import { gamification } from './gamification.js';
import { ROUTINES_POOL } from './workouts.js';
import { ZONE_COLORS, ZONE_LABELS, getZoneBpmBounds, getZoneBpmRange } from './constants.js';
import { soundEngine } from './audio.js';
import { trainingTracker, formatDateISO, getCycleDayForDate, ROTATING_CYCLE_DAYS } from './trainingTracker.js';

const CIRC = 2 * Math.PI * 90;

export function formatTime(seconds) {
  const m = Math.floor(seconds / 60);
  const s = seconds % 60;
  return `${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
}

export function generateMiniProfileSvg(steps, width = 90, height = 20) {
  const total = steps.reduce((a, s) => a + s.t, 0);
  if (total === 0) return '';
  let x = 0;
  let rects = '';

  steps.forEach(st => {
    const w = Math.max(1.2, (st.t / total) * width);
    const rpeVal = st.rpe || (st.zone === 'SS' ? 7.8 : (st.zone ? st.zone * 2 : 5));
    const h = Math.max(3, Math.min(height, (rpeVal / 10) * height));
    const y = height - h;
    const color = ZONE_COLORS[st.zone] || ZONE_COLORS[2];
    rects += `<rect x="${x.toFixed(1)}" y="${y.toFixed(1)}" width="${w.toFixed(1)}" height="${h.toFixed(1)}" fill="${color}" rx="1" />`;
    x += w;
  });

  return `<svg width="${width}" height="${height}" viewBox="0 0 ${width} ${height}" class="overflow-hidden rounded opacity-85 group-hover:opacity-100 transition-opacity shrink-0">${rects}</svg>`;
}

export class UIManager {
  constructor() {
    this.CIRC = CIRC;
    this.currentWorkoutSteps = [];
    this.currentStep = null;
    this.selectedCalendarDate = formatDateISO(new Date());
    this.calendarViewDate = new Date();
    this.activeView = 'train';
    this.isRideActive = false;
    this.showRemainingTime = false;
    this.lastTickData = null;
    this.hydrationToastTimeout = null;
  }

  init() {
    this.initTheme();
    this.updateMiniRank();
    this.renderHeroTodayCard();
    document.addEventListener('fullscreenchange', () => this.handleFullscreenChange());
  }

  initTheme() {
    const saved = typeof localStorage !== 'undefined' ? localStorage.getItem('painCaveTheme') : 'light';
    const isDark = saved === 'dark';
    this.applyTheme(isDark);
  }

  toggleTheme() {
    const isDark = !document.body.classList.contains('dark-mode');
    this.applyTheme(isDark);
    if (typeof localStorage !== 'undefined') {
      localStorage.setItem('painCaveTheme', isDark ? 'dark' : 'light');
    }
  }

  applyTheme(isDark) {
    if (document.body && document.body.classList) {
      document.body.classList.toggle('dark-mode', isDark);
    }
    const icon = document.getElementById('themeToggleIcon');
    if (icon) {
      icon.className = isDark ? 'ti ti-sun text-base' : 'ti ti-moon text-base';
    }
    if (typeof document.querySelector === 'function') {
      const meta = document.querySelector('meta[name="theme-color"]');
      if (meta) meta.setAttribute('content', isDark ? '#121212' : '#F6F6F8');
    }
  }

  updateMiniRank() {
    const weekOverview = trainingTracker.getWeekOverview();
    const todayCycle = weekOverview.todayCycle;
    const sub = document.getElementById('headerSubLabel');
    if (sub && !this.isRideActive && todayCycle) {
      sub.textContent = `Día ${todayCycle.cycleDay} de 8 · ${todayCycle.shortName.replace(/Día \d+: /, '')}`;
    }
  }

  switchView(viewName) {
    this.activeView = viewName;
    const views = {
      train: document.getElementById('viewTrain'),
      progress: document.getElementById('viewProgress'),
      profile: document.getElementById('viewProfile')
    };
    const navBtns = {
      train: document.getElementById('navBtnTrain'),
      progress: document.getElementById('navBtnProgress'),
      profile: document.getElementById('navBtnProfile')
    };
    const titles = {
      train: 'Entrenar',
      progress: 'Progreso',
      profile: 'Perfil'
    };

    const label = document.getElementById('sessionLabel');
    if (label && !this.isRideActive) {
      label.textContent = titles[viewName] || 'Pain Cave';
    }
    this.updateMiniRank();

    Object.keys(views).forEach(k => {
      if (views[k]) views[k].classList.toggle('hidden', k !== viewName);
      if (navBtns[k]) {
        navBtns[k].classList.toggle('nav-active', k === viewName);
      }
    });

    if (viewName === 'progress') {
      this.renderProgressView();
    } else if (viewName === 'profile') {
      this.renderProfileView();
    } else {
      this.renderHeroTodayCard();
    }
  }

  setRideMode(isRunning, isPaused = false) {
    this.isRideActive = isRunning;
    const cockpit = document.getElementById('cockpitSection');
    const views = document.getElementById('viewsContainer');
    const bottomNav = document.getElementById('bottomNav');
    const profile = document.getElementById('workoutProfileContainer');
    const controls = document.getElementById('inRideControls');
    const pauseBtn = document.getElementById('btnMainPause');
    const pauseBadge = document.getElementById('timerPauseBadge');

    if (isRunning) {
      if (cockpit) cockpit.classList.remove('hidden');
      if (views) views.classList.add('hidden');
      if (bottomNav) bottomNav.classList.add('hidden');
      if (profile) profile.classList.remove('hidden');
      if (controls) controls.classList.remove('hidden');
      if (pauseBadge) pauseBadge.classList.toggle('hidden', !isPaused);
      if (pauseBtn) {
        pauseBtn.innerHTML = isPaused ? '<i class="ti ti-player-play text-lg"></i> REANUDAR' : '<i class="ti ti-player-pause text-lg"></i> PAUSAR';
        pauseBtn.className = isPaused
          ? 'flex-1 py-3.5 rounded-xl font-black text-sm text-white bg-emerald-600 hover:bg-emerald-500 flex items-center justify-center gap-2 active:scale-95 transition-all shadow-md'
          : 'flex-1 py-3.5 rounded-xl font-black text-sm text-white bg-[#FC5200] hover:bg-[#E04800] flex items-center justify-center gap-2 active:scale-95 transition-all shadow-md';
      }
    } else {
      if (cockpit) cockpit.classList.add('hidden');
      if (views) views.classList.remove('hidden');
      if (bottomNav) bottomNav.classList.remove('hidden');
      if (profile) profile.classList.add('hidden');
      if (controls) controls.classList.add('hidden');
      if (pauseBadge) pauseBadge.classList.add('hidden');
      this.updateMiniRank();
      this.renderHeroTodayCard();
    }
  }

  toggleFullscreen() {
    const btn = document.getElementById('btnFullscreen');
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen({ navigationUI: 'hide' }).catch(() => {
        document.documentElement.requestFullscreen().catch(() => {});
      });
      document.body.classList.add('is-fullscreen');
      if (btn) btn.innerHTML = '<i class="ti ti-minimize text-base"></i>';
    } else {
      if (document.exitFullscreen) {
        document.exitFullscreen().catch(() => {});
      }
      document.body.classList.remove('is-fullscreen');
      if (btn) btn.innerHTML = '<i class="ti ti-maximize text-base"></i>';
    }
  }

  handleFullscreenChange() {
    const btn = document.getElementById('btnFullscreen');
    const active = Boolean(document.fullscreenElement);
    document.body.classList.toggle('is-fullscreen', active);
    if (!btn) return;
    btn.innerHTML = active ? '<i class="ti ti-minimize text-base"></i>' : '<i class="ti ti-maximize text-base"></i>';
  }

  updateInterfaceColors(currentBpm, fallbackRpe, isHRMConnected) {
    let color = '#FC5200';
    const card = document.getElementById('mainCard');
    const bpmDeltaIcon = document.getElementById('bpmDeltaIcon');
    const bpmLabel = document.getElementById('bpmLabel');

    if (card) {
      card.className = "pc-card rounded-2xl p-4 transition-all duration-500 relative";
    }

    if (isHRMConnected && currentBpm) {
      const maxHr = gamification.getMaxHR();
      const pct = (currentBpm / maxHr) * 100;
      if (pct < 60) {
        color = '#9CA3AF';
      } else if (pct < 75) {
        color = '#10B981';
        if (card) card.classList.add('zone-card-z2');
      } else if (pct < 85) {
        color = '#EAB308';
        if (card) card.classList.add('zone-card-z3');
      } else if (pct < 94) {
        color = '#FC5200';
        if (card) card.classList.add('zone-card-ss');
      } else {
        color = '#EF4444';
        if (card) card.classList.add('zone-card-z5');
      }

      if (this.currentStep && this.currentStep.zone) {
        const bounds = getZoneBpmBounds(this.currentStep.zone, maxHr);
        if (bpmDeltaIcon && bpmLabel) {
          bpmDeltaIcon.classList.remove('hidden');
          if (currentBpm < bounds.min) {
            bpmDeltaIcon.textContent = '↑';
            bpmDeltaIcon.className = 'text-xs font-bold font-mono pc-amber';
            bpmLabel.textContent = 'Sube el ritmo';
          } else if (currentBpm > bounds.max) {
            bpmDeltaIcon.textContent = '↓';
            bpmDeltaIcon.className = 'text-xs font-bold font-mono pc-rose';
            bpmLabel.textContent = 'Baja el ritmo';
          } else {
            bpmDeltaIcon.textContent = '✓';
            bpmDeltaIcon.className = 'text-xs font-bold font-mono pc-emerald';
            bpmLabel.textContent = 'En zona';
          }
        }
      } else if (bpmDeltaIcon && bpmLabel) {
        bpmDeltaIcon.textContent = '';
        bpmDeltaIcon.classList.add('hidden');
        bpmLabel.textContent = 'Pulsómetro BLE';
      }
    } else {
      if (bpmDeltaIcon) {
        bpmDeltaIcon.textContent = '';
        bpmDeltaIcon.classList.add('hidden');
      }
      if (bpmLabel) bpmLabel.textContent = isHRMConnected ? 'Conectado' : 'Conectar';

      const rpe = fallbackRpe !== null && fallbackRpe !== undefined ? fallbackRpe : 4;
      if (card) {
        if (rpe <= 4) {
          color = '#10B981';
        } else if (rpe <= 6.5) {
          color = '#EAB308';
          card.classList.add('zone-card-z3');
        } else if (rpe <= 8.5) {
          color = '#FC5200';
          card.classList.add('zone-card-ss');
        } else {
          color = '#EF4444';
          card.classList.add('zone-card-z5');
        }
      }
    }

    const ring = document.getElementById('timerRing');
    if (ring) ring.style.stroke = color;
  }

  renderStep({ step, stepIndex, totalSteps, nextStep }, isHRMConnected, currentBpm) {
    this.currentStep = step;
    document.getElementById('sessionLabel').textContent = step.phase;
    document.getElementById('exPhase').textContent = `FASE ${stepIndex + 1} / ${totalSteps}`;
    document.getElementById('exName').textContent = step.phase;

    const postBadge = document.getElementById('exPostureBadge');
    const postText = document.getElementById('exPostureText');
    const postIcon = document.getElementById('exPostureIcon');
    postBadge.classList.remove('hidden');
    postBadge.classList.add('flex');
    if (step.posture === 'aero') {
      postText.textContent = 'Posición Aero';
      postIcon.textContent = '🚴';
      postBadge.className = 'flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] uppercase tracking-wider font-extrabold pc-pill-orange-soft';
    } else if (step.posture === 'de pie') {
      postText.textContent = 'De pie';
      postIcon.textContent = '⚡';
      postBadge.className = 'flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] uppercase tracking-wider font-extrabold pc-tile pc-amber';
    } else {
      postText.textContent = 'Sentado';
      postIcon.textContent = '🪑';
      postBadge.className = 'flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[11px] uppercase tracking-wider font-extrabold pc-tile pc-muted';
    }

    document.getElementById('cadenceVal').textContent = step.cadence ? step.cadence : '—';
    document.getElementById('cadenceUnit').textContent = step.cadence ? 'RPM' : 'Libre';

    const pacerDot = document.getElementById('cadencePacerDot');
    if (pacerDot) {
      if (step.cadence && step.cadence > 0) {
        pacerDot.classList.remove('hidden');
        pacerDot.style.animationDuration = `${(60 / step.cadence).toFixed(2)}s`;
      } else {
        pacerDot.classList.add('hidden');
      }
    }

    const zoneStr = step.zone ? (String(step.zone).toUpperCase() === 'SS' ? 'SS' : 'Z' + step.zone) : '—';
    document.getElementById('zoneVal').textContent = zoneStr;
    document.getElementById('zoneBpmTarget').textContent = step.zone ? getZoneBpmRange(step.zone) + ' BPM' : 'BPM';

    document.getElementById('rpeVal').textContent = step.rpe !== null ? step.rpe : '—';
    document.getElementById('rpeFill').style.width = step.rpe ? (step.rpe / 10 * 100) + '%' : '0%';

    document.getElementById('bpmVal').textContent = (isHRMConnected && currentBpm) ? currentBpm : '—';
    this.updateInterfaceColors(currentBpm, step.rpe, isHRMConnected);

    document.getElementById('stepCounter').textContent = `${stepIndex + 1} / ${totalSteps}`;
    this.updateDots(stepIndex, totalSteps);

    const ring = document.getElementById('timerRing');
    if (ring) ring.style.strokeDashoffset = 0;

    if (nextStep) {
      document.getElementById('nextName').textContent = nextStep.phase;
      const details = [];
      if (nextStep.cadence) details.push(`${nextStep.cadence} RPM`);
      if (nextStep.rpe) details.push(`RPE ${nextStep.rpe}`);
      details.push(formatTime(nextStep.t));
      details.push(nextStep.posture === 'aero' ? '🚴 Aero' : (nextStep.posture === 'de pie' ? '⚡ De pie' : '🪑 Sentado'));
      document.getElementById('nextMeta').textContent = details.join(' · ');
    } else {
      document.getElementById('nextName').textContent = 'Meta';
      document.getElementById('nextMeta').textContent = 'Último bloque';
    }

    this.highlightProfileStep(stepIndex);
  }

  renderTick({ timeLeft, stepTotal, elapsedTotal, durationTotal, globalProgress }) {
    this.lastTickData = { elapsedTotal, durationTotal };
    document.getElementById('timerDisplay').textContent = formatTime(timeLeft);
    const ring = document.getElementById('timerRing');
    if (ring) {
      ring.style.strokeDashoffset = this.CIRC * (1 - (timeLeft / stepTotal));
    }
    this.updateGlobalTimeText(elapsedTotal, durationTotal);
    document.getElementById('globalProgress').style.width = `${Math.min(100, globalProgress * 100)}%`;

    const marker = document.getElementById('profileProgressMarker');
    if (marker) {
      marker.style.left = `${Math.min(100, globalProgress * 100)}%`;
    }
  }

  updateGlobalTimeText(elapsedTotal, durationTotal) {
    const el = document.getElementById('globalTime');
    if (!el) return;
    if (this.showRemainingTime) {
      const rem = Math.max(0, durationTotal - elapsedTotal);
      el.textContent = `-${formatTime(rem)} rest.`;
    } else {
      el.textContent = `${formatTime(elapsedTotal)} / ${formatTime(durationTotal)}`;
    }
  }

  toggleTimeDisplayMode() {
    this.showRemainingTime = !this.showRemainingTime;
    if (this.lastTickData) {
      this.updateGlobalTimeText(this.lastTickData.elapsedTotal, this.lastTickData.durationTotal);
    }
  }

  showHydrationToast() {
    const el = document.getElementById('hydrationToast');
    if (!el) return;
    el.classList.remove('hidden');
    clearTimeout(this.hydrationToastTimeout);
    this.hydrationToastTimeout = setTimeout(() => {
      el.classList.add('hidden');
    }, 6000);
  }

  renderWorkoutProfileBar(steps) {
    this.currentWorkoutSteps = steps;
    const container = document.getElementById('workoutProfileBar');
    if (!container) return;

    container.innerHTML = '';
    const totalDuration = steps.reduce((a, s) => a + s.t, 0);
    if (totalDuration === 0) return;

    steps.forEach((st, idx) => {
      const widthPct = (st.t / totalDuration) * 100;
      const rpeVal = st.rpe || (st.zone === 'SS' ? 7.8 : (st.zone ? st.zone * 2 : 5));
      const heightPct = Math.max(30, Math.min(100, (rpeVal / 10) * 100));
      const color = ZONE_COLORS[st.zone] || ZONE_COLORS[2];

      const block = document.createElement('div');
      block.id = `profile-step-${idx}`;
      block.className = "relative h-full flex flex-col justify-end group transition-all duration-300";
      block.style.width = `${widthPct}%`;
      block.innerHTML = `<div class="w-full rounded-t-sm transition-all duration-300 opacity-75 group-hover:opacity-100" style="height: ${heightPct}%; background-color: ${color};"></div>`;
      block.title = `${idx + 1}. ${st.phase} (${formatTime(st.t)})`;
      container.appendChild(block);
    });

    const marker = document.createElement('div');
    marker.id = 'profileProgressMarker';
    marker.className = "absolute top-0 bottom-0 w-1 bg-white shadow-[0_0_6px_#ffffff] z-10 transition-all duration-1000 ease-linear pointer-events-none";
    marker.style.left = '0%';
    container.appendChild(marker);
  }

  highlightProfileStep(stepIndex) {
    if (!this.currentWorkoutSteps) return;
    this.currentWorkoutSteps.forEach((_, idx) => {
      const block = document.getElementById(`profile-step-${idx}`);
      if (!block) return;
      const inner = block.firstElementChild;
      if (!inner || !inner.classList) return;
      if (idx === stepIndex) {
        inner.classList.remove('opacity-75');
        inner.classList.add('opacity-100', 'ring-1', 'ring-white');
      } else if (idx < stepIndex) {
        inner.classList.remove('opacity-100', 'ring-1', 'ring-white');
        inner.classList.add('opacity-40');
      } else {
        inner.classList.remove('opacity-40', 'ring-1', 'ring-white');
        inner.classList.add('opacity-75');
      }
    });
  }

  buildDots(count) {
    const c = document.getElementById('stepDots');
    if (!c) return;
    c.innerHTML = '';
    const max = Math.min(count, 16);
    for (let i = 0; i < max; i++) {
      const d = document.createElement('div');
      d.id = 'dot-' + i;
      c.appendChild(d);
    }
    if (count > 16) {
      const s = document.createElement('span');
      s.className = 'text-[10px] text-zinc-500 font-bold ml-0.5';
      s.textContent = '+' + (count - 16);
      c.appendChild(s);
    }
  }

  updateDots(currentStep, count) {
    for (let i = 0; i < Math.min(count, 16); i++) {
      const d = document.getElementById('dot-' + i);
      if (!d) continue;
      d.className = 'rounded-full transition-all duration-300 ' + (
        i < currentStep
          ? 'w-[6px] h-[6px] bg-[#10b981]'
          : (i === currentStep ? 'w-[9px] h-[9px] bg-[#FC5200] shadow-[0_0_6px_#FC5200]' : 'w-[6px] h-[6px] bg-[#333333]')
      );
    }
  }

  /**
   * Tarjeta semanal con barras píldora L-D (inspirada en pantalla 1) + Hero de hoy
   */
  renderHeroTodayCard() {
    const strip = document.getElementById('weeklyStripCard');
    const weekOverview = trainingTracker.getWeekOverview();

    if (strip) {
      const barsHtml = weekOverview.days.map(d => {
        const shortL = d.shortName[0];
        const hasWork = d.isCompleted;
        const hPct = hasWork ? Math.max(38, Math.min(100, Math.round((d.totalDuration / 80) * 100))) : (d.isToday ? 35 : 48);
        const barColor = hasWork ? '#FC5200' : (d.isToday ? 'rgba(252,82,0,0.45)' : 'var(--pc-bar-idle)');
        const txtColor = d.isToday ? 'text-[#FC5200] font-black' : 'pc-subtle';
        return `
          <div style="display:flex; flex-direction:column; align-items:center; gap:5px;">
            <div style="width:10px; height:38px; border-radius:9999px; background:var(--pc-bar-track); display:flex; align-items:flex-end; overflow:hidden;">
              <div style="width:100%; height:${hPct}%; background:${barColor}; border-radius:9999px;"></div>
            </div>
            <span class="text-[9px] font-bold ${txtColor}">${shortL}</span>
          </div>
        `;
      }).join('');

      strip.innerHTML = `
        <div class="flex items-center justify-between gap-4">
          <div class="min-w-0">
            <div class="text-[10px] font-bold pc-muted uppercase tracking-wider">Esta Semana</div>
            <div class="text-2xl font-black pc-text font-mono tabular-nums leading-tight mt-0.5">
              ${weekOverview.totalMinutesThisWeek} <span class="text-xs font-bold pc-muted">min</span>
            </div>
            <div class="text-[11px] pc-emerald font-bold mt-0.5">
              ${weekOverview.completedDaysCount} sesiones · Día ${weekOverview.todayCycle?.cycleDay || 1}/8
            </div>
          </div>
          <div style="display:flex; align-items:flex-end; gap:6px; flex-shrink:0;">${barsHtml}</div>
        </div>
      `;
    }

    const container = document.getElementById('heroTodayCard');
    if (!container) return;

    const todayCycle = weekOverview.todayCycle;
    const todayStr = formatDateISO(new Date());
    const todayWorkouts = trainingTracker.getWorkoutsForDate(todayStr);
    const doneToday = todayWorkouts.length > 0;

    if (!todayCycle || todayCycle.isRest) {
      const restDayNum = todayCycle?.cycleDay || 4;
      const weights = gamification.getWeightHistory();
      const todayWeight = weights.find(w => w.date === todayStr);
      const lastWeight = weights.length > 0 ? weights[weights.length - 1] : null;
      const weightPlaceholder = lastWeight ? String(lastWeight.kg) : '75.0';

      container.innerHTML = `
        <div class="pc-card rounded-2xl p-4 space-y-3">
          <div>
            <div class="flex items-center justify-between mb-1.5">
              <span class="text-[10px] font-bold uppercase tracking-wider pc-muted">Microciclo 8D</span>
              <span class="text-[10px] font-bold px-2.5 py-0.5 rounded-full pc-tile pc-muted">Día ${restDayNum} · Descanso</span>
            </div>
            <h2 class="text-lg font-black pc-text flex items-center gap-2">
              <i class="ti ti-moon text-[#FC5200]"></i> Descanso Total
            </h2>
            <p class="text-xs pc-muted mt-0.5">Asimilación muscular y control de peso en ayunas.</p>
          </div>
          <div class="pc-tile rounded-xl p-2.5 flex items-center justify-between gap-2">
            <div class="min-w-0">
              <span class="text-[10px] font-bold uppercase text-[#FC5200] block">Peso de Control (W/kg)</span>
              <span class="text-xs pc-text font-semibold">${todayWeight ? `✓ Registrado hoy: ${todayWeight.kg} kg` : 'Registra tu peso de hoy'}</span>
            </div>
            <div class="flex items-center gap-1.5 shrink-0">
              <input type="number" id="restDayWeightInput" step="0.1" min="30" max="250" value="${todayWeight ? todayWeight.kg : ''}" placeholder="${weightPlaceholder}" class="w-16 pc-input rounded-lg text-center font-mono font-bold text-xs py-1.5 outline-none">
              <button type="button" onclick="window.painCaveApp.saveWeightFromInput('restDayWeightInput')" class="px-3 py-1.5 rounded-lg text-xs font-bold bg-[#FC5200] text-white active:scale-95">Guardar</button>
            </div>
          </div>
        </div>
      `;
      return;
    }

    const routine = ROUTINES_POOL.find(r => r.id === todayCycle.routineId) || ROUTINES_POOL[0];
    const steps = routine.steps;
    const mins = Math.round(steps.reduce((a, s) => a + s.t, 0) / 60);
    const miniSvg = generateMiniProfileSvg(steps, 120, 24);

    container.innerHTML = `
      <div class="pc-card rounded-2xl p-4">
        <div class="flex items-center justify-between mb-1.5">
          <span class="text-[10px] font-black uppercase tracking-wider text-[#FC5200] flex items-center gap-1">
            <i class="ti ti-target"></i> Día ${todayCycle.cycleDay} · Hoy
          </span>
          ${doneToday
            ? `<span class="text-[10px] font-bold px-2.5 py-0.5 rounded-full pc-badge-auto">✓ Completada</span>`
            : `<span class="text-[10px] font-mono font-bold px-2.5 py-0.5 rounded-full pc-tile pc-text">${mins} min</span>`
          }
        </div>
        <div class="flex items-center justify-between gap-3 mb-3">
          <div class="min-w-0">
            <h2 class="text-lg sm:text-xl font-black pc-text leading-tight truncate">${routine.title}</h2>
            <p class="text-xs pc-muted mt-0.5 truncate">${routine.subtitle}</p>
          </div>
          ${miniSvg}
        </div>
        <button type="button" onclick="window.painCaveApp.openPreWorkoutModal('${routine.id}')" class="w-full py-3 rounded-full text-xs font-black bg-[#FC5200] hover:bg-[#E04800] text-white flex items-center justify-between px-5 shadow-md active:scale-95 transition-all">
          <span class="flex items-center gap-2"><i class="ti ti-bike text-base"></i> ${doneToday ? 'Repetir Sesión' : 'Iniciar Sesión'}</span>
          <i class="ti ti-chevron-right text-base"></i>
        </button>
      </div>
    `;
  }

  renderRoutinesPool(activeCategory = 'todos') {
    const container = document.getElementById('routinesPoolGrid');
    if (!container) return;
    container.innerHTML = '';

    const weekOverview = trainingTracker.getWeekOverview();
    const todayCycle = weekOverview.todayCycle;
    const tomorrowCycle = weekOverview.tomorrowCycle;

    const dotCalidad = document.getElementById('pillDotCalidad');
    const dotFondo = document.getElementById('pillDotFondo');
    const dotFuerza = document.getElementById('pillDotFuerza');
    if (dotCalidad) dotCalidad.classList.toggle('hidden', todayCycle?.category !== 'calidad');
    if (dotFondo) dotFondo.classList.toggle('hidden', todayCycle?.category !== 'fondo');
    if (dotFuerza) dotFuerza.classList.toggle('hidden', todayCycle?.category !== 'fuerza');

    const filtered = ROUTINES_POOL.filter(r => activeCategory === 'todos' || r.category === activeCategory);

    filtered.forEach(routine => {
      const steps = routine.steps;
      const totalSec = steps.reduce((a, s) => a + s.t, 0);
      const minutes = Math.round(totalSec / 60);
      const miniSvg = generateMiniProfileSvg(steps);

      const isTodayRoutine = (todayCycle && todayCycle.routineId === routine.id);
      const isTomorrowRoutine = (tomorrowCycle && tomorrowCycle.routineId === routine.id);

      let badgeHtml = '';
      if (isTodayRoutine) {
        badgeHtml = `<span class="text-[9px] uppercase font-bold pc-pill-orange-soft px-2 py-0.5 rounded-full">Hoy</span>`;
      } else if (isTomorrowRoutine) {
        badgeHtml = `<span class="text-[9px] uppercase font-bold pc-tile pc-amber px-2 py-0.5 rounded-full">Mañana</span>`;
      }

      const card = document.createElement('button');
      card.className = `pc-card p-3.5 rounded-2xl text-left transition-all active:scale-[0.98] group flex flex-col justify-between`;
      if (isTodayRoutine) card.style.borderColor = 'rgba(252, 82, 0, 0.55)';
      card.onclick = () => window.painCaveApp.openPreWorkoutModal(routine.id);

      card.innerHTML = `
        <div class="w-full">
          <div class="flex items-center justify-between mb-1">
            <span class="text-xs sm:text-sm font-black pc-text group-hover:text-[#FC5200] transition-colors truncate mr-1.5">
              ${routine.title}
            </span>
            <div class="flex items-center gap-1 shrink-0">
              ${badgeHtml}
              <span class="text-[10px] font-mono font-bold pc-text pc-tile px-2 py-0.5 rounded-full">
                ${minutes}m
              </span>
            </div>
          </div>
          <div class="text-[11px] pc-muted mb-2.5 truncate">
            ${routine.subtitle}
          </div>
        </div>
        <div class="w-full pt-2 pc-border-t flex items-center justify-between">
          ${miniSvg}
          <span class="text-[#FC5200] text-xs font-bold flex items-center gap-0.5 group-hover:translate-x-0.5 transition-transform">
            Abrir <i class="ti ti-chevron-right text-xs"></i>
          </span>
        </div>
      `;
      container.appendChild(card);
    });

    if (activeCategory === 'todos' || activeCategory === 'descanso') {
      const isTodayRest = (todayCycle && todayCycle.isRest);
      const isTomorrowRest = (tomorrowCycle && tomorrowCycle.isRest);

      let restBadge = `<span class="text-[9px] uppercase font-mono font-bold pc-muted pc-tile px-2 py-0.5 rounded-full">Relax</span>`;
      if (isTodayRest) restBadge = `<span class="text-[9px] uppercase font-bold pc-pill-orange-soft px-2 py-0.5 rounded-full">Hoy</span>`;
      else if (isTomorrowRest) restBadge = `<span class="text-[9px] uppercase font-bold pc-tile pc-amber px-2 py-0.5 rounded-full">Mañana</span>`;

      const restCard = document.createElement('div');
      restCard.className = `pc-card p-3.5 rounded-2xl text-left flex flex-col justify-between opacity-85`;
      if (isTodayRest) restCard.style.borderColor = 'rgba(252, 82, 0, 0.55)';
      restCard.innerHTML = `
        <div class="flex items-center justify-between mb-1">
          <span class="text-xs sm:text-sm font-black pc-text flex items-center gap-1.5">
            <i class="ti ti-moon text-[#FC5200]"></i> Días 4 y 8 · Descanso Total
          </span>
          ${restBadge}
        </div>
        <div class="text-[11px] pc-muted">
          Asimilación y descanso muscular completo.
        </div>
      `;
      container.appendChild(restCard);
    }
  }

  showWorkoutSummaryModal(summaryData) {
    const { sessionTitle, totalSeconds, hrStats, statsRecorded } = summaryData;

    document.getElementById('summarySessionTitle').textContent = sessionTitle;
    document.getElementById('summaryTotalTime').textContent = formatTime(totalSeconds);
    document.getElementById('summaryXp').textContent = `+${statsRecorded ? statsRecorded.earnedXP : 0} XP`;

    const avgEl = document.getElementById('summaryAvgHr');
    const compEl = document.getElementById('summaryCompliance');
    if (hrStats && hrStats.avg) {
      avgEl.textContent = `${hrStats.avg} BPM`;
      compEl.textContent = typeof hrStats.targetCompliancePct === 'number' ? `${hrStats.targetCompliancePct}%` : `Máx ${hrStats.max}`;
    } else {
      avgEl.textContent = '—';
      compEl.textContent = 'Sin BLE';
    }

    const driftRow = document.getElementById('summaryDriftRow');
    const driftVal = document.getElementById('summaryDriftVal');
    if (driftRow && driftVal) {
      if (hrStats && typeof hrStats.cardiacDriftPct === 'number') {
        const sign = hrStats.cardiacDriftPct > 0 ? '+' : '';
        driftVal.textContent = `${sign}${hrStats.cardiacDriftPct}%`;
        driftVal.className = `font-mono font-black ${hrStats.cardiacDriftPct <= 4 ? 'pc-emerald' : 'pc-amber'}`;
        driftRow.classList.remove('hidden');
      } else {
        driftRow.classList.add('hidden');
      }
    }

    const resInput = document.getElementById('summaryResistanceInput');
    if (resInput) resInput.value = '';
    document.querySelectorAll('.feeling-btn').forEach(b => {
      b.className = 'feeling-btn py-1.5 rounded-lg text-[11px] font-bold pc-card pc-muted';
    });

    this.updateMiniRank();
    this.openModal('summaryModal');
  }

  openModal(id) {
    const overlay = document.getElementById('modalOverlay');
    if (overlay) {
      overlay.classList.remove('hidden');
      overlay.classList.add('flex');
    }
    ['preWorkoutModal', 'resumeModal', 'customModal', 'exitModal', 'summaryModal'].forEach(m => {
      const el = document.getElementById(m);
      if (el) el.classList.add('hidden');
    });
    const target = document.getElementById(id);
    if (target) target.classList.remove('hidden');
  }

  closeModals() {
    const overlay = document.getElementById('modalOverlay');
    if (overlay) {
      overlay.classList.add('hidden');
      overlay.classList.remove('flex');
    }
    ['preWorkoutModal', 'resumeModal', 'customModal', 'exitModal', 'summaryModal'].forEach(m => {
      const el = document.getElementById(m);
      if (el) el.classList.add('hidden');
    });
  }

  /**
   * VISTA PROGRESO (Reemplaza el antiguo modal limitado)
   */
  renderProgressView(selectedDate = null) {
    const weekOverview = trainingTracker.getWeekOverview();
    const adherence = trainingTracker.getCycleAdherence(28);
    const stats = gamification.getStats();

    const streakTitle = document.getElementById('progStreakTitle');
    if (streakTitle) {
      const st = stats.streak || 0;
      streakTitle.textContent = `${st} ${st === 1 ? 'semana' : 'semanas'} de racha`;
    }

    const cycleSub = document.getElementById('progCycleSub');
    if (cycleSub && weekOverview.todayCycle) {
      cycleSub.textContent = `Día ${weekOverview.todayCycle.cycleDay} de 8 · ${weekOverview.todayCycle.shortName.replace(/Día \d+: /, '')}`;
    }

    const totalBadge = document.getElementById('progTotalWorkoutsBadge');
    if (totalBadge) totalBadge.textContent = `${(stats.workouts || []).length} ses.`;

    const thisWeekDays = document.getElementById('progThisWeekDays');
    if (thisWeekDays) thisWeekDays.textContent = `${weekOverview.completedDaysCount} Sesiones`;

    const thisWeekMinutes = document.getElementById('progThisWeekMinutes');
    if (thisWeekMinutes) thisWeekMinutes.textContent = `${weekOverview.totalMinutesThisWeek} min`;

    const adherenceEl = document.getElementById('progAdherencePct');
    if (adherenceEl) adherenceEl.textContent = `${adherence.pct}% (${adherence.completedActive}/${adherence.expectedActive})`;

    const cycleContainer = document.getElementById('cyclePillsContainer');
    if (cycleContainer) {
      cycleContainer.innerHTML = '';
      const todayCycleDay = weekOverview.todayCycle?.cycleDay || 1;
      const tomorrowCycleDay = weekOverview.tomorrowCycle?.cycleDay || 2;

      ROTATING_CYCLE_DAYS.forEach(d => {
        const isToday = (d.cycleDay === todayCycleDay);
        const isTomorrow = (d.cycleDay === tomorrowCycleDay);

        let extraStyle = '';
        let badgeHtml = '';
        if (isToday) {
          extraStyle = 'background:#FFF1EB; border-color:rgba(252,82,0,0.5);';
          badgeHtml = `<span class="text-[8px] font-black uppercase text-[#FC5200] px-1.5 py-0.5 rounded-full" style="background:#FFFFFF;">Hoy</span>`;
        } else if (isTomorrow) {
          badgeHtml = `<span class="text-[8px] font-black uppercase pc-amber">Mañana</span>`;
        }

        const pill = document.createElement('button');
        pill.type = 'button';
        pill.className = `p-2.5 rounded-xl pc-tile transition-all text-left flex flex-col justify-between cursor-pointer active:scale-95`;
        if (extraStyle) pill.setAttribute('style', extraStyle);
        pill.onclick = () => window.painCaveApp.alignCycleDay(d.cycleDay);
        pill.innerHTML = `
          <div class="flex items-center justify-between mb-1">
            <span class="text-[9px] font-bold pc-muted uppercase font-mono">Día ${d.cycleDay}</span>
            ${badgeHtml}
          </div>
          <div class="text-[11px] font-bold pc-text truncate">
            ${d.shortName.replace(/Día \d+: /, '')}
          </div>
        `;
        cycleContainer.appendChild(pill);
      });
    }

    this.renderWeeklyVolumeChart();
    this.renderZoneDistribution();
    this.renderEfficiencyTrend();
    this.renderWeightTrend();
    this.renderLoadFeelingSummary();

    const dateToSelect = selectedDate || this.selectedCalendarDate || formatDateISO(new Date());
    this.renderCalendar(dateToSelect);
    this.renderDayDetail(dateToSelect);
  }

  renderLoadFeelingSummary() {
    const container = document.getElementById('loadFeelingContainer');
    if (!container) return;

    const stats = gamification.getStats();
    const withFeedback = (stats.workouts || []).filter(w => w.feeling || w.resistanceLevel || typeof w.cardiacDriftPct === 'number');
    if (withFeedback.length === 0) {
      container.innerHTML = `<p class="text-[11px] pc-muted py-1">Al terminar tus sesiones, marca tu sensación y nivel de resistencia para ver tu evolución aquí.</p>`;
      return;
    }

    // Mostrar las últimas 5 sesiones con datos de sensación/carga/deriva
    const recent = withFeedback.slice(-5).reverse();
    const feelingColor = { 'Fácil': 'pc-emerald', 'Justa': 'text-[#FC5200]', 'Dura': 'pc-amber', 'Límite': 'pc-rose' };

    container.innerHTML = recent.map(w => {
      const fClass = feelingColor[w.feeling] || 'pc-muted';
      const driftTxt = typeof w.cardiacDriftPct === 'number' ? ` · Deriva ${w.cardiacDriftPct > 0 ? '+' : ''}${w.cardiacDriftPct}%` : '';
      const resTxt = w.resistanceLevel ? `Niv. ${w.resistanceLevel}` : 'Sin niv.';
      return `
        <div class="p-2.5 rounded-xl pc-tile flex items-center justify-between gap-2">
          <div class="min-w-0">
            <div class="text-xs font-bold pc-text truncate">${w.session || 'Sesión'}</div>
            <div class="text-[10px] pc-muted font-mono">${w.date}${w.avgBpm ? ` · ${w.avgBpm} BPM` : ''}${driftTxt}</div>
          </div>
          <div class="text-right shrink-0">
            <div class="text-xs font-black font-mono pc-text">${resTxt}</div>
            <div class="text-[10px] font-bold ${fClass}">${w.feeling || '—'}</div>
          </div>
        </div>
      `;
    }).join('');
  }

  renderWeightTrend() {
    const chart = document.getElementById('weightTrendChart');
    const summary = document.getElementById('weightTrendSummary');
    if (!chart) return;

    const weights = gamification.getWeightHistory();
    if (weights.length === 0) {
      if (summary) summary.textContent = 'Regístralo en tus días de descanso total';
      chart.innerHTML = `<p class="text-[11px] pc-muted py-1">Aún no hay registros de peso.</p>`;
      return;
    }

    const latest = weights[weights.length - 1];
    const first = weights[0];
    const diff = Number((latest.kg - first.kg).toFixed(1));
    if (summary) {
      const diffTxt = weights.length > 1 ? ` · ${diff > 0 ? '+' : ''}${diff} kg desde ${first.date.slice(5)}` : ` · ${latest.date}`;
      summary.textContent = `Actual: ${latest.kg} kg${diffTxt}`;
    }

    if (weights.length === 1) {
      chart.innerHTML = `<div class="text-xs font-mono font-bold pc-text py-1">${latest.kg} kg <span class="pc-muted font-normal">(${latest.date}) · Registra en el próximo descanso para ver la tendencia.</span></div>`;
      return;
    }

    const slice = weights.slice(-10);
    const minKg = Math.min(...slice.map(w => w.kg)) - 0.5;
    const maxKg = Math.max(...slice.map(w => w.kg)) + 0.5;
    const range = Math.max(1, maxKg - minKg);
    const svgW = 300;
    const svgH = 74;

    const pts = slice.map((w, i) => {
      const x = 16 + (i / (slice.length - 1)) * (svgW - 32);
      const y = 54 - ((w.kg - minKg) / range) * 38;
      return { x, y, kg: w.kg, date: w.date.slice(5) };
    });

    const polyPoints = pts.map(p => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');
    const dots = pts.map((p, i) => `
      <circle cx="${p.x.toFixed(1)}" cy="${p.y.toFixed(1)}" r="${i === pts.length - 1 ? 4 : 3}" fill="#FC5200" />
      ${(i === 0 || i === pts.length - 1) ? `<text x="${p.x.toFixed(1)}" y="${(p.y - 7).toFixed(1)}" text-anchor="middle" style="fill:var(--pc-text)" font-size="9" font-weight="bold" font-family="monospace">${p.kg}</text>` : ''}
      <text x="${p.x.toFixed(1)}" y="69" text-anchor="middle" style="fill:var(--pc-subtle)" font-size="8" font-family="monospace">${p.date}</text>
    `).join('');

    chart.innerHTML = `
      <svg viewBox="0 0 ${svgW} ${svgH}" class="w-full h-20 overflow-visible">
        <polyline fill="none" stroke="#FC5200" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" points="${polyPoints}" />
        ${dots}
      </svg>
    `;
  }

  renderWeeklyVolumeChart() {
    const container = document.getElementById('weeklyVolumeChart');
    if (!container) return;

    const data = trainingTracker.getWeeklyVolumeHistory(8);
    const maxMin = Math.max(60, ...data.map(d => d.totalMinutes));

    const svgW = 320;
    const svgH = 110;
    const barW = 24;
    const gap = (svgW - data.length * barW) / (data.length + 1);

    let bars = '';
    data.forEach((w, idx) => {
      const x = gap + idx * (barW + gap);
      const totalH = Math.round((w.totalMinutes / maxMin) * 72);
      const fondoH = w.totalMinutes > 0 ? Math.round((w.fondoMinutes / w.totalMinutes) * totalH) : 0;
      const calidadH = totalH - fondoH;

      const yFondo = 82 - fondoH;
      const yCalidad = yFondo - calidadH;

      if (w.totalMinutes === 0) {
        bars += `<rect x="${x.toFixed(1)}" y="74" width="${barW}" height="8" rx="4" style="fill:var(--pc-bar-idle)" />`;
      } else {
        if (fondoH > 0) {
          bars += `<rect x="${x.toFixed(1)}" y="${yFondo}" width="${barW}" height="${fondoH}" rx="4" fill="#10B981" />`;
        }
        if (calidadH > 0) {
          bars += `<rect x="${x.toFixed(1)}" y="${yCalidad}" width="${barW}" height="${calidadH}" rx="4" fill="#FC5200" />`;
        }
        bars += `<text x="${(x + barW / 2).toFixed(1)}" y="${Math.max(10, yCalidad - 4)}" text-anchor="middle" style="fill:var(--pc-text)" font-size="9" font-weight="bold" font-family="monospace">${w.totalMinutes}m</text>`;
      }

      bars += `<text x="${(x + barW / 2).toFixed(1)}" y="99" text-anchor="middle" style="fill:${idx === data.length - 1 ? '#FC5200' : 'var(--pc-subtle)'}" font-size="9" font-weight="${idx === data.length - 1 ? 'bold' : 'normal'}">${w.label}</text>`;
    });

    container.innerHTML = `
      <svg viewBox="0 0 ${svgW} ${svgH}" class="w-full h-28 overflow-visible">
        <line x1="0" y1="82" x2="${svgW}" y2="82" style="stroke:var(--pc-border)" stroke-width="1" />
        ${bars}
      </svg>
    `;
  }

  renderZoneDistribution() {
    const container = document.getElementById('zoneDistContainer');
    const badge = document.getElementById('zoneComplianceBadge');
    if (!container) return;

    const { totals, totalSeconds, avgCompliancePct } = trainingTracker.getZoneDistributionStats(30);
    if (badge) {
      badge.textContent = avgCompliancePct !== null ? `${avgCompliancePct}% en zona obj.` : '';
    }

    if (totalSeconds === 0) {
      container.innerHTML = `<p class="text-[11px] pc-muted py-2">Conecta tu pulsómetro BLE en tus sesiones para ver tu distribución real por zonas.</p>`;
      return;
    }

    const order = ['1', '2', '3', 'SS', '4', '5'];
    const barSegments = order.map(z => {
      const sec = totals[z] || 0;
      if (sec === 0) return '';
      const pct = (sec / totalSeconds) * 100;
      return `<div style="width:${pct.toFixed(1)}%; background:${ZONE_COLORS[z]};" title="${ZONE_LABELS[z]}: ${Math.round(pct)}%"></div>`;
    }).join('');

    const rows = order.filter(z => (totals[z] || 0) > 0).map(z => {
      const sec = totals[z];
      const pct = Math.round((sec / totalSeconds) * 100);
      const mins = Math.round(sec / 60);
      return `
        <div class="flex items-center justify-between text-[11px]">
          <span class="flex items-center gap-1.5 pc-text">
            <span class="w-2 h-2 rounded-full inline-block" style="background:${ZONE_COLORS[z]}"></span>
            ${ZONE_LABELS[z]}
          </span>
          <span class="font-mono pc-muted"><strong class="pc-text">${mins}m</strong> · ${pct}%</span>
        </div>
      `;
    }).join('');

    container.innerHTML = `
      <div class="h-3 w-full pc-track-bg rounded-full overflow-hidden flex">${barSegments}</div>
      <div class="grid grid-cols-2 gap-x-3 gap-y-1 pt-1">${rows}</div>
    `;
  }

  renderEfficiencyTrend() {
    const container = document.getElementById('efficiencyTrendContainer');
    if (!container) return;

    const trend = trainingTracker.getEfficiencyTrend();

    const renderRow = (label, data, targetInfo) => {
      if (!data.latestAvg) {
        return `
          <div class="p-2.5 rounded-xl pc-tile flex items-center justify-between">
            <div>
              <div class="text-xs font-bold pc-text">${label}</div>
              <div class="text-[10px] pc-muted">${targetInfo}</div>
            </div>
            <span class="text-xs font-mono pc-subtle">Sin datos BLE</span>
          </div>
        `;
      }
      let deltaHtml = `<span class="text-[10px] font-mono pc-muted">${data.count} ses.</span>`;
      if (data.delta !== null) {
        const improved = data.delta <= 0;
        const sign = data.delta > 0 ? '+' : '';
        deltaHtml = `<span class="text-[10px] font-mono font-bold ${improved ? 'pc-emerald' : 'pc-amber'}">${sign}${data.delta} BPM vs prev.</span>`;
      }
      return `
        <div class="p-2.5 rounded-xl pc-tile flex items-center justify-between">
          <div>
            <div class="text-xs font-bold pc-text">${label}</div>
            <div class="text-[10px] pc-muted">${targetInfo}</div>
          </div>
          <div class="text-right">
            <div class="text-sm font-black font-mono pc-text">${data.latestAvg} BPM</div>
            ${deltaHtml}
          </div>
        </div>
      `;
    };

    container.innerHTML = `
      ${renderRow('Fondo Aeróbico (Z2)', trend.z2, 'Objetivo 113-140 BPM')}
      ${renderRow('Sweet Spot (SS)', trend.ss, 'Objetivo 157-166 BPM')}
    `;
  }

  /**
   * VISTA PERFIL, LOGROS Y AJUSTES
   */
  renderProfileView() {
    try {
      const stats = gamification.getStats() || {};

      const streakEl = document.getElementById('statStreak');
      if (streakEl) streakEl.textContent = stats.streak || 0;

      const totalMins = stats.totalMinutes || 0;
      const totalTimeEl = document.getElementById('statTotalTime');
      if (totalTimeEl) totalTimeEl.textContent = `${Math.floor(totalMins / 60)}h ${totalMins % 60}m`;

      const totalSesEl = document.getElementById('statTotalSessions');
      if (totalSesEl) totalSesEl.textContent = (stats.workouts || []).length;

      const rank = gamification.calculateRank(stats.totalXP || 0);
      const rankTitleEl = document.getElementById('rankTitle');
      if (rankTitleEl) rankTitleEl.textContent = rank.title;

      const currentXpEl = document.getElementById('currentXpText');
      if (currentXpEl) currentXpEl.textContent = `${stats.totalXP || 0} XP`;

      const nextRankEl = document.getElementById('nextRankXpText');
      if (nextRankEl) nextRankEl.textContent = rank.next === Infinity ? "MAX" : `${rank.next} XP`;

      const progressBar = document.getElementById('rankProgressBar');
      if (progressBar) progressBar.style.width = `${rank.progress}%`;

      this.renderAchievements();

      const hr = gamification.getMaxHR();
      const maxHrInput = document.getElementById('maxHrInput');
      if (maxHrInput) maxHrInput.value = hr;

      this.updateProfileZonesDisplay(hr);
      this.populateVoiceSelect();
    } catch (err) {
      console.error('Error rendering profile view:', err);
    }
  }

  renderAchievements() {
    const grid = document.getElementById('achievementsGrid');
    const badge = document.getElementById('achievementsCountBadge');
    if (!grid) return;

    const list = gamification.getAchievements();
    const unlockedCount = list.filter(a => a.unlocked).length;
    if (badge) badge.textContent = `${unlockedCount} / ${list.length}`;

    grid.innerHTML = list.map(a => `
      <div class="p-2.5 rounded-xl pc-tile flex flex-col items-center text-center ${a.unlocked ? '' : 'opacity-50'}" style="${a.unlocked ? 'background:#FFF1EB; border-color:rgba(252,82,0,0.3);' : ''}">
        <div class="w-8 h-8 rounded-full flex items-center justify-center mb-1.5" style="background:${a.unlocked ? 'rgba(252,82,0,0.16)' : '#E5E7EB'};">
          <i class="ti ${a.icon} text-base ${a.unlocked ? 'text-[#FC5200]' : 'pc-muted'}"></i>
        </div>
        <div class="text-[11px] font-bold pc-text leading-tight">${a.title}</div>
        <div class="text-[9px] pc-muted mt-0.5 leading-tight">${a.desc}</div>
      </div>
    `).join('');
  }

  updateProfileZonesDisplay(maxHr = null) {
    const hr = maxHr || gamification.getMaxHR();
    const container = document.getElementById('profileZonesGrid');
    if (!container) return;
    container.innerHTML = `
      <div class="pc-muted">Z1 (&lt; 60%): ${getZoneBpmRange(1, hr)} BPM</div>
      <div class="pc-emerald font-bold">Z2 (60-74%): ${getZoneBpmRange(2, hr)} BPM</div>
      <div class="pc-amber">Z3 (75-85%): ${getZoneBpmRange(3, hr)} BPM</div>
      <div class="text-[#FC5200] font-bold">SS (83-88%): ${getZoneBpmRange('SS', hr)} BPM</div>
      <div class="pc-amber font-bold">Z4 (85-94%): ${getZoneBpmRange(4, hr)} BPM</div>
      <div class="pc-rose font-bold">Z5 (94-100%): ${getZoneBpmRange(5, hr)} BPM</div>
    `;
  }

  populateVoiceSelect() {
    const select = document.getElementById('voiceSelect');
    if (!select) return;
    const voices = soundEngine.getSpanishVoices();
    const current = soundEngine.getCurrentVoiceId();

    select.innerHTML = '<option value="system">Voz natural del sistema (Por defecto)</option>';
    if (voices && Array.isArray(voices)) {
      voices.forEach(v => {
        const opt = document.createElement('option');
        opt.value = v.voiceURI || v.name;
        opt.textContent = `${v.name} (${v.lang})`;
        select.appendChild(opt);
      });
    }
    if (current) select.value = current;
  }

  changeCalendarMonth(offset) {
    if (!this.calendarViewDate) this.calendarViewDate = new Date();
    this.calendarViewDate.setDate(1);
    this.calendarViewDate.setMonth(this.calendarViewDate.getMonth() + offset);
    this.renderCalendar(this.selectedCalendarDate);
  }

  selectCalendarDate(dateStr) {
    this.selectedCalendarDate = dateStr;
    const parts = dateStr.split('-');
    if (parts.length === 3) {
      this.calendarViewDate = new Date(parseInt(parts[0], 10), parseInt(parts[1], 10) - 1, 1);
    }
    this.renderCalendar(dateStr);
    this.renderDayDetail(dateStr);
  }

  renderCalendar(selectedDateStr = null) {
    const stats = gamification.getStats();
    const cal = document.getElementById('calendarGrid');
    if (!cal) return;

    const now = new Date();
    const viewDate = this.calendarViewDate || now;
    const m = viewDate.getMonth();
    const y = viewDate.getFullYear();

    const monthLabel = document.getElementById('calendarMonthLabel');
    if (monthLabel) {
      monthLabel.textContent = [
        'Enero','Febrero','Marzo','Abril','Mayo','Junio','Julio','Agosto','Septiembre','Octubre','Noviembre','Diciembre'
      ][m] + ' ' + y;
    }

    const cells = [];
    let fDay = new Date(y, m, 1).getDay() - 1;
    if (fDay === -1) fDay = 6;
    for (let i = 0; i < fDay; i++) {
      cells.push(`<div class="h-9"></div>`);
    }

    const totalDays = new Date(y, m + 1, 0).getDate();

    for (let d = 1; d <= totalDays; d++) {
      const ds = `${y}-${String(m + 1).padStart(2, '0')}-${String(d).padStart(2, '0')}`;
      const ws = stats.workouts.filter(w => w.date === ds);
      const isSelected = (selectedDateStr === ds);
      const isToday = (now.getDate() === d && now.getMonth() === m && now.getFullYear() === y);
      const hasWorkout = ws.length > 0;

      let dotStyle = 'background:var(--pc-tile); color:var(--pc-muted);';
      if (hasWorkout) {
        dotStyle = 'background:#FC5200; color:#FFFFFF; box-shadow:0 0 0 3px var(--pc-orange-soft);';
      } else if (isToday) {
        dotStyle = 'background:var(--pc-orange-soft); color:#FC5200; border:1px solid #FC5200;';
      }
      if (isSelected) {
        dotStyle += ' box-shadow:0 0 0 2px var(--pc-cal-ring);';
      }

      cells.push(`
        <button type="button" onclick="window.painCaveApp.selectCalendarDate('${ds}')" class="flex items-center justify-center h-9 cursor-pointer">
          <span class="w-7 h-7 rounded-full flex items-center justify-center text-[11px] font-bold transition-all" style="${dotStyle}">${d}</span>
        </button>
      `);
    }

    cal.innerHTML = cells.join('');
  }

  renderDayDetail(dateStr) {
    const box = document.getElementById('calendarDayDetailBox');
    if (!box) return;

    const dayName = trainingTracker.getDayName(dateStr);
    const workouts = trainingTracker.getWorkoutsForDate(dateStr);

    if (workouts.length === 0) {
      const anchorDate = trainingTracker.plan.cycleAnchorDate || '2026-10-29';
      const anchorDay = trainingTracker.plan.cycleAnchorDay || 1;
      const cycleDay = getCycleDayForDate(dateStr, anchorDate, anchorDay);
      const isRest = cycleDay.isRest;

      box.innerHTML = `
        <div class="flex items-center justify-between pc-muted">
          <div>
            <span class="font-bold pc-text">${dayName}, ${dateStr}</span>
            <span class="block text-[11px] ${isRest ? 'pc-muted' : 'text-[#FC5200] font-semibold'} mt-0.5">
              ${isRest ? '🛌 Programado: Descanso Total' : `🚴 Programado: ${cycleDay.name}`}
            </span>
          </div>
          <span class="text-[10px] uppercase font-mono px-2.5 py-0.5 rounded-full pc-card ${isRest ? 'pc-muted' : 'text-[#FC5200] font-bold'}">
            ${cycleDay.shortName}
          </span>
        </div>
      `;
      return;
    }

    const itemsHtml = workouts.map(w => {
      const tagBadge = w.dayName || (w.category ? w.category.toUpperCase() : 'Bici');
      const hrText = w.avgBpm ? ` · ❤️ ${w.avgBpm} BPM` : '';
      const compText = typeof w.targetCompliancePct === 'number' ? ` · <span class="pc-emerald font-bold">${w.targetCompliancePct}% zona</span>` : '';
      const driftText = typeof w.cardiacDriftPct === 'number' ? ` · Deriva ${w.cardiacDriftPct > 0 ? '+' : ''}${w.cardiacDriftPct}%` : '';
      const extraMeta = [
        w.resistanceLevel ? `Niv. ${w.resistanceLevel}` : '',
        w.feeling || ''
      ].filter(Boolean).join(' · ');
      const xpText = w.earnedXP ? `<span class="text-[#FC5200] font-bold font-mono">+${w.earnedXP} XP</span>` : '';

      return `
        <div class="p-2.5 rounded-xl pc-card last:mb-0 mb-1.5">
          <div class="flex items-center justify-between mb-1">
            <span class="font-bold pc-text text-xs truncate mr-2">${w.session || 'Sesión de Ciclismo'}</span>
            <span class="px-2 py-0.5 rounded-full text-[9px] font-bold pc-pill-orange-soft shrink-0">${tagBadge}</span>
          </div>
          <div class="flex items-center justify-between text-[11px] pc-muted font-mono">
            <span>⏱️ ${w.durationMinutes || 0}m${hrText}${compText}${driftText}</span>
            ${xpText}
          </div>
          ${extraMeta ? `<div class="text-[10px] pc-muted mt-1 font-semibold">${extraMeta}</div>` : ''}
        </div>
      `;
    }).join('');

    box.innerHTML = `
      <div class="mb-1.5 flex items-center justify-between">
        <span class="font-bold pc-text text-xs flex items-center gap-1.5">
          <i class="ti ti-calendar text-[#FC5200]"></i> ${dayName}, ${dateStr}
        </span>
        <span class="text-[10px] font-bold pc-badge-auto px-2 py-0.5 rounded-full">
          ${workouts.length} ${workouts.length === 1 ? 'Sesión' : 'Sesiones'}
        </span>
      </div>
      <div class="space-y-1">${itemsHtml}</div>
    `;
  }

  resetDisplay() {
    this.currentStep = null;
    const titles = { train: 'Entrenar', progress: 'Progreso', profile: 'Perfil' };
    document.getElementById('sessionLabel').textContent = titles[this.activeView] || 'Entrenar';
    document.getElementById('timerDisplay').textContent = '00:00';
    document.getElementById('globalTime').textContent = '00:00 / 00:00';
    document.getElementById('globalProgress').style.width = '0%';
    document.getElementById('exPhase').textContent = 'LISTO';
    document.getElementById('exName').textContent = 'Selecciona una rutina';
    document.getElementById('exPostureBadge').classList.add('hidden');

    const pauseBadge = document.getElementById('timerPauseBadge');
    if (pauseBadge) pauseBadge.classList.add('hidden');

    const bpmDeltaIcon = document.getElementById('bpmDeltaIcon');
    if (bpmDeltaIcon) {
      bpmDeltaIcon.textContent = '';
      bpmDeltaIcon.classList.add('hidden');
    }
    const bpmLabel = document.getElementById('bpmLabel');
    if (bpmLabel) bpmLabel.textContent = 'Conectar';

    document.getElementById('cadenceVal').textContent = '—';
    document.getElementById('cadenceUnit').textContent = 'RPM';
    const pacerDot = document.getElementById('cadencePacerDot');
    if (pacerDot) pacerDot.classList.add('hidden');

    document.getElementById('zoneVal').textContent = '—';
    document.getElementById('zoneBpmTarget').textContent = 'BPM';
    document.getElementById('rpeVal').textContent = '—';
    document.getElementById('rpeFill').style.width = '0%';

    document.getElementById('nextName').textContent = '—';
    document.getElementById('nextMeta').textContent = '';
    document.getElementById('stepCounter').textContent = '— / —';
    document.getElementById('stepDots').innerHTML = '';

    const ring = document.getElementById('timerRing');
    if (ring) ring.style.strokeDashoffset = this.CIRC;
    this.updateInterfaceColors(null, 0, false);

    this.setRideMode(false);
  }
}

export const ui = new UIManager();
