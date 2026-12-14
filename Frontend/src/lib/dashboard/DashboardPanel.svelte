<script>
  import { onMount }                          from 'svelte';
  import { walletState, refreshBalance }      from '../stores/wallet.js';
  import { JsonRpcProvider, formatEther }     from 'ethers';
  import { getProperties, getContracts,
           getPayments, getProfile }          from '../services/backendApi.js';
  import { fileUrl }                          from '../services/fileService.js';

  export let onNavigate = (view) => {};

  $: address  = $walletState.address;
  $: chainId  = $walletState.chainId;
  $: balance  = $walletState.balance;
  $: provider = $walletState.provider;

  // ─── Fecha ─────────────────────────────────────────────────────────────────
  const fechaLabel = new Date().toLocaleDateString('es-PE', {
    weekday: 'long', year: 'numeric', month: 'long', day: 'numeric'
  }).toUpperCase();

  // ─── Helpers red ───────────────────────────────────────────────────────────
  function networkName(id) {
    const map = {
      1:'Ethereum', 137:'Polygon', 80001:'Mumbai', 80002:'Amoy',
      11155111:'Sepolia', 560048:'Hoodi', 97:'BSC Testnet',
      56:'BNB Chain', 43114:'Avalanche', 57057:'zkSYS'
    };
    return map[id] ?? `Chain ${id}`;
  }

  function getExplorerAddr(id, addr) {
    const map = {
      1:`https://etherscan.io/address/${addr}`,
      137:`https://polygonscan.com/address/${addr}`,
      11155111:`https://sepolia.etherscan.io/address/${addr}`,
      560048:`https://hoodi.etherscan.io/address/${addr}`,
      56:`https://bscscan.com/address/${addr}`,
      43114:`https://snowtrace.io/address/${addr}`,
      80002:`https://amoy.polygonscan.com/address/${addr}`,
      97:`https://testnet.bscscan.com/address/${addr}`,
      57057:`https://explorer.zksync.io/address/${addr}`,
    };
    return map[id] ?? `https://blockscan.com/address/${addr}`;
  }

  let copied = false;
  async function copyAddress() {
    if (!address) return;
    await navigator.clipboard.writeText(address);
    copied = true;
    setTimeout(() => (copied = false), 1800);
  }

  async function handleRefresh() {
    if (provider && address) await refreshBalance(provider, address);
  }

  // ─── Solo las 3 redes donde tienes saldo ───────────────────────────────────
  const BALANCE_NETS = [
    {
      id: 57057,    name: 'zkSYS',  symbol: 'SYS',
      type: 'Testnet · zkSYS Genesis', explorer: 'https://tanenbaum.io',
      rpcs: ['https://rpc-zk.tanenbaum.io']
    },
    {
      id: 560048,   name: 'Hoodi',  symbol: 'ETH',
      type: 'Testnet · Ethereum', explorer: 'https://hoodi.etherscan.io',
      rpcs: ['https://rpc.hoodi.ethpandaops.io', 'https://ethereum-hoodi-rpc.publicnode.com']
    },
    {
      id: 11155111, name: 'Sepolia', symbol: 'ETH',
      type: 'Testnet · Ethereum', explorer: 'https://sepolia.etherscan.io',
      rpcs: ['https://rpc.ankr.com/eth_sepolia', 'https://ethereum-sepolia.publicnode.com']
    },
  ];

  let netBalances = [];
  let loadingBals = false;

  async function loadNetBalances() {
    if (!address) return;
    loadingBals = true;
    netBalances = BALANCE_NETS.map(n => ({ ...n, balance: null, status: 'loading' }));

    BALANCE_NETS.forEach(async (net, i) => {
      for (const rpc of net.rpcs) {
        try {
          const p   = new JsonRpcProvider(rpc, undefined, { staticNetwork: true });
          const raw = await Promise.race([
            p.getBalance(address),
            new Promise((_, r) => setTimeout(() => r(new Error('timeout')), 8000)),
          ]);
          netBalances[i] = { ...net, balance: formatEther(raw), status: 'done' };
          netBalances = [...netBalances];
          return;
        } catch (_) {}
      }
      netBalances[i] = { ...net, balance: null, status: 'error' };
      netBalances = [...netBalances];
    });
    loadingBals = false;
  }

  // ─── Datos de negocio ──────────────────────────────────────────────────────
  let properties      = [];
  let pendingPayments = [];
  let contracts       = [];
  let profileName     = '';
  let kpiLoading      = true;

  const PROPS_STATUS_MAP = {
    available: { cls: 'badge-ok',   label: 'Disponible' },
    rented:    { cls: 'badge-info', label: 'Alquilado'  },
    sold:      { cls: 'badge-mute', label: 'Vendido'    },
    paused:    { cls: 'badge-mute', label: 'Pausado'    },
  };

  async function loadKPIData() {
    if (!address) { kpiLoading = false; return; }
    kpiLoading = true;
    try {
      const [props, pays, conts, prof] = await Promise.all([
        getProperties(address).catch(() => []),
        getPayments(address).catch(() => []),
        getContracts(address).catch(() => []),
        getProfile(address).catch(() => null),
      ]);
      properties      = props;
      pendingPayments = pays.filter(p => p.status !== 'paid');
      contracts       = conts;
      profileName     = prof?.name ?? '';
    } catch (_) {}
    kpiLoading = false;
  }

  const TX_KEY = 'alquilaperu_tx_history';
  let txHistory = [];

  onMount(() => {
    loadKPIData();
    try {
      const saved = localStorage.getItem(TX_KEY);
      if (saved) txHistory = JSON.parse(saved);
    } catch (_) {}
    loadNetBalances();
  });

  $: if (address) { loadKPIData(); loadNetBalances(); }

  // KPIs
  $: propStats = {
    total:     properties.length,
    available: properties.filter(p => p.status === 'available').length,
    rented:    properties.filter(p => p.status === 'rented').length,
  };
  $: kpiIngresos      = contracts.flatMap(c => c.paymentSchedule ?? []).filter(s => s.status === 'PAID').reduce((a, s) => a + (s.amount ?? 0), 0);
  $: kpiProyectado    = contracts.flatMap(c => c.paymentSchedule ?? []).reduce((a, s) => a + (s.amount ?? 0), 0);
  $: kpiOcupabilidad  = properties.length > 0 ? Math.round((properties.filter(p => p.status === 'rented').length / properties.length) * 100) : 0;
  $: kpiContratosActivos = contracts.filter(c => c.status === 'ACTIVE' || c.status === 'active').length;

  // 3 propiedades más recientes (últimas del array)
  $: recentProps = [...properties].slice(-3).reverse();

  // 6 TX más recientes (una más para llenar el espacio)
  $: recentTx = txHistory.slice(0, 6);

  const shortAddr = (a) => a ? `${a.slice(0,6)}…${a.slice(-4)}` : '—';
  const shortHash = (h) => h ? `${h.slice(0,10)}…${h.slice(-8)}` : '—';
