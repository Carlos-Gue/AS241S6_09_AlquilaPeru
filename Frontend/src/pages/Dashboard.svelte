<script>
  import { onMount }       from 'svelte';
  import { push }          from 'svelte-spa-router';
  import { walletState, shortAddress, requestDisconnect } from '../lib/stores/wallet.js';

  import { getProfile } from '../lib/services/backendApi.js';
  import DisconnectModal        from '../lib/DisconnectModal.svelte';
  import DashboardPanel         from '../lib/dashboard/DashboardPanel.svelte';
  import DashboardTransacciones from '../lib/dashboard/DashboardTransacciones.svelte';
  import DashboardPerfil        from '../lib/dashboard/DashboardPerfil.svelte';
  import DashboardRedes         from '../lib/dashboard/DashboardRedes.svelte';
  import DashboardSaldo         from '../lib/dashboard/DashboardSaldo.svelte';
  import DashboardPropiedades   from '../lib/dashboard/DashboardPropiedades.svelte';
  import DashboardPagos         from '../lib/dashboard/DashboardPagos.svelte';
  import DashboardContratos     from '../lib/dashboard/DashboardContratos.svelte';

  // Guard: volver al home solo si se desconectó intencionalmente (no mientras cambia de red)
  onMount(() => {
    const unsub = walletState.subscribe((s) => {
      if (!s.connected && !s.switching) push('/');
    });
    return unsub;
  });

  // ── Navegación interna con grupos ────────────────────────────────────────
  let activeView = 'panel';

  // Grupos del sidebar
  const navGroups = [
    {
      label: 'Inicio',
      items: [
        { id: 'panel',  label: 'Panel',  icon: 'grid' },
        { id: 'perfil', label: 'Perfil', icon: 'user' },
      ],
    },
    {
      label: 'Inmuebles',
      items: [
        { id: 'propiedades', label: 'Propiedades', icon: 'building' },
        { id: 'contratos',   label: 'Contratos',   icon: 'shield'   },
        { id: 'pagos',       label: 'Pagos',       icon: 'wallet'   },
      ],
    },
    {
      label: 'Operaciones',
      items: [
        { id: 'transacciones', label: 'Transacciones', icon: 'send'    },
        { id: 'saldo',         label: 'Saldo',         icon: 'search'  },
        { id: 'redes',         label: 'Redes',         icon: 'network' },
      ],
    },
  ];

  // Aplanar para breadcrumb
  const allNavItems = navGroups.flatMap(g => g.items);

  // ── Derived ───────────────────────────────────────────────────────────────
  $: address  = $walletState.address;
  $: chainId  = $walletState.chainId;
  $: balance  = $walletState.balance;

  $: networkLabel = getNetworkLabel(chainId);

  // ── Perfil para sidebar ───────────────────────────────────────────────────
  let sidebarProfile = null;
  $: if (address) loadSidebarProfile(address);

  async function loadSidebarProfile(addr) {
    try {
      const data = await getProfile(addr);
      sidebarProfile = data ?? null;
    } catch { sidebarProfile = null; }
  }

  // "Carlos Guerrero A." → nombre + inicial primer apellido
  function formatSidebarName(name) {
    if (!name) return '';
    const parts = name.trim().split(/\s+/);
    if (parts.length <= 2) return name;
    // Asume: Nombre Nombre Apellido Apellido
    // Muestra: Nombre PrimerApellido I.
    const firstName  = parts[0];
    const lastName1  = parts[parts.length - 2] ?? '';
    const lastName2  = parts[parts.length - 1] ?? '';
    return `${firstName} ${lastName1} ${lastName2[0]}.`;
  }

  function getNetworkLabel(id) {
    const map = { 1:'Ethereum', 137:'Polygon', 80001:'Mumbai', 80002:'Amoy', 11155111:'Sepolia', 560048:'Hoodi', 97:'BSC Testnet', 56:'BNB Chain', 43114:'Avalanche', 57057:'zkSYS' };
    return map[id] ?? `Chain ${id}`;
  }

  function handleDisconnect() {
    requestDisconnect();
  }
</script>

