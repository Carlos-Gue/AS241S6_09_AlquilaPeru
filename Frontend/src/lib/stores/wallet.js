import { writable, derived } from 'svelte/store';
import { BrowserProvider, formatEther } from 'ethers';
import { push } from 'svelte-spa-router';
import { bestAvailableProvider } from '../services/walletProviders.js';

// ─── State ────────────────────────────────────────────────────────────────────
export const walletState = writable({
  connected:          false,
  address:            null,
  chainId:            null,
  balance:            null,
  provider:           null,   // ethers BrowserProvider
  signer:             null,
  eip1193:            null,   // proveedor inyectado elegido (MetaMask, Pali Wallet, ...)
  walletName:         null,   // nombre de la wallet conectada
  switching:          false,   // true mientras se procesa un chainChanged
  pendingDisconnect:  false,   // true cuando el usuario pide desconectarse (muestra modal)
});

// ─── Derived helpers ──────────────────────────────────────────────────────────
export const isConnected = derived(walletState, ($w) => $w.connected);
export const shortAddress = derived(walletState, ($w) =>
  $w.address ? `${$w.address.slice(0, 6)}…${$w.address.slice(-4)}` : null
);

// Proveedor EIP-1193 activo (wallet elegida) con fallback a inyección del navegador.
let _activeEip1193 = null;

export function getEip1193() {
  if (_activeEip1193 && typeof _activeEip1193.request === 'function') return _activeEip1193;
  const fallback = bestAvailableProvider();
  if (fallback) return fallback;
  if (typeof window !== 'undefined' && window.ethereum?.request) return window.ethereum;
  return null;
}

// Listeners registrados en el proveedor activo
let _listenersBound = null;

function unbindListeners() {
  const p = _listenersBound;
  if (p && typeof p.removeListener === 'function') {
    try { p.removeListener('accountsChanged', onAccountsChanged); } catch (_) {}
    try { p.removeListener('chainChanged', onChainChanged); } catch (_) {}
  }
  _listenersBound = null;
}

async function onAccountsChanged(accounts) {
  if (!accounts || accounts.length === 0) {
    await disconnectWallet();
  } else {
    // Reconectar con la nueva cuenta (ya autorizada por la wallet; sin re-prompt forzado)
    connectWallet(_activeEip1193 ?? undefined, { silent: true, forceReprompt: false }).catch(() => disconnectWallet());
  }
}

async function onChainChanged(hexChainId) {
  walletState.update((s) => ({ ...s, switching: true }));
  try {
    const eip = _activeEip1193;
    const newProvider = new BrowserProvider(eip);
    const newSigner   = await newProvider.getSigner();
    const newAddr     = await newSigner.getAddress();
    const newBal      = await newProvider.getBalance(newAddr);

    walletState.update((s) => ({
      ...s,
      connected:  true,          // mantener conectado explícitamente
      chainId:    parseInt(hexChainId, 16),
      balance:    formatEther(newBal),
      provider:   newProvider,
      signer:     newSigner,
      address:    newAddr,
      switching:  false,
    }));
  } catch (_) {
    walletState.update((s) => ({ ...s, switching: false }));
  }
}

// ─── Connect ──────────────────────────────────────────────────────────────────
/**
 * Conecta una wallet EIP-1193.
 * @param {object} [eip1193] proveedor inyectado elegido (MetaMask, Pali Wallet, ...).
 *                           Si se omite, se usa la mejor wallet disponible.
 * @param {object} [opts]
 * @param {boolean} [opts.silent=false] no navegar a /dashboard (para reconexiones internas)
 * @param {boolean} [opts.forceReprompt=true] pedir confirmación de acceso de nuevo
 *                                            (wallet_requestPermissions + eth_requestAccounts)
 */