</script>

<!-- ══════════════════════════════════════════════════════════════════════════ -->
<div class="panel">

  <!-- ── FILA 1: Bienvenida (izq) + Wallet/Saldo (der) ─────────────────────── -->
  <div class="row-2col">

    <div class="card welcome-card">
      <!-- Fondo decorativo sutil -->
      <div class="welcome-bg-deco" aria-hidden="true"></div>

      <div class="welcome-body">
        <!-- Columna izquierda: texto principal -->
        <div class="welcome-left">
          <p class="date-lbl">{fechaLabel}</p>
          <h1 class="welcome-title">
            Bienvenido{profileName ? `, ${profileName.split(' ')[0]}` : ' al Panel'} 👋
          </h1>

          <p class="welcome-sub">
            {#if !kpiLoading}
              {#if propStats.rented > 0}
                Tienes <strong>{propStats.rented}</strong> {propStats.rented === 1 ? 'inmueble alquilado' : 'inmuebles alquilados'} con una ocupabilidad del <strong>{kpiOcupabilidad}%</strong>.
              {:else if propStats.total > 0}
                Tienes {propStats.total} {propStats.total === 1 ? 'propiedad registrada' : 'propiedades registradas'} — ninguna alquilada aún.
              {:else}
                Registra tu primera propiedad para empezar a gestionar alquileres on-chain.
              {/if}
            {:else}
              Tu wallet está conectada. Aquí tienes un resumen de tus propiedades, contratos e ingresos.
            {/if}
          </p>

          <!-- Píldoras de estado -->
          {#if !kpiLoading}
            <div class="welcome-pills">
              <span class="wpill wpill-green">
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><rect x="2" y="10" width="20" height="12" rx="2" stroke="currentColor" stroke-width="2"/><path d="M12 2L2 10h20L12 2z" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/></svg>
                {propStats.total} {propStats.total === 1 ? 'propiedad' : 'propiedades'}
              </span>
              <span class="wpill wpill-blue">
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                {kpiContratosActivos} {kpiContratosActivos === 1 ? 'contrato activo' : 'contratos activos'}
              </span>
              {#if pendingPayments.length > 0}
                <span class="wpill wpill-warn">
                  <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="2"/><path d="M2 10h20" stroke="currentColor" stroke-width="2"/></svg>
                  {pendingPayments.length} cobro{pendingPayments.length > 1 ? 's' : ''} pendiente{pendingPayments.length > 1 ? 's' : ''}
                </span>
              {/if}
            </div>
          {/if}
        </div>

        <!-- Columna derecha: mini-stats + red -->
        <div class="welcome-right">
          <div class="net-pill">
            <span class="dot-green"></span>
            <span>{networkName(chainId)}</span>
          </div>

          <!-- Mini-stats verticales -->
          {#if !kpiLoading}
            <div class="welcome-mstats">
              <div class="mstat">
                <span class="mstat-val">{kpiIngresos > 0 ? kpiIngresos.toLocaleString('es-PE') : '—'}</span>
                <span class="mstat-lbl">USDC cobrados</span>
              </div>
              <div class="mstat-divider"></div>
              <div class="mstat">
                <span class="mstat-val">{kpiOcupabilidad}%</span>
                <span class="mstat-lbl">Ocupabilidad</span>
              </div>
              <div class="mstat-divider"></div>
              <div class="mstat">
                <span class="mstat-val">{contracts.filter(c => c.status === 'PENDING_SIGNATURE').length}</span>
                <span class="mstat-lbl">Por firmar</span>
              </div>
            </div>
          {/if}
        </div>
      </div>
    </div>

    <div class="card wallet-card">
      <!-- Dirección -->
      <p class="card-label">
        <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/><path d="M2 10h20" stroke="#22c55e" stroke-width="1.8"/></svg>
        DIRECCIÓN CONECTADA
      </p>
      <p class="addr-full mono">{address ?? '—'}</p>
      <div class="addr-row">
        <button class="chip" on:click={copyAddress}>
          {#if copied}
            <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round"/></svg>
            Copiado
          {:else}
            <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
            Copiar
          {/if}
        </button>
        {#if address}
          <a href={getExplorerAddr(chainId, address)} target="_blank"
             rel="noopener noreferrer" class="chip chip-green">
            <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
            Explorador
          </a>
        {/if}
      </div>

      <div class="sep"></div>

      <!-- Saldo activo -->
      <p class="card-label">
        <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><line x1="12" y1="1" x2="12" y2="23" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/><path d="M17 5H9.5a3.5 3.5 0 0 0 0 7h5a3.5 3.5 0 0 1 0 7H6" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/></svg>
        SALDO EN RED ACTIVA
      </p>
      <div class="balance-row">
        <div>
          <p class="balance-num">{Number(balance ?? 0).toFixed(6)}</p>
          <p class="balance-net">{networkName(chainId)}</p>
        </div>
        <button class="chip" on:click={handleRefresh}>
          <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M23 4v6h-6M1 20v-6h6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
          Actualizar
        </button>
      </div>
    </div>
  </div>

  <!-- ── FILA 2: 4 KPIs ─────────────────────────────────────────────────────── -->
  <div class="kpi-row">
    <div class="kpi-card">
      <div class="kpi-icon kpi-green">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><rect x="2" y="10" width="20" height="12" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M12 2L2 10h20L12 2z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/></svg>
      </div>
      <div>
        <p class="kpi-lbl">Propiedades</p>
        {#if kpiLoading}<span class="kpi-skeleton"></span>{:else}
          <p class="kpi-val">{propStats.rented} <span class="kpi-of">de {propStats.total}</span></p>
          <p class="kpi-sub">{propStats.available} disponibles · {propStats.rented} alquiladas</p>
        {/if}
      </div>
    </div>
    <div class="kpi-card">
      <div class="kpi-icon kpi-blue">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
      </div>
      <div>
        <p class="kpi-lbl">Contratos vigentes</p>
        {#if kpiLoading}<span class="kpi-skeleton"></span>{:else}
          <p class="kpi-val">{kpiContratosActivos} <span class="kpi-of">de {contracts.length}</span></p>
          <p class="kpi-sub">{contracts.filter(c => c.status === 'PENDING_SIGNATURE').length} pendientes de firma</p>
        {/if}
      </div>
    </div>
    <div class="kpi-card">
      <div class="kpi-icon kpi-yellow">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/><path d="M2 10h20" stroke="currentColor" stroke-width="1.8"/></svg>
      </div>
      <div>
        <p class="kpi-lbl">Ingresos cobrados</p>
        {#if kpiLoading}<span class="kpi-skeleton"></span>{:else}
          <p class="kpi-val">{kpiIngresos.toLocaleString('es-PE')} <span class="kpi-of">USDC</span></p>
          <p class="kpi-sub">de {kpiProyectado.toLocaleString('es-PE')} proyectados</p>
        {/if}
      </div>
    </div>
    <div class="kpi-card">
      <div class="kpi-icon kpi-purple">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><path d="M18 20V10M12 20V4M6 20v-6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
      </div>
      <div>
        <p class="kpi-lbl">Ocupabilidad</p>
        {#if kpiLoading}<span class="kpi-skeleton"></span>{:else}
          <p class="kpi-val">{kpiOcupabilidad}<span class="kpi-of">%</span></p>
          <p class="kpi-sub">{propStats.rented} inmuebles alquilados</p>
        {/if}
      </div>
    </div>
  </div>

  <!-- ── FILA 3: Saldos de red (izq) + Acciones rápidas (der) ──────────────── -->
  <div class="row-2col row-2col--narrow-right">

    <!-- Saldos: zkSYS, Hoodi, Sepolia -->
    <div class="card balances-card">
      <div class="card-hdr">
        <p class="card-label">SALDOS POR RED</p>
        <button class="mini-action" on:click={loadNetBalances} disabled={loadingBals}>
          {loadingBals ? 'Cargando…' : '↻ Actualizar'}
        </button>
      </div>
      <div class="bal-grid">
        {#each netBalances as net}
          {@const isActive = net.id === chainId}
          <div class="bal-card" class:active={isActive}>
            <!-- Cabecera: símbolo + indicador -->
            <div class="bal-top">
              <div class="bal-sym-wrap">
                <span class="bal-sym">{net.symbol}</span>
                <span class="bal-name">{net.name}</span>
              </div>
              {#if isActive}
                <span class="dot-green dot-sm"></span>
              {:else if net.status === 'loading'}
                <span class="mini-spin"></span>
              {:else if net.status === 'done'}
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round"/></svg>
              {:else}
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/><path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/></svg>
              {/if}
            </div>

            <!-- Saldo principal -->
            {#if net.status === 'loading'}
              <p class="bal-val muted">…</p>
              <p class="bal-sub">Consultando RPC</p>
            {:else if net.status === 'done'}
              <p class="bal-val" class:bright={Number(net.balance) > 0}>{Number(net.balance).toFixed(4)}</p>
              <p class="bal-sub">{net.symbol} en {net.name}</p>
            {:else}
              <p class="bal-val error">Sin datos</p>
              <p class="bal-sub muted-txt">RPC no disponible</p>
            {/if}

            <!-- Fila inferior: tipo de red + link explorador -->
            <div class="bal-footer">
              <span class="bal-type">{net.type}</span>
              {#if address && net.explorer}
                <a href="{net.explorer}/address/{address}" target="_blank" rel="noopener noreferrer" class="bal-explorer-link">
                  <svg width="9" height="9" viewBox="0 0 24 24" fill="none"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                  Explorer
                </a>
              {/if}
            </div>

            {#if isActive}
              <div class="bal-active-chip">Red activa</div>
            {/if}
          </div>
        {/each}
      </div>
    </div>

    <!-- Acciones rápidas -->
    <div class="card quick-card">
      <p class="card-label">ACCIONES RÁPIDAS</p>
      <div class="quick-list">
        <button class="qbtn qbtn-primary" on:click={() => onNavigate('propiedades')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"/></svg>
          Nueva propiedad
        </button>
        <button class="qbtn" on:click={() => onNavigate('contratos')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="currentColor" stroke-width="1.8"/></svg>
          Nuevo contrato
        </button>
        <button class="qbtn" on:click={() => onNavigate('pagos')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M2 10h20" stroke="currentColor" stroke-width="1.8"/></svg>
          Cobrar pago
        </button>
        <button class="qbtn" on:click={() => onNavigate('transacciones')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
          Nueva TX
        </button>
        <button class="qbtn" on:click={() => onNavigate('saldo')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="1.8"/><path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
          Consultar saldo
        </button>
        <button class="qbtn" on:click={() => onNavigate('redes')}>
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="5" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="5" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="19" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><path d="M12 7v4M12 11l-5.5 6M12 11l5.5 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
          Cambiar red
        </button>
      </div>
    </div>
  </div>

  <!-- ── FILA 4: Propiedades recientes (izq) + Historial TX (der) ───────────── -->
  <div class="row-2col row-2col--half">

    <!-- Propiedades recientes — layout lista horizontal -->
    <div class="card props-card">
      <div class="card-hdr">
        <p class="card-label">MIS PROPIEDADES <span class="label-hint">— 3 más recientes</span></p>
        <button class="mini-action" on:click={() => onNavigate('propiedades')}>Ver todas →</button>
      </div>

      {#if recentProps.length === 0}
        <div class="empty-state">
          <svg width="30" height="30" viewBox="0 0 24 24" fill="none" opacity="0.15"><rect x="2" y="10" width="20" height="12" rx="2" stroke="white" stroke-width="1.5"/><path d="M12 2L2 10h20L12 2z" stroke="white" stroke-width="1.5"/></svg>
          <p>No tienes propiedades aún.</p>
          <button class="chip chip-green" on:click={() => onNavigate('propiedades')}>Registrar propiedad →</button>
        </div>
      {:else}
        <div class="props-list">
          {#each recentProps as prop}
            {@const st = PROPS_STATUS_MAP[prop.status] ?? { cls: 'badge-mute', label: prop.status }}
            {@const imgSrc = fileUrl(prop.images?.[0]) || fileUrl(prop.image) || ''}
            <div class="prop-row" on:click={() => onNavigate('propiedades')} role="button" tabindex="0" on:keydown={(e) => e.key === 'Enter' && onNavigate('propiedades')}>
              <!-- Miniatura -->
              <div class="prop-thumb">
                {#if imgSrc}
                  <img src={imgSrc} alt={prop.title} loading="lazy"
                       on:error={(e) => e.target.style.display='none'} />
                {:else}
                  <div class="prop-thumb-placeholder">
                    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" opacity="0.25"><rect x="2" y="10" width="20" height="12" rx="2" stroke="white" stroke-width="1.5"/><path d="M12 2L2 10h20L12 2z" stroke="white" stroke-width="1.5"/></svg>
                  </div>
                {/if}
              </div>

              <!-- Info central -->
              <div class="prop-info">
                <div class="prop-info-top">
                  <span class="prop-id mono">{prop.propertyId ?? prop.id}</span>
                  <span class="prop-badge {st.cls}">{st.label}</span>
                  {#if prop.type}<span class="prop-type-chip">{prop.type}</span>{/if}
                </div>
                <p class="prop-title">{prop.title}</p>
                <div class="prop-meta">
                  <span class="prop-loc">
                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="10" r="3" stroke="currentColor" stroke-width="1.8"/></svg>
                    {prop.district}
                  </span>
                  {#if prop.features?.bedrooms}
                    <span class="prop-feat">
                      <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" stroke="currentColor" stroke-width="1.8"/></svg>
                      {prop.features.bedrooms} hab.
                    </span>
                  {/if}
                  {#if prop.area}
                    <span class="prop-feat">{prop.area}</span>
                  {/if}
                </div>
              </div>

              <!-- Precio -->
              <div class="prop-price-col">
                <span class="prop-price mono">{prop.price ?? '—'}</span>
                {#if prop.modalidad}
                  <span class="prop-modalidad">{prop.modalidad}</span>
                {/if}
              </div>
            </div>
          {/each}
        </div>
      {/if}
    </div>

    <!-- Historial de transacciones — mismo alto que propiedades -->
    <div class="card tx-card">
      <div class="card-hdr">
        <p class="card-label">HISTORIAL DE TRANSACCIONES</p>
        {#if txHistory.length > 0}
          <button class="mini-action" on:click={() => onNavigate('transacciones')}>Ver todas →</button>
        {/if}
      </div>

      {#if recentTx.length === 0}
        <div class="empty-state">
          <svg width="30" height="30" viewBox="0 0 24 24" fill="none" opacity="0.15"><path d="M12 8v4l3 3m6-3a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="white" stroke-width="1.5" stroke-linecap="round"/></svg>
          <p>No hay transacciones registradas.</p>
          <button class="chip chip-green" on:click={() => onNavigate('transacciones')}>Enviar primera TX →</button>
        </div>
      {:else}
        <div class="tx-list">
          {#each recentTx as tx}
            <div class="tx-row">
              <div class="tx-icon-wrap" class:ok={tx.confirmed}>
                {#if tx.confirmed}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/></svg>
                {:else}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/><path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/></svg>
                {/if}
              </div>
              <div class="tx-info">
                <div class="tx-net-row">
                  <span class="tx-net">{tx.network}</span>
                  <span class="tx-status-chip" class:ok={tx.confirmed}>{tx.confirmed ? 'Confirmada' : 'Fallida'}</span>
                </div>
                <span class="tx-addr mono">
                  <span class="tx-label">De:</span> {shortAddr(tx.from ?? address)}
                  <span class="tx-arrow">→</span>
                  <span class="tx-label">A:</span> {shortAddr(tx.to)}
                </span>
              </div>
              <div class="tx-right">
                <span class="tx-amount">{tx.valueEth ?? tx.amount ?? '0'} ETH</span>
                <a href={tx.explorerUrl ?? tx.explorer} target="_blank"
                   rel="noopener noreferrer" class="tx-hash mono" title={tx.hash}>
                  {shortHash(tx.hash)} ↗
                </a>
                <span class="tx-time">{tx.date ?? tx.time ?? ''}</span>
              </div>
            </div>
          {/each}
        </div>
      {/if}
    </div>
  </div>

</div>

<!-- ══════════════════════════════════════════════════════════════════════════ -->
<style>
  .panel { display: flex; flex-direction: column; gap: 16px; }

  /* ── Tarjeta base ── */
  .card {
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-xl);
    padding: 20px 22px;
  }

  .card-label {
    display: inline-flex; align-items: center; gap: 6px;
    font-size: 10px; letter-spacing: .1em; text-transform: uppercase;
    color: var(--text-muted);
  }
  .label-hint { font-weight: 400; letter-spacing: 0; text-transform: none; opacity: .6; font-size: 10px; }

  .card-hdr {
    display: flex; align-items: center; justify-content: space-between;
    margin-bottom: 14px;
  }

  .sep { height: 1px; background: var(--border); margin: 14px 0; }

  .mini-action {
    background: none; border: none; color: var(--green);
    font-size: 11px; cursor: pointer; transition: opacity .2s; padding: 0;
  }
  .mini-action:hover { opacity: .75; }
  .mini-action:disabled { opacity: .4; cursor: not-allowed; color: var(--text-muted); }

  .chip {
    display: inline-flex; align-items: center; gap: 5px;
    background: var(--bg-elevated); border: 1px solid var(--border-light);
    color: var(--text-secondary); font-size: 11px;
    padding: 5px 11px; border-radius: var(--radius-sm); cursor: pointer;
    transition: color .2s, border-color .2s;
  }
  .chip:hover { color: var(--text-primary); }
  .chip-green { color: var(--green); border-color: rgba(34,197,94,.3); background: rgba(34,197,94,.06); }

  /* ── 2 columnas genérico ── */
  .row-2col {
    display: grid;
    grid-template-columns: 1fr 440px;
    gap: 16px;
    align-items: stretch;   /* mismo alto en ambas columnas */
  }
  /* Fila 3: saldos ancho, acciones misma anchura que wallet card */
  .row-2col--narrow-right {
    grid-template-columns: 1fr 440px;
  }
  /* Fila 4: propiedades e historial al 50/50 exacto */
  .row-2col--half {
    grid-template-columns: 1fr 1fr;
  }

  /* ── FILA 1: Bienvenida ── */
  .welcome-card {
    position: relative; overflow: hidden;
    display: flex; align-items: stretch;
    min-height: 160px; padding: 0;
  }

  .welcome-bg-deco {
    position: absolute; top: -50px; right: -50px;
    width: 240px; height: 240px; border-radius: 50%;
    background: radial-gradient(circle, rgba(34,197,94,.09) 0%, transparent 68%);
    pointer-events: none;
  }

  .welcome-body {
    position: relative; z-index: 1;
    display: flex; align-items: center;        /* centrado vertical */
    justify-content: space-between; gap: 32px;
    padding: 22px 24px; width: 100%;
  }

  /* Columna izquierda */
  .welcome-left {
    display: flex; flex-direction: column; gap: 8px;
    flex: 1; min-width: 0;
  }

  .date-lbl { font-size: 10px; letter-spacing: .1em; text-transform: uppercase; color: var(--text-muted); }

  /* Título con gradiente animado */
  .welcome-title {
    font-size: 26px; font-weight: 900; letter-spacing: -.03em;
    margin: 0; line-height: 1.15;
    color: var(--text-primary);
  }

  .welcome-sub {
    font-size: 13px; color: var(--text-muted); line-height: 1.6;
    max-width: 460px; margin: 0;
  }
  .welcome-sub strong { color: var(--text-secondary); font-weight: 600; }

  /* Píldoras */
  .welcome-pills { display: flex; align-items: center; gap: 7px; flex-wrap: wrap; }
  .wpill {
    display: inline-flex; align-items: center; gap: 5px;
    font-size: 11px; font-weight: 600;
    padding: 4px 11px; border-radius: 999px; border: 1px solid transparent;
    white-space: nowrap;
  }
  .wpill-green { background: rgba(34,197,94,.08); border-color: rgba(34,197,94,.22); color: var(--green); }
  .wpill-blue  { background: rgba(96,165,250,.08); border-color: rgba(96,165,250,.22); color: #60a5fa; }
  .wpill-warn  { background: rgba(245,158,11,.08); border-color: rgba(245,158,11,.28); color: #f59e0b; }

  /* Columna derecha */
  .welcome-right {
    display: flex; flex-direction: column; align-items: flex-end;
    justify-content: space-between; gap: 16px;
    flex-shrink: 0; height: 100%;
  }

  .net-pill {
    display: inline-flex; align-items: center; gap: 7px;
    white-space: nowrap; flex-shrink: 0;
    background: rgba(34,197,94,.08); border: 1px solid rgba(34,197,94,.22);
    border-radius: 999px; padding: 6px 14px;
    font-size: 12px; color: var(--green); font-weight: 500;
  }

  /* Mini-stats en la columna derecha */
  .welcome-mstats {
    display: flex; align-items: stretch; gap: 0;
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-lg); overflow: hidden;
  }

  .mstat {
    display: flex; flex-direction: column; align-items: center;
    justify-content: center;
    gap: 4px; padding: 12px 22px;
  }

  .mstat-val {
    font-size: 20px; font-weight: 900; letter-spacing: -.025em;
    color: var(--text-primary); line-height: 1;
  }

  .mstat-lbl {
    font-size: 9px; color: var(--text-muted);
    text-transform: uppercase; letter-spacing: .08em;
    white-space: nowrap;
  }

  .mstat-divider {
    width: 1px; align-self: stretch;
    background: var(--border); flex-shrink: 0;
  }

  /* ── Wallet card ── */
  .wallet-card { display: flex; flex-direction: column; min-height: 160px; }
  .addr-full {
    font-size: 11px; color: var(--text-primary); word-break: break-all;
    line-height: 1.65; margin: 10px 0 10px; font-family: 'Courier New', monospace;
  }
  .addr-row { display: flex; gap: 7px; flex-wrap: wrap; }
  .balance-row { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 10px; }
  .balance-num { font-size: 26px; font-weight: 900; letter-spacing: -.03em; color: var(--text-primary); line-height: 1; }
  .balance-net { font-size: 11px; color: var(--text-muted); margin-top: 3px; }

  /* ── FILA 2: KPIs ── */
  .kpi-row { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
  .kpi-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 16px 18px;
    display: flex; align-items: center; gap: 14px;
  }
  .kpi-icon {
    width: 44px; height: 44px; border-radius: var(--radius-md); flex-shrink: 0;
    display: flex; align-items: center; justify-content: center;
  }
  .kpi-green  { background: rgba(34,197,94,.1);   color: var(--green); border: 1px solid rgba(34,197,94,.2);  }
  .kpi-blue   { background: rgba(96,165,250,.1);  color: #60a5fa;      border: 1px solid rgba(96,165,250,.2); }
  .kpi-yellow { background: rgba(251,191,36,.1);  color: #f59e0b;      border: 1px solid rgba(251,191,36,.2); }
  .kpi-purple { background: rgba(167,139,250,.1); color: #a78bfa;      border: 1px solid rgba(167,139,250,.2);}
  .kpi-lbl { font-size: 11px; color: var(--text-muted); margin-bottom: 3px; }
  .kpi-val { font-size: 22px; font-weight: 900; color: var(--text-primary); line-height: 1; }
  .kpi-of  { font-size: 13px; font-weight: 400; color: var(--text-muted); }
  .kpi-sub { font-size: 11px; color: var(--text-muted); margin-top: 3px; }
  .kpi-skeleton {
    display: block; width: 60px; height: 22px;
    background: var(--bg-elevated); border-radius: 4px;
    animation: shimmer 1.5s infinite;
  }
  @keyframes shimmer { 0%,100%{opacity:.4} 50%{opacity:1} }

  /* ── FILA 3: Saldos ── */
  .balances-card { display: flex; flex-direction: column; min-height: 200px; }
  .bal-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 10px; flex: 1; }
  .bal-card {
    background: var(--bg-elevated); border: 1px solid var(--border);
    border-radius: var(--radius-lg); padding: 14px 16px;
    display: flex; flex-direction: column; gap: 6px;
    transition: border-color .2s;
  }
  .bal-card.active { border-color: rgba(34,197,94,.4); background: rgba(34,197,94,.04); }
  .bal-top { display: flex; align-items: flex-start; justify-content: space-between; }
  .bal-sym-wrap { display: flex; flex-direction: column; gap: 2px; }
  .bal-sym  { font-size: 13px; font-weight: 700; color: var(--green); line-height: 1; }
  .bal-name { font-size: 11px; color: var(--text-muted); }
  .bal-val  { font-size: 22px; font-weight: 900; letter-spacing: -.02em; color: var(--text-secondary); line-height: 1; margin-top: 4px; }
  .bal-val.bright { color: var(--text-primary); }
  .bal-val.muted  { color: var(--text-muted); font-size: 15px; font-weight: 400; }
  .bal-val.error  { color: #f87171; font-size: 14px; font-weight: 600; }
  .bal-sub { font-size: 11px; color: var(--text-muted); }
  .bal-sub.muted-txt { color: var(--text-faint); font-style: italic; }

  /* Fila inferior del bal-card */
  .bal-footer {
    display: flex; align-items: center; justify-content: space-between;
    gap: 6px; margin-top: auto; padding-top: 8px;
    border-top: 1px solid var(--border);
  }
  .bal-type { font-size: 10px; color: var(--text-faint); letter-spacing: .04em; }
  .bal-explorer-link {
    display: inline-flex; align-items: center; gap: 3px;
    font-size: 10px; color: var(--green); opacity: .7;
    transition: opacity .2s;
  }
  .bal-explorer-link:hover { opacity: 1; }

  /* Chip "Red activa" */
  .bal-active-chip {
    display: inline-flex; align-self: flex-start;
    font-size: 9px; font-weight: 700; letter-spacing: .06em;
    text-transform: uppercase;
    color: var(--green); background: rgba(34,197,94,.1);
    border: 1px solid rgba(34,197,94,.25);
    padding: 2px 8px; border-radius: 999px;
    margin-top: 2px;
  }

  .mini-spin {
    display: inline-block; width: 11px; height: 11px;
    border: 1.5px solid rgba(34,197,94,.2); border-top-color: var(--green);
    border-radius: 50%; animation: spin .7s linear infinite;
  }
  @keyframes spin { to { transform: rotate(360deg); } }

  /* ── FILA 3: Acciones rápidas ── */
  .quick-card { display: flex; flex-direction: column; gap: 10px; min-height: 200px; }
  .quick-list { display: flex; flex-direction: column; gap: 7px; margin-top: 2px; flex: 1; }
  .qbtn {
    display: flex; align-items: center; gap: 8px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-secondary); font-size: 12px; font-weight: 500;
    padding: 10px 12px; border-radius: var(--radius-md); cursor: pointer;
    transition: color .2s, border-color .2s, background .2s; width: 100%;
    flex: 1;    /* todos los botones toman el mismo alto disponible */
  }
  .qbtn:hover { color: var(--green); border-color: rgba(34,197,94,.3); background: rgba(34,197,94,.04); }
  .qbtn-primary { background: var(--green); color: #000; border-color: var(--green); font-weight: 700; }
  .qbtn-primary:hover { background: var(--green-light); border-color: var(--green-light); color: #000; }

  /* ── FILA 4: Propiedades lista ── */
  .props-card { display: flex; flex-direction: column; }
  .props-list { display: flex; flex-direction: column; gap: 0; }

  .prop-row {
    display: flex; align-items: center; gap: 14px;
    padding: 12px 0; border-bottom: 1px solid var(--border);
    cursor: pointer; transition: background .15s;
    border-radius: var(--radius-sm);
  }
  .prop-row:hover { background: rgba(34,197,94,.03); }
  .prop-row:last-child { border-bottom: none; padding-bottom: 0; }

  .prop-thumb {
    width: 70px; height: 54px; border-radius: var(--radius-md);
    overflow: hidden; flex-shrink: 0; background: var(--bg-elevated);
    border: 1px solid var(--border);
  }
  .prop-thumb img { width: 100%; height: 100%; object-fit: cover; }
  .prop-thumb-placeholder {
    width: 100%; height: 100%;
    display: flex; align-items: center; justify-content: center;
  }

  .prop-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
  .prop-info-top { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
  .prop-id    { font-family: 'Courier New', monospace; font-size: 10px; color: var(--text-faint); }
  .prop-badge {
    font-size: 10px; font-weight: 600; padding: 1px 7px;
    border-radius: 999px; flex-shrink: 0;
  }
  .prop-type-chip {
    font-size: 10px; color: var(--text-muted);
    background: var(--bg-elevated); border: 1px solid var(--border);
    padding: 1px 7px; border-radius: 999px;
  }
  .badge-ok   { background: var(--color-success-bg); border: 1px solid var(--color-success-border); color: var(--color-success); }
  .badge-info { background: var(--color-info-bg);    border: 1px solid var(--color-info-border);    color: var(--color-info);    }
  .badge-mute { background: var(--color-neutral-bg); border: 1px solid var(--color-neutral-border); color: var(--color-neutral); }

  .prop-title { font-size: 13px; font-weight: 600; color: var(--text-primary); line-height: 1.3; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }

  .prop-meta { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
  .prop-loc  { display: inline-flex; align-items: center; gap: 3px; font-size: 11px; color: var(--text-muted); }
  .prop-feat { font-size: 11px; color: var(--text-muted); }

  .prop-price-col { display: flex; flex-direction: column; align-items: flex-end; gap: 3px; flex-shrink: 0; }
  .prop-price { font-size: 12px; font-weight: 700; color: var(--green); }
  .prop-modalidad { font-size: 10px; color: var(--text-muted); }

  /* ── FILA 4: TX list ── */
  .tx-card { display: flex; flex-direction: column; }
  .tx-list { display: flex; flex-direction: column; gap: 0; }

  .tx-row {
    display: flex; align-items: center; gap: 10px;
    padding: 11px 0; border-bottom: 1px solid var(--border);
    transition: background .15s;
  }
  .tx-row:last-child { border-bottom: none; padding-bottom: 0; }

  .tx-icon-wrap {
    width: 32px; height: 32px; border-radius: 50%; flex-shrink: 0;
    background: rgba(239,68,68,.1); border: 1px solid rgba(239,68,68,.3);
    display: flex; align-items: center; justify-content: center;
  }
  .tx-icon-wrap.ok { background: rgba(34,197,94,.1); border-color: rgba(34,197,94,.3); }

  .tx-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
  .tx-net-row { display: flex; align-items: center; gap: 7px; }
  .tx-net  { font-size: 12px; font-weight: 600; color: var(--text-primary); }
  .tx-status-chip {
    font-size: 10px; font-weight: 600; padding: 1px 7px; border-radius: 999px;
    background: rgba(239,68,68,.08); border: 1px solid rgba(239,68,68,.25); color: #f87171;
  }
  .tx-status-chip.ok {
    background: rgba(34,197,94,.08); border-color: rgba(34,197,94,.25); color: var(--green);
  }
  .tx-addr { font-size: 11px; color: var(--text-muted); font-family: 'Courier New', monospace; }
  .tx-label { color: var(--text-faint); font-size: 10px; }
  .tx-arrow { color: var(--text-faint); margin: 0 3px; }

  .tx-right { display: flex; flex-direction: column; align-items: flex-end; gap: 3px; flex-shrink: 0; }
  .tx-amount { font-size: 13px; font-weight: 700; color: var(--text-primary); }
  .tx-hash { font-size: 10px; color: var(--green); font-family: 'Courier New', monospace; transition: opacity .2s; }
  .tx-hash:hover { opacity: .75; }
  .tx-time { font-size: 10px; color: var(--text-muted); }

  /* ── Estados vacíos ── */
  .empty-state {
    display: flex; flex-direction: column; align-items: center; gap: 10px;
    padding: 28px 0; color: var(--text-muted); font-size: 13px; text-align: center;
  }

  /* ── Dots ── */
  .dot-green {
    width: 8px; height: 8px; border-radius: 50%; background: var(--green);
    animation: pulse-green 2s infinite; flex-shrink: 0;
  }
  .dot-sm { width: 7px; height: 7px; }

  .mono { font-family: 'Courier New', monospace; }

  /* ── Responsive ── */
  @media (max-width: 1100px) {
    .row-2col              { grid-template-columns: 1fr; }
    .row-2col--narrow-right{ grid-template-columns: 1fr; }
    .row-2col--half        { grid-template-columns: 1fr; }
    .kpi-row               { grid-template-columns: repeat(2, 1fr); }
    .bal-grid              { grid-template-columns: repeat(3, 1fr); }
  }

  @media (max-width: 768px) {
    .kpi-row  { grid-template-columns: repeat(2, 1fr); }
    .bal-grid { grid-template-columns: 1fr 1fr; }
  }
</style>
