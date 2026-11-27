/**
 * Pain Cave Pro - Orquestador Principal
 */

import { soundEngine } from './audio.js';
import { bluetoothManager } from './bluetooth.js';
import { gamification } from './gamification.js';
import { workoutEngine } from './engine.js';
import { ui, formatTime } from './ui.js';
import { getRoutine, parseCSV, getZoneBpmRange } from './workouts.js';
import { trainingTracker, formatDateISO } from './trainingTracker.js';

class PainCaveApp {
  constructor() {
    this.activeCategory = 'todos';
    this.tempWorkoutBuffer = null;
  }

  init() {
    if ('serviceWorker' in navigator) {
      navigator.serviceWorker.getRegistrations().then(registrations => {
        for (const reg of registrations) reg.unregister();
      }).catch(() => {});
      if ('caches' in window) {
        caches.keys().then(keys => {
          keys.forEach(key => caches.delete(key));
        }).catch(() => {});
      }
    }

    if (gamification.getMaxHR() === 190) {
      gamification.setMaxHR(189);
    }

    ui.init();
    workoutEngine.initVisibilityWatcher();

    // Conectar callbacks de Bluetooth
    bluetoothManager.onConnectionChange = (connected) => {
      const btn = document.getElementById('btnBluetooth');
      const headerBleText = document.getElementById('headerBleText');
      const headerBleIcon = document.getElementById('headerBleIcon');
      const label = document.getElementById('bpmLabel');
      const icon = document.getElementById('hrIcon');
      const delta = document.getElementById('bpmDeltaIcon');

      if (connected) {
        if (label) label.textContent = "BPM";
        if (icon) {
          icon.classList.remove('hidden');
          icon.classList.add('animate-heart-beat');
        }
        if (delta) delta.classList.remove('hidden');
        if (btn) btn.classList.add('ble-connected');
        if (headerBleText) headerBleText.textContent = 'OK';
        if (headerBleIcon) headerBleIcon.className = 'ti ti-heart-filled text-sm text-rose-500 animate-heart-beat';
      } else {
        if (label) label.textContent = "Conectar";
        if (icon) {
          icon.classList.add('hidden');
          icon.classList.remove('animate-heart-beat');
        }
        document.getElementById('bpmVal').textContent = "—";
        if (delta) {
          delta.textContent = '';
          delta.classList.add('hidden');
        }
        if (btn) btn.classList.remove('ble-connected');
        if (headerBleText) headerBleText.textContent = 'BLE';
        if (headerBleIcon) headerBleIcon.className = 'ti ti-bluetooth text-sm text-[#FC5200]';
      }
    };

    bluetoothManager.onBpmUpdate = (bpm) => {
      document.getElementById('bpmVal').textContent = bpm;
      const headerBleText = document.getElementById('headerBleText');
      if (headerBleText) headerBleText.textContent = `${bpm}`;
      if (workoutEngine.workout.length > 0) {
        ui.updateInterfaceColors(bpm, null, true);
      }
    };

    // Conectar callbacks del motor de entrenamiento
    workoutEngine.onStepChange = (data) => {
      ui.renderStep(data, bluetoothManager.isConnected, bluetoothManager.currentBpm);
      if ('vibrate' in navigator) {
        try { navigator.vibrate([120, 60, 120]); } catch (e) {}
      }
    };

    workoutEngine.onTick = (tickData) => {
      ui.renderTick(tickData);
      if (tickData.timeLeft >= 1 && tickData.timeLeft <= 3 && 'vibrate' in navigator) {
        try { navigator.vibrate(60); } catch (e) {}
      }
    };

    workoutEngine.onHydrationCue = () => {
      ui.showHydrationToast();
    };

    workoutEngine.onWorkoutComplete = (summaryData) => {
      if ('vibrate' in navigator) {
        try { navigator.vibrate([200, 100, 200, 100, 300]); } catch (e) {}
      }
      ui.showWorkoutSummaryModal(summaryData);
      ui.resetDisplay();
      ui.updateMiniRank();
      ui.renderHeroTodayCard();
      if (ui.activeView === 'progress') ui.renderProgressView();
      if (ui.activeView === 'profile') ui.renderProfileView();
    };

    workoutEngine.onStatusChange = ({ isRunning, isPaused }) => {
      const display = document.getElementById('timerDisplay');
      const pauseBadge = document.getElementById('timerPauseBadge');
      if (!isRunning) {
        if (display) display.classList.remove('opacity-50', 'animate-pulse');
        if (pauseBadge) pauseBadge.classList.add('hidden');
      } else {
        if (display) {
          display.classList.toggle('opacity-50', isPaused);
          display.classList.toggle('animate-pulse', isPaused);
        }
        if (pauseBadge) pauseBadge.classList.toggle('hidden', !isPaused);
      }
      ui.setRideMode(isRunning, isPaused);
    };

    // Verificar si hay sesión pendiente para reanudar
    const savedState = workoutEngine.getSavedState();
    if (savedState && savedState.workout && savedState.workout.length > 0) {
      const savedAt = savedState.savedAt || 0;
      const ageMinutes = (Date.now() - savedAt) / (1000 * 60);

      // Si la sesión se guardó recientemente (menos de 90 min, ej. cambio a WhatsApp / Spotify o recarga)
      if (savedAt > 0 && ageMinutes < 90) {
        // Restaurar directamente en el cockpit de entrenamiento sin interrumpir con modal
        this.resumeSavedState();
      } else {
        // Sesión más antigua: mostrar diálogo de confirmación
        ui.openModal('resumeModal');
      }
    }

    // Renderizar Pool de Rutinas y vista inicial
    ui.renderRoutinesPool(this.activeCategory);
  }

