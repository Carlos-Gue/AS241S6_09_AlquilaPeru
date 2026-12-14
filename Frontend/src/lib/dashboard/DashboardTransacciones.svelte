<script>
  import { onMount, onDestroy }          from 'svelte';
  import { walletState, refreshBalance, getEip1193 } from '../stores/wallet.js';
  import { parseEther, isAddress, formatEther, BrowserProvider } from 'ethers';
  import { fetchTxHistory, shortAddr, shortHash } from '../services/explorerApi.js';
  import { EXPLORER_APIS, EXPLORER_ADDR, TESTNET_NETWORKS } from '../stores/config.js';

  // ─── Store reactivo ───────────────────────────────────────────────────────
  $: chainId  = $walletState.chainId;
  $: provider = $walletState.provider;
  $: address  = $walletState.address;
  $: activeNetName = netName(chainId);
  $: explorerCfg   = EXPLORER_APIS[chainId];
  $: explorerBase  = explorerCfg?.tx ?? 'https://blockscan.com/tx/';
  $: explorerAddrFn = EXPLORER_ADDR[chainId] ?? ((a) => `https://blockscan.com/address/${a}`);

  // ─── TAB activa: 'enviar' | 'historial' ──────────────────────────────────
  let tab = 'historial';

  // ══════════════════════════════════════════════════════════════════════════
  // SECCIÓN: HISTORIAL ON-CHAIN (API Etherscan / Polygonscan)
  // ══════════════════════════════════════════════════════════════════════════
  let onchainTxs    = [];
  let loadingOnchain = false;
  let onchainError  = '';
  let onchainPage   = 1;
  let hasMore       = false;

  // Filtros
  let dirFilter    = 'all';     // 'all' | 'in' | 'out'
  let statusFilter = 'all';     // 'all' | 'ok' | 'error'
  let searchQ      = '';

  // ─── Filtro por red testnet ───────────────────────────────────────────────
  // 0 = red activa (comportamiento original); otro número = chainId fijo
  let netFilter = 0;
  let prevNetFilter = 0;

  // chainId efectivo para consultar el historial
  $: effectiveChainId   = netFilter === 0 ? chainId : netFilter;
  $: effectiveNetName   = netFilter === 0 ? activeNetName : (TESTNET_NETWORKS.find(n => n.chainId === netFilter)?.name ?? `Chain ${netFilter}`);
  $: effectiveExplorer  = EXPLORER_APIS[effectiveChainId];
  $: effectiveExplorerBase = effectiveExplorer?.tx ?? 'https://blockscan.com/tx/';

  // Cuando el usuario selecciona una red distinta, recargamos
  $: if (netFilter !== prevNetFilter && address) {
    prevNetFilter = netFilter;
    onchainTxs = []; onchainPage = 1;
    loadOnchain(1, effectiveChainId);
  }

  // Filtrado reactivo sobre los datos reales
  $: filteredTxs = onchainTxs.filter(tx => {
    if (dirFilter === 'in'  && tx.from.toLowerCase() === address?.toLowerCase()) return false;
    if (dirFilter === 'out' && tx.to?.toLowerCase()  === address?.toLowerCase()) return false;
    if (statusFilter === 'ok'    && tx.isError)  return false;
    if (statusFilter === 'error' && !tx.isError) return false;
    if (searchQ.trim()) {
      const q = searchQ.toLowerCase();
      return tx.hash.toLowerCase().includes(q) ||
             tx.from.toLowerCase().includes(q) ||
             (tx.to ?? '').toLowerCase().includes(q) ||
             (tx.functionName ?? '').toLowerCase().includes(q);
    }
    return true;
  });

  async function loadOnchain(page = 1, forChainId = null) {
    if (!address) return;
    const targetChain = forChainId ?? effectiveChainId;
    loadingOnchain = true;
    onchainError   = '';
    const { txs, supported, error } = await fetchTxHistory(address, targetChain, {
      page, offset: 50, sort: 'desc',
    });
    loadingOnchain = false;
    if (!supported) { onchainError = error; return; }
    if (error)      { onchainError = error; return; }
    if (page === 1) onchainTxs = txs;
    else            onchainTxs = [...onchainTxs, ...txs];
    hasMore       = txs.length === 50;
    onchainPage   = page;
  }

  function loadMore() { loadOnchain(onchainPage + 1); }

  // Recargar cuando cambia la red activa o la address (solo cuando netFilter = 0)
  let prevChain = null;
  let prevAddr  = null;
  $: if ((chainId !== prevChain || address !== prevAddr) && address) {
    prevChain = chainId; prevAddr = address;
    if (netFilter === 0) {
      onchainTxs = []; onchainPage = 1;
      loadOnchain(1, chainId);
    }
  }

  // ══════════════════════════════════════════════════════════════════════════
  // SECCIÓN: ENVIAR TRANSACCIÓN
  // ══════════════════════════════════════════════════════════════════════════
  let accounts     = [];
  let loadingAccts = true;
  let fromIndex    = 0;

  let toAddress = '';
  let toPreset  = '';
  let amount    = '';
  let concept   = '';      // descripción del pago (referencia)
  let status    = 'idle';  // idle | pending | success | error
  let txHash    = '';
  let txError   = '';
  let receipt   = null;

  // Local TX history (propio del usuario)
  const LOCAL_KEY = 'alquilaperu_tx_history';
  let localHistory = [];

  onMount(async () => {
    try {
      const saved = localStorage.getItem(LOCAL_KEY);
      if (saved) localHistory = JSON.parse(saved);
    } catch (_) {}
    await loadAccounts();
    if (address) loadOnchain(1);
  });

  async function loadAccounts() {
    loadingAccts = true;
    try {
      const eip1193 = getEip1193();
      if (!eip1193 || !provider) return;
      const addrs = await eip1193.request({ method: 'eth_accounts' });
      const results = await Promise.all(
        addrs.map(async (addr) => {
          const raw = await provider.getBalance(addr);
          return {
            address: addr,
            balance: formatEther(raw),
            short:   shortAddr(addr),
          };
        })
      );
      accounts = results;
      const idx = accounts.findIndex(a => a.address.toLowerCase() === address?.toLowerCase());
      if (idx > 0) { const [a] = accounts.splice(idx, 1); accounts = [a, ...accounts]; }
      fromIndex = 0;
    } catch (e) {
      console.error('loadAccounts:', e);
    } finally {
      loadingAccts = false;
    }
  }

  $: if (toPreset) toAddress = toPreset;
  $: fromAccount = accounts[fromIndex] ?? null;
  $: addrValid   = toAddress.length === 0 || isAddress(toAddress);
  $: amtValid    = amount.length === 0 || (Number(amount) > 0 && !isNaN(Number(amount)));
  $: sameAddr    = fromAccount && toAddress &&
                   fromAccount.address.toLowerCase() === toAddress.toLowerCase();
  $: canSend     = isAddress(toAddress) && Number(amount) > 0 &&
                   !sameAddr && status !== 'pending' && !!fromAccount;

  async function sendTx() {
    if (!canSend) return;
    status = 'pending'; txHash = ''; txError = ''; receipt = null;
    try {
      const eip1193 = getEip1193();
      const ethProvider = new BrowserProvider(eip1193);
      await eip1193.request({
        method: 'wallet_requestPermissions',
        params: [{ eth_accounts: {} }],
      }).catch(() => {});

      const signer = await ethProvider.getSigner(fromAccount.address);
      const tx = await signer.sendTransaction({
        to:    toAddress,
        value: parseEther(String(amount)),
      });

      txHash  = tx.hash;
      receipt = await tx.wait(1);
      status  = 'success';

      // Guardar en historial local
      const entry = {
        hash:      tx.hash,
        from:      fromAccount.address,
        to:        toAddress,
        valueEth:  amount,
        concept:   concept.trim() || 'Transferencia',
        network:   activeNetName,
        date:      new Date().toLocaleString('es-PE'),
        confirmed: receipt.status === 1,
        block:     receipt.blockNumber,
        explorerUrl: explorerBase + tx.hash,
        type:      'local',
      };
      localHistory = [entry, ...localHistory];
      try { localStorage.setItem(LOCAL_KEY, JSON.stringify(localHistory)); } catch (_) {}

      // Recargar historial on-chain
      setTimeout(() => loadOnchain(1), 3000);
      await loadAccounts();
      await refreshBalance(provider, address);
      toAddress = ''; toPreset = ''; amount = ''; concept = '';
    } catch (e) {
      status  = 'error';
      txError = e?.reason ?? e?.shortMessage ?? e?.message ?? 'Error desconocido';
    }
  }

  function resetSend() { status = 'idle'; txHash = ''; txError = ''; }

  function netName(id) {
    const m = {
      1:'Ethereum', 137:'Polygon', 80001:'Mumbai', 80002:'Amoy',
      11155111:'Sepolia', 560048:'Hoodi', 97:'BSC Testnet', 56:'BNB Chain',
    };
    return m[id] ?? `Chain ${id}`;
  }

  // Indica si la TX es entrante para la wallet conectada
  const isIncoming = (tx) => tx.to?.toLowerCase() === address?.toLowerCase();
