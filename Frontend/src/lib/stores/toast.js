/**
 * toast.js — Sistema de notificaciones flotantes de AlquilaPeru
 *
 * API pública:
 *   toast.success(title, detail?)
 *   toast.error(title, detail?)
 *   toast.warning(title, detail?)
 *   toast.info(title, detail?)
 *   toast.dismiss(id)
 *   toast.clear()
 *
 * Comportamiento:
 *   - Cada toast tiene su propio timer que lo elimina del DOM al expirar.
 *   - Sin pausa al pasar el mouse (timers van hasta el final).
 *   - Máximo 3 visibles (el más antiguo se elimina si llega un cuarto).
 *   - Deduplicación: si llega un toast con el mismo título y tipo que uno
 *     existente, reinicia el timer del existente en lugar de duplicar.
 *   - Al cambiar de ruta se limpian todos (llama toast.clear()).
 *   - Un éxito elimina el error previo del mismo "formulario" si tienen la
 *     misma clave de dedup.
 */

import { writable } from 'svelte/store';

const DURATION = {
  success: 3500,
  error:   5000,
  warning: 4500,
  info:    3500,
};

const MAX_TOASTS = 3;

// Mapa de timers activos: id → timeoutId
const timers = new Map();

function createToastStore() {
  const { subscribe, update, set } = writable([]);

  function scheduleRemoval(id, duration) {
    // Cancelar timer previo si existe (dedup)
    if (timers.has(id)) clearTimeout(timers.get(id));
    const tid = setTimeout(() => dismiss(id), duration);
    timers.set(id, tid);
  }

  function add(type, title, detail = '') {
    const duration = DURATION[type] ?? 4000;

    update(list => {
      // Deduplicación: buscar toast existente con mismo tipo y título
      const existing = list.find(t => t.type === type && t.title === title);
      if (existing) {
        // Reiniciar timer del existente
        scheduleRemoval(existing.id, duration);
        return list; // sin cambios visuales
      }

      const id = `t-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`;

      // Eliminar el más antiguo si ya hay MAX_TOASTS
      let next = list.length >= MAX_TOASTS ? list.slice(1) : [...list];
      // Si es success, eliminar errores previos (opcional: misma clave de form)
      next = next.filter(t => !(t.type === 'error' && type === 'success'));

      const entry = { id, type, title, detail, duration };
      next.push(entry);

      scheduleRemoval(id, duration);
      return next;
    });
  }

  function dismiss(id) {
    if (timers.has(id)) {
      clearTimeout(timers.get(id));
      timers.delete(id);
    }
    update(list => list.filter(t => t.id !== id));
  }

  function clear() {
    // Cancelar todos los timers
    timers.forEach((tid) => clearTimeout(tid));
    timers.clear();
    set([]);
  }

  return {
    subscribe,
    success: (title, detail) => add('success', title, detail),
    error:   (title, detail) => add('error',   title, detail),
    warning: (title, detail) => add('warning', title, detail),
    info:    (title, detail) => add('info',    title, detail),
    dismiss,
    clear,
  };
}

export const toast = createToastStore();