export async function connectWallet(eip1193, opts = {}) {
  const { silent = false, forceReprompt = true } = opts;

  const provider1193 = eip1193
    ?? _activeEip1193
    ?? bestAvailableProvider()
    ?? (typeof window !== 'undefined' ? window.ethereum : null);

  if (!provider1193 || typeof provider1193.request !== 'function') {
    throw new Error('No se detectó ninguna wallet EVM. Instala MetaMask o Pali Wallet.');
  }

  // ── Pedir confirmación de acceso a la wallet (re-prompt) ────────────────────
  // Tras un logout revocamos permisos; aquí volvemos a solicitarlos explícitamente.
  if (forceReprompt) {
    try {
      await provider1193.request({
        method: 'wallet_requestPermissions',
        params: [{ eth_accounts: {} }],
      });
    } catch (_) {
      // wallet no soporta wallet_requestPermissions → continuar con eth_requestAccounts
    }
  }
  await provider1193.request({ method: 'eth_requestAccounts', params: [] });

  const provider = new BrowserProvider(provider1193);
  const signer   = await provider.getSigner();
  const address  = await signer.getAddress();
  const network  = await provider.getNetwork();
  const rawBal   = await provider.getBalance(address);

  _activeEip1193 = provider1193;

  walletState.set({
    connected:          true,
    address,
    chainId:            Number(network.chainId),
    balance:            formatEther(rawBal),
    provider,
    signer,
    eip1193:            provider1193,
    walletName:         detectWalletName(provider1193),
    switching:          false,
    pendingDisconnect:  false,
  });

  // Registrar listeners una sola vez en el proveedor activo
  unbindListeners();
  if (typeof provider1193.on === 'function') {
    provider1193.on('accountsChanged', onAccountsChanged);
    provider1193.on('chainChanged', onChainChanged);
    _listenersBound = provider1193;
  }

  if (!silent) push('/dashboard');
  return { address, chainId: Number(network.chainId) };
}

function detectWalletName(p) {
  if (!p) return null;
  if (p.isPali || p.isPaliWallet) return 'Pali Wallet';
  if (p.isMetaMask) return 'MetaMask';
  if (p.isCoinbaseWallet) return 'Coinbase Wallet';
  return null;
}

// ─── Disconnect ───────────────────────────────────────────────────────────────

/** Solicita desconexión: abre el modal de confirmación. */
export function requestDisconnect() {
  walletState.update((s) => ({ ...s, pendingDisconnect: true }));
}

/** Cancela la solicitud de desconexión. */
export function cancelDisconnect() {
  walletState.update((s) => ({ ...s, pendingDisconnect: false }));
}

/**
 * Revoca el permiso de acceso a cuentas en la wallet (EIP-2255).
 * Así, al volver a conectar, la wallet VUELVE A PEDIR confirmación
 * en lugar de reconectar en silencio.
 */
async function revokePermissions() {
  const p = _activeEip1193 ?? (typeof window !== 'undefined' ? window.ethereum : null);
  if (!p || typeof p.request !== 'function') return;
  try {
    await p.request({
      method: 'wallet_revokePermissions',
      params: [{ eth_accounts: {} }],
    });
  } catch (_) {
    // wallet no soporta revocación; igual limpiamos estado local
  }
}

/**
 * Confirma la desconexión:
 *  - revoca permisos en la wallet (para que al reconectar vuelva a pedir confirmación)
 *  - limpia listeners y estado
 *  - redirige a '/'
 */
let _disconnecting = false;

export async function disconnectWallet() {
  if (_disconnecting) return;
  _disconnecting = true;
  // Quitar listeners PRIMERO para no reentrar por accountsChanged al revocar
  unbindListeners();
  try { await revokePermissions(); } catch (_) {}
  _activeEip1193 = null;
  walletState.set({
    connected:          false,
    address:            null,
    chainId:            null,
    balance:            null,
    provider:           null,
    signer:             null,
    eip1193:            null,
    walletName:         null,
    switching:          false,
    pendingDisconnect:  false,
  });
  _disconnecting = false;
  push('/');
}

// ─── Refresh balance ──────────────────────────────────────────────────────────
export async function refreshBalance(provider, address) {
  const rawBal = await provider.getBalance(address);
  walletState.update((s) => ({ ...s, balance: formatEther(rawBal) }));
}
