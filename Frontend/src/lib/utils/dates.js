/**
 * dates.js — Utilidades de fecha sin desfase UTC
 *
 * Regla: NUNCA usar toISOString() para obtener la fecha local,
 *        NUNCA usar new Date("YYYY-MM-DD") (se interpreta UTC → día -1).
 *
 * Todas las funciones trabajan con la zona horaria LOCAL del navegador.
 */

/**
 * Hoy como string "YYYY-MM-DD" en zona horaria local.
 * Seguro para usar como valor inicial de <input type="date">.
 */
export function localDateToday() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

/**
 * Convierte "YYYY-MM-DD" (valor de <input type="date">) a un objeto Date
 * interpretado en hora LOCAL (evita el desfase UTC de new Date("YYYY-MM-DD")).
 *
 * @param {string} dateStr — "YYYY-MM-DD"
 * @returns {Date|null}
 */
export function parseLocalDate(dateStr) {
  if (!dateStr || typeof dateStr !== 'string') return null;
  const parts = dateStr.split('-');
  if (parts.length !== 3) return null;
  const [y, m, d] = parts.map(Number);
  if (!y || !m || !d) return null;
  // new Date(year, monthIndex, day) usa hora local
  return new Date(y, m - 1, d);
}

/**
 * Formatea un string "YYYY-MM-DD" al formato legible "dd MMM yyyy" en español.
 * Si ya viene en otro formato (ej: "29 oct 2026"), lo devuelve sin cambios.
 *
 * @param {string} dateStr
 * @returns {string}
 */
export function formatDate(dateStr) {
  if (!dateStr || dateStr === '—') return '—';

  // Si ya tiene formato "dd MMM yyyy" (del backend), devolverlo tal cual
  if (/^\d{1,2}\s[a-záéíóúñ]{3,}/i.test(dateStr)) return dateStr;

  // Parsear "YYYY-MM-DD" sin desfase UTC
  const d = parseLocalDate(dateStr);
  if (!d) return dateStr;

  return d.toLocaleDateString('es-PE', {
    day:   '2-digit',
    month: 'short',
    year:  'numeric',
  });
}

/**
 * Compara dos strings "YYYY-MM-DD".
 * Devuelve true si a < b (a es anterior a b).
 */
export function isBefore(a, b) {
  return a < b; // comparación lexicográfica válida para "YYYY-MM-DD"
}

/**
 * Devuelve true si el string "YYYY-MM-DD" representa una fecha pasada
 * respecto a hoy (en hora local).
 */
export function isPast(dateStr) {
  if (!dateStr) return false;
  return dateStr < localDateToday();
}

/**
 * Devuelve true si el string "YYYY-MM-DD" es hoy.
 */
export function isToday(dateStr) {
  if (!dateStr) return false;
  return dateStr === localDateToday();
}

/**
 * Convierte un string de fecha del backend ("29 oct 2026" o "YYYY-MM-DD")
 * a "YYYY-MM-DD" para comparaciones y atributo `min` de inputs.
 *
 * @param {string} dateStr
 * @returns {string|null}
 */
export function toIsoDate(dateStr) {
  if (!dateStr || dateStr === '—') return null;

  // Ya es ISO
  if (/^\d{4}-\d{2}-\d{2}$/.test(dateStr)) return dateStr;

  // Formato "dd MMM yyyy" del backend (ej: "29 oct 2026")
  const months = {
    ene:1,feb:2,mar:3,abr:4,may:5,jun:6,
    jul:7,ago:8,sep:9,oct:10,nov:11,dic:12,
  };
  const m = dateStr.match(/^(\d{1,2})\s+([a-z]{3})\.?\s+(\d{4})$/i);
  if (m) {
    const day  = String(m[1]).padStart(2, '0');
    const mon  = String(months[m[2].toLowerCase()] ?? 1).padStart(2, '0');
    const year = m[3];
    return `${year}-${mon}-${day}`;
  }

  return null;
}

/**
 * Suma N meses a un string "YYYY-MM-DD" usando aritmética local
 * (igual que LocalDate.plusMonths en Java).
 * Ajusta el día si el mes destino tiene menos días (ej: 31 ene + 1 = 28 feb).
 *
 * @param {string} dateStr — "YYYY-MM-DD"
 * @param {number} months
 * @returns {string} — "YYYY-MM-DD"
 */
export function addMonths(dateStr, months) {
  const d = parseLocalDate(dateStr);
  if (!d) return dateStr;
  const day = d.getDate();
  d.setDate(1);                      // ir al día 1 para evitar overflow
  d.setMonth(d.getMonth() + months); // sumar meses
  // Ajustar al último día del mes si el día original no existe
  const lastDay = new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate();
  d.setDate(Math.min(day, lastDay));
  const y  = d.getFullYear();
  const mo = String(d.getMonth() + 1).padStart(2, '0');
  const dy = String(d.getDate()).padStart(2, '0');
  return `${y}-${mo}-${dy}`;
}
