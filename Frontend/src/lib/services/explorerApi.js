/**
 * explorerApi.js
 * Consulta el historial on-chain usando Etherscan API V2.
 * V2 usa un único endpoint: https://api.etherscan.io/v2/api?chainid=CHAIN_ID&...
 * Documentación: https://docs.etherscan.io/v2-api-docs
 */

import { ETHERSCAN_API_KEY, ETHERSCAN_V2_API, EXPLORER_APIS } from '../stores/config.js';

// zkSYS Testnet (Tanenbaum). Etherscan API v2 NO soporta chainid 57057;
// su explorador (Blockscout) expone API v1 compatible con Etherscan.
const ZKSYS_CHAIN_ID = 57057;
const ZKSYS_API_BASE = 'https://explorer-zk.tanenbaum.io/api';

/**
 * Historial de transacciones normales (ETH transfers + contract calls).
 * @param {string} address
 * @param {number} chainId
 * @param {{ page?: number, offset?: number, sort?: string }} options
 */
export async function fetchTxHistory(address, chainId, options = {}) {
  const config = EXPLORER_APIS[chainId];

  if (!config) {
    return {
      txs: [],
      supported: false,
      error: `La red actual (Chain ${chainId}) no tiene soporte de explorador configurado. Cambia a Sepolia, Hoodi, Polygon o Ethereum.`,
    };
  }

  const { page = 1, offset = 50, sort = 'desc' } = options;

  // ── zkSYS (Blockscout, no Etherscan v2) ───────────────────────────────────
  if (Number(chainId) === ZKSYS_CHAIN_ID || config?.zksys) {
    return fetchBlockscoutV1(address, config, { page, offset, sort });
  }

  // API V2: un solo endpoint con chainid=
  const params = new URLSearchParams({
    chainid:    String(config.chainid),
    module:     'account',
    action:     'txlist',
    address:    address,
    startblock: '0',
    endblock:   '99999999',
    page:       String(page),
    offset:     String(offset),
    sort:       sort,
    apikey:     ETHERSCAN_API_KEY,
  });

  try {
    const res  = await fetch(`${ETHERSCAN_V2_API}?${params.toString()}`);
    const data = await res.json();

    if (data.status === '0' && data.message === 'No transactions found') {
      return { txs: [], supported: true, error: null };
    }

    if (data.status === '0') {
      const msg = data.result ?? data.message ?? 'Error de API';
      return {
        txs: [],
        supported: true,
        error: `API Error: ${msg}`,
      };
    }

    const txs = (data.result ?? []).map((tx) => normalizeV2Tx(tx, config));
    return { txs, supported: true, error: null };

  } catch (e) {
    return {
      txs: [],
      supported: true,
      error: `Error de red: ${e.message}`,
    };
  }
}

/**
 * Historial vía Blockscout API v1 (compatible con Etherscan) para zkSYS.
 * `explorer-zk.tanenbaum.io/api?module=account&action=txlist&...`
 */
async function fetchBlockscoutV1(address, config, { page = 1, offset = 50, sort = 'desc' }) {
  const apiBase = config?.api ?? ZKSYS_API_BASE;
  const params = new URLSearchParams({
    module:     'account',
    action:     'txlist',
    address:    address,
    startblock: '0',
    endblock:   '99999999',
    page:       String(page),
    offset:     String(offset),
    sort:       sort === 'asc' ? 'asc' : 'desc',
  });

  try {
    const res  = await fetch(`${apiBase}?${params.toString()}`);
    const data = await res.json();

    if (data.status === '0' && /no transactions found/i.test(data.message ?? '')) {
      return { txs: [], supported: true, error: null };
    }
    if (data.status === '0') {
      const msg = (typeof data.result === 'string' && data.result) || data.message || 'Error de API';
      return { txs: [], supported: true, error: `API Error: ${msg}` };
    }

    const list = Array.isArray(data.result) ? data.result : [];
    const txs  = list.map((tx) => normalizeV2Tx(tx, config ?? { name: 'zkSYS Testnet', tx: 'https://explorer-zk.tanenbaum.io/tx/' }));
    return { txs, supported: true, error: null };
  } catch (e) {
    return { txs: [], supported: true, error: `Error de red: ${e.message}` };
  }
}

/**
 * Normaliza una TX de la API V2 a nuestro formato interno.
 */
function normalizeV2Tx(tx, config) {
  return {
    hash:         tx.hash,
    from:         tx.from?.toLowerCase() ?? '',
    to:           tx.to?.toLowerCase()   ?? '',
    value:        tx.value,
    valueEth:     weiToEth(tx.value),
    blockNumber:  Number(tx.blockNumber),
    timeStamp:    Number(tx.timeStamp),
    date:         tsToDate(Number(tx.timeStamp)),
    gasUsed:      tx.gasUsed,
    isError:      tx.isError === '1',
    methodId:     tx.methodId      ?? '',
    functionName: tx.functionName  ?? '',
    network:      config.name,
    explorerUrl:  `${config.tx}${tx.hash}`,
  };
}

// ─── Utilidades ───────────────────────────────────────────────────────────────
function weiToEth(wei) {
  if (!wei || wei === '0') return '0';
  try {
    const eth = Number(BigInt(wei)) / 1e18;
    if (eth === 0) return '0';
    return eth < 0.0001 ? eth.toFixed(8) : eth.toFixed(6);
  } catch {
    return '0';
  }
}

function tsToDate(ts) {
  return new Date(ts * 1000).toLocaleString('es-PE', {
    day:    '2-digit',
    month:  'short',
    year:   'numeric',
    hour:   '2-digit',
    minute: '2-digit',
  });
}

export function shortAddr(addr) {
  if (!addr) return '—';
  return `${addr.slice(0, 8)}…${addr.slice(-6)}`;
}

export function shortHash(hash) {
  if (!hash) return '—';
  return `${hash.slice(0, 12)}…${hash.slice(-8)}`;
}
