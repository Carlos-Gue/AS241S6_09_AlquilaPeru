// ─── Descubrimiento de proveedores EIP-1193 / EIP-6963 ───────────────────────
//
// Soporta múltiples wallets inyectadas en el navegador:
//   - MetaMask            (window.ethereum.isMetaMask)
//   - Pali Wallet         (window.ethereum.isPali / isPaliWallet, window.pali, window.paliWallet, window.syscoin)
//   - cualquier otra EIP-1193 + descubrimiento EIP-6963
//
// EIP-6963: las wallets anuncian sus proveedores vía evento 'eip6963:announceProvider'
// tras recibir 'eip6963:requestProvider'. Así se pueden listar TODAS las instaladas
// y el usuario elige cuál usar, en lugar de mostrar opciones no disponibles.

const _announced = new Map(); // uuid -> { info, provider }

let _listening = false;

function ensureListening() {
  if (_listening || typeof window === 'undefined') return;
  _listening = true;
  window.addEventListener('eip6963:announceProvider', (event) => {
    try {
      const detail = event.detail;
      if (detail?.info?.uuid && detail?.provider) {
        _announced.set(detail.info.uuid, detail);
      }
    } catch (_) {}
  });
}

/** Pide a todas las wallets que se anuncien (EIP-6963). */
export function requestProviders() {
  ensureListening();
  try { window.dispatchEvent(new Event('eip6963:requestProvider')); } catch (_) {}
}

/** Proveedor "legacy" inyectado en window. */
function legacyInjected() {
  if (typeof window === 'undefined') return [];
  const found = [];
  const seen = new Set();
  const candidates = [
    { provider: window.ethereum, fallbackName: null },
    { provider: window.pali, fallbackName: 'Pali Wallet' },
    { provider: window.paliWallet, fallbackName: 'Pali Wallet' },
    { provider: window.syscoin, fallbackName: 'Pali Wallet' },
  ];
  for (const { provider, fallbackName } of candidates) {
    if (!provider || typeof provider.request !== 'function') continue;
    if (seen.has(provider)) continue;
    seen.add(provider);
    found.push(normalize(provider, null, fallbackName));
  }
  // window.ethereum.providers[] (MetaMask + otras conviven)
  const arr = window.ethereum?.providers;
  if (Array.isArray(arr)) {
    for (const p of arr) {
      if (!p || typeof p.request !== 'function' || seen.has(p)) continue;
      seen.add(p);
      found.push(normalize(p, null, null));
    }
  }
  return found;
}

function detectName(provider, fallbackName) {
  if (fallbackName) return fallbackName;
  if (!provider) return 'Wallet EVM';
  if (provider.isPali || provider.isPaliWallet) return 'Pali Wallet';
  if (provider.isMetaMask) return 'MetaMask';
  if (provider.isCoinbaseWallet) return 'Coinbase Wallet';
  if (provider.isTrust || provider.isTrustWallet) return 'Trust Wallet';
  if (provider.isRabby) return 'Rabby';
  if (provider.isBraveWallet) return 'Brave Wallet';
  if (provider.isFrame) return 'Frame';
  return 'Wallet EVM';
}

function normalize(provider, info, fallbackName) {
  const name = info?.name || detectName(provider, fallbackName);
  const rdns = info?.rdns || '';
  const id = info?.uuid || info?.rdns || name;
  return {
    id,
    uuid: info?.uuid || id,
    name,
    icon: info?.icon || '',
    rdns,
    provider,
    isPali: !!(provider?.isPali || provider?.isPaliWallet || /pali/i.test(name) || /pali/i.test(rdns)),
    isMetaMask: !!provider?.isMetaMask,
  };
}

/**
 * Devuelve la lista de wallets disponibles (EIP-6963 + inyectadas legacy),
 * SIN duplicar el mismo proveedor. Vacío si no hay ninguna.
 */
export async function discoverProviders() {
  ensureListening();
  requestProviders();
  // Dar tiempo a que las wallets anuncien (evento síncrono normalmente, pero damos un tick)
  await new Promise((r) => setTimeout(r, 50));

  const list = [];
  const seenProviders = new Set();
  const seenKeys = new Set();

  // EIP-6963 primero
  for (const detail of _announced.values()) {
    const p = detail.provider;
    if (!p || seenProviders.has(p)) continue;
    seenProviders.add(p);
    const n = normalize(p, detail.info, null);
    if (seenKeys.has(n.id)) continue;
    seenKeys.add(n.id);
    list.push(n);
  }

  // Legacy inyectadas (evitar duplicar proveedor ya anunciado por EIP-6963)
  for (const n of legacyInjected()) {
    if (seenProviders.has(n.provider)) continue;
    seenProviders.add(n.provider);
    if (seenKeys.has(n.id)) continue;
    seenKeys.add(n.id);
    list.push(n);
  }

  return list;
}

/** Proveedor EIP-1193 "mejor disponible" sin elección explícita. */
export function bestAvailableProvider() {
  if (typeof window === 'undefined') return null;
  // EIP-6963 anunciado
  for (const detail of _announced.values()) {
    if (detail?.provider?.request) return detail.provider;
  }
  // Pali por nombre
  const pali = window.pali || window.paliWallet || window.syscoin;
  if (pali?.request) return pali;
  if (window.ethereum?.request) return window.ethereum;
  // window.ethereum.providers[]
  if (Array.isArray(window.ethereum?.providers)) {
    const p = window.ethereum.providers.find((x) => x?.request);
    if (p) return p;
  }
  return null;
}

/** ¿Hay alguna wallet EVM inyectada? */
export function hasAnyProvider() {
  return bestAvailableProvider() != null;
}

export { normalize as normalizeProvider };
