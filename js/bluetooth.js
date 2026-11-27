/**
 * Manejador de Web Bluetooth para Frecuencia Cardíaca (HRM BLE)
 */

import { DEFAULT_MAX_HR, classifyBpmZone, getZoneBpmBounds } from './constants.js';

class BluetoothManager {
  constructor() {
    this.device = null;
    this.server = null;
    this.characteristic = null;
    this.isConnected = false;
    this.currentBpm = null;
    this.currentTargetZone = null;
    this.samples = []; // { timestamp, bpm, targetZone }
    this.onBpmUpdate = null;
    this.onConnectionChange = null;
  }

  isSupported() {
    return typeof navigator !== 'undefined' && 'bluetooth' in navigator;
  }

  setTargetZone(zone) {
    this.currentTargetZone = zone || null;
  }

  async connect() {
    if (!this.isSupported()) {
      throw new Error("Web Bluetooth no está soportado en este navegador. Utiliza Chrome o Edge.");
    }

    this.device = await navigator.bluetooth.requestDevice({
      filters: [{ services: ['heart_rate'] }]
    });

    this.device.addEventListener('gattserverdisconnected', () => this.handleDisconnected());
    this.server = await this.device.gatt.connect();
    const service = await this.server.getPrimaryService('heart_rate');
    this.characteristic = await service.getCharacteristic('heart_rate_measurement');
    await this.characteristic.startNotifications();
    this.characteristic.addEventListener('characteristicvaluechanged', (e) => this.handleMeasurement(e));

    this.isConnected = true;
    if (this.onConnectionChange) this.onConnectionChange(true);
    return true;
  }

  disconnect() {
    if (this.device && this.device.gatt.connected) {
      this.device.gatt.disconnect();
    }
    this.handleDisconnected();
  }

  handleDisconnected() {
    this.isConnected = false;
    this.currentBpm = null;
    this.device = null;
    this.server = null;
    this.characteristic = null;
    if (this.onConnectionChange) this.onConnectionChange(false);
  }

  handleMeasurement(event) {
    const val = event.target.value;
    const bpm = (val.getUint8(0) & 0x01) === 0 ? val.getUint8(1) : val.getUint16(1, true);
    this.currentBpm = bpm;
    this.samples.push({
      timestamp: Date.now(),
      bpm,
      targetZone: this.currentTargetZone
    });

    if (this.onBpmUpdate) {
      this.onBpmUpdate(bpm);
    }
  }

  clearSessionSamples() {
    this.samples = [];
  }

  getHeartRateStats(maxHr = DEFAULT_MAX_HR) {
    if (this.samples.length === 0) {
      return { avg: null, max: null, samplesCount: 0, zoneSeconds: null, targetCompliancePct: null };
    }

    const zoneSeconds = { '1': 0, '2': 0, '3': 0, 'SS': 0, '4': 0, '5': 0 };
    let weightedSum = 0;
    let totalWeight = 0;
    let maxBpm = 0;
    let targetTotalSec = 0;
    let targetInZoneSec = 0;

    for (let i = 0; i < this.samples.length; i++) {
      const s = this.samples[i];
      const next = this.samples[i + 1];
      const dt = next ? Math.max(1, Math.min(5, Math.round((next.timestamp - s.timestamp) / 1000))) : 1;

      weightedSum += s.bpm * dt;
      totalWeight += dt;
      if (s.bpm > maxBpm) maxBpm = s.bpm;

      const z = classifyBpmZone(s.bpm, maxHr, s.targetZone);
      zoneSeconds[z] = (zoneSeconds[z] || 0) + dt;

      if (s.targetZone) {
        targetTotalSec += dt;
        const bounds = getZoneBpmBounds(s.targetZone, maxHr);
        if (s.bpm >= bounds.min && s.bpm <= bounds.max) {
          targetInZoneSec += dt;
        }
      }
    }

    // Deriva cardíaca (1.ª mitad vs 2.ª mitad del cuerpo principal, excluyendo 10% inicial/final)
    let cardiacDriftPct = null;
    if (this.samples.length >= 60) {
      const trim = Math.floor(this.samples.length * 0.10);
      const core = this.samples.slice(trim, this.samples.length - trim);
      const mid = Math.floor(core.length / 2);
      if (mid >= 10) {
        const avg1 = core.slice(0, mid).reduce((s, x) => s + x.bpm, 0) / mid;
        const avg2 = core.slice(mid).reduce((s, x) => s + x.bpm, 0) / (core.length - mid);
        if (avg1 > 0) {
          cardiacDriftPct = Number((((avg2 - avg1) / avg1) * 100).toFixed(1));
        }
      }
    }

    return {
      avg: totalWeight > 0 ? Math.round(weightedSum / totalWeight) : null,
      max: maxBpm || null,
      samplesCount: this.samples.length,
      zoneSeconds,
      targetCompliancePct: targetTotalSec > 0 ? Math.round((targetInZoneSec / targetTotalSec) * 100) : null,
      cardiacDriftPct
    };
  }
}

export const bluetoothManager = new BluetoothManager();