  setCategoryFilter(category) {
    this.activeCategory = category;
    document.querySelectorAll('.cat-pill').forEach(btn => {
      btn.classList.toggle('chip-active', btn.dataset.category === category);
    });
    ui.renderRoutinesPool(this.activeCategory);
  }

  toggleVoiceQuick() {
    const nextState = !soundEngine.voiceEnabled;
    soundEngine.setVoiceEnabled(nextState);
    const lbl = document.getElementById('voiceQuickLabel');
    const btn = document.getElementById('voiceQuickBtn');
    if (lbl) lbl.textContent = nextState ? 'Voz ON' : 'Voz OFF';
    if (btn) {
      btn.classList.toggle('text-[#FC5200]', nextState);
      btn.classList.toggle('text-zinc-400', !nextState);
    }
    if (nextState) {
      soundEngine.init();
      soundEngine.testVoice();
    }
  }

  openPreWorkoutModal(routineId, durationMinutes = null) {
    const routine = getRoutine(routineId, durationMinutes);
    if (!routine) return;

    const totalSec = routine.steps.reduce((a, s) => a + s.t, 0);
    const totalMins = Math.round(totalSec / 60);

    this.tempWorkoutBuffer = {
      routine: routine.steps,
      name: routine.selectedDuration === 90 ? `${routine.title} (90m)` : routine.title,
      routineId: routine.id,
      category: routine.category || null,
      day: routine.day
    };

    document.getElementById('preWorkoutType').textContent = routine.title;
    const badgeEl = document.getElementById('preWorkoutDurationBadge');
    if (badgeEl) badgeEl.textContent = `${totalMins} min · ${routine.steps.length} bloques`;

    const refEl = document.getElementById('preWorkoutLastRef');
    if (refEl) {
      const lastRef = gamification.getLastRoutineReference(routine.id);
      if (lastRef) {
        const parts = [];
        if (lastRef.resistanceLevel) parts.push(`Nivel ${lastRef.resistanceLevel}`);
        if (lastRef.feeling) parts.push(lastRef.feeling);
        refEl.innerHTML = `<i class="ti ti-history text-[#FC5200]"></i> Última vez: <strong class="pc-text">${parts.join(' · ')}</strong>`;
        refEl.classList.remove('hidden');
      } else {
        refEl.classList.add('hidden');
      }
    }

    const durToggle = document.getElementById('preWorkoutDurationToggle');
    if (durToggle) {
      if (routine.durationOptions) {
        durToggle.classList.remove('hidden');
        durToggle.querySelectorAll('.dur-opt-btn').forEach(btn => {
          btn.classList.toggle('segmented-active', parseInt(btn.dataset.dur, 10) === routine.selectedDuration);
        });
      } else {
        durToggle.classList.add('hidden');
      }
    }

    const listEl = document.getElementById('preWorkoutStepsList');
    listEl.innerHTML = '';
    routine.steps.forEach((st, idx) => {
      const item = document.createElement('div');
      item.className = 'flex items-center justify-between py-2 pc-border-t first:border-t-0 text-xs';

      const tags = [];
      if (st.cadence) tags.push(`${st.cadence} RPM`);
      if (st.zone) tags.push(`${getZoneBpmRange(st.zone)} BPM`);
      if (st.posture === 'aero') tags.push('🚴 Aero');
      else if (st.posture === 'de pie') tags.push('⚡ De pie');

      item.innerHTML = `
        <div class="truncate mr-2">
          <span class="font-bold pc-text text-xs">${idx + 1}. ${st.phase}</span>
          <span class="text-[10px] sm:text-[11px] pc-muted block font-mono">${tags.join(' · ')}</span>
        </div>
        <span class="font-mono pc-text shrink-0 font-bold text-xs">${formatTime(st.t)}</span>
      `;
      listEl.appendChild(item);
    });

    ui.openModal('preWorkoutModal');
  }

