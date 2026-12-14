// ─── Configuración central de AlquilaPeru ────────────────────────────────────

// ── Etherscan API ─────────────────────────────────────────────────────────────
// Se usa `VITE_ETHERSCAN_API_KEY` si está definida; si no, se cae a la key
// incluida (que ya estaba commiteada). Recomendado: rotar y usar solo env.
export const ETHERSCAN_API_KEY =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_ETHERSCAN_API_KEY) ||
  '5N72ED8Y1EACDZFFV87EJ7PP7TRUJDSDTZ';
export const ETHERSCAN_V2_API  = 'https://api.etherscan.io/v2/api';

// ── Las 3 redes de trabajo ────────────────────────────────────────────────────
// Fuente de verdad única: aquí se define todo lo necesario para cada red.
// Los componentes solo importan NETWORKS_MAP o SUPPORTED_NETWORKS.
export const SUPPORTED_NETWORKS = [
  {
    chainId:     11155111,
    name:        'Sepolia',
    shortName:   'Sepolia',
    symbol:      'ETH',
    decimals:    18,
    rpc:         'https://ethereum-sepolia-rpc.publicnode.com/',
    explorer:    'https://sepolia.etherscan.io',
    explorerTx:  'https://sepolia.etherscan.io/tx/',
    explorerAddr:'https://sepolia.etherscan.io/address/',
    faucet:      'https://cloud.google.com/application/web3/faucet/ethereum/sepolia',
    usdcAddress: '',           // activar cuando haya dirección disponible
    color:       '#627EEA',    // azul Ethereum
    addable:     true,
    isDefault:   true,
  },
  {
    chainId:     560048,
    name:        'Hoodi',
    shortName:   'Hoodi',
    symbol:      'ETH',
    decimals:    18,
    rpc:         'https://0xrpc.io/hoodi',
    explorer:    'https://hoodi.etherscan.io',
    explorerTx:  'https://hoodi.etherscan.io/tx/',
    explorerAddr:'https://hoodi.etherscan.io/address/',
    faucet:      'https://cloud.google.com/application/web3/faucet/ethereum/hoodi',
    usdcAddress: '',
    color:       '#8B5CF6',    // violeta
    addable:     true,
    isDefault:   false,
  },
  {
    chainId:     57057,
    name:        'zkSYS Testnet',
    shortName:   'zkSYS',
    symbol:      'TSYS',
    decimals:    18,
    rpc:         'https://rpc-zk.tanenbaum.io/',
    explorer:    'https://explorer-zk.tanenbaum.io',
    explorerTx:  'https://explorer-zk.tanenbaum.io/tx/',
    explorerAddr:'https://explorer-zk.tanenbaum.io/address/',
    faucet:      'https://faucet.syscoin.org',
    faucet2:     'https://faucet-zk.tanenbaum.io',
    usdcAddress: '',
    color:       '#06B6D4',    // cyan Syscoin
    addable:     true,
    isDefault:   false,
  },
];

// Mapa rápido por chainId para lookups O(1)
export const NETWORKS_MAP = Object.fromEntries(
  SUPPORTED_NETWORKS.map(n => [n.chainId, n])
);

// ── Helpers ───────────────────────────────────────────────────────────────────

/** Devuelve el objeto de red por chainId, o undefined si no está soportada */
export const getNetwork = (chainId) => NETWORKS_MAP[chainId];

/** URL de TX en el explorador correcto */
export const explorerTxUrl = (chainId, hash) => {
  const net = NETWORKS_MAP[chainId];
  return net ? `${net.explorerTx}${hash}` : `https://blockscan.com/tx/${hash}`;
};

/** URL de dirección en el explorador correcto */
export const explorerAddrUrl = (chainId, address) => {
  const net = NETWORKS_MAP[chainId];
  return net ? `${net.explorerAddr}${address}` : `https://blockscan.com/address/${address}`;
};

/** Nombre corto de la red por chainId */
export const networkName = (chainId) =>
  NETWORKS_MAP[chainId]?.name ?? `Chain ${chainId}`;

// ── Compatibilidad hacia atrás (DashboardTransacciones, DashboardRedes) ───────
// Mantener EXPLORER_APIS y EXPLORER_ADDR para no romper lo que ya funciona.
export const EXPLORER_APIS = {
  1:        { name: 'Ethereum',       chainid: 1,        tx: 'https://etherscan.io/tx/',                 addr: 'https://etherscan.io/address/' },
  11155111: { name: 'Sepolia',        chainid: 11155111, tx: 'https://sepolia.etherscan.io/tx/',         addr: 'https://sepolia.etherscan.io/address/' },
  560048:   { name: 'Hoodi',          chainid: 560048,   tx: 'https://hoodi.etherscan.io/tx/',           addr: 'https://hoodi.etherscan.io/address/' },
  57057:    { name: 'zkSYS Testnet',  chainid: 57057,    tx: 'https://explorer-zk.tanenbaum.io/tx/',     addr: 'https://explorer-zk.tanenbaum.io/address/', api: 'https://explorer-zk.tanenbaum.io/api', zksys: true },
  137:      { name: 'Polygon',        chainid: 137,       tx: 'https://polygonscan.com/tx/',              addr: 'https://polygonscan.com/address/' },
  80002:    { name: 'Amoy',           chainid: 80002,    tx: 'https://amoy.polygonscan.com/tx/',          addr: 'https://amoy.polygonscan.com/address/' },
  56:       { name: 'BNB Chain',      chainid: 56,       tx: 'https://bscscan.com/tx/',                  addr: 'https://bscscan.com/address/' },
  97:       { name: 'BSC Testnet',    chainid: 97,       tx: 'https://testnet.bscscan.com/tx/',          addr: 'https://testnet.bscscan.com/address/' },
};

export const EXPLORER_ADDR = {
  1:        (a) => `https://etherscan.io/address/${a}`,
  11155111: (a) => `https://sepolia.etherscan.io/address/${a}`,
  560048:   (a) => `https://hoodi.etherscan.io/address/${a}`,
  57057:    (a) => `https://explorer-zk.tanenbaum.io/address/${a}`,
  137:      (a) => `https://polygonscan.com/address/${a}`,
  80002:    (a) => `https://amoy.polygonscan.com/address/${a}`,
  56:       (a) => `https://bscscan.com/address/${a}`,
  97:       (a) => `https://testnet.bscscan.com/address/${a}`,
};

// Las 3 testnets de trabajo para el filtro de historial de transacciones
export const TESTNET_NETWORKS = [
  { chainId: 11155111, name: 'Sepolia',       symbol: 'ETH'  },
  { chainId: 560048,   name: 'Hoodi',         symbol: 'ETH'  },
  { chainId: 57057,    name: 'zkSYS Testnet', symbol: 'TSYS' },
];