</script>

<!-- ════════════════════════════════════════════════════════════════════════ -->
<div class="txs-root">

  <!-- Header + tabs -->
  <div class="txs-header">
    <div class="txs-title-block">
      <p class="dash-page-label">Blockchain · {activeNetName}</p>
      <h2 class="dash-page-title">Transacciones</h2>
    </div>
    <div class="tab-bar">
      <button class="tab-btn" class:active={tab === 'historial'} on:click={() => tab = 'historial'}>
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <path d="M12 8v4l3 3m6-3a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
        </svg>
        Historial on-chain
      </button>
      <button class="tab-btn" class:active={tab === 'enviar'} on:click={() => tab = 'enviar'}>
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
        Enviar fondos
      </button>
    </div>
  </div>

  <!-- ══ TAB: HISTORIAL ON-CHAIN ══════════════════════════════════════════ -->
  {#if tab === 'historial'}
    <div class="hist-section">

      <!-- Info de red + recarga -->
      <div class="hist-meta-bar">
        <div class="net-badge">
          <span class="nb-dot"></span>
          <span class="nb-name">{effectiveNetName}</span>
          {#if effectiveExplorer}
            <span class="nb-sup">· Etherscan API</span>
          {:else}
            <span class="nb-unsup">· Sin API configurada</span>
          {/if}
          {#if netFilter !== 0}
            <span class="nb-fixed-badge">Red fija</span>
          {/if}
        </div>
        <button class="btn-reload" on:click={() => { onchainTxs = []; loadOnchain(1, effectiveChainId); }} disabled={loadingOnchain}>
          {#if loadingOnchain}
            <span class="g-spinner"></span> Cargando…
          {:else}
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
              <path d="M23 4v6h-6M1 20v-6h6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
              <path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
            </svg>
            Actualizar
          {/if}
        </button>
      </div>

      <!-- Error de API -->
      {#if onchainError}
        <div class="api-error">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="10" stroke="#f59e0b" stroke-width="1.8"/>
            <path d="M12 8v4M12 16h.01" stroke="#f59e0b" stroke-width="2" stroke-linecap="round"/>
          </svg>
          <div>
            <p class="api-error-title">No se pudo cargar el historial</p>
            <p class="api-error-msg">{onchainError}</p>
            {#if onchainError.includes('config.js')}
              <p class="api-error-hint">
                Configura tu API key en <code>src/lib/stores/config.js</code>
                → <code>ETHERSCAN_API_KEY = 'TU_KEY'</code>
              </p>
            {/if}
          </div>
        </div>
      {/if}

      <!-- Selector de red testnet -->
      <div class="net-filter-bar">
        <span class="nf-label">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="5" r="2" stroke="currentColor" stroke-width="1.8"/>
            <circle cx="5" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/>
            <circle cx="19" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/>
            <path d="M12 7v4M12 11l-5.5 6M12 11l5.5 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
          </svg>
          Red:
        </span>
        <div class="nf-pills">
          <button
            class="nf-pill"
            class:active={netFilter === 0}
            on:click={() => { netFilter = 0; }}
          >
            <span class="nf-dot" class:live={netFilter === 0}></span>
            Activa ({activeNetName})
          </button>
          {#each TESTNET_NETWORKS as tn}
            <button
              class="nf-pill"
              class:active={netFilter === tn.chainId}
              on:click={() => { netFilter = tn.chainId; }}
            >
              {tn.name}
              <span class="nf-sym">{tn.symbol}</span>
            </button>
          {/each}
        </div>
      </div>

      <!-- Filtros -->
      <div class="filters-bar">
        <div class="filter-group">
          <div class="pill-tabs">
            {#each [
              { v: 'all', l: 'Todas' },
              { v: 'in',  l: '↙ Entrantes' },
              { v: 'out', l: '↗ Salientes' },
            ] as f}
              <button class="pill-tab" class:active={dirFilter === f.v}
                on:click={() => dirFilter = f.v}>{f.l}</button>
            {/each}
          </div>

          <div class="pill-tabs">
            {#each [
              { v: 'all',   l: 'Todos' },
              { v: 'ok',    l: '✓ Confirmadas' },
              { v: 'error', l: '✗ Fallidas' },
            ] as f}
              <button class="pill-tab" class:active={statusFilter === f.v}
                on:click={() => statusFilter = f.v}>{f.l}</button>
            {/each}
          </div>
        </div>

        <div class="search-wrap">
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none" class="si">
            <circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="1.8"/>
            <path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
          </svg>
          <input class="search-inp mono" bind:value={searchQ}
            placeholder="Hash, dirección…" spellcheck="false" />
          {#if searchQ}<button class="search-clr" on:click={() => searchQ = ''}>✕</button>{/if}
        </div>
      </div>

      <!-- Resumen rápido -->
      {#if !loadingOnchain && filteredTxs.length > 0}
        <div class="summary-bar">
          <span class="sb-item">
            <span class="sb-num">{filteredTxs.length}</span>
            <span class="sb-lbl">transacciones</span>
          </span>
          <span class="sb-item">
            <span class="sb-num ok">{filteredTxs.filter(t => !t.isError).length}</span>
            <span class="sb-lbl">confirmadas</span>
          </span>
          <span class="sb-item">
            <span class="sb-num in">{filteredTxs.filter(t => isIncoming(t)).length}</span>
            <span class="sb-lbl">entrantes</span>
          </span>
          <span class="sb-item">
            <span class="sb-num out">{filteredTxs.filter(t => !isIncoming(t)).length}</span>
            <span class="sb-lbl">salientes</span>
          </span>
        </div>
      {/if}

      <!-- Skeleton de carga -->
      {#if loadingOnchain && onchainTxs.length === 0}
        <div class="skeleton-list">
          {#each [1,2,3,4,5] as _}
            <div class="skeleton-row">
              <div class="sk-icon"></div>
              <div class="sk-body">
                <div class="sk-line w60"></div>
                <div class="sk-line w40"></div>
              </div>
              <div class="sk-right">
                <div class="sk-line w30"></div>
              </div>
            </div>
          {/each}
        </div>
      {:else if !onchainError && filteredTxs.length === 0 && !loadingOnchain}
        <div class="empty-state">
          <svg width="40" height="40" viewBox="0 0 24 24" fill="none" opacity="0.2">
            <path d="M12 8v4l3 3m6-3a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="white" stroke-width="1.5" stroke-linecap="round"/>
          </svg>
          <p>No hay transacciones{dirFilter !== 'all' || searchQ ? ' con estos filtros' : ' registradas en esta red'}.</p>
          {#if dirFilter !== 'all' || searchQ || statusFilter !== 'all'}
            <button class="btn-ghost-sm" on:click={() => { dirFilter='all'; statusFilter='all'; searchQ=''; }}>
              Limpiar filtros
            </button>
          {/if}
        </div>
      {:else}
        <!-- Tabla de transacciones reales -->
        <div class="tx-table-wrap">
          <table class="tx-table">
            <thead>
              <tr>
                <th>Tipo</th>
                <th>Hash</th>
                <th>Función / Concepto</th>
                <th>De</th>
                <th>Para</th>
                <th class="tr">Valor</th>
                <th>Estado</th>
                <th>Fecha</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              {#each filteredTxs as tx (tx.hash)}
                {@const incoming = isIncoming(tx)}
                <tr class:error-row={tx.isError}>
                  <!-- Tipo -->
                  <td>
                    <span class="dir-chip" class:inc={incoming} class:out={!incoming}>
                      {#if incoming}
                        <svg width="10" height="10" viewBox="0 0 24 24" fill="none">
                          <path d="M12 19V5M5 12l7 7 7-7" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/>
                        </svg>
                        Recibida
                      {:else}
                        <svg width="10" height="10" viewBox="0 0 24 24" fill="none">
                          <path d="M12 5v14M19 12l-7-7-7 7" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/>
                        </svg>
                        Enviada
                      {/if}
                    </span>
                  </td>
                  <!-- Hash -->
                  <td>
                    <a href={effectiveExplorerBase + tx.hash} target="_blank" rel="noopener noreferrer"
                       class="hash-link mono" title={tx.hash}>
                      {shortHash(tx.hash)}
                    </a>
                  </td>
                  <!-- Función -->
                  <td class="fn-cell">
                    {#if tx.functionName}
                      <span class="fn-tag" title={tx.functionName}>
                        {tx.functionName.split('(')[0]}
                      </span>
                    {:else}
                      <span class="muted-sm">Transferencia</span>
                    {/if}
                  </td>
                  <!-- De -->
                  <td class="mono addr-cell"
                      title={tx.from}
                      class:self={tx.from.toLowerCase() === address?.toLowerCase()}>
                    {tx.from.toLowerCase() === address?.toLowerCase()
                      ? 'Yo'
                      : shortAddr(tx.from)}
                  </td>
                  <!-- Para -->
                  <td class="mono addr-cell"
                      title={tx.to}
                      class:self={tx.to?.toLowerCase() === address?.toLowerCase()}>
                    {tx.to?.toLowerCase() === address?.toLowerCase()
                      ? 'Yo'
                      : shortAddr(tx.to)}
                  </td>
                  <!-- Valor -->
                  <td class="tr mono value-cell"
                      class:inc-val={incoming && tx.valueEth !== '0'}>
                    {tx.valueEth === '0' ? '—' : `${tx.valueEth}`}
                    {#if tx.valueEth !== '0'}<span class="coin-sm">ETH</span>{/if}
                  </td>
                  <!-- Estado -->
                  <td>
                    {#if tx.isError}
                      <span class="badge badge-danger">Fallida</span>
                    {:else}
                      <span class="badge badge-success">OK</span>
                    {/if}
                  </td>
                  <!-- Fecha -->
                  <td class="date-cell muted-sm">{tx.date}</td>
                  <!-- Link -->
                  <td>
                    <a href={effectiveExplorerBase + tx.hash} target="_blank" rel="noopener noreferrer"
                       class="ext-link" title="Ver en explorador">
                      <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
                        <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3"
                          stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
                      </svg>
                    </a>
                  </td>
                </tr>
              {/each}
            </tbody>
          </table>
        </div>

        {#if hasMore && !loadingOnchain}
          <div class="load-more-wrap">
            <button class="btn-load-more" on:click={loadMore}>
              Cargar más transacciones
            </button>
          </div>
        {/if}
        {#if loadingOnchain && onchainTxs.length > 0}
          <div class="load-more-wrap">
            <span class="g-spinner"></span> Cargando más…
          </div>
        {/if}
      {/if}

    </div>
  {/if}

  <!-- ══ TAB: ENVIAR FONDOS ════════════════════════════════════════════════ -->
  {#if tab === 'enviar'}
    <div class="send-section">

      <!-- Cuentas MetaMask -->
      <div class="accounts-block">
        <div class="block-hdr">
          <span class="block-label">TUS CUENTAS EN METAMASK</span>
          <button class="btn-ghost-sm" on:click={loadAccounts} disabled={loadingAccts}>
            {loadingAccts ? 'Actualizando…' : '↻ Actualizar saldos'}
          </button>
        </div>

        {#if loadingAccts && accounts.length === 0}
          <div class="loading-msg">
            <span class="g-spinner"></span> Obteniendo cuentas…
          </div>
        {:else if accounts.length === 0}
          <p class="empty-msg">No se encontraron cuentas. ¿MetaMask está desbloqueado?</p>
        {:else}
          <div class="accounts-grid">
            {#each accounts as acct, i}
              <div class="acct-card" class:active={i === fromIndex}>
                <div class="acct-addr mono">{acct.address}</div>
                {#if acct.address.toLowerCase() === address?.toLowerCase()}
                  <span class="acct-active-badge">Activa</span>
                {/if}
                <div class="acct-bal">
                  <span class="acct-bal-num">{Number(acct.balance).toFixed(6)}</span>
                  <span class="acct-bal-sym">ETH</span>
                </div>
                <div class="acct-actions">
                  <button class="acct-btn" class:selected={i === fromIndex}
                    on:click={() => fromIndex = i}>
                    {i === fromIndex ? '✓ Cuenta origen' : 'Usar como origen'}
                  </button>
                  <a href={explorerAddrFn(acct.address)} target="_blank"
                     rel="noopener noreferrer" class="acct-btn link">Ver en explorador ↗</a>
                </div>
              </div>
            {/each}
          </div>
        {/if}
      </div>

      <!-- Formulario de envío -->
      <div class="send-card">
        <div class="send-card-hdr">
          <span class="block-label">NUEVA TRANSACCIÓN</span>
          <div class="net-pill-sm">
            <span class="nps-dot"></span>
            {activeNetName}
          </div>
        </div>

        {#if fromAccount}
          <div class="from-strip">
            <span class="fs-label">ORIGEN</span>
            <span class="fs-addr mono">{fromAccount.address}</span>
            <span class="fs-bal">Saldo: <strong>{Number(fromAccount.balance).toFixed(8)}</strong> ETH</span>
          </div>
        {/if}

        <div class="send-form">
          <!-- Destino rápido entre tus cuentas -->
          {#if accounts.length > 1}
            <div class="field-g">
              <span class="field-lbl">Destino rápido (tus cuentas)</span>
              <div class="quick-dest-list">
                {#each accounts as acct, i}
                  {#if i !== fromIndex}
                    <button class="qd-btn"
                      class:selected={toAddress.toLowerCase() === acct.address.toLowerCase()}
                      on:click={() => { toAddress = acct.address; toPreset = acct.address; }}>
                      <span class="mono">{acct.short}</span>
                      <span class="qd-bal">{Number(acct.balance).toFixed(4)} ETH</span>
                    </button>
                  {/if}
                {/each}
              </div>
            </div>
          {/if}

          <!-- Dirección manual -->
          <div class="field-g" class:field-err={!addrValid && toAddress.length > 0}>
            <label class="field-lbl" for="to-addr">Dirección destino *</label>
            <input id="to-addr" bind:value={toAddress} placeholder="0x…"
              spellcheck="false" autocomplete="off" disabled={status === 'pending'}
              class="mono" />
            {#if !addrValid && toAddress.length > 0}
              <span class="err-hint">Dirección EVM inválida</span>
            {:else if sameAddr}
              <span class="err-hint">Origen y destino no pueden ser iguales</span>
            {/if}
          </div>

          <!-- Monto -->
          <div class="field-g" class:field-err={!amtValid && amount.length > 0}>
            <label class="field-lbl" for="amt">Monto (ETH / MATIC) *</label>
            <div class="amt-wrap">
              <input id="amt" bind:value={amount} type="number" step="0.000001"
                min="0" placeholder="0.001" disabled={status === 'pending'} />
              <span class="amt-sym">ETH</span>
            </div>
            {#if !amtValid && amount.length > 0}
              <span class="err-hint">Monto inválido</span>
            {/if}
          </div>

          <!-- Concepto (referencia) -->
          <div class="field-g">
            <label class="field-lbl" for="concept">Concepto / Referencia</label>
            <input id="concept" bind:value={concept}
              placeholder="Ej: Alquiler Oct 2026 · AP-0142" disabled={status === 'pending'} />
          </div>

          <button class="btn-send" disabled={!canSend} on:click={sendTx}>
            {#if status === 'pending'}
              <span class="g-spinner white"></span> Enviando…
            {:else}
              <svg width="15" height="15" viewBox="0 0 24 24" fill="none">
                <path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="currentColor"
                  stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
              Enviar transacción
            {/if}
          </button>
        </div>

        <!-- Feedback pending -->
        {#if status === 'pending' && txHash}
          <div class="fb pending-fb">
            <span class="g-spinner"></span>
            <div>
              <p class="fb-title">Transacción enviada — esperando confirmación…</p>
              <p class="fb-hash mono">{txHash}</p>
              <a href="{explorerBase}{txHash}" target="_blank" rel="noopener" class="fb-link">
                Ver en explorador ↗
              </a>
            </div>
          </div>
        {/if}

        <!-- Feedback success -->
        {#if status === 'success'}
          <div class="fb success-fb">
            <div class="fb-check">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
                <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round"/>
              </svg>
            </div>
            <div class="fb-body">
              <p class="fb-title">¡Confirmada en bloque {receipt?.blockNumber}!</p>
              <p class="fb-hash mono">{txHash}</p>
              <div class="fb-actions">
                <button class="btn-ghost-sm" on:click={() => navigator.clipboard.writeText(txHash)}>
                  Copiar hash
                </button>
                <a href="{explorerBase}{txHash}" target="_blank" rel="noopener" class="btn-ghost-sm link">
                  Ver en explorador ↗
                </a>
                <button class="btn-ghost-sm" on:click={resetSend}>Nueva TX</button>
              </div>
            </div>
          </div>
        {/if}

        <!-- Feedback error -->
        {#if status === 'error'}
          <div class="fb error-fb">
            <div class="fb-x">✗</div>
            <div class="fb-body">
              <p class="fb-title">Transacción rechazada</p>
              <p class="fb-err">{txError}</p>
              <button class="btn-ghost-sm" on:click={resetSend}>Intentar de nuevo</button>
            </div>
          </div>
        {/if}
      </div>

      <!-- Historial local de envíos propios -->
      {#if localHistory.length > 0}
        <div class="local-hist">
          <div class="block-hdr">
            <span class="block-label">MIS ENVÍOS RECIENTES (esta sesión)</span>
            <button class="btn-ghost-sm danger" on:click={() => {
              localHistory = [];
              try { localStorage.removeItem(LOCAL_KEY); } catch(_) {}
            }}>Limpiar</button>
          </div>
          <div class="local-list">
            {#each localHistory.slice(0, 10) as lx}
              <div class="lx-row">
                <div class="lx-left">
                  <span class="lx-concept">{lx.concept}</span>
                  <span class="mono lx-addr">→ {shortAddr(lx.to)}</span>
                </div>
                <div class="lx-right">
                  <span class="lx-amount">{lx.valueEth} ETH</span>
                  <span class="lx-net">{lx.network}</span>
                  <a href={lx.explorerUrl} target="_blank" rel="noopener" class="lx-hash mono" title={lx.hash}>
                    {shortHash(lx.hash)} ↗
                  </a>
                  <span class="lx-date">{lx.date}</span>
                </div>
              </div>
            {/each}
          </div>
        </div>
      {/if}

    </div>
  {/if}

</div>

<!-- ════════════════════════════════════════════════════════════════════════ -->
<style>
  .txs-root { display: flex; flex-direction: column; gap: 20px; }

  /* ── Selector de red testnet ─────────────────────────────────────────────── */
  .net-filter-bar {
    display: flex;
    align-items: center;
    gap: 10px;
    flex-wrap: wrap;
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-lg);
    padding: 10px 14px;
  }

  .nf-label {
    display: flex;
    align-items: center;
    gap: 5px;
    font-size: 11px;
    font-weight: 600;
    color: var(--text-muted);
    text-transform: uppercase;
    letter-spacing: .07em;
    white-space: nowrap;
    flex-shrink: 0;
  }

  .nf-pills {
    display: flex;
    gap: 6px;
    flex-wrap: wrap;
  }

  .nf-pill {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    padding: 5px 12px;
    border-radius: 999px;
    font-size: 12px;
    font-weight: 500;
    background: var(--bg-card);
    border: 1px solid var(--border);
    color: var(--text-muted);
    cursor: pointer;
    transition: background .15s, border-color .15s, color .15s;
    white-space: nowrap;
  }
  .nf-pill:hover      { color: var(--text-secondary); border-color: var(--border-light); }
  .nf-pill.active     {
    background: rgba(34,197,94,.1);
    border-color: rgba(34,197,94,.4);
    color: var(--green);
    font-weight: 700;
  }

  .nf-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--text-muted);
    flex-shrink: 0;
    transition: background .15s;
  }
  .nf-dot.live { background: var(--green); animation: pulse-green 2s infinite; }

  .nf-sym {
    font-size: 10px;
    font-weight: 700;
    color: inherit;
    opacity: .7;
  }

  .nb-fixed-badge {
    font-size: 10px;
    font-weight: 600;
    padding: 1px 7px;
    border-radius: 999px;
    background: rgba(251,191,36,.1);
    border: 1px solid rgba(251,191,36,.3);
    color: #fbbf24;
    letter-spacing: .04em;
  }

  /* Header */
  .txs-header {
    display: flex; align-items: flex-end; justify-content: space-between;
    gap: 16px; flex-wrap: wrap;
  }
  .txs-title-block { display: flex; flex-direction: column; gap: 2px; }

  /* Tabs */
  .tab-bar {
    display: flex; gap: 4px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-md); padding: 4px;
  }
  .tab-btn {
    display: flex; align-items: center; gap: 7px;
    font-size: 13px; font-weight: 500;
    padding: 7px 16px; border-radius: 7px;
    background: none; border: none; color: var(--text-muted);
    cursor: pointer; transition: background .15s, color .15s;
  }
  .tab-btn:hover { color: var(--text-secondary); }
  .tab-btn.active {
    background: var(--bg-elevated-2); color: var(--text-primary);
    box-shadow: 0 1px 4px rgba(0,0,0,.3);
  }

  /* Historial section */
  .hist-section { display: flex; flex-direction: column; gap: 14px; }

  .hist-meta-bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
  .net-badge { display: flex; align-items: center; gap: 6px; }
  .nb-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--green); animation: pulse-green 2s infinite; flex-shrink: 0; }
  .nb-name { font-size: 13px; font-weight: 600; color: var(--text-primary); }
  .nb-sup  { font-size: 11px; color: var(--text-muted); }
  .nb-unsup { font-size: 11px; color: var(--color-warning); }

  .btn-reload {
    display: inline-flex; align-items: center; gap: 6px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-secondary); font-size: 12px;
    padding: 6px 14px; border-radius: var(--radius-md);
    cursor: pointer; transition: color .2s;
  }
  .btn-reload:hover { color: var(--green); }
  .btn-reload:disabled { opacity: .5; cursor: not-allowed; }

  /* API error */
  .api-error {
    display: flex; gap: 12px; align-items: flex-start;
    background: rgba(245,158,11,.07); border: 1px solid rgba(245,158,11,.25);
    border-radius: var(--radius-lg); padding: 16px;
  }
  .api-error-title { font-size: 13px; font-weight: 600; color: var(--color-warning); margin-bottom: 4px; }
  .api-error-msg   { font-size: 12px; color: var(--text-secondary); line-height: 1.5; }
  .api-error-hint  { font-size: 11px; color: var(--text-muted); margin-top: 6px; line-height: 1.6; }
  .api-error-hint code { color: var(--green); font-family: 'Courier New', monospace; }

  /* Filtros */
  .filters-bar {
    display: flex; align-items: center; justify-content: space-between;
    gap: 10px; flex-wrap: wrap;
  }
  .filter-group { display: flex; gap: 8px; flex-wrap: wrap; }

  .search-wrap {
    display: flex; align-items: center; gap: 7px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-md); padding: 6px 12px; min-width: 220px;
    transition: border-color .2s;
  }
  .search-wrap:focus-within { border-color: rgba(34,197,94,.4); }
  .si { color: var(--text-muted); flex-shrink: 0; }
  .search-inp {
    background: none; border: none; outline: none;
    color: var(--text-primary); font-size: 12px; flex: 1;
  }
  .search-inp::placeholder { color: var(--text-faint); }
  .search-clr { background: none; border: none; color: var(--text-muted); font-size: 11px; cursor: pointer; }

  /* Summary */
  .summary-bar {
    display: flex; gap: 20px; flex-wrap: wrap;
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 12px 18px;
  }
  .sb-item { display: flex; align-items: center; gap: 6px; }
  .sb-num  { font-size: 18px; font-weight: 800; color: var(--text-primary); }
  .sb-num.ok  { color: var(--color-success); }
  .sb-num.in  { color: var(--green); }
  .sb-num.out { color: var(--color-info); }
  .sb-lbl  { font-size: 11px; color: var(--text-muted); }

  /* Skeleton */
  .skeleton-list { display: flex; flex-direction: column; gap: 8px; }
  .skeleton-row {
    display: flex; align-items: center; gap: 12px;
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-md); padding: 12px 16px;
    animation: shimmer 1.4s ease infinite;
  }
  .sk-icon  { width: 32px; height: 32px; border-radius: 50%; background: var(--bg-elevated); flex-shrink: 0; }
  .sk-body  { flex: 1; display: flex; flex-direction: column; gap: 6px; }
  .sk-right { width: 80px; }
  .sk-line  { height: 10px; background: var(--bg-elevated); border-radius: 4px; }
  .w60 { width: 60%; } .w40 { width: 40%; } .w30 { width: 30%; }
  @keyframes shimmer { 0%,100%{opacity:.6} 50%{opacity:1} }

  /* Empty */
  .empty-state {
    display: flex; flex-direction: column; align-items: center; gap: 10px;
    padding: 48px 0; color: var(--text-muted); font-size: 14px; text-align: center;
  }

  /* Tabla */
  .tx-table-wrap {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); overflow: hidden;
  }
  .tx-table { width: 100%; border-collapse: collapse; font-size: 12px; }
  .tx-table thead tr { border-bottom: 1px solid var(--border); }
  .tx-table th {
    padding: 10px 14px; text-align: left;
    font-size: 10px; font-weight: 500; letter-spacing: .08em;
    text-transform: uppercase; color: var(--text-faint);
    font-family: 'Courier New', monospace;
  }
  .tx-table tbody tr { border-bottom: 1px solid var(--border); transition: background .15s; }
  .tx-table tbody tr:last-child { border-bottom: none; }
  .tx-table tbody tr:hover { background: rgba(255,255,255,.02); }
  .tx-table tbody tr.error-row td { opacity: .6; }
  .tx-table td { padding: 10px 14px; }
  .tr { text-align: right; }

  .dir-chip {
    display: inline-flex; align-items: center; gap: 4px;
    font-size: 11px; font-weight: 500; padding: 3px 8px;
    border-radius: 999px; white-space: nowrap;
  }
  .dir-chip.inc { background: var(--color-success-bg); color: var(--color-success); border: 1px solid var(--color-success-border); }
  .dir-chip.out { background: var(--color-info-bg);    color: var(--color-info);    border: 1px solid var(--color-info-border); }

  .hash-link {
    color: var(--green); font-size: 11px; transition: opacity .2s; white-space: nowrap;
  }
  .hash-link:hover { opacity: .75; }

  .fn-cell { max-width: 130px; }
  .fn-tag {
    font-size: 11px; color: var(--text-secondary);
    background: var(--bg-elevated); border: 1px solid var(--border);
    padding: 2px 7px; border-radius: 999px;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    display: inline-block; max-width: 120px;
  }
  .muted-sm { font-size: 11px; color: var(--text-muted); }

  .addr-cell { font-size: 11px; }
  .addr-cell.self { color: var(--green); font-weight: 600; }

  .value-cell { font-size: 12px; color: var(--text-secondary); }
  .value-cell.inc-val { color: var(--color-success); font-weight: 600; }
  .coin-sm { font-size: 10px; color: var(--text-muted); margin-left: 2px; }

  .date-cell { white-space: nowrap; font-size: 11px; }
  .ext-link { color: var(--text-muted); transition: color .2s; display: inline-flex; }
  .ext-link:hover { color: var(--green); }

  .load-more-wrap {
    display: flex; align-items: center; justify-content: center; gap: 8px;
    padding: 16px;
  }
  .btn-load-more {
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-secondary); font-size: 13px;
    padding: 8px 24px; border-radius: var(--radius-md);
    cursor: pointer; transition: color .2s, border-color .2s;
  }
  .btn-load-more:hover { color: var(--green); border-color: rgba(34,197,94,.3); }

  /* ══ ENVIAR ══ */
  .send-section { display: flex; flex-direction: column; gap: 18px; }

  .accounts-block, .local-hist {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 20px;
    display: flex; flex-direction: column; gap: 14px;
  }

  .block-hdr { display: flex; align-items: center; justify-content: space-between; }
  .block-label { font-size: 10px; letter-spacing: .08em; text-transform: uppercase; color: var(--text-muted); }

  .loading-msg, .empty-msg {
    font-size: 13px; color: var(--text-muted);
    display: flex; align-items: center; gap: 8px; padding: 8px 0;
  }

  .accounts-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(280px, 1fr)); gap: 10px; }
  .acct-card {
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 14px 16px;
    display: flex; flex-direction: column; gap: 8px;
    transition: border-color .2s;
  }
  .acct-card.active { border-color: rgba(34,197,94,.4); background: rgba(34,197,94,.03); }
  .acct-addr { font-size: 11px; color: var(--text-secondary); word-break: break-all; line-height: 1.5; }
  .acct-active-badge {
    display: inline-block; font-size: 10px; font-weight: 600;
    background: rgba(34,197,94,.12); color: var(--green);
    border: 1px solid rgba(34,197,94,.3); padding: 1px 7px; border-radius: 999px; width: fit-content;
  }
  .acct-bal { display: flex; align-items: baseline; gap: 5px; }
  .acct-bal-num { font-size: 20px; font-weight: 800; color: var(--text-primary); }
  .acct-bal-sym { font-size: 11px; color: var(--text-muted); }
  .acct-actions { display: flex; gap: 6px; }
  .acct-btn {
    flex: 1; font-size: 11px; color: var(--text-muted);
    background: var(--bg-card); border: 1px solid var(--border);
    padding: 5px 8px; border-radius: var(--radius-sm);
    cursor: pointer; transition: color .2s; text-align: center;
  }
  .acct-btn:hover { color: var(--text-primary); }
  .acct-btn.selected { color: var(--green); border-color: rgba(34,197,94,.4); font-weight: 600; }
  .acct-btn.link:hover { color: var(--green); }

  /* Formulario envío */
  .send-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 22px;
    display: flex; flex-direction: column; gap: 16px;
  }
  .send-card-hdr { display: flex; align-items: center; justify-content: space-between; }
  .net-pill-sm {
    display: flex; align-items: center; gap: 5px;
    font-size: 11px; color: var(--green);
    background: rgba(34,197,94,.1); border: 1px solid rgba(34,197,94,.25);
    padding: 3px 10px; border-radius: 999px;
  }
  .nps-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--green); animation: pulse-green 2s infinite; }

  .from-strip {
    display: flex; flex-direction: column; gap: 3px;
    background: rgba(34,197,94,.05); border: 1px solid rgba(34,197,94,.2);
    border-radius: var(--radius-md); padding: 10px 14px;
  }
  .fs-label { font-size: 9px; letter-spacing: .1em; text-transform: uppercase; color: var(--green); }
  .fs-addr  { font-size: 11px; color: var(--text-primary); word-break: break-all; }
  .fs-bal   { font-size: 12px; color: var(--text-secondary); }
  .fs-bal strong { color: var(--text-primary); }

  .send-form { display: flex; flex-direction: column; gap: 14px; }
  .field-g { display: flex; flex-direction: column; gap: 6px; }
  .field-lbl { font-size: 11px; color: var(--text-secondary); font-weight: 500; }
  .field-g input {
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-primary); font-family: inherit; font-size: 13px;
    padding: 9px 12px; border-radius: var(--radius-md); outline: none;
    transition: border-color .2s;
  }
  .field-g input:focus { border-color: rgba(34,197,94,.5); }
  .field-g.field-err input { border-color: var(--color-danger); }
  .err-hint { font-size: 11px; color: var(--color-danger); }

  .quick-dest-list { display: flex; flex-direction: column; gap: 5px; }
  .qd-btn {
    display: flex; justify-content: space-between;
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-md); padding: 8px 12px;
    cursor: pointer; transition: border-color .2s;
  }
  .qd-btn:hover  { border-color: rgba(34,197,94,.3); }
  .qd-btn.selected { border-color: var(--green); background: rgba(34,197,94,.06); }
  .qd-btn .mono { font-size: 11px; color: var(--text-primary); }
  .qd-bal { font-size: 11px; color: var(--text-muted); }

  .amt-wrap { position: relative; }
  .amt-wrap input { padding-right: 50px; }
  .amt-sym {
    position: absolute; right: 12px; top: 50%; transform: translateY(-50%);
    font-size: 11px; color: var(--text-muted); pointer-events: none;
  }
  input[type='number']::-webkit-inner-spin-button { -webkit-appearance: none; }
  input[type='number'] { -moz-appearance: textfield; }

  .btn-send {
    display: flex; align-items: center; justify-content: center; gap: 8px;
    background: var(--green); color: #000; font-weight: 700; font-size: 14px;
    padding: 12px; border-radius: var(--radius-md); border: none;
    cursor: pointer; transition: background .2s, opacity .2s;
  }
  .btn-send:hover:not(:disabled) { background: var(--green-light); }
  .btn-send:disabled { opacity: .4; cursor: not-allowed; }

  /* Feedback */
  .fb {
    display: flex; gap: 12px; border-radius: var(--radius-lg); padding: 14px 16px;
  }
  .pending-fb { background: rgba(245,158,11,.07); border: 1px solid rgba(245,158,11,.25); }
  .success-fb { background: rgba(34,197,94,.07);  border: 1px solid rgba(34,197,94,.25); }
  .error-fb   { background: rgba(239,68,68,.07);  border: 1px solid rgba(239,68,68,.25); }
  .fb-check { width: 30px; height: 30px; border-radius: 50%; background: rgba(34,197,94,.15); display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
  .fb-x { width: 30px; height: 30px; border-radius: 50%; background: rgba(239,68,68,.15); display: flex; align-items: center; justify-content: center; font-size: 16px; color: #ef4444; flex-shrink: 0; }
  .fb-body { flex: 1; display: flex; flex-direction: column; gap: 6px; }
  .fb-title { font-size: 13px; font-weight: 600; color: var(--text-primary); }
  .fb-hash  { font-size: 11px; color: var(--green); word-break: break-all; }
  .fb-err   { font-size: 12px; color: var(--color-danger); line-height: 1.5; }
  .fb-link  { font-size: 12px; color: var(--green); }
  .fb-actions { display: flex; gap: 8px; flex-wrap: wrap; margin-top: 4px; }

  /* Local history */
  .local-list { display: flex; flex-direction: column; gap: 8px; }
  .lx-row {
    display: flex; justify-content: space-between; align-items: center; gap: 12px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-md); padding: 10px 14px;
  }
  .lx-left  { display: flex; flex-direction: column; gap: 2px; }
  .lx-concept { font-size: 12px; font-weight: 600; color: var(--text-primary); }
  .lx-addr  { font-size: 11px; color: var(--text-muted); }
  .lx-right { display: flex; flex-direction: column; align-items: flex-end; gap: 2px; }
  .lx-amount { font-size: 13px; font-weight: 700; color: var(--text-primary); }
  .lx-net   { font-size: 10px; color: var(--text-muted); }
  .lx-hash  { font-size: 10px; color: var(--green); transition: opacity .2s; }
  .lx-hash:hover { opacity: .75; }
  .lx-date  { font-size: 10px; color: var(--text-muted); }

  /* Shared */
  .btn-ghost-sm {
    display: inline-flex; align-items: center; gap: 5px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-secondary); font-size: 11px; font-family: inherit;
    padding: 4px 10px; border-radius: var(--radius-sm);
    cursor: pointer; transition: color .2s, border-color .2s;
  }
  .btn-ghost-sm:hover { color: var(--text-primary); }
  .btn-ghost-sm.link  { color: var(--green); }
  .btn-ghost-sm.danger:hover { color: var(--color-danger); border-color: var(--color-danger-border); }
  .btn-ghost-sm:disabled { opacity: .4; cursor: not-allowed; }

  .mono { font-family: 'Courier New', monospace; }

  @keyframes pulse-green {
    0%,100% { box-shadow: 0 0 0 0 rgba(34,197,94,.4); }
    50%      { box-shadow: 0 0 0 6px rgba(34,197,94,0); }
  }

  .g-spinner {
    display: inline-block; width: 14px; height: 14px;
    border: 2px solid rgba(34,197,94,.15); border-top-color: var(--green);
    border-radius: 50%; animation: spin .7s linear infinite; flex-shrink: 0;
  }
  .g-spinner.white {
    border-color: rgba(0,0,0,.15); border-top-color: #000;
  }
  @keyframes spin { to { transform: rotate(360deg); } }

  @media (max-width: 900px) {
    .filters-bar { flex-direction: column; align-items: flex-start; }
    .search-wrap { min-width: 100%; }
    .accounts-grid { grid-template-columns: 1fr; }
  }
</style>
