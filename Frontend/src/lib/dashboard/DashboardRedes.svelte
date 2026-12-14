<script>
  import { walletState, getEip1193 } from '../stores/wallet.js';
  import { BrowserProvider, formatEther } from 'ethers';

  // ─── Estado ───────────────────────────────────────────────────────────────
  let switching   = null;   // chainId que se está cambiando
  let switchError = '';
  let switchOk    = null;   // chainId que acaba de cambiar OK

  $: currentChainId = $walletState.chainId;

  // ─── Definición de redes ──────────────────────────────────────────────────
  //
  // UTXO: Bitcoin y sus forks no son compatibles con window.ethereum.
  // MetaMask NO soporta UTXO. Lo que hacemos es mostrar la información
  // de esas redes (explorador, faucet) con botón "Ver en explorador",
  // y para las EVM testnets/mainnets soportadas hacemos el switch real.
  //
  const EVM_NETWORKS = [
    {
      chainId:     1,
      name:        'Ethereum Mainnet',
      symbol:      'ETH',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/eth',
      explorer:    'https://etherscan.io',
      type:        'mainnet',
      addable:     false,
    },
    {
      chainId:     137,
      name:        'Polygon Mainnet',
      symbol:      'MATIC',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/polygon',
      explorer:    'https://polygonscan.com',
      type:        'mainnet',
      addable:     true,
    },
    {
      chainId:     11155111,
      name:        'Sepolia Testnet',
      symbol:      'ETH',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/eth_sepolia',
      explorer:    'https://sepolia.etherscan.io',
      type:        'testnet',
      addable:     true,
    },
    {
      chainId:     560048,
      name:        'Hoodi Testnet',
      symbol:      'ETH',
      decimals:    18,
      rpc:         'https://rpc.hoodi.ethpandaops.io',
      explorer:    'https://hoodi.etherscan.io',
      type:        'testnet',
      addable:     true,
    },
    {
      chainId:     80002,
      name:        'Polygon Amoy',
      symbol:      'MATIC',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/polygon_amoy',
      explorer:    'https://amoy.polygonscan.com',
      type:        'testnet',
      addable:     true,
    },
    {
      chainId:     97,
      name:        'BNB Smart Chain Testnet',
      symbol:      'BNB',
      decimals:    18,
      rpc:         'https://bsc-testnet.publicnode.com',
      explorer:    'https://testnet.bscscan.com',
      type:        'testnet',
      addable:     true,
    },
    {
      chainId:     57057,
      name:        'zkSYS Testnet',
      symbol:      'TSYS',
      decimals:    18,
      rpc:         'https://rpc-zk.tanenbaum.io/',
      explorer:    'https://explorer-zk.tanenbaum.io',
      faucet:      'https://faucet.syscoin.org',
      type:        'testnet',
      addable:     true,
    },
    {
      chainId:     56,
      name:        'BNB Smart Chain',
      symbol:      'BNB',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/bsc',
      explorer:    'https://bscscan.com',
      type:        'mainnet',
      addable:     true,
    },
    {
      chainId:     43114,
      name:        'Avalanche C-Chain',
      symbol:      'AVAX',
      decimals:    18,
      rpc:         'https://rpc.ankr.com/avalanche',
      explorer:    'https://snowtrace.io',
      type:        'mainnet',
      addable:     true,
    },
  ];

  const UTXO_NETWORKS = [
    {
      name:        'Bitcoin Mainnet',
      symbol:      'BTC',
      type:        'mainnet',
      explorer:    'https://mempool.space',
      faucet:      null,
      note:        'No compatible con MetaMask. Usa una wallet Bitcoin nativa (Pali, Ledger, etc.).',
      color:       '#f7931a',
    },
    {
      name:        'Bitcoin Testnet4',
      symbol:      'tBTC',
      type:        'testnet',
      explorer:    'https://mempool.space/testnet4',
      faucet:      'https://coinfaucet.eu/en/btc-testnet/',
      note:        'Red de pruebas de Bitcoin. No compatible con MetaMask.',
      color:       '#f7931a',
    },
    {
      name:        'Litecoin',
      symbol:      'LTC',
      type:        'mainnet',
      explorer:    'https://litecoinspace.org',
      faucet:      null,
      note:        'UTXO nativo. No compatible con MetaMask.',
      color:       '#a6a9aa',
    },
    {
      name:        'Dogecoin',
      symbol:      'DOGE',
      type:        'mainnet',
      explorer:    'https://dogechain.info',
      faucet:      null,
      note:        'UTXO nativo. No compatible con MetaMask.',
      color:       '#c2a633',
    },
    {
      name:        'Syscoin UTXO',
      symbol:      'SYS',
      type:        'mainnet',
      explorer:    'https://explorer.syscoin.org',
      faucet:      null,
      note:        'Syscoin tiene capa UTXO y capa EVM (NEVM). Esta es la capa UTXO.',
      color:       '#0082c8',
    },
    {
      name:        'Syscoin NEVM (EVM)',
      symbol:      'SYS',
      type:        'mainnet',
      explorer:    'https://explorer.syscoin.org',
      faucet:      null,
      note:        'Capa EVM de Syscoin — compatible con MetaMask.',
      color:       '#0082c8',
      chainId:     57,
      rpc:         'https://rpc.syscoin.org',
      addable:     true,
      isEVM:       true,
    },
  ];

  // ─── Cambio de red EVM ────────────────────────────────────────────────────
  async function switchToEVM(net) {
    const eip1193 = getEip1193();
    if (!eip1193) return;
    if (net.chainId === currentChainId) return;

    switching   = net.chainId;
    switchError = '';
    switchOk    = null;

    const hexChainId = '0x' + net.chainId.toString(16);

    try {
      // 1. Intentar switch directo
      await eip1193.request({
        method: 'wallet_switchEthereumChain',
        params: [{ chainId: hexChainId }],
      });
      afterSwitch(net);

    } catch (err) {
      // Error 4902 = red no existe en MetaMask → añadirla automáticamente
      if (err.code === 4902 || err?.data?.originalError?.code === 4902) {
        if (!net.addable) {
          switchError = 'Esta red no se puede añadir automáticamente.';
          switching = null;
          return;
        }
        try {
          await eip1193.request({
            method: 'wallet_addEthereumChain',
            params: [{
              chainId:            hexChainId,
              chainName:          net.name,
              nativeCurrency: {
                name:     net.name,
                symbol:   net.symbol,
                decimals: net.decimals,
              },
              rpcUrls:            [net.rpc],
              blockExplorerUrls:  [net.explorer],
            }],
          });
          afterSwitch(net);
        } catch (addErr) {
          switchError = addErr?.message ?? 'No se pudo añadir la red.';
          switching = null;
        }
      } else if (err.code === 4001) {
        switchError = 'Operación cancelada por el usuario.';
        switching = null;
      } else {
        switchError = err?.message ?? 'Error al cambiar de red.';
        switching = null;
      }
    }
  }

  async function afterSwitch(net) {
    // Actualizar el store con los nuevos datos de la red
    try {
      const provider = new BrowserProvider(getEip1193());
      const network  = await provider.getNetwork();
      const signer   = await provider.getSigner();
      const addr     = await signer.getAddress();
      const rawBal   = await provider.getBalance(addr);

      walletState.update((s) => ({
        ...s,
        chainId:  Number(network.chainId),
        balance:  formatEther(rawBal),
        provider,
        signer,
      }));

      switchOk  = net.chainId;
      switching = null;
      setTimeout(() => (switchOk = null), 3000);
    } catch (_) {
      switching = null;
    }
  }

  // ─── Helpers ──────────────────────────────────────────────────────────────
  const hexId = (id) => '0x' + id.toString(16);
