// ─── API Service — AlquilaPeru Backend ──────────────────────────────────────
const BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

async function request(method, path, body) {
  const opts = { method, headers: { 'Content-Type': 'application/json' } };
  if (body !== undefined) opts.body = JSON.stringify(body);
  const res = await fetch(`${BASE_URL}${path}`, opts);
  if (!res.ok) {
    const text = await res.text().catch(() => res.statusText);
    // Intentar parsear el mensaje de error del backend SIN tragarse nuestro propio throw
    let msg = text;
    try {
      const json = JSON.parse(text);
      msg = json.error ?? json.message ?? text;
    } catch {
      // no era JSON; usar texto crudo
    }
    const err = new Error(`[${res.status}] ${msg}`);
    err.status = res.status;
    err.body = msg;
    throw err;
  }
  if (res.status === 204) return null;
  return res.json();
}

// ─── Profile ─────────────────────────────────────────────────────────────────

export async function getProfile(walletAddress) {
  try { return await request('GET', `/api/profiles/${walletAddress}`); }
  catch (e) { if (e.message.startsWith('[404]')) return null; throw e; }
}

export async function saveProfile(walletAddress, profileData) {
  return request('PUT', `/api/profiles/${walletAddress}`, profileData);
}

// ─── Properties ──────────────────────────────────────────────────────────────

export async function getProperties(walletAddress) {
  return request('GET', `/api/properties?wallet=${encodeURIComponent(walletAddress)}`);
}

export async function createProperty(propertyData) {
  return request('POST', '/api/properties', propertyData);
}

/**
 * Edita campos permitidos de una propiedad: priceUsd, salePriceUsd, modalidad, status.
 * El backend bloquea rented/sold y cambios si hay contrato activo.
 */
export async function updateProperty(propertyId, fields) {
  return request('PATCH', `/api/properties/${propertyId}`, fields);
}

export async function updatePropertyStatus(propertyId, status) {
  return request('PATCH', `/api/properties/${propertyId}/status`, { status });
}

export async function deleteProperty(propertyId) {
  return request('DELETE', `/api/properties/${propertyId}`);
}

// ─── Contracts ───────────────────────────────────────────────────────────────

/**
 * Devuelve contratos donde la wallet es propietario O inquilino.
 */
export async function getContracts(walletAddress) {
  return request('GET', `/api/contracts?wallet=${encodeURIComponent(walletAddress)}`);
}

export async function createContract(contractData) {
  return request('POST', '/api/contracts', contractData);
}

/**
 * Actualiza el estado del contrato (ACTIVE, CANCELLED, TERMINATED).
 */
export async function updateContractStatus(contractId, status) {
  return request('PATCH', `/api/contracts/${contractId}/status`, { status });
}

/**
 * Registra la firma EIP-191 de una parte ("owner" | "tenant").
 * @param {string} contractId
 * @param {'owner'|'tenant'} part
 * @param {string} message   — mensaje que se firmó
 * @param {string} signature — hex devuelto por personal_sign
 * @param {string} wallet    — wallet del firmante
 */
export async function signContract(contractId, part, message, signature, wallet) {
  return request('PATCH', `/api/contracts/${contractId}/sign/${part}`, {
    message, signature, wallet,
  });
}

export async function deleteContract(contractId) {
  return request('DELETE', `/api/contracts/${contractId}`);
}

// ─── Payments ────────────────────────────────────────────────────────────────

/**
 * Devuelve pagos donde la wallet es propietario O inquilino.
 */
export async function getPayments(walletAddress) {
  return request('GET', `/api/payments?wallet=${encodeURIComponent(walletAddress)}`);
}

export async function createPayment(paymentData) {
  return request('POST', '/api/payments', paymentData);
}

/**
 * Confirma el cobro de un pago y actualiza la cuota del cronograma.
 * @param {string}  paymentId
 * @param {string}  status           — "paid"
 * @param {string}  txHash           — hash on-chain
 * @param {string}  network          — nombre de la red
 * @param {number}  [installmentIndex] — índice 0-based de la cuota (opcional)
 */
export async function updatePaymentStatus(paymentId, status, txHash, network, installmentIndex) {
  return request('PATCH', `/api/payments/${paymentId}/status`, {
    status, txHash, network,
    ...(installmentIndex !== undefined ? { installmentIndex } : {}),
  });
}
