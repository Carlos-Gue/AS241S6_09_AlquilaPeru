<script>
  import { JsonRpcProvider, formatEther, isAddress } from 'ethers';

  // ─── Helper: intenta varios RPCs hasta que uno responda ───────────────────
  async function getBalanceWithFallback(rpcs, address, timeoutMs = 10000) {
    for (const rpc of rpcs) {
      try {
        const provider = new JsonRpcProvider(rpc, undefined, { staticNetwork: true });
        const raw = await Promise.race([
          provider.getBalance(address),
          new Promise((_, r) => setTimeout(() => r(new Error('timeout')), timeoutMs)),
        ]);
        return formatEther(raw);
      } catch (_) { /* probar siguiente */ }
    }
    throw new Error('Todos los RPCs fallaron o tardaron demasiado');
  }

  // ─── Redes con múltiples RPCs de respaldo ─────────────────────────────────
  const REDES = [
    {
      id: 1, name: 'Ethereum Mainnet', symbol: 'ETH',
      rpcs: ['https://rpc.ankr.com/eth', 'https://ethereum.publicnode.com', 'https://1rpc.io/eth'],
      explorer: 'https://etherscan.io/address/',
    },
    {
      id: 137, name: 'Polygon Mainnet', symbol: 'MATIC',
      rpcs: ['https://rpc.ankr.com/polygon', 'https://polygon.drpc.org', 'https://polygon.api.onfinality.io/public'],
      explorer: 'https://polygonscan.com/address/',
    },
    {
      id: 11155111, name: 'Sepolia Testnet', symbol: 'ETH',
      rpcs: ['https://rpc.ankr.com/eth_sepolia', 'https://ethereum-sepolia.publicnode.com', 'https://1rpc.io/sepolia'],
      explorer: 'https://sepolia.etherscan.io/address/',
    },
    {
      id: 560048, name: 'Hoodi Testnet', symbol: 'ETH',
      rpcs: ['https://rpc.hoodi.ethpandaops.io', 'https://ethereum-hoodi-rpc.publicnode.com'],
      explorer: 'https://hoodi.etherscan.io/address/',
    },
    {
      id: 56, name: 'BNB Smart Chain', symbol: 'BNB',
      rpcs: ['https://rpc.ankr.com/bsc', 'https://bsc.publicnode.com', 'https://1rpc.io/bnb'],
      explorer: 'https://bscscan.com/address/',
    },
    {
      id: 43114, name: 'Avalanche C-Chain', symbol: 'AVAX',
      rpcs: ['https://rpc.ankr.com/avalanche', 'https://avalanche.publicnode.com', 'https://1rpc.io/avax/c'],
      explorer: 'https://snowtrace.io/address/',
    },
    {
      id: 80002, name: 'Polygon Amoy', symbol: 'MATIC',
      rpcs: ['https://rpc.ankr.com/polygon_amoy', 'https://polygon-amoy.drpc.org'],
      explorer: 'https://amoy.polygonscan.com/address/',
    },
    {
      id: 97, name: 'BSC Testnet', symbol: 'BNB',
      rpcs: ['https://bsc-testnet.publicnode.com', 'https://rpc.ankr.com/bsc_testnet_chapel'],
      explorer: 'https://testnet.bscscan.com/address/',
    },
  ];

  // ─── Estado ────────────────────────────────────────────────────────────────
  let inputAddress = '';
  let mode         = 'single'; // 'single' | 'multi'
  let selectedNet  = REDES[0];

  // Consulta simple
  let singleResult = null;  // { balance, symbol, network, explorer }
  let singleStatus = 'idle'; // idle | loading | done | error
  let singleError  = '';

  // Consulta masiva
  let multiResults = [];    // [{ ...red, balance, status }]
  let multiStatus  = 'idle';

  // ─── Validación ───────────────────────────────────────────────────────────
  $: addrValid = inputAddress.length === 0 || isAddress(inputAddress);
  $: canQuery  = isAddress(inputAddress);

  // ─── Consulta en 1 red ────────────────────────────────────────────────────
  async function querySingle() {
    if (!canQuery) return;
    singleStatus = 'loading';
    singleError  = '';
    singleResult = null;
    try {
      const balance = await getBalanceWithFallback(selectedNet.rpcs, inputAddress);
      singleResult = {
        balance,
        symbol:   selectedNet.symbol,
        network:  selectedNet.name,
        chainId:  selectedNet.id,
        explorer: selectedNet.explorer + inputAddress,
      };
      singleStatus = 'done';
    } catch (e) {
      singleError  = e?.message ?? 'Error de conexión con la red';
      singleStatus = 'error';
    }
  }

  // ─── Consulta masiva ──────────────────────────────────────────────────────
  async function queryMulti() {
    if (!canQuery) return;
    multiStatus  = 'loading';
    multiResults = REDES.map(r => ({ ...r, balance: null, status: 'loading' }));

    // Disparar todas en paralelo, actualizar cada una cuando llega
    REDES.forEach(async (red, i) => {
      try {
        const balance = await getBalanceWithFallback(red.rpcs, inputAddress, 12000);
        multiResults[i] = { ...red, balance, status: 'done' };
        multiResults = [...multiResults];
      } catch (_) {
        multiResults[i] = { ...red, balance: null, status: 'error' };
        multiResults = [...multiResults];
      }
    });

    multiStatus = 'done';
  }

  function clear() {
    inputAddress = ''; singleResult = null; singleStatus = 'idle';
    multiResults = []; multiStatus = 'idle'; singleError = '';
  }
