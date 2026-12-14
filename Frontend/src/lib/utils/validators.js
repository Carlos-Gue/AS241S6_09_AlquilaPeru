/**
 * validators.js — Reglas de validación reutilizables para AlquilaPeru
 *
 * Cada función devuelve `null` si es válido, o un string de mensaje de error.
 * Los componentes las usan para validación inline y para habilitar/deshabilitar
 * el botón de envío.
 *
 * El backend replica las mismas reglas con Bean Validation (@Pattern, @Size, etc.)
 */

// ── Expresiones regulares base ────────────────────────────────────────────────

/** Solo letras (con acentos, ñ), espacios, guion y apóstrofe. Sin números. */
const RE_NAME = /^[a-zA-ZáéíóúÁÉÍÓÚüÜñÑ\s\-']+$/u;

/** Título/descripción: letras, números y símbolos permitidos (. , - # / ° ( ) & ' " : ; y acentos). Sin emojis. */
const RE_TITLE = /^[a-zA-Z0-9áéíóúÁÉÍÓÚüÜñÑ\s.,\-#/°()&'"':;]+$/u;

/** Wallet Ethereum: 0x seguido de exactamente 40 caracteres hex */
const RE_WALLET = /^0x[a-fA-F0-9]{40}$/;

/** Número: solo dígitos, punto decimal opcional, máx. 2 decimales, sin e/+/- */
const RE_NUMBER = /^\d+(\.\d{1,2})?$/;

// ── Validadores individuales ──────────────────────────────────────────────────

/**
 * Nombre de persona: 2–80 caracteres, solo letras, acentos, ñ, espacios, guion y apóstrofe.
 */
export function validateName(value, fieldLabel = 'El nombre') {
  const v = (value ?? '').trim();
  if (!v)                     return `${fieldLabel} es obligatorio.`;
  if (v.length < 2)           return `${fieldLabel} debe tener al menos 2 caracteres.`;
  if (v.length > 80)          return `${fieldLabel} no puede superar 80 caracteres.`;
  if (!RE_NAME.test(v))       return `${fieldLabel} solo puede contener letras, acentos, espacios, guion y apóstrofe.`;
  return null;
}

/**
 * Título de propiedad: 5–120 caracteres, letras/números/símbolos permitidos.
 */
export function validateTitle(value, fieldLabel = 'El título') {
  const v = (value ?? '').trim();
  if (!v)                     return `${fieldLabel} es obligatorio.`;
  if (v.length < 5)           return `${fieldLabel} debe tener al menos 5 caracteres.`;
  if (v.length > 120)         return `${fieldLabel} no puede superar 120 caracteres.`;
  if (!RE_TITLE.test(v))      return `${fieldLabel} contiene caracteres no permitidos.`;
  return null;
}

/**
 * Dirección/ubicación: 5–200 caracteres.
 */
export function validateAddress(value, fieldLabel = 'La dirección') {
  const v = (value ?? '').trim();
  if (!v)                     return `${fieldLabel} es obligatoria.`;
  if (v.length < 5)           return `${fieldLabel} debe tener al menos 5 caracteres.`;
  if (v.length > 200)         return `${fieldLabel} no puede superar 200 caracteres.`;
  if (!RE_TITLE.test(v))      return `${fieldLabel} contiene caracteres no permitidos.`;
  return null;
}

/**
 * Descripción: hasta 2000 caracteres (opcional).
 */
export function validateDescription(value) {
  const v = (value ?? '').trim();
  if (v.length > 2000) return 'La descripción no puede superar 2000 caracteres.';
  return null;
}

/**
 * Número positivo: mayor que 0, máx. 2 decimales, sin letras.
 * @param {string|number} value
 * @param {string} fieldLabel
 * @param {{ min?, max?, allowZero?, required? }} opts
 */
export function validateNumber(value, fieldLabel = 'El valor', opts = {}) {
  const { min = 0, max = 1_000_000_000, allowZero = false, required = true } = opts;
  const str = String(value ?? '').trim();

  if (!str) {
    return required ? `${fieldLabel} es obligatorio.` : null;
  }

  if (!RE_NUMBER.test(str))   return `${fieldLabel} debe ser un número válido (sin letras ni símbolos especiales).`;

  const num = parseFloat(str);
  if (isNaN(num))             return `${fieldLabel} debe ser un número válido.`;
  if (!allowZero && num <= 0) return `${fieldLabel} debe ser mayor que 0.`;
  if (allowZero && num < 0)   return `${fieldLabel} no puede ser negativo.`;
  if (num > max)              return `${fieldLabel} no puede superar ${max.toLocaleString('es-PE')}.`;
  if (min !== undefined && num < min) return `${fieldLabel} debe ser al menos ${min}.`;

  return null;
}

/**
 * Número de cuotas: entero entre 1 y 120.
 */
export function validateInstallments(value) {
  const str = String(value ?? '').trim();
  if (!str)                   return 'El número de cuotas es obligatorio.';
  if (!/^\d+$/.test(str))     return 'El número de cuotas debe ser un entero positivo.';
  const n = parseInt(str, 10);
  if (n < 1)                  return 'El número de cuotas debe ser al menos 1.';
  if (n > 120)                return 'El número de cuotas no puede superar 120.';
  return null;
}

/**
 * Área en m²: número positivo.
 */
export function validateArea(value) {
  return validateNumber(value, 'El área', { min: 1, max: 100_000 });
}

/**
 * Wallet Ethereum: formato 0x + 40 hex.
 * @param {string} value
 * @param {boolean} required
 */
export function validateWallet(value, required = false) {
  const v = (value ?? '').trim();
  if (!v) return required ? 'La dirección de wallet es obligatoria.' : null;
  if (!RE_WALLET.test(v)) return 'La wallet debe tener el formato 0x seguido de 40 caracteres hexadecimales.';
  return null;
}

/**
 * Fecha en formato "YYYY-MM-DD": no puede ser anterior a hoy.
 * @param {string} value — "YYYY-MM-DD"
 * @param {string} minDate — "YYYY-MM-DD" (por defecto hoy)
 * @param {string} fieldLabel
 */
export function validateDateNotPast(value, minDate, fieldLabel = 'La fecha') {
  if (!value)   return `${fieldLabel} es obligatoria.`;
  if (value < minDate) return `${fieldLabel} no puede ser anterior a hoy.`;
  return null;
}

/**
 * Valida que `endDate` sea posterior a `startDate`.
 * Ambas en "YYYY-MM-DD".
 */
export function validateDateRange(startDate, endDate) {
  if (!startDate || !endDate) return null;
  if (endDate <= startDate) return 'La fecha de fin debe ser posterior a la de inicio.';
  return null;
}

/**
 * Valida que `dueDate` esté entre `startDate` y `endDate` (inclusive).
 * Todas en "YYYY-MM-DD".
 */
export function validateDueBetween(dueDate, startDate, endDate) {
  if (!dueDate || !startDate) return null;
  if (dueDate < startDate) return 'El vencimiento no puede ser anterior al inicio del contrato.';
  if (endDate && dueDate > endDate) return 'El vencimiento no puede ser posterior al fin del contrato.';
  return null;
}

// ── Sanitización ─────────────────────────────────────────────────────────────

/**
 * Elimina caracteres inválidos para campos de nombre al escribir o pegar.
 * Colapsa espacios múltiples y hace trim.
 */
export function sanitizeName(value) {
  return (value ?? '')
    .replace(/[^a-zA-ZáéíóúÁÉÍÓÚüÜñÑ\s\-']/gu, '')
    .replace(/\s{2,}/g, ' ')
    .trimStart();
}

/**
 * Elimina caracteres inválidos para campos de número al escribir.
 * Permite solo dígitos y punto decimal.
 */
export function sanitizeNumber(value) {
  // Eliminar todo excepto dígitos y el primer punto decimal
  let v = String(value ?? '').replace(/[^0-9.]/g, '');
  const parts = v.split('.');
  if (parts.length > 2) v = parts[0] + '.' + parts.slice(1).join('');
  // Máx. 2 decimales
  if (parts[1]?.length > 2) v = parts[0] + '.' + parts[1].slice(0, 2);
  return v;
}

/**
 * Sanitiza campos de texto general (título, dirección).
 * Colapsa espacios múltiples, hace trim de inicio.
 */
export function sanitizeText(value) {
  return (value ?? '')
    .replace(/[\u{1F600}-\u{1F6FF}\u{2700}-\u{27BF}]/gu, '') // sin emojis
    .replace(/[\x00-\x08\x0B\x0C\x0E-\x1F\x7F]/g, '')        // sin control chars
    .replace(/\s{2,}/g, ' ')
    .trimStart();
}

// ── Helper: ejecutar múltiples validadores y devolver primer error ────────────

/**
 * @param {Array<() => string|null>} fns
 * @returns {string|null}
 */
export function firstError(...fns) {
  for (const fn of fns) {
    const err = fn();
    if (err) return err;
  }
  return null;
}

/**
 * Ejecuta un mapa de validadores y devuelve un objeto { field: errorMsg|null }.
 * @param {Record<string, () => string|null>} schema
 * @returns {Record<string, string|null>}
 */
export function validateSchema(schema) {
  const errors = {};
  for (const [field, fn] of Object.entries(schema)) {
    errors[field] = fn();
  }
  return errors;
}

/**
 * True si el objeto de errores devuelto por validateSchema no tiene ningún error.
 */
export function isSchemaValid(errors) {
  return Object.values(errors).every(e => !e);
}