  selectPreWorkoutDuration(minutes) {
    if (!this.tempWorkoutBuffer || !this.tempWorkoutBuffer.routineId) return;
    this.openPreWorkoutModal(this.tempWorkoutBuffer.routineId, minutes);
  }

  startWorkout() {
    if (!this.tempWorkoutBuffer) return;
    ui.closeModals();

    const { routine, name, ...meta } = this.tempWorkoutBuffer;
    ui.buildDots(routine.length);
    ui.renderWorkoutProfileBar(routine);

    const profileContainer = document.getElementById('workoutProfileContainer');
    if (profileContainer) profileContainer.classList.remove('hidden');

    workoutEngine.start(routine, name, meta);

    const first = routine[0];
    const cue = soundEngine.formatCoachCue(first, true);
    soundEngine.announce(cue);
  }

  togglePause() {
    workoutEngine.togglePause();
  }

  skipStep() {
    workoutEngine.skipStep();
  }

  adjustTime(seconds) {
    workoutEngine.adjustTime(seconds);
  }

  toggleFullscreen() {
    ui.toggleFullscreen();
  }

  toggleTheme() {
    ui.toggleTheme();
  }

  toggleTimeDisplayMode() {
    ui.toggleTimeDisplayMode();
  }

  setSummaryFeeling(feeling) {
    gamification.updateLastWorkoutFeedback({ feeling });
    document.querySelectorAll('.feeling-btn').forEach(btn => {
      const active = btn.dataset.feeling === feeling;
      btn.className = active
        ? 'feeling-btn py-1.5 rounded-lg text-[11px] font-black bg-[#FC5200] text-white'
        : 'feeling-btn py-1.5 rounded-lg text-[11px] font-bold pc-card pc-muted';
    });
  }

  saveSummaryResistance(val) {
    gamification.updateLastWorkoutFeedback({ resistanceLevel: val });
  }

  saveWeightFromInput(inputId) {
    const el = document.getElementById(inputId);
    if (!el || !el.value) return;
    try {
      gamification.recordWeight(el.value);
      el.value = '';
      ui.renderHeroTodayCard();
      if (ui.activeView === 'progress') {
        ui.renderWeightTrend();
      }
    } catch (e) {
      alert(e.message);
    }
  }

  resetWorkout() {
    if (workoutEngine.workout.length === 0) return;
    workoutEngine.isPaused = true;
    workoutEngine.onStatusChange({ isRunning: true, isPaused: true });

    if (workoutEngine.getElapsedTotal() >= 15) {
      ui.openModal('exitModal');
    } else {
      workoutEngine.stop(false);
      ui.resetDisplay();
    }
  }

  cancelExit() {
    ui.closeModals();
    workoutEngine.isPaused = false;
    workoutEngine.onStatusChange({ isRunning: true, isPaused: false });
  }

  confirmExit(saveXP) {
    workoutEngine.stop(saveXP);
    ui.closeModals();
    ui.resetDisplay();
    ui.updateMiniRank();
    if (ui.activeView === 'progress') ui.renderProgressView();
    if (ui.activeView === 'profile') ui.renderProfileView();
  }

  resumeSavedState() {
    const ok = workoutEngine.resumeSavedState();
    if (ok) {
      ui.closeModals();
      ui.buildDots(workoutEngine.workout.length);
      ui.updateDots(workoutEngine.currentStep, workoutEngine.workout.length);
      ui.renderWorkoutProfileBar(workoutEngine.workout);
      ui.highlightProfileStep(workoutEngine.currentStep);
      const profileContainer = document.getElementById('workoutProfileContainer');
      if (profileContainer) profileContainer.classList.remove('hidden');
    }
  }

  discardSavedState() {
    workoutEngine.clearSavedState();
    ui.closeModals();
  }

  // Bluetooth HRM
  async toggleHRM() {
    if (bluetoothManager.isConnected) {
      bluetoothManager.disconnect();
    } else {
      try {
        await bluetoothManager.connect();
      } catch (e) {
        if (e.name !== 'NotFoundError') {
          alert("Error de conexión Bluetooth: " + e.message);
        }
      }
    }
  }

  // Modales
  openCustomModal() {
    ui.openModal('customModal');
  }

  handleFileUpload(event) {
    const file = event.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = (e) => {
      document.getElementById('csvInput').value = e.target.result;
    };
    reader.readAsText(file);
  }