</script>

<div class="redes-page">

  <div class="page-header">
    <h2 class="page-title">Redes</h2>
    <p class="page-sub">
      Cambia de red directamente desde aquí. Si la red no existe en tu wallet se añadirá automáticamente.
    </p>
  </div>

  <!-- Red activa -->
  <div class="current-net-banner">
    <span class="cur-dot"></span>
    <div>
      <span class="cur-label">RED ACTIVA</span>
      <span class="cur-name">
        {EVM_NETWORKS.find(n => n.chainId === currentChainId)?.name ??
         UTXO_NETWORKS.find(n => n.chainId === currentChainId)?.name ??
         `Chain ${currentChainId}`}
      </span>
      <span class="cur-id">Chain ID: {currentChainId} · {hexId(currentChainId ?? 0)}</span>
    </div>
  </div>

  <!-- ── Banner: 3 redes testnet mapeadas (actividad) ───────────────────────── -->
  <div class="testnet-banner">
    <div class="tb-header">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
        <path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0 1 12 2.944a11.955 11.955 0 0 1-8.618 3.04A12.02 12.02 0 0 0 3 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"
          stroke="#22c55e" stroke-width="2" stroke-linecap="round"/>
      </svg>
      <span class="tb-title">Redes testnet mapeadas</span>
      <span class="tb-count">3 redes activas</span>
    </div>
    <div class="tb-nets">
      {#each [
        { chainId: 11155111, name: 'Sepolia',           symbol: 'ETH', explorer: 'https://sepolia.etherscan.io',  faucet: 'https://sepoliafaucet.com' },
        { chainId: 560048,   name: 'Hoodi',             symbol: 'ETH', explorer: 'https://hoodi.etherscan.io',   faucet: 'https://hoodi.ethpandaops.io/faucet' },
        { chainId: 57057,    name: 'zkSYS Testnet',     symbol: 'TSYS', explorer: 'https://explorer-zk.tanenbaum.io', faucet: 'https://faucet.syscoin.org' },
      ] as tn}
        {@const isActive = tn.chainId === currentChainId}
        <div class="tb-net" class:tb-active={isActive}>
          <div class="tb-net-top">
            <span class="tb-sym">{tn.symbol}</span>
            {#if isActive}
              <span class="tb-active-dot"></span>
            {/if}
          </div>
          <span class="tb-name">{tn.name}</span>
          <span class="tb-chain mono">Chain {tn.chainId}</span>
          <div class="tb-links">
            <a href={tn.explorer} target="_blank" rel="noopener noreferrer" class="tb-link">Explorador ↗</a>
            <a href={tn.faucet}   target="_blank" rel="noopener noreferrer" class="tb-link faucet">Faucet ↗</a>
          </div>
        </div>
      {/each}
    </div>
  </div>

  <!-- Error global -->
  {#if switchError}
    <div class="error-bar">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
        <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
      </svg>
      {switchError}
      <button on:click={() => switchError = ''}>✕</button>
    </div>
  {/if}

  <!-- ── EVM Networks ─────────────────────────────────────────────────────── -->
  <section class="net-section">
    <div class="section-header">
      <div class="section-title-row">
        <div class="section-icon evm">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <path d="M12 2L2 7l10 5 10-5-10-5zM2 17l10 5 10-5M2 12l10 5 10-5" stroke="#22c55e" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
        </div>
        <div>
          <h3 class="section-title">EVM Networks</h3>
          <p class="section-sub">Compatibles con MetaMask · Cambio automático</p>
        </div>
      </div>
    </div>

    <div class="nets-grid">
      {#each EVM_NETWORKS as net}
        {@const isActive  = net.chainId === currentChainId}
        {@const isLoading = switching   === net.chainId}
        {@const isDone    = switchOk    === net.chainId}

        <div class="net-card evm-card" class:active={isActive}>
          <!-- Badge tipo -->
          <div class="card-top">
            <div class="net-symbol">{net.symbol}</div>
            <span class="type-badge" class:mainnet={net.type==='mainnet'}>
              {net.type === 'mainnet' ? 'Mainnet' : 'Testnet'}
            </span>
          </div>

          <div class="net-name">{net.name}</div>
          <div class="net-meta">
            <span class="meta-chip">Chain ID: {net.chainId}</span>
            <span class="meta-chip mono">{hexId(net.chainId)}</span>
          </div>

          <div class="card-actions">
            {#if isActive}
              <span class="active-tag">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="none">
                  <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
                Conectado
              </span>
            {:else}
              <button
                class="switch-btn"
                class:loading={isLoading}
                class:done={isDone}
                on:click={() => switchToEVM(net)}
                disabled={!!switching}
              >
                {#if isLoading}
                  <span class="spinner"></span> Cambiando…
                {:else if isDone}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
                  </svg>
                  ¡Listo!
                {:else}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M8 3H5a2 2 0 0 0-2 2v3m18 0V5a2 2 0 0 0-2-2h-3m0 18h3a2 2 0 0 0 2-2v-3M3 16v3a2 2 0 0 0 2 2h3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                  {net.addable ? 'Cambiar / Añadir' : 'Cambiar red'}
                {/if}
              </button>
            {/if}

            <a
              href={net.explorer}
              target="_blank" rel="noopener noreferrer"
              class="explorer-link">
              Explorador ↗
            </a>

            {#if net.faucet}
              <a href={net.faucet} target="_blank" rel="noopener noreferrer" class="faucet-link">
                Faucet ↗
              </a>
            {/if}
          </div>

          <!-- Info tooltip para addable -->
          {#if net.addable && !isActive}
            <p class="add-hint">
              <svg width="10" height="10" viewBox="0 0 24 24" fill="none">
                <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
                <path d="M12 8v4m0 4h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
              </svg>
              Si no existe en tu wallet se añadirá automáticamente
            </p>
          {/if}
        </div>
      {/each}
    </div>
  </section>

  <!-- ── UTXO Networks ────────────────────────────────────────────────────── -->
  <section class="net-section">
    <div class="section-header">
      <div class="section-title-row">
        <div class="section-icon utxo">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="3" stroke="#f7931a" stroke-width="2"/>
            <path d="M12 2v4M12 18v4M4.22 4.22l2.83 2.83M16.95 16.95l2.83 2.83M2 12h4M18 12h4M4.22 19.78l2.83-2.83M16.95 7.05l2.83-2.83" stroke="#f7931a" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </div>
        <div>
          <h3 class="section-title utxo-title">UTXO Networks</h3>
          <p class="section-sub">Bitcoin y derivados · No compatibles con MetaMask/EVM</p>
        </div>
      </div>
    </div>

    <div class="nets-grid">
      {#each UTXO_NETWORKS as net}
        {@const isEVM    = !!net.isEVM}
        {@const isActive = isEVM && net.chainId === currentChainId}

        <div class="net-card utxo-card" class:active={isActive} style="--utxo-color:{net.color}">
          <div class="card-top">
            <div class="net-symbol utxo-sym" style="color:{net.color}">{net.symbol}</div>
            <span class="type-badge" class:mainnet={net.type==='mainnet'}>
              {net.type === 'mainnet' ? 'Mainnet' : 'Testnet'}
            </span>
          </div>

          <div class="net-name">{net.name}</div>

          {#if net.chainId}
            <div class="net-meta">
              <span class="meta-chip">Chain ID: {net.chainId}</span>
              <span class="meta-chip evm-tag">EVM compatible</span>
            </div>
          {:else}
            <div class="net-meta">
              <span class="meta-chip utxo-tag">UTXO nativo</span>
            </div>
          {/if}

          <p class="utxo-note">{net.note}</p>

          <div class="card-actions">
            {#if isEVM && net.chainId}
              {#if isActive}
                <span class="active-tag">
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="none">
                    <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
                  </svg>
                  Conectado
                </span>
              {:else}
                <button
                  class="switch-btn"
                  on:click={() => switchToEVM(net)}
                  disabled={!!switching}
                >
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M8 3H5a2 2 0 0 0-2 2v3m18 0V5a2 2 0 0 0-2-2h-3m0 18h3a2 2 0 0 0 2-2v-3M3 16v3a2 2 0 0 0 2 2h3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                  Cambiar / Añadir
                </button>
              {/if}
            {:else}
              <span class="utxo-badge">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="none">
                  <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
                  <path d="M12 8v4m0 4h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                </svg>
                Requiere wallet UTXO
              </span>
            {/if}

            <a href={net.explorer} target="_blank" rel="noopener noreferrer" class="explorer-link">
              Explorador ↗
            </a>

            {#if net.faucet}
              <a href={net.faucet} target="_blank" rel="noopener noreferrer" class="faucet-link">
                Faucet ↗
              </a>
            {/if}
          </div>
        </div>
      {/each}
    </div>
  </section>

  <!-- ── Nota informativa ─────────────────────────────────────────────────── -->
  <div class="info-note">
    <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
      <circle cx="12" cy="12" r="10" stroke="#22c55e" stroke-width="2"/>
      <path d="M12 8v4m0 4h.01" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/>
    </svg>
    <div>
      <p class="info-title">¿Por qué las redes UTXO no se pueden cambiar desde MetaMask?</p>
      <p class="info-text">
        MetaMask implementa el estándar <strong>EIP-1193</strong> que solo soporta redes EVM
        (Ethereum Virtual Machine). Bitcoin, Litecoin, Dogecoin y otros usan el modelo UTXO
        (Unspent Transaction Output), una arquitectura diferente que requiere wallets
        especializadas como <strong>Pali Wallet, Ledger, Trezor</strong> o wallets nativas de
        cada red. Las redes UTXO no tienen <code>chainId</code> en el sentido EVM, por lo que
        no se pueden añadir a MetaMask con <code>wallet_addEthereumChain</code>.
      </p>
    </div>
  </div>

</div>

<style>
  .redes-page { display: flex; flex-direction: column; gap: 24px; }
  .page-title  { font-size: 24px; font-weight: 800; letter-spacing: -.02em; color: var(--text-primary); }
  .page-sub    { font-size: 13px; color: var(--text-secondary); margin-top: 4px; }

  /* Red activa banner */
  .current-net-banner {
    display: flex; align-items: center; gap: 14px;
    background: rgba(34,197,94,.06); border: 1px solid rgba(34,197,94,.25);
    border-radius: var(--radius-xl); padding: 14px 20px;
  }
  .cur-dot { width: 11px; height: 11px; border-radius: 50%; background: var(--green); flex-shrink: 0; animation: pulse-green 2s infinite; }
  .cur-label { display: block; font-size: 10px; letter-spacing: .08em; color: var(--text-muted); text-transform: uppercase; margin-bottom: 2px; }
  .cur-name  { display: block; font-size: 16px; font-weight: 700; color: var(--text-primary); }
  .cur-id    { display: block; font-size: 11px; color: var(--text-muted); margin-top: 2px; font-family: 'Courier New', monospace; }

  /* Error bar */
  .error-bar {
    display: flex; align-items: center; gap: 8px;
    background: rgba(239,68,68,.08); border: 1px solid rgba(239,68,68,.3);
    border-radius: var(--radius-md); padding: 10px 14px;
    font-size: 13px; color: #f87171;
  }
  .error-bar button { margin-left: auto; background: none; border: none; color: #f87171; cursor: pointer; font-size: 14px; }

  /* Section */
  .net-section { display: flex; flex-direction: column; gap: 16px; }
  .section-header { }
  .section-title-row { display: flex; align-items: center; gap: 12px; }
  .section-icon {
    width: 36px; height: 36px; border-radius: var(--radius-md);
    display: flex; align-items: center; justify-content: center; flex-shrink: 0;
  }
  .section-icon.evm  { background: rgba(34,197,94,.1);  border: 1px solid rgba(34,197,94,.25); }
  .section-icon.utxo { background: rgba(247,147,26,.1); border: 1px solid rgba(247,147,26,.25); }
  .section-title      { font-size: 17px; font-weight: 700; color: var(--text-primary); }
  .section-title.utxo-title { color: #f7931a; }
  .section-sub        { font-size: 12px; color: var(--text-muted); margin-top: 2px; }

  /* Grid */
  .nets-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(240px, 1fr));
    gap: 12px;
  }

  /* Card base */
  .net-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 18px;
    display: flex; flex-direction: column; gap: 10px;
    transition: border-color .2s, background .2s;
  }

  .evm-card:hover  { border-color: rgba(34,197,94,.3); }
  .utxo-card:hover { border-color: color-mix(in srgb, var(--utxo-color, #f7931a) 40%, transparent); }

  .evm-card.active  { border-color: rgba(34,197,94,.5); background: rgba(34,197,94,.04); }
  .utxo-card.active { border-color: rgba(34,197,94,.5); background: rgba(34,197,94,.04); }

  /* Card content */
  .card-top { display: flex; align-items: center; justify-content: space-between; }

  .net-symbol {
    font-size: 13px; font-weight: 800; letter-spacing: -.01em;
    color: var(--green);
  }
  .utxo-sym { /* color viene de style="" */ }

  .type-badge {
    font-size: 10px; font-weight: 600; padding: 2px 8px; border-radius: 999px;
    background: rgba(239,68,68,.1); color: #f87171; border: 1px solid rgba(239,68,68,.3);
  }
  .type-badge.mainnet { background: rgba(34,197,94,.1); color: var(--green); border-color: rgba(34,197,94,.3); }

  .net-name { font-size: 14px; font-weight: 600; color: var(--text-primary); line-height: 1.3; }

  .net-meta { display: flex; gap: 6px; flex-wrap: wrap; }
  .meta-chip {
    font-size: 10px; color: var(--text-muted);
    background: var(--bg-elevated); border: 1px solid var(--border);
    padding: 2px 8px; border-radius: 999px;
  }
  .meta-chip.mono { font-family: 'Courier New', monospace; }
  .evm-tag  { color: var(--green);  border-color: rgba(34,197,94,.3);  background: rgba(34,197,94,.08); }
  .utxo-tag { color: #f7931a; border-color: rgba(247,147,26,.3); background: rgba(247,147,26,.08); }

  .utxo-note { font-size: 11px; color: var(--text-muted); line-height: 1.5; }

  /* Actions */
  .card-actions { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; margin-top: 2px; }

  .switch-btn {
    display: inline-flex; align-items: center; gap: 5px;
    background: var(--green); color: #000;
    font-size: 11px; font-weight: 700;
    padding: 5px 12px; border-radius: var(--radius-sm); border: none;
    transition: background .2s, opacity .2s; cursor: pointer;
  }
  .switch-btn:hover:not(:disabled) { background: var(--green-light); }
  .switch-btn:disabled { opacity: .4; cursor: not-allowed; }
  .switch-btn.loading  { background: #fbbf24; color: #000; }
  .switch-btn.done     { background: var(--green); }

  .active-tag {
    display: inline-flex; align-items: center; gap: 5px;
    font-size: 11px; font-weight: 600; color: var(--green);
    background: rgba(34,197,94,.1); border: 1px solid rgba(34,197,94,.3);
    padding: 4px 10px; border-radius: 999px;
  }

  .utxo-badge {
    display: inline-flex; align-items: center; gap: 5px;
    font-size: 10px; color: var(--text-muted);
    background: var(--bg-elevated); border: 1px solid var(--border);
    padding: 3px 8px; border-radius: 999px;
  }

  .explorer-link, .faucet-link {
    font-size: 11px; color: var(--text-muted);
    transition: color .2s;
  }
  .explorer-link:hover { color: var(--green); }
  .faucet-link:hover   { color: #fbbf24; }

  .add-hint {
    display: flex; align-items: center; gap: 5px;
    font-size: 10px; color: var(--text-muted); line-height: 1.4;
  }

  /* Spinner */
  .spinner {
    display: inline-block; width: 11px; height: 11px;
    border: 2px solid rgba(0,0,0,.2); border-top-color: #000;
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  @keyframes spin { to { transform: rotate(360deg); } }

  /* Info note */
  .info-note {
    display: flex; gap: 14px;
    background: rgba(34,197,94,.04); border: 1px solid rgba(34,197,94,.15);
    border-radius: var(--radius-xl); padding: 20px 22px;
  }
  .info-note svg { flex-shrink: 0; margin-top: 2px; }
  .info-title { font-size: 13px; font-weight: 600; color: var(--text-primary); margin-bottom: 6px; }
  .info-text  { font-size: 12px; color: var(--text-secondary); line-height: 1.7; }
  .info-text strong { color: var(--text-primary); }
  .info-text code   { font-family: 'Courier New', monospace; font-size: 11px; color: var(--green); }

  @media (max-width: 640px) { .nets-grid { grid-template-columns: 1fr; } }

  /* ── Banner 3 redes testnet ─────────────────────────────────────────────── */
  .testnet-banner {
    background: rgba(34,197,94,.04);
    border: 1px solid rgba(34,197,94,.2);
    border-radius: var(--radius-xl);
    padding: 16px 20px;
    display: flex;
    flex-direction: column;
    gap: 14px;
  }

  .tb-header {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .tb-title {
    font-size: 13px;
    font-weight: 700;
    color: var(--text-primary);
    flex: 1;
  }

  .tb-count {
    font-size: 10px;
    font-weight: 700;
    letter-spacing: .07em;
    text-transform: uppercase;
    color: var(--green);
    background: rgba(34,197,94,.1);
    border: 1px solid rgba(34,197,94,.25);
    padding: 2px 10px;
    border-radius: 999px;
  }

  .tb-nets {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 10px;
  }

  .tb-net {
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-lg);
    padding: 12px 14px;
    display: flex;
    flex-direction: column;
    gap: 4px;
    transition: border-color .2s;
  }

  .tb-net:hover      { border-color: rgba(34,197,94,.3); }
  .tb-net.tb-active  { border-color: rgba(34,197,94,.5); background: rgba(34,197,94,.05); }

  .tb-net-top { display: flex; align-items: center; justify-content: space-between; }

  .tb-sym {
    font-size: 12px;
    font-weight: 800;
    color: var(--green);
  }

  .tb-active-dot {
    width: 7px; height: 7px;
    border-radius: 50%;
    background: var(--green);
    animation: pulse-green 2s infinite;
  }

  .tb-name  { font-size: 12px; font-weight: 600; color: var(--text-primary); }
  .tb-chain { font-size: 10px; color: var(--text-muted); }

  .tb-links { display: flex; gap: 10px; margin-top: 4px; }

  .tb-link {
    font-size: 10px;
    color: var(--text-muted);
    transition: color .2s;
  }
  .tb-link:hover        { color: var(--green); }
  .tb-link.faucet:hover { color: #fbbf24; }

  @media (max-width: 640px) { .tb-nets { grid-template-columns: 1fr; } }
</style>