</script>

<section id="consulta-saldo" class="section consulta-section">
  <div class="container">

    <div class="consulta-header">
      <span class="section-label">Consulta de Saldo</span>
      <h2 class="section-title">Consultar saldo por dirección</h2>
      <p class="section-subtitle">
        Ingresa cualquier dirección Ethereum/EVM. No necesitas iniciar sesión.
      </p>
    </div>

    <!-- Input + modo -->
    <div class="query-box">
      <div class="input-row">
        <div class="field-wrap" class:err={!addrValid && inputAddress.length > 0}>
          <svg class="input-icon" width="16" height="16" viewBox="0 0 24 24" fill="none">
            <rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.8"/>
            <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/>
            <path d="M2 10h20" stroke="#22c55e" stroke-width="1.8"/>
          </svg>
          <input
            bind:value={inputAddress}
            placeholder="0x… dirección EVM"
            spellcheck="false"
            autocomplete="off"
            class="addr-input mono"
          />
          {#if inputAddress}
            <button class="clear-btn" on:click={clear} title="Limpiar">✕</button>
          {/if}
        </div>
        {#if !addrValid && inputAddress.length > 0}
          <span class="field-err">Dirección inválida</span>
        {/if}
      </div>

      <!-- Tabs de modo -->
      <div class="mode-tabs">
        <button class="tab" class:active={mode==='single'} on:click={() => mode='single'}>
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
            <path d="M12 8v4m0 4h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
          </svg>
          Consulta por red
        </button>
        <button class="tab" class:active={mode==='multi'} on:click={() => mode='multi'}>
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
            <rect x="3" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
            <rect x="14" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
            <rect x="3" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
            <rect x="14" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
          </svg>
          Consulta masiva ({REDES.length} redes)
        </button>
      </div>

      <!-- ── Modo single ── -->
      {#if mode === 'single'}
        <div class="single-controls">
          <select bind:value={selectedNet} class="net-select">
            {#each REDES as r}
              <option value={r}>{r.name} ({r.symbol})</option>
            {/each}
          </select>
          <button class="btn-query" on:click={querySingle} disabled={!canQuery || singleStatus==='loading'}>
            {#if singleStatus === 'loading'}
              <span class="spinner"></span> Consultando…
            {:else}
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
                <circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="2"/>
                <path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
              </svg>
              Consultar saldo
            {/if}
          </button>
        </div>

        {#if singleStatus === 'done' && singleResult}
          <div class="result-card">
            <div class="result-header">
              <span class="result-net">{singleResult.network}</span>
              <span class="result-ok-badge">Consultado</span>
            </div>
            <div class="result-addr-row">
              <span class="r-lbl">Dirección</span>
              <span class="mono r-val small">{inputAddress}</span>
            </div>
            <div class="result-balance">
              <span class="bal-num">{Number(singleResult.balance).toFixed(8)}</span>
              <span class="bal-sym">{singleResult.symbol}</span>
            </div>
            <a href={singleResult.explorer} target="_blank" rel="noopener noreferrer" class="exp-link">
              Ver en explorador →
            </a>
          </div>
        {/if}

        {#if singleStatus === 'error'}
          <div class="error-bar">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/><path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/></svg>
            {singleError}
          </div>
        {/if}
      {/if}

      <!-- ── Modo multi ── -->
      {#if mode === 'multi'}
        <button class="btn-query wide" on:click={queryMulti} disabled={!canQuery || multiStatus==='loading'}>
          {#if multiStatus === 'loading'}
            <span class="spinner"></span> Consultando {REDES.length} redes en paralelo…
          {:else}
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
              <circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="2"/>
              <path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
            </svg>
            Consultar en todas las redes ({REDES.length})
          {/if}
        </button>

        {#if multiResults.length > 0}
          <div class="multi-addr-label">
            <span class="r-lbl">Dirección consultada:</span>
            <span class="mono small">{inputAddress}</span>
          </div>
          <div class="multi-grid">
            {#each multiResults as r}
              <div class="multi-card" class:loading={r.status==='loading'}>
                <div class="mc-top">
                  <span class="mc-sym">{r.symbol}</span>
                  {#if r.status === 'loading'}
                    <span class="mini-spinner"></span>
                  {:else if r.status === 'done'}
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  {:else}
                    <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/><path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/></svg>
                  {/if}
                </div>
                <div class="mc-name">{r.name}</div>
                {#if r.status === 'loading'}
                  <div class="mc-bal loading-text">consultando…</div>
                {:else if r.status === 'done'}
                  <div class="mc-bal">{Number(r.balance).toFixed(6)}</div>
                {:else}
                  <div class="mc-bal error-text">error / timeout</div>
                {/if}
                <a href="{r.explorer}{inputAddress}" target="_blank" rel="noopener noreferrer" class="mc-link">Ver ↗</a>
              </div>
            {/each}
          </div>
        {/if}
      {/if}
    </div>

  </div>
</section>

<style>
  .consulta-section {
    background: var(--bg-secondary);
    border-top: 1px solid var(--border);
  }

  .consulta-header { margin-bottom: 32px; }

  /* Query box */
  .query-box {
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-xl);
    padding: 28px;
    display: flex; flex-direction: column; gap: 18px;
    max-width: 780px;
  }

  /* Input */
  .input-row { display: flex; flex-direction: column; gap: 6px; }
  .field-wrap {
    display: flex; align-items: center; gap: 10px;
    background: var(--bg-elevated); border: 1px solid var(--border-light);
    border-radius: var(--radius-md); padding: 10px 14px;
    transition: border-color .2s;
  }
  .field-wrap:focus-within { border-color: var(--green); }
  .field-wrap.err { border-color: #ef4444; }
  .input-icon { flex-shrink: 0; }
  .addr-input {
    flex: 1; background: none; border: none; outline: none;
    color: var(--text-primary); font-size: 13px; font-family: 'Courier New', monospace;
  }
  .addr-input::placeholder { color: var(--text-muted); font-family: var(--font); }
  .clear-btn {
    background: none; border: none; color: var(--text-muted);
    font-size: 13px; cursor: pointer; padding: 2px 4px;
    transition: color .2s;
  }
  .clear-btn:hover { color: var(--text-primary); }
  .field-err { font-size: 11px; color: #ef4444; }

  /* Tabs */
  .mode-tabs { display: flex; gap: 6px; }
  .tab {
    display: inline-flex; align-items: center; gap: 6px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-muted); font-size: 12px; font-weight: 500;
    padding: 7px 14px; border-radius: var(--radius-md);
    transition: all .2s; cursor: pointer;
  }
  .tab:hover  { color: var(--text-primary); border-color: var(--border-light); }
  .tab.active { background: rgba(34,197,94,.1); border-color: rgba(34,197,94,.35); color: var(--green); }

  /* Single controls */
  .single-controls { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
  .net-select {
    flex: 1; min-width: 200px;
    background: var(--bg-elevated); border: 1px solid var(--border-light);
    color: var(--text-primary); font-size: 13px;
    padding: 9px 12px; border-radius: var(--radius-md); outline: none;
    transition: border-color .2s;
  }
  .net-select:focus { border-color: var(--green); }

  /* Buttons */
  .btn-query {
    display: inline-flex; align-items: center; gap: 7px;
    background: var(--green); color: #000;
    font-size: 13px; font-weight: 700;
    padding: 10px 20px; border-radius: var(--radius-md); border: none;
    transition: background .2s, opacity .2s; cursor: pointer; white-space: nowrap;
  }
  .btn-query:hover:not(:disabled) { background: var(--green-light); }
  .btn-query:disabled { opacity: .4; cursor: not-allowed; }
  .btn-query.wide { width: 100%; justify-content: center; }

  /* Result single */
  .result-card {
    background: rgba(34,197,94,.06); border: 1px solid rgba(34,197,94,.25);
    border-radius: var(--radius-lg); padding: 20px;
    display: flex; flex-direction: column; gap: 10px;
    animation: fadeUp .2s ease;
  }
  .result-header { display: flex; justify-content: space-between; align-items: center; }
  .result-net    { font-size: 12px; font-weight: 600; color: var(--text-secondary); }
  .result-ok-badge {
    font-size: 10px; font-weight: 600; color: var(--green);
    background: rgba(34,197,94,.12); border: 1px solid rgba(34,197,94,.3);
    padding: 2px 8px; border-radius: 999px;
  }
  .result-addr-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
  .r-lbl  { font-size: 11px; color: var(--text-muted); flex-shrink: 0; }
  .r-val  { font-size: 12px; color: var(--text-secondary); word-break: break-all; }
  .result-balance { display: flex; align-items: baseline; gap: 8px; }
  .bal-num { font-size: 32px; font-weight: 900; letter-spacing: -.03em; color: var(--text-primary); }
  .bal-sym { font-size: 16px; font-weight: 600; color: var(--green); }
  .exp-link {
    font-size: 12px; color: var(--green); display: inline-flex; align-items: center; gap: 4px;
  }
  .exp-link:hover { opacity: .75; }

  /* Error bar */
  .error-bar {
    display: flex; align-items: center; gap: 8px;
    background: rgba(239,68,68,.07); border: 1px solid rgba(239,68,68,.3);
    border-radius: var(--radius-md); padding: 10px 14px;
    font-size: 12px; color: #f87171;
  }

  /* Multi */
  .multi-addr-label {
    display: flex; align-items: center; gap: 8px;
    font-size: 11px; flex-wrap: wrap;
  }
  .multi-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(160px, 1fr));
    gap: 10px;
  }
  .multi-card {
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 14px;
    display: flex; flex-direction: column; gap: 6px;
    transition: border-color .2s;
  }
  .multi-card:not(.loading):hover { border-color: rgba(34,197,94,.3); }
  .mc-top { display: flex; justify-content: space-between; align-items: center; }
  .mc-sym  { font-size: 12px; font-weight: 700; color: var(--green); }
  .mc-name { font-size: 11px; color: var(--text-secondary); line-height: 1.3; }
  .mc-bal  { font-size: 18px; font-weight: 800; letter-spacing: -.02em; color: var(--text-primary); }
  .mc-bal.loading-text { font-size: 11px; color: var(--text-muted); font-weight: 400; }
  .mc-bal.error-text   { font-size: 11px; color: #f87171;         font-weight: 400; }
  .mc-link { font-size: 10px; color: var(--text-muted); transition: color .2s; }
  .mc-link:hover { color: var(--green); }

  /* Spinners */
  .spinner {
    display: inline-block; width: 14px; height: 14px;
    border: 2px solid rgba(0,0,0,.2); border-top-color: #000;
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  .mini-spinner {
    display: inline-block; width: 11px; height: 11px;
    border: 2px solid rgba(34,197,94,.2); border-top-color: var(--green);
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  @keyframes spin { to { transform: rotate(360deg); } }
  .mono  { font-family: 'Courier New', monospace; }
  .small { font-size: 11px; }

  @media (max-width: 640px) {
    .query-box { padding: 18px; }
    .single-controls { flex-direction: column; }
    .net-select { min-width: unset; width: 100%; }
    .btn-query  { width: 100%; justify-content: center; }
    .mode-tabs  { flex-direction: column; }
  }
</style>
