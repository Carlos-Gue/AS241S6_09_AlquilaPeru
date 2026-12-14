<script>
  import { JsonRpcProvider, formatEther, isAddress } from 'ethers';
  import { walletState } from '../stores/wallet.js';

  // ─── Helper: intenta varios RPCs hasta que uno responda ───────────────────
  // Usa staticNetwork para evitar el bucle de detección de red de ethers v6
  async function getBalanceWithFallback(rpcs, address, timeoutMs = 10000, chainId = null) {
    for (const rpc of rpcs) {
      try {
        const opts = chainId
          ? { staticNetwork: { chainId } }
          : { staticNetwork: true };     // staticNetwork:true desactiva la autodetección
        const provider = new JsonRpcProvider(rpc, undefined, opts);
        const raw = await Promise.race([
          provider.getBalance(address),
          new Promise((_, r) => setTimeout(() => r(new Error('timeout')), timeoutMs)),
        ]);
        return formatEther(raw);
      } catch (_) { /* probar siguiente */ }
    }
    throw new Error('Todos los RPCs fallaron o tardaron demasiado');
  }

  // ─── Redes con múltiples RPCs de respaldo (las 3 redes de trabajo + extras) ─
  const REDES = [
    {
      id: 11155111, name: 'Sepolia Testnet', symbol: 'ETH',
      rpcs: ['https://ethereum-sepolia-rpc.publicnode.com/', 'https://rpc.ankr.com/eth_sepolia', 'https://ethereum-sepolia.publicnode.com'],
      explorer: 'https://sepolia.etherscan.io/address/',
    },
    {
      id: 560048, name: 'Hoodi Testnet', symbol: 'ETH',
      rpcs: ['https://0xrpc.io/hoodi', 'https://rpc.hoodi.ethpandaops.io', 'https://ethereum-hoodi-rpc.publicnode.com'],
      explorer: 'https://hoodi.etherscan.io/address/',
    },
    {
      id: 57057, name: 'zkSYS Testnet', symbol: 'TSYS',
      rpcs: ['https://rpc-zk.tanenbaum.io/'],
      explorer: 'https://explorer-zk.tanenbaum.io/address/',
    },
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
      id: 56, name: 'BNB Smart Chain', symbol: 'BNB',
      rpcs: ['https://rpc.ankr.com/bsc', 'https://bsc.publicnode.com', 'https://1rpc.io/bnb'],
      explorer: 'https://bscscan.com/address/',
    },
    {
      id: 43114, name: 'Avalanche C-Chain', symbol: 'AVAX',
      rpcs: ['https://rpc.ankr.com/avalanche', 'https://avalanche.publicnode.com', 'https://1rpc.io/avax/c'],
      explorer: 'https://snowtrace.io/address/',
    },
  ];

  // ─── Estado ───────────────────────────────────────────────────────────────
  let inputAddress = '';
  let selectedNet  = REDES[0];
  let mode         = 'single'; // 'single' | 'multi'

  // Single
  let singleResult = null;
  let singleStatus = 'idle'; // idle | loading | done | error
  let singleError  = '';

  // Multi
  let multiResults = [];
  let multiStatus  = 'idle';

  // ─── Autorellenar con la wallet conectada ─────────────────────────────────
  $: connectedAddr = $walletState.address;
  $: if (connectedAddr && !inputAddress) inputAddress = connectedAddr;

  // ─── Validación ───────────────────────────────────────────────────────────
  $: addrValid = inputAddress.length === 0 || isAddress(inputAddress);
  $: canQuery  = isAddress(inputAddress);

  function useMyWallet() { inputAddress = connectedAddr ?? ''; }

  // ─── Consulta en 1 red ────────────────────────────────────────────────────
  async function querySingle() {
    if (!canQuery) return;
    singleStatus = 'loading'; singleError = ''; singleResult = null;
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
      singleError  = e?.message ?? 'Error de conexión';
      singleStatus = 'error';
    }
  }

  // ─── Consulta masiva ──────────────────────────────────────────────────────
  async function queryMulti() {
    if (!canQuery) return;
    multiStatus  = 'loading';
    multiResults = REDES.map(r => ({ ...r, balance: null, status: 'loading' }));

    REDES.forEach(async (red, i) => {
      try {
        const balance = await getBalanceWithFallback(red.rpcs, inputAddress, 15000);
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

  // Total masivo (solo redes con resultado)
  $: multiTotal = multiResults
    .filter(r => r.status === 'done' && Number(r.balance) > 0)
    .length;
</script>

<div class="saldo-page">

  <div class="page-header">
    <h2 class="page-title">Consulta de Saldo</h2>
    <p class="page-sub">Consulta el saldo nativo de cualquier dirección EVM en una o varias redes simultáneamente.</p>
  </div>

  <!-- ── Input principal ───────────────────────────────────────────────── -->
  <div class="input-card">
    <div class="input-card-header">
      <span class="input-label">DIRECCIÓN A CONSULTAR</span>
      {#if connectedAddr}
        <button class="use-mine-btn" on:click={useMyWallet}>
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
            <rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="2"/>
            <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/>
            <path d="M2 10h20" stroke="currentColor" stroke-width="2"/>
          </svg>
          Usar mi wallet
        </button>
      {/if}
    </div>

    <div class="field-wrap" class:err={!addrValid && inputAddress.length > 0}>
      <svg class="fi" width="15" height="15" viewBox="0 0 24 24" fill="none">
        <rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.8"/>
        <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/>
        <path d="M2 10h20" stroke="#22c55e" stroke-width="1.8"/>
      </svg>
      <input
        bind:value={inputAddress}
        placeholder="0x… cualquier dirección EVM"
        spellcheck="false"
        autocomplete="off"
        class="addr-input mono"
      />
      {#if inputAddress}
        <button class="clear-btn" on:click={clear}>✕</button>
      {/if}
    </div>
    {#if !addrValid && inputAddress.length > 0}
      <span class="field-err">Dirección inválida — debe comenzar con 0x y tener 42 caracteres</span>
    {/if}

    <!-- Indicador wallet propia -->
    {#if connectedAddr && inputAddress.toLowerCase() === connectedAddr.toLowerCase()}
      <div class="own-wallet-hint">
        <span class="dot-green"></span>
        Consultando tu propia wallet conectada
      </div>
    {/if}
  </div>

  <!-- ── Tabs modo ─────────────────────────────────────────────────────── -->
  <div class="mode-tabs">
    <button class="tab" class:active={mode==='single'} on:click={() => mode='single'}>
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
        <path d="M12 8v4m0 4h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
      </svg>
      Consulta por red (1 red)
    </button>
    <button class="tab" class:active={mode==='multi'} on:click={() => mode='multi'}>
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
        <rect x="3" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
        <rect x="14" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
        <rect x="3" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
        <rect x="14" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="2"/>
      </svg>
      Consulta masiva ({REDES.length} redes)
    </button>
  </div>

  <!-- ══════════════════════════════════════════════════════════════════════ -->
  <!--  MODO SINGLE                                                           -->
  <!-- ══════════════════════════════════════════════════════════════════════ -->
  {#if mode === 'single'}
    <div class="panel-card">
      <div class="panel-card-title">Selecciona la red</div>
      <div class="single-row">
        <select bind:value={selectedNet} class="net-select">
          {#each REDES as r}
            <option value={r}>{r.name} — {r.symbol}</option>
          {/each}
        </select>
        <button class="btn-query" on:click={querySingle}
                disabled={!canQuery || singleStatus==='loading'}>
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

      <!-- Resultado single -->
      {#if singleStatus === 'done' && singleResult}
        <div class="result-box">
          <div class="rb-header">
            <div class="rb-net">{singleResult.network}</div>
            <span class="ok-pill">
              <svg width="10" height="10" viewBox="0 0 24 24" fill="none">
                <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
              OK
            </span>
          </div>
          <div class="rb-addr-row">
            <span class="lbl">Dirección</span>
            <span class="mono rb-addr">{inputAddress}</span>
          </div>
          <div class="rb-balance-row">
            <span class="rb-bal-num">{Number(singleResult.balance).toFixed(8)}</span>
            <span class="rb-bal-sym">{singleResult.symbol}</span>
          </div>
          <div class="rb-footer">
            <span class="lbl">Chain ID: {singleResult.chainId}</span>
            <a href={singleResult.explorer} target="_blank" rel="noopener noreferrer" class="exp-link">
              Ver en explorador →
            </a>
          </div>
        </div>
      {/if}

      {#if singleStatus === 'error'}
        <div class="error-bar">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
            <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
          </svg>
          {singleError}
          <button class="err-close" on:click={() => singleStatus='idle'}>✕</button>
        </div>
      {/if}
    </div>
  {/if}

  <!-- ══════════════════════════════════════════════════════════════════════ -->
  <!--  MODO MULTI                                                            -->
  <!-- ══════════════════════════════════════════════════════════════════════ -->
  {#if mode === 'multi'}
    <div class="panel-card">
      <div class="panel-card-header">
        <div>
          <div class="panel-card-title">Consulta masiva — {REDES.length} redes en paralelo</div>
          <p class="panel-card-sub">Todas las consultas se lanzan simultáneamente. Cada red responde de forma independiente.</p>
        </div>
        <button class="btn-query" on:click={queryMulti}
                disabled={!canQuery || multiStatus==='loading'}>
          {#if multiStatus === 'loading'}
            <span class="spinner"></span> Consultando…
          {:else}
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
              <circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="2"/>
              <path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
            </svg>
            Consultar todas
          {/if}
        </button>
      </div>

      {#if multiResults.length > 0}
        <!-- Resumen -->
        <div class="multi-summary">
          <span class="ms-item">
            <span class="ms-dot green"></span>
            {multiResults.filter(r => r.status === 'done').length} completadas
          </span>
          <span class="ms-item">
            <span class="ms-dot yellow"></span>
            {multiResults.filter(r => r.status === 'loading').length} pendientes
          </span>
          <span class="ms-item">
            <span class="ms-dot red"></span>
            {multiResults.filter(r => r.status === 'error').length} con error
          </span>
          {#if multiTotal > 0}
            <span class="ms-item highlight">
              {multiTotal} red{multiTotal > 1 ? 'es' : ''} con saldo
            </span>
          {/if}
        </div>

        <!-- Dirección consultada -->
        <div class="queried-addr">
          <span class="lbl">Dirección consultada:</span>
          <span class="mono addr-sm">{inputAddress}</span>
        </div>

        <!-- Grid de resultados -->
        <div class="multi-grid">
          {#each multiResults as r}
            <div class="multi-card"
                 class:done={r.status==='done'}
                 class:has-balance={r.status==='done' && Number(r.balance) > 0}>
              <!-- Top row -->
              <div class="mc-top">
                <span class="mc-sym">{r.symbol}</span>
                {#if r.status === 'loading'}
                  <span class="mini-spin"></span>
                {:else if r.status === 'done'}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
                  </svg>
                {:else}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
                    <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                {/if}
              </div>

              <div class="mc-name">{r.name}</div>
              <div class="mc-chainid">Chain {r.id}</div>

              <!-- Balance -->
              {#if r.status === 'loading'}
                <div class="mc-bal-loading">
                  <span class="mini-spin-sm"></span>
                  consultando…
                </div>
              {:else if r.status === 'done'}
                <div class="mc-bal" class:nonzero={Number(r.balance) > 0}>
                  {Number(r.balance).toFixed(6)}
                </div>
              {:else}
                <div class="mc-bal-err">timeout / error</div>
              {/if}

              <a href="{r.explorer}{inputAddress}" target="_blank"
                 rel="noopener noreferrer" class="mc-link">
                Explorador ↗
              </a>
            </div>
          {/each}
        </div>
      {:else if multiStatus === 'idle'}
        <div class="multi-empty">
          <svg width="40" height="40" viewBox="0 0 24 24" fill="none" opacity="0.2">
            <circle cx="11" cy="11" r="8" stroke="white" stroke-width="1.5"/>
            <path d="m21 21-4.35-4.35" stroke="white" stroke-width="1.5" stroke-linecap="round"/>
          </svg>
          <p>Ingresa una dirección y pulsa "Consultar todas" para ver el saldo en {REDES.length} redes a la vez.</p>
        </div>
      {/if}
    </div>
  {/if}

</div>

<style>
  .saldo-page { display: flex; flex-direction: column; gap: 20px; }
  .page-title { font-size: 24px; font-weight: 800; letter-spacing: -.02em; color: var(--text-primary); }
  .page-sub   { font-size: 13px; color: var(--text-secondary); margin-top: 4px; }

  /* Input card */
  .input-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 20px 22px;
    display: flex; flex-direction: column; gap: 10px;
  }
  .input-card-header { display: flex; align-items: center; justify-content: space-between; }
  .input-label { font-size: 10px; letter-spacing: .08em; color: var(--text-muted); text-transform: uppercase; }

  .use-mine-btn {
    display: inline-flex; align-items: center; gap: 6px;
    background: rgba(34,197,94,.08); border: 1px solid rgba(34,197,94,.25);
    color: var(--green); font-size: 11px; font-weight: 500;
    padding: 4px 10px; border-radius: var(--radius-sm);
    transition: opacity .2s; cursor: pointer;
  }
  .use-mine-btn:hover { opacity: .8; }

  .field-wrap {
    display: flex; align-items: center; gap: 10px;
    background: var(--bg-elevated); border: 1px solid var(--border-light);
    border-radius: var(--radius-md); padding: 10px 14px;
    transition: border-color .2s;
  }
  .field-wrap:focus-within { border-color: var(--green); }
  .field-wrap.err { border-color: #ef4444; }
  .fi { flex-shrink: 0; }
  .addr-input {
    flex: 1; background: none; border: none; outline: none;
    color: var(--text-primary); font-size: 13px;
    font-family: 'Courier New', monospace;
  }
  .addr-input::placeholder { color: var(--text-muted); font-family: var(--font); }
  .clear-btn {
    background: none; border: none; color: var(--text-muted); cursor: pointer;
    padding: 2px 4px; font-size: 13px; transition: color .2s;
  }
  .clear-btn:hover { color: var(--text-primary); }
  .field-err { font-size: 11px; color: #ef4444; }

  .own-wallet-hint {
    display: flex; align-items: center; gap: 6px;
    font-size: 11px; color: var(--green);
  }
  .dot-green { width: 7px; height: 7px; border-radius: 50%; background: var(--green); }

  /* Tabs */
  .mode-tabs { display: flex; gap: 8px; flex-wrap: wrap; }
  .tab {
    display: inline-flex; align-items: center; gap: 7px;
    background: var(--bg-card); border: 1px solid var(--border);
    color: var(--text-muted); font-size: 12px; font-weight: 500;
    padding: 8px 16px; border-radius: var(--radius-md);
    transition: all .2s; cursor: pointer;
  }
  .tab:hover  { color: var(--text-primary); border-color: var(--border-light); }
  .tab.active { background: rgba(34,197,94,.08); border-color: rgba(34,197,94,.35); color: var(--green); }

  /* Panel card */
  .panel-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 22px;
    display: flex; flex-direction: column; gap: 16px;
  }
  .panel-card-header { display: flex; align-items: flex-start; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
  .panel-card-title { font-size: 14px; font-weight: 700; color: var(--text-primary); margin-bottom: 3px; }
  .panel-card-sub   { font-size: 12px; color: var(--text-muted); }

  /* Single */
  .single-row { display: flex; gap: 10px; flex-wrap: wrap; align-items: center; }
  .net-select {
    flex: 1; min-width: 200px;
    background: var(--bg-elevated); border: 1px solid var(--border-light);
    color: var(--text-primary); font-size: 13px;
    padding: 9px 12px; border-radius: var(--radius-md); outline: none;
    transition: border-color .2s;
  }
  .net-select:focus { border-color: var(--green); }

  /* Query button */
  .btn-query {
    display: inline-flex; align-items: center; gap: 7px;
    background: var(--green); color: #000;
    font-size: 13px; font-weight: 700;
    padding: 10px 20px; border-radius: var(--radius-md); border: none;
    transition: background .2s, opacity .2s; cursor: pointer; white-space: nowrap;
  }
  .btn-query:hover:not(:disabled) { background: var(--green-light); }
  .btn-query:disabled { opacity: .4; cursor: not-allowed; }

  /* Result box */
  .result-box {
    background: rgba(34,197,94,.05); border: 1px solid rgba(34,197,94,.25);
    border-radius: var(--radius-lg); padding: 18px;
    display: flex; flex-direction: column; gap: 10px;
    animation: fadeUp .2s ease;
  }
  .rb-header   { display: flex; justify-content: space-between; align-items: center; }
  .rb-net      { font-size: 12px; font-weight: 600; color: var(--text-secondary); }
  .ok-pill {
    display: inline-flex; align-items: center; gap: 4px;
    font-size: 10px; font-weight: 700; color: var(--green);
    background: rgba(34,197,94,.12); border: 1px solid rgba(34,197,94,.3);
    padding: 2px 8px; border-radius: 999px;
  }
  .rb-addr-row { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
  .rb-addr     { font-size: 11px; color: var(--text-secondary); word-break: break-all; }
  .rb-balance-row { display: flex; align-items: baseline; gap: 8px; }
  .rb-bal-num  { font-size: 36px; font-weight: 900; letter-spacing: -.03em; color: var(--text-primary); line-height: 1; }
  .rb-bal-sym  { font-size: 18px; font-weight: 700; color: var(--green); }
  .rb-footer   { display: flex; justify-content: space-between; align-items: center; }
  .lbl         { font-size: 11px; color: var(--text-muted); }
  .exp-link    { font-size: 12px; color: var(--green); transition: opacity .2s; }
  .exp-link:hover { opacity: .75; }

  /* Error bar */
  .error-bar {
    display: flex; align-items: center; gap: 8px;
    background: rgba(239,68,68,.07); border: 1px solid rgba(239,68,68,.3);
    border-radius: var(--radius-md); padding: 10px 14px;
    font-size: 12px; color: #f87171;
  }
  .err-close { margin-left: auto; background: none; border: none; color: #f87171; cursor: pointer; }

  /* Multi summary */
  .multi-summary { display: flex; gap: 16px; flex-wrap: wrap; }
  .ms-item { display: flex; align-items: center; gap: 5px; font-size: 12px; color: var(--text-secondary); }
  .ms-dot  { width: 8px; height: 8px; border-radius: 50%; flex-shrink: 0; }
  .ms-dot.green  { background: var(--green); }
  .ms-dot.yellow { background: #fbbf24; }
  .ms-dot.red    { background: #ef4444; }
  .ms-item.highlight { font-weight: 600; color: var(--green); }

  .queried-addr { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 11px; }
  .addr-sm { font-family: 'Courier New', monospace; color: var(--text-secondary); word-break: break-all; }

  /* Multi grid */
  .multi-grid {
    display: grid;
    grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
    gap: 10px;
  }
  .multi-card {
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 14px;
    display: flex; flex-direction: column; gap: 5px;
    transition: border-color .2s, background .2s;
  }
  .multi-card.done           { border-color: var(--border-light); }
  .multi-card.has-balance    { border-color: rgba(34,197,94,.4); background: rgba(34,197,94,.04); }
  .multi-card:hover          { border-color: rgba(34,197,94,.25); }

  .mc-top      { display: flex; justify-content: space-between; align-items: center; }
  .mc-sym      { font-size: 12px; font-weight: 700; color: var(--green); }
  .mc-name     { font-size: 12px; font-weight: 600; color: var(--text-primary); line-height: 1.3; }
  .mc-chainid  { font-size: 10px; color: var(--text-muted); }
  .mc-bal      { font-size: 20px; font-weight: 800; letter-spacing: -.02em; color: var(--text-secondary); margin-top: 4px; }
  .mc-bal.nonzero { color: var(--text-primary); }
  .mc-bal-loading { display: flex; align-items: center; gap: 6px; font-size: 11px; color: var(--text-muted); margin-top: 4px; }
  .mc-bal-err  { font-size: 11px; color: #f87171; margin-top: 4px; }
  .mc-link     { font-size: 10px; color: var(--text-muted); margin-top: 2px; transition: color .2s; }
  .mc-link:hover { color: var(--green); }

  /* Empty state */
  .multi-empty {
    display: flex; flex-direction: column; align-items: center; gap: 12px;
    padding: 32px 0; text-align: center;
    color: var(--text-muted); font-size: 13px; max-width: 380px; margin: 0 auto;
    line-height: 1.6;
  }

  /* Spinners */
  .spinner {
    display: inline-block; width: 14px; height: 14px;
    border: 2px solid rgba(0,0,0,.2); border-top-color: #000;
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  .mini-spin {
    display: inline-block; width: 12px; height: 12px;
    border: 2px solid rgba(34,197,94,.2); border-top-color: var(--green);
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  .mini-spin-sm {
    display: inline-block; width: 10px; height: 10px;
    border: 1.5px solid rgba(34,197,94,.2); border-top-color: var(--green);
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  @keyframes spin { to { transform: rotate(360deg); } }

  .mono { font-family: 'Courier New', monospace; }

  @media (max-width: 640px) {
    .single-row    { flex-direction: column; }
    .net-select    { min-width: unset; width: 100%; }
    .btn-query     { width: 100%; justify-content: center; }
    .multi-grid    { grid-template-columns: repeat(2, 1fr); }
  }
</style>