<div class="dashboard-root">

  <!-- ── Sidebar ──────────────────────────────────────────────────────────── -->
  <aside class="sidebar">
    <!-- Logo texto animado -->
    <div class="sidebar-logo">
      <a href="#/" class="sidebar-logo-link">
        <span class="logo-text">
          <span class="logo-alquila">Alquila</span><span class="logo-peru">Peru</span><span class="logo-dot">.</span>
        </span>
      </a>
    </div>

    <!-- Nav por grupos -->
    <nav class="sidebar-nav">
      {#each navGroups as group}
        <div class="nav-group">
          <span class="nav-group-label">{group.label}</span>
          {#each group.items as item}
            <button
              class="nav-item"
              class:active={activeView === item.id}
              on:click={() => activeView = item.id}
            >
              <!-- Icons -->
              {#if item.icon === 'grid'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><rect x="3" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="1.8"/><rect x="14" y="3" width="7" height="7" rx="1" stroke="currentColor" stroke-width="1.8"/><rect x="3" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="1.8"/><rect x="14" y="14" width="7" height="7" rx="1" stroke="currentColor" stroke-width="1.8"/></svg>
              {:else if item.icon === 'send'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
              {:else if item.icon === 'building'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><rect x="2" y="10" width="20" height="12" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M12 2L2 10h20L12 2z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/><rect x="9" y="14" width="6" height="8" rx="1" stroke="currentColor" stroke-width="1.8"/></svg>
              {:else if item.icon === 'shield'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/></svg>
              {:else if item.icon === 'search'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="1.8"/><path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
              {:else if item.icon === 'user'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><circle cx="12" cy="7" r="4" stroke="currentColor" stroke-width="1.8"/></svg>
              {:else if item.icon === 'network'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="5" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="5" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="19" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><path d="M12 7v4M12 11l-5.5 6M12 11l5.5 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
              {:else if item.icon === 'wallet'}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/><path d="M2 10h20" stroke="currentColor" stroke-width="1.8"/></svg>
              {/if}
              <span>{item.label}</span>
              {#if activeView === item.id}
                <span class="active-bar"></span>
              {/if}
            </button>
          {/each}
        </div>
      {/each}
    </nav>

    <!-- Bottom: perfil + network + balance -->
    <div class="sidebar-bottom">

      <!-- Perfil del usuario -->
      {#if sidebarProfile}
        <div class="sb-profile">
          <div class="sb-avatar">
            {#if sidebarProfile.avatarUrl}
              <img src={sidebarProfile.avatarUrl} alt="avatar" class="sb-avatar-img" />
            {:else}
              <span class="sb-avatar-initials">
                {sidebarProfile.name ? sidebarProfile.name.split(' ').map(w => w[0]).slice(0,2).join('').toUpperCase() : '?'}
              </span>
            {/if}
          </div>
          <div class="sb-profile-info">
            <span class="sb-profile-name">{formatSidebarName(sidebarProfile.name)}</span>
            {#if sidebarProfile.email}
              <span class="sb-profile-email">{sidebarProfile.email}</span>
            {/if}
          </div>
        </div>
        <div class="sb-divider"></div>
      {/if}

      <div class="net-info">
        <span class="net-dot"></span>
        <span class="net-label">{networkLabel}</span>
      </div>
      <div class="bal-info">
        <span class="bal-lbl">Saldo</span>
        <span class="bal-val">{Number(balance ?? 0).toFixed(4)}</span>
      </div>
    </div>
  </aside>

  <!-- ── Main area ─────────────────────────────────────────────────────────── -->
  <div class="main-area">

    <!-- Topbar -->
    <header class="topbar">
      <div class="topbar-breadcrumb">
        <a href="#/" class="bc-link">alquila.pe</a>
        <span class="bc-sep">/</span>
        <span class="bc-current">
          {allNavItems.find(n => n.id === activeView)?.label ?? 'Panel'}
        </span>
      </div>

      <div class="topbar-right">
        <!-- Address pill -->
        <div class="address-pill">
          <span class="addr-dot"></span>
          <span class="addr-text mono">{$shortAddress}</span>
          <button class="copy-addr" on:click={() => navigator.clipboard.writeText(address ?? '')} title="Copiar dirección">
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
          </button>
        </div>

        <!-- Disconnect — abre modal de confirmación -->
        <button class="disconnect-btn" on:click={handleDisconnect} title="Desconectar wallet">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none">
            <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
        </button>
      </div>
    </header>

    <!-- Content -->
    <main class="content">
      {#if activeView === 'panel'}
        <DashboardPanel onNavigate={(v) => (activeView = v)} />
      {:else if activeView === 'transacciones'}
        <DashboardTransacciones />
      {:else if activeView === 'propiedades'}
        <DashboardPropiedades />
      {:else if activeView === 'pagos'}
        <DashboardPagos />
      {:else if activeView === 'contratos'}
        <DashboardContratos />
      {:else if activeView === 'saldo'}
        <DashboardSaldo />
      {:else if activeView === 'redes'}
        <DashboardRedes />
      {:else if activeView === 'perfil'}
        <DashboardPerfil />
      {/if}
    </main>

  </div>
</div>

<!-- Modal de confirmación de cierre de sesión -->
{#if $walletState.pendingDisconnect}
  <DisconnectModal />
{/if}

<style>
  .dashboard-root {
    display: flex;
    min-height: 100vh;
    background: var(--bg-primary);
  }

  /* ── Sidebar ── */
  .sidebar {
    width: 220px;
    flex-shrink: 0;
    background: #0e0e0e;
    border-right: 1px solid var(--border);
    display: flex;
    flex-direction: column;
    padding: 0;
    position: fixed;
    top: 0; left: 0; bottom: 0;
    z-index: 40;
    overflow-y: auto;
  }

  .sidebar-logo {
    border-bottom: 1px solid var(--border);
    padding: 16px 18px;
    flex-shrink: 0;
  }

  .sidebar-logo-link {
    display: flex;
    align-items: center;
    text-decoration: none;
  }

  /* ── Logo texto animado ── */
  .logo-text {
    font-size: 18px;
    font-weight: 900;
    letter-spacing: -.03em;
    line-height: 1;
    display: inline-flex;
    align-items: baseline;
    gap: 0;
  }

  .logo-alquila {
    color: var(--text-primary);
    background: linear-gradient(90deg, #fff 0%, #d1fae5 60%, #22c55e 100%);
    -webkit-background-clip: text;
    -webkit-text-fill-color: transparent;
    background-clip: text;
    animation: logo-shimmer 4s ease-in-out infinite;
    background-size: 200% auto;
  }

  .logo-peru {
    color: var(--green);
    -webkit-text-fill-color: var(--green);
    font-style: italic;
  }

  .logo-dot {
    color: var(--green);
    -webkit-text-fill-color: var(--green);
    font-size: 22px;
    line-height: 1;
    animation: dot-blink 2.5s ease-in-out infinite;
  }

  @keyframes logo-shimmer {
    0%   { background-position: 200% center; }
    50%  { background-position: 0% center; }
    100% { background-position: 200% center; }
  }

  @keyframes dot-blink {
    0%, 100% { opacity: 1; }
    50%       { opacity: .3; }
  }

  /* Nav items */
  .sidebar-nav {
    flex: 1;
    padding: 8px 8px;
    display: flex;
    flex-direction: column;
    gap: 0;
    overflow-y: auto;
  }

  .nav-group {
    display: flex;
    flex-direction: column;
    gap: 1px;
    padding: 10px 0 6px;
    border-bottom: 1px solid var(--border);
  }
  .nav-group:last-child { border-bottom: none; }

  .nav-group-label {
    font-size: 9px;
    font-weight: 700;
    letter-spacing: .12em;
    text-transform: uppercase;
    color: var(--text-faint);
    padding: 0 12px 6px;
    display: block;
  }

  .nav-item {
    position: relative;
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 9px 12px;
    border-radius: var(--radius-md);
    background: none;
    border: none;
    color: var(--text-muted);
    font-size: 13px;
    font-weight: 500;
    width: 100%;
    text-align: left;
    transition: color .15s, background .15s;
    cursor: pointer;
    /* fix outline amarillo — solo foco con teclado, en verde sutil */
    outline: none;
  }
  .nav-item:focus-visible {
    outline: 2px solid rgba(34,197,94,.5);
    outline-offset: -2px;
  }

  .nav-item:hover {
    color: var(--text-secondary);
    background: var(--bg-card);
  }

  .nav-item.active {
    color: var(--text-primary);
    background: rgba(34,197,94,.08);
  }

  .active-bar {
    position: absolute;
    right: 0; top: 50%;
    transform: translateY(-50%);
    width: 3px; height: 20px;
    background: var(--green);
    border-radius: 2px 0 0 2px;
  }

  /* Sidebar bottom */
  .sidebar-bottom {
    padding: 14px 16px;
    border-top: 1px solid var(--border);
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  /* Perfil en sidebar */
  .sb-profile {
    display: flex;
    align-items: center;
    gap: 10px;
    padding-bottom: 2px;
  }

  .sb-avatar {
    width: 36px;
    height: 36px;
    border-radius: 50%;
    flex-shrink: 0;
    background: linear-gradient(135deg, rgba(34,197,94,.3), rgba(34,197,94,.08));
    border: 1px solid rgba(34,197,94,.35);
    display: flex;
    align-items: center;
    justify-content: center;
    overflow: hidden;
  }

  .sb-avatar-img {
    width: 100%;
    height: 100%;
    object-fit: cover;
  }

  .sb-avatar-initials {
    font-size: 13px;
    font-weight: 800;
    color: var(--green);
  }

  .sb-profile-info {
    display: flex;
    flex-direction: column;
    gap: 2px;
    min-width: 0;
  }

  .sb-profile-name {
    font-size: 12px;
    font-weight: 600;
    color: var(--text-primary);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .sb-profile-email {
    font-size: 10px;
    color: var(--text-muted);
    white-space: nowrap;
    overflow: hidden;
    text-overflow: ellipsis;
  }

  .sb-divider {
    height: 1px;
    background: var(--border);
    margin: 2px 0 4px;
  }

  .net-info { display: flex; align-items: center; gap: 7px; }
  .net-dot  { width: 8px; height: 8px; border-radius: 50%; background: var(--green); flex-shrink: 0; animation: pulse-green 2s infinite; }
  .net-label { font-size: 11px; color: var(--green); font-weight: 500; }

  .bal-info  { display: flex; justify-content: space-between; }
  .bal-lbl   { font-size: 10px; color: var(--text-muted); }
  .bal-val   { font-size: 11px; color: var(--text-secondary); font-weight: 600; }

  /* ── Main area ── */
  .main-area {
    flex: 1;
    margin-left: 220px;
    display: flex;
    flex-direction: column;
    min-height: 100vh;
  }

  /* Topbar */
  .topbar {
    height: 52px;
    background: rgba(10,10,10,.9);
    backdrop-filter: blur(10px);
    border-bottom: 1px solid var(--border);
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 28px;
    position: sticky;
    top: 0;
    z-index: 30;
  }

  .topbar-breadcrumb { display: flex; align-items: center; gap: 8px; font-size: 13px; }
  .bc-link    { color: var(--text-muted); transition: color .2s; }
  .bc-link:hover { color: var(--text-secondary); }
  .bc-sep     { color: var(--border-light); }
  .bc-current { color: var(--text-primary); font-weight: 600; }

  .topbar-right { display: flex; align-items: center; gap: 10px; }

  .address-pill {
    display: flex; align-items: center; gap: 7px;
    background: rgba(34,197,94,.07);
    border: 1px solid rgba(34,197,94,.2);
    border-radius: var(--radius-md);
    padding: 5px 12px;
  }

  .addr-dot  { width: 7px; height: 7px; border-radius: 50%; background: var(--green); animation: pulse-green 2s infinite; flex-shrink: 0; }
  .addr-text { font-size: 12px; color: var(--green); }

  .copy-addr {
    background: none; border: none;
    color: var(--text-muted); display: flex; align-items: center;
    padding: 2px; border-radius: 3px;
    transition: color .2s;
    outline: none;
  }
  .copy-addr:focus-visible { outline: 2px solid rgba(34,197,94,.5); border-radius: 3px; }
  .copy-addr:hover { color: var(--green); }

  .disconnect-btn {
    display: flex; align-items: center; justify-content: center;
    width: 34px; height: 34px;
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-md);
    color: var(--text-muted);
    transition: color .2s, border-color .2s;
    outline: none;
  }
  .disconnect-btn:focus-visible { outline: 2px solid rgba(34,197,94,.5); outline-offset: 2px; }
  .disconnect-btn:hover { color: #ef4444; border-color: rgba(239,68,68,.4); }

  /* Content */
  .content {
    flex: 1;
    padding: 28px;
    overflow-y: auto;
  }

  .mono { font-family: 'Courier New', monospace; }

  @media (max-width: 768px) {
    .sidebar { width: 60px; }
    .nav-item span:not(.active-bar), .bal-info, .net-label { display: none; }
    .logo-alquila, .logo-peru, .logo-dot { display: none; }
    .nav-item { justify-content: center; padding: 10px; }
    .sidebar-logo { justify-content: center; padding: 16px 0; }
    .main-area { margin-left: 60px; }
    .content { padding: 16px; }
    .sidebar-bottom { align-items: center; }
    .net-info { justify-content: center; }
    .sb-profile-info, .sb-profile-name, .sb-profile-email, .sb-divider { display: none; }
    .sb-profile { justify-content: center; }
  }
</style>