  loadCustomCSV() {
    const text = document.getElementById('csvInput').value.trim();
    if (!text) {
      alert("El contenido CSV está vacío.");
      return;
    }
    try {
      const { steps } = parseCSV(text);
      this.tempWorkoutBuffer = {
        routine: steps,
        name: 'Rutina Personalizada (CSV)'
      };
      document.getElementById('preWorkoutType').textContent = this.tempWorkoutBuffer.name;
      const durToggle = document.getElementById('preWorkoutDurationToggle');
      if (durToggle) durToggle.classList.add('hidden');

      const listEl = document.getElementById('preWorkoutStepsList');
      listEl.innerHTML = '';
      steps.forEach((st, idx) => {
        const item = document.createElement('div');
        item.className = 'flex items-center justify-between py-1.5 pc-border-t first:border-t-0 text-xs';
        item.innerHTML = `
          <div class="truncate mr-2">
            <span class="font-bold pc-text">${idx + 1}. ${st.phase}</span>
            <span class="text-[10px] pc-muted block">${st.posture === 'aero' ? '🚴 Aero' : (st.posture === 'de pie' ? '⚡ De pie' : '🪑 Sentado')} · ${st.cadence ? st.cadence + ' RPM · ' : ''}RPE ${st.rpe || '—'}</span>
          </div>
          <span class="font-mono pc-text shrink-0 font-semibold">${formatTime(st.t)}</span>
        `;
        listEl.appendChild(item);
      });

      ui.openModal('preWorkoutModal');
    } catch (e) {
      alert("Error en el archivo CSV: " + e.message);
    }
  }

  switchView(viewName) {
    ui.switchView(viewName);
  }

  selectCalendarDate(dateStr) {
    ui.selectCalendarDate(dateStr);
  }

  changeCalendarMonth(offset) {
    ui.changeCalendarMonth(offset);
  }

  alignCycleDay(cycleDay) {
    trainingTracker.setCycleAnchor(formatDateISO(new Date()), cycleDay);
    ui.updateMiniRank();
    ui.renderHeroTodayCard();
    ui.renderRoutinesPool(this.activeCategory);
    if (ui.activeView === 'progress') {
      ui.renderProgressView();
    }
  }

  saveMaxHR(val) {
    try {
      gamification.setMaxHR(val);
      ui.updateProfileZonesDisplay(gamification.getMaxHR());
      if (workoutEngine.workout.length > 0) {
        const current = workoutEngine.workout[workoutEngine.currentStep];
        document.getElementById('zoneBpmTarget').textContent = current.zone ? getZoneBpmRange(current.zone) + ' BPM' : 'BPM';
      }
    } catch (e) {
      alert(e.message);
      document.getElementById('maxHrInput').value = gamification.getMaxHR();
    }
  }

  exportStats() {
    try {
      const stats = gamification.getStats();
      const plan = trainingTracker.exportPlanData();
      const backup = {
        version: 2,
        exportedAt: new Date().toISOString(),
        stats,
        plan
      };
      const blob = new Blob([JSON.stringify(backup, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `paincave-backup-${new Date().toISOString().split('T')[0]}.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (e) {
      alert(e.message);
    }
  }

  importStats(event) {
    const file = event.target.files[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = (e) => {
      try {
        const parsed = JSON.parse(e.target.result);
        if (parsed.stats && Array.isArray(parsed.stats.workouts)) {
          gamification.importData(JSON.stringify(parsed.stats));
          if (parsed.plan) {
            trainingTracker.importPlanData(parsed.plan);
          }
        } else if (Array.isArray(parsed.workouts)) {
          // Archivo versión 1 anterior
          gamification.importData(e.target.result);
        } else {
          throw new Error("El archivo no tiene el formato de Pain Cave.");
        }
        ui.updateMiniRank();
        ui.renderHeroTodayCard();
        ui.renderProgressView();
        ui.renderProfileView();
        alert("¡Datos y plan importados con éxito!");
      } catch (err) {
        alert("Error al importar: " + err.message);
      }
    };
    reader.readAsText(file);
    event.target.value = '';
  }

  testVoice() {
    soundEngine.init();
    soundEngine.testVoice();
  }

  changeVoice(voiceUri) {
    soundEngine.init();
    soundEngine.setVoiceByUri(voiceUri);
    soundEngine.testVoice();
  }

  closeModals() {
    ui.closeModals();
  }
}

// Inicializar y exponer al objeto global para enlaces HTML inline
window.painCaveApp = new PainCaveApp();
window.addEventListener('DOMContentLoaded', () => {
  window.painCaveApp.init();
});
