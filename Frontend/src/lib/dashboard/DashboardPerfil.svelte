<script>
  import { onMount }                        from 'svelte';
  import { walletState, refreshBalance }    from '../stores/wallet.js';
  import { EXPLORER_ADDR, EXPLORER_APIS }   from '../stores/config.js';
  import { getProfile, saveProfile }        from '../services/backendApi.js';
  import { toast }                          from '../stores/toast.js';
  import { networkName as netName }         from '../stores/config.js';
  import { processAndUploadImage, fileUrl } from '../services/fileService.js';

  $: address  = $walletState.address;
  $: chainId  = $walletState.chainId;
  $: balance  = $walletState.balance;
  $: provider = $walletState.provider;

  let profile = {
    name: '', role: '', bio: '', location: '',
    email: '', phoneNumber: '', avatarUrl: '',
    github: '', linkedin: '', youtube: '', website: '',
    isVerified: false,
    notifications: { email: true, onChain: true },
  };

  let modalOpen     = false;
  let profileCardOpen = false;  // modal de vista de perfil
  let saving        = false;
  let saveSuccess   = false;
  let loadError     = '';
  let avatarPreview = '';
  let draft = { ...profile, notifications: { ...profile.notifications } };
  let copied = false;

  onMount(async () => { if (address) await loadProfile(address); });
  $: if (address) loadProfile(address);

  async function loadProfile(addr) {
    try {
      const data = await getProfile(addr);
      if (data) {
        profile = { ...profile, ...data, notifications: { email: true, onChain: true, ...(data.notifications ?? {}) } };
        draft   = { ...profile, notifications: { ...profile.notifications } };
        avatarPreview = profile.avatarUrl ?? '';
      }
    } catch (e) { loadError = 'No se pudo cargar el perfil.'; }
  }

  function openModal() {
    draft = { ...profile, notifications: { ...profile.notifications } };
    avatarPreview = draft.avatarUrl ?? '';
    modalOpen = true;
  }
  function closeModal() { modalOpen = false; }
  function onAvatarUrlInput() { avatarPreview = draft.avatarUrl ?? ''; }

  // ── Subida de imagen de perfil ────────────────────────────────────────────
  let avatarUploading = false;
  let avatarUploadProgress = 0;
  let avatarFileInput;

  async function handleAvatarFile(e) {
    const file = e.target.files?.[0];
    if (!file) return;
    avatarUploading = true;
    avatarUploadProgress = 0;
    try {
      const result = await processAndUploadImage(file, (p) => { avatarUploadProgress = Math.round(p * 100); });
      // result.url es relativo (/api/files/{id}), fileUrl lo convierte a absoluta
      const fullUrl = result.url.startsWith('http') ? result.url : fileUrl(result.id ?? result.url.split('/').pop());
      draft.avatarUrl = fullUrl;
      avatarPreview   = fullUrl;
      toast.success('Imagen subida correctamente');
    } catch (err) {
      toast.error('Error al subir imagen', err.message);
    } finally {
      avatarUploading = false;
      avatarUploadProgress = 0;
      // Limpiar el input para permitir subir el mismo archivo de nuevo
      if (avatarFileInput) avatarFileInput.value = '';
    }
  }

  async function handleSave() {
    if (!address) { toast.error('Wallet no conectada', 'Conecta tu wallet primero.'); return; }
    saving = true;
    try {
      const saved = await saveProfile(address, draft);
      profile     = { ...profile, ...saved, notifications: { email: true, onChain: true, ...(saved.notifications ?? {}) } };
      draft       = { ...profile, notifications: { ...profile.notifications } };
      avatarPreview = profile.avatarUrl ?? '';
      modalOpen   = false;
      saveSuccess = true;
      toast.success('Perfil guardado con éxito');
      setTimeout(() => (saveSuccess = false), 2500);
    } catch (e) {
      toast.error('Error al guardar', e.message);
    } finally { saving = false; }
  }

  async function handleRefreshBalance() {
    if (provider && address) await refreshBalance(provider, address);
  }

  async function copyAddress() {
    if (!address) return;
    await navigator.clipboard.writeText(address);
    copied = true;
    setTimeout(() => (copied = false), 1800);
  }

  function handleKeydown(e) {
    if (e.key === 'Escape') {
      closeModal();
      profileCardOpen = false;
    }
  }

  function networkName(id) { return netName(id) ?? `Chain ID: ${id}`; }

  $: explorerAddrUrl = address && EXPLORER_ADDR[chainId] ? EXPLORER_ADDR[chainId](address) : `https://blockscan.com/address/${address}`;
  $: explorerName    = EXPLORER_APIS[chainId] ? (networkName(chainId).includes('Polygon') ? 'Polygonscan' : 'Etherscan') : 'Blockscan';
  $: initials        = profile.name ? profile.name.split(' ').map(w => w[0]).slice(0,2).join('').toUpperCase() : '?';
  $: isNewProfile    = !profile.name;
</script>

<svelte:window on:keydown={handleKeydown} />

<!-- ══════════════════════════════════════════════════════════════════════════ -->
<div class="perfil-root">

  <!-- ── Cabecera ── -->
  <div class="page-hdr">
    <div>
      <p class="page-label">CUENTA · CONFIGURACIÓN</p>
      <h2 class="page-title">Mi Perfil</h2>
    </div>
    <div class="hdr-actions">
      {#if profile.isVerified}
        <span class="verified-badge">
          <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0 1 12 2.944a11.955 11.955 0 0 1-8.618 3.04A12.02 12.02 0 0 0 3 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
          Verificado
        </span>
      {/if}
      {#if saveSuccess}
        <span class="save-ok">
          <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>
          Guardado
        </span>
      {/if}
      {#if loadError}<span class="load-error">{loadError}</span>{/if}
      <button class="btn-edit" on:click={openModal}>
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        {isNewProfile ? 'Crear perfil' : 'Editar perfil'}
      </button>
    </div>
  </div>

  <!-- ── Layout ── -->
  <div class="perfil-layout">

    <!-- ══ Columna izquierda ══ -->
    <div class="left-col">

      <!-- Hero -->
      <div class="card profile-hero">
        <div class="hero-bg" aria-hidden="true"></div>
        <div class="hero-body">
          <div class="avatar-wrap">
            <button class="avatar avatar-btn" on:click={() => profileCardOpen = true} title="Ver perfil completo">
              {#if profile.avatarUrl}
                <img src={profile.avatarUrl} alt="avatar" class="avatar-img" />
              {:else}
                <span class="avatar-initials">{initials}</span>
              {/if}
              <span class="avatar-zoom-hint">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="2"/><path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M11 8v6M8 11h6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
              </span>
            </button>
            {#if profile.isVerified}
              <span class="avatar-verified" title="Cuenta verificada">
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0 1 12 2.944a11.955 11.955 0 0 1-8.618 3.04A12.02 12.02 0 0 0 3 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/></svg>
              </span>
            {/if}
          </div>
          <div class="hero-info">
            {#if profile.name}
              <h3 class="hero-name">{profile.name}</h3>
            {:else}
              <p class="no-data">Sin nombre — <button class="inline-link" on:click={openModal}>Configurar →</button></p>
            {/if}
            {#if profile.role}<span class="hero-role">{profile.role}</span>{/if}
            {#if profile.location}
              <span class="hero-loc">
                <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="10" r="3" stroke="currentColor" stroke-width="1.8"/></svg>
                {profile.location}
              </span>
            {/if}
          </div>
        </div>
      </div>

      <!-- Bio -->
      {#if profile.bio}
        <div class="card bio-card">
          <p class="sec-label">SOBRE MÍ</p>
          <p class="bio-text">{profile.bio}</p>
        </div>
      {/if}

      <!-- Contacto + Redes -->
      <div class="card contact-card">
        <p class="sec-label">CONTACTO</p>
        <div class="contact-list">
          {#if profile.email}
            <div class="contact-row">
              <div class="contact-icon">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="2" y="4" width="20" height="16" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" stroke="currentColor" stroke-width="1.8"/></svg>
              </div>
              <div class="contact-data">
                <span class="contact-lbl">Email</span>
                <span class="contact-val">{profile.email}</span>
              </div>
            </div>
          {/if}
          {#if profile.phoneNumber}
            <div class="contact-row">
              <div class="contact-icon">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07A19.5 19.5 0 0 1 4.69 12a19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 3.62 1h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L7.91 8.6a16 16 0 0 0 6 6l.96-.96a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z" stroke="currentColor" stroke-width="1.8"/></svg>
              </div>
              <div class="contact-data">
                <span class="contact-lbl">Teléfono</span>
                <span class="contact-val">{profile.phoneNumber}</span>
              </div>
            </div>
          {/if}
          {#if !profile.email && !profile.phoneNumber}
            <p class="empty-hint">Sin datos de contacto.</p>
          {/if}
        </div>

        {#if profile.github || profile.linkedin || profile.youtube || profile.website}
          <div class="social-sep"></div>
          <p class="sec-label" style="margin-bottom:10px">REDES</p>
          <div class="social-row">
            {#if profile.github}
              <a href={profile.github.startsWith('http') ? profile.github : `https://github.com/${profile.github}`} target="_blank" rel="noopener" class="soc-pill">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M9 19c-5 1.5-5-2.5-7-3m14 6v-3.87a3.37 3.37 0 0 0-.94-2.61c3.14-.35 6.44-1.54 6.44-7A5.44 5.44 0 0 0 20 4.77 5.07 5.07 0 0 0 19.91 1S18.73.65 16 2.48a13.38 13.38 0 0 0-7 0C6.27.65 5.09 1 5.09 1A5.07 5.07 0 0 0 5 4.77a5.44 5.44 0 0 0-1.5 3.78c0 5.42 3.3 6.61 6.44 7A3.37 3.37 0 0 0 9 18.13V22" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
                GitHub
              </a>
            {/if}
            {#if profile.linkedin}
              <a href={profile.linkedin.startsWith('http') ? profile.linkedin : `https://linkedin.com/in/${profile.linkedin}`} target="_blank" rel="noopener" class="soc-pill">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M16 8a6 6 0 0 1 6 6v7h-4v-7a2 2 0 0 0-2-2 2 2 0 0 0-2 2v7h-4v-7a6 6 0 0 1 6-6zM2 9h4v12H2z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><circle cx="4" cy="4" r="2" stroke="currentColor" stroke-width="1.8"/></svg>
                LinkedIn
              </a>
            {/if}
            {#if profile.youtube}
              <a href={profile.youtube.startsWith('http') ? profile.youtube : `https://youtube.com/@${profile.youtube}`} target="_blank" rel="noopener" class="soc-pill">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M22.54 6.42a2.78 2.78 0 0 0-1.95-1.96C18.88 4 12 4 12 4s-6.88 0-8.59.46A2.78 2.78 0 0 0 1.46 6.42 29 29 0 0 0 1 12a29 29 0 0 0 .46 5.58A2.78 2.78 0 0 0 3.41 19.6C5.12 20 12 20 12 20s6.88 0 8.59-.46a2.78 2.78 0 0 0 1.95-1.95A29 29 0 0 0 23 12a29 29 0 0 0-.46-5.58z" stroke="currentColor" stroke-width="1.8"/><polygon points="9.75,15.02 15.5,12 9.75,8.98 9.75,15.02" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/></svg>
                YouTube
              </a>
            {/if}
            {#if profile.website}
              <a href={profile.website.startsWith('http') ? profile.website : `https://${profile.website}`} target="_blank" rel="noopener" class="soc-pill">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="1.8"/><path d="M2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" stroke="currentColor" stroke-width="1.8"/></svg>
                Web
              </a>
            {/if}
          </div>
        {/if}
      </div>

      <!-- Notificaciones -->
      <div class="card notif-card">
        <p class="sec-label">NOTIFICACIONES</p>
        <div class="notif-list">
          <div class="notif-row">
            <div class="notif-info">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="2" y="4" width="20" height="16" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" stroke="currentColor" stroke-width="1.8"/></svg>
              <span>Email</span>
            </div>
            <span class="notif-badge" class:on={profile.notifications?.email}>{profile.notifications?.email ? 'Activo' : 'Inactivo'}</span>
          </div>
          <div class="notif-row">
            <div class="notif-info">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="5" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="5" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><circle cx="19" cy="19" r="2" stroke="currentColor" stroke-width="1.8"/><path d="M12 7v4M12 11l-5.5 6M12 11l5.5 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
              <span>On-Chain</span>
            </div>
            <span class="notif-badge" class:on={profile.notifications?.onChain}>{profile.notifications?.onChain ? 'Activo' : 'Inactivo'}</span>
          </div>
        </div>
      </div>
    </div>

    <!-- ══ Columna derecha ══ -->
    <div class="right-col">

      <!-- Wallet card mejorada -->
      <div class="card wallet-card">
        <!-- Header de la card -->
        <div class="wc-header">
          <div class="wc-header-left">
            <div class="wc-icon">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/><path d="M2 10h20" stroke="#22c55e" stroke-width="1.8"/></svg>
            </div>
            <div>
              <p class="wc-title">Wallet Conectada</p>
              <p class="wc-subtitle">EVM Compatible</p>
            </div>
          </div>
          <span class="wc-status">
            <span class="nc-dot"></span>
            Activa
          </span>
        </div>

        <!-- Dirección -->
        <div class="wc-addr-block">
          <p class="wc-addr-lbl">DIRECCIÓN</p>
          <div class="wc-addr-row">
            <span class="wc-addr mono">{address ?? '—'}</span>
            {#if address}
              <button class="icon-btn" on:click={copyAddress} title="Copiar dirección">
                {#if copied}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round"/></svg>
                {:else}
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
                {/if}
              </button>
            {/if}
          </div>
        </div>

        <!-- Red activa -->
        <div class="wc-net-block">
          <div class="wc-net-row">
            <div class="wc-net-info">
              <p class="wc-addr-lbl">RED ACTIVA</p>
              <p class="wc-net-name">{networkName(chainId)}</p>
            </div>
            <span class="wc-chain-id">Chain #{chainId}</span>
          </div>
        </div>

        <div class="wc-sep"></div>

        <!-- Saldo -->
        <div class="wc-balance-block">
          <div class="wc-balance-left">
            <p class="wc-addr-lbl">SALDO NATIVO</p>
            <p class="wc-balance-num">{Number(balance ?? 0).toFixed(6)}</p>
            <p class="wc-balance-sym">ETH / MATIC</p>
          </div>
          <button class="btn-refresh" on:click={handleRefreshBalance}>
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M23 4v6h-6M1 20v-6h6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
            Actualizar
          </button>
        </div>
      </div>

      <!-- Explorador mejorado -->
      {#if address}
        <div class="card explorer-card">
          <div class="exp-header">
            <div class="exp-icon">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="8" stroke="#a78bfa" stroke-width="1.8"/><path d="m21 21-4.35-4.35" stroke="#a78bfa" stroke-width="1.8" stroke-linecap="round"/></svg>
            </div>
            <div>
              <p class="exp-title">Explorador de Bloques</p>
              <p class="exp-net">{explorerName} · {networkName(chainId)}</p>
            </div>
          </div>

          <p class="exp-desc">Consulta transacciones, tokens y actividad on-chain de esta wallet.</p>

          <div class="exp-actions">
            <a href={explorerAddrUrl} target="_blank" rel="noopener noreferrer" class="exp-btn exp-btn-primary">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
              Ver en {explorerName}
            </a>
            <a href="{explorerAddrUrl}#tokentxns" target="_blank" rel="noopener noreferrer" class="exp-btn">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="1.8"/><path d="M12 8v4l3 3" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
              Tokens
            </a>
          </div>
        </div>
      {/if}
    </div>
  </div>
</div>

<!-- ══════════════════════════════════════════════════════════════════════════
     MODAL de tarjeta de identidad (clic en avatar)
═══════════════════════════════════════════════════════════════════════════ -->
{#if profileCardOpen}
  <!-- svelte-ignore a11y-click-events-have-key-events -->
  <!-- svelte-ignore a11y-no-static-element-interactions -->
  <div class="pc-overlay" on:click|self={() => profileCardOpen = false}>
    <div class="pc-modal" role="dialog" aria-modal="true">

      <!-- Botón cerrar -->
      <button class="pc-close" on:click={() => profileCardOpen = false} aria-label="Cerrar">
        <svg width="15" height="15" viewBox="0 0 24 24" fill="none"><path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
      </button>

      <!-- Fondo decorativo -->
      <div class="pc-bg" aria-hidden="true"></div>

      <!-- Avatar grande -->
      <div class="pc-avatar-wrap">
        <div class="pc-avatar">
          {#if profile.avatarUrl}
            <img src={profile.avatarUrl} alt={profile.name} class="avatar-img" />
          {:else}
            <span class="pc-initials">{initials}</span>
          {/if}
        </div>
        {#if profile.isVerified}
          <span class="pc-verified" title="Verificado">
            <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0 1 12 2.944a11.955 11.955 0 0 1-8.618 3.04A12.02 12.02 0 0 0 3 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" stroke="#fff" stroke-width="2.2" stroke-linecap="round"/></svg>
          </span>
        {/if}
      </div>

      <!-- Nombre + rol -->
      <div class="pc-identity">
        <h3 class="pc-name">{profile.name || 'Sin nombre'}</h3>
        {#if profile.role}
          <span class="pc-role">{profile.role}</span>
        {/if}
        {#if profile.location}
          <span class="pc-loc">
            <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="10" r="3" stroke="currentColor" stroke-width="1.8"/></svg>
            {profile.location}
          </span>
        {/if}
      </div>

      <!-- Bio -->
      {#if profile.bio}
        <p class="pc-bio">{profile.bio}</p>
      {/if}

      <!-- Detalles -->
      <div class="pc-details">
        {#if profile.email}
          <div class="pc-detail-row">
            <div class="pc-detail-icon">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="2" y="4" width="20" height="16" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7" stroke="currentColor" stroke-width="1.8"/></svg>
            </div>
            <div class="pc-detail-data">
              <span class="pc-detail-lbl">Email</span>
              <span class="pc-detail-val">{profile.email}</span>
            </div>
          </div>
        {/if}
        {#if profile.phoneNumber}
          <div class="pc-detail-row">
            <div class="pc-detail-icon">
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07A19.5 19.5 0 0 1 4.69 12a19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 3.62 1h3a2 2 0 0 1 2 1.72c.127.96.361 1.903.7 2.81a2 2 0 0 1-.45 2.11L7.91 8.6a16 16 0 0 0 6 6l.96-.96a2 2 0 0 1 2.11-.45c.907.339 1.85.573 2.81.7A2 2 0 0 1 22 16.92z" stroke="currentColor" stroke-width="1.8"/></svg>
            </div>
            <div class="pc-detail-data">
              <span class="pc-detail-lbl">Teléfono</span>
              <span class="pc-detail-val">{profile.phoneNumber}</span>
            </div>
          </div>
        {/if}
        <!-- Wallet -->
        <div class="pc-detail-row">
          <div class="pc-detail-icon">
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/><path d="M2 10h20" stroke="currentColor" stroke-width="1.8"/></svg>
          </div>
          <div class="pc-detail-data">
            <span class="pc-detail-lbl">Wallet</span>
            <span class="pc-detail-val mono pc-addr">{address ? `${address.slice(0,10)}…${address.slice(-8)}` : '—'}</span>
          </div>
        </div>
      </div>

      <!-- Redes sociales -->
      {#if profile.github || profile.linkedin || profile.youtube || profile.website}
        <div class="pc-socials">
          {#if profile.github}
            <a href={profile.github.startsWith('http') ? profile.github : `https://github.com/${profile.github}`} target="_blank" rel="noopener" class="pc-soc">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M9 19c-5 1.5-5-2.5-7-3m14 6v-3.87a3.37 3.37 0 0 0-.94-2.61c3.14-.35 6.44-1.54 6.44-7A5.44 5.44 0 0 0 20 4.77 5.07 5.07 0 0 0 19.91 1S18.73.65 16 2.48a13.38 13.38 0 0 0-7 0C6.27.65 5.09 1 5.09 1A5.07 5.07 0 0 0 5 4.77a5.44 5.44 0 0 0-1.5 3.78c0 5.42 3.3 6.61 6.44 7A3.37 3.37 0 0 0 9 18.13V22" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
            </a>
          {/if}
          {#if profile.linkedin}
            <a href={profile.linkedin.startsWith('http') ? profile.linkedin : `https://linkedin.com/in/${profile.linkedin}`} target="_blank" rel="noopener" class="pc-soc">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M16 8a6 6 0 0 1 6 6v7h-4v-7a2 2 0 0 0-2-2 2 2 0 0 0-2 2v7h-4v-7a6 6 0 0 1 6-6zM2 9h4v12H2z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><circle cx="4" cy="4" r="2" stroke="currentColor" stroke-width="1.8"/></svg>
            </a>
          {/if}
          {#if profile.youtube}
            <a href={profile.youtube.startsWith('http') ? profile.youtube : `https://youtube.com/@${profile.youtube}`} target="_blank" rel="noopener" class="pc-soc">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M22.54 6.42a2.78 2.78 0 0 0-1.95-1.96C18.88 4 12 4 12 4s-6.88 0-8.59.46A2.78 2.78 0 0 0 1.46 6.42 29 29 0 0 0 1 12a29 29 0 0 0 .46 5.58A2.78 2.78 0 0 0 3.41 19.6C5.12 20 12 20 12 20s6.88 0 8.59-.46a2.78 2.78 0 0 0 1.95-1.95A29 29 0 0 0 23 12a29 29 0 0 0-.46-5.58z" stroke="currentColor" stroke-width="1.8"/><polygon points="9.75,15.02 15.5,12 9.75,8.98 9.75,15.02" stroke="currentColor" stroke-width="1.8"/></svg>
            </a>
          {/if}
          {#if profile.website}
            <a href={profile.website.startsWith('http') ? profile.website : `https://${profile.website}`} target="_blank" rel="noopener" class="pc-soc">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="1.8"/><path d="M2 12h20M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z" stroke="currentColor" stroke-width="1.8"/></svg>
            </a>
          {/if}
        </div>
      {/if}

      <!-- Acciones -->
      <div class="pc-actions">
        <button class="pc-btn-edit" on:click={() => { profileCardOpen = false; openModal(); }}>
          <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
          Editar perfil
        </button>
      </div>
    </div>
  </div>
{/if}
{#if modalOpen}
  <!-- svelte-ignore a11y-click-events-have-key-events -->
  <!-- svelte-ignore a11y-no-static-element-interactions -->
  <div class="modal-overlay" on:click|self={closeModal}>
    <div class="modal" role="dialog" aria-modal="true" aria-labelledby="modal-title">

      <!-- Modal header -->
      <div class="modal-hdr">
        <div class="modal-hdr-left">
          <div class="modal-avatar">
            {#if avatarPreview}
              <img src={avatarPreview} alt="preview" class="avatar-img" on:error={() => avatarPreview = ''} />
            {:else}
              <span class="modal-avatar-initials">{initials}</span>
            {/if}
          </div>
          <div>
            <h3 id="modal-title" class="modal-title">
              {isNewProfile ? 'Crear perfil' : 'Editar perfil'}
            </h3>
            <p class="modal-subtitle">
              {isNewProfile ? 'Configura tu identidad en AlquilaPeru' : 'Actualiza tu información personal'}
            </p>
          </div>
        </div>
        <button class="modal-close" on:click={closeModal} aria-label="Cerrar">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        </button>
      </div>

      <!-- Modal body con scroll -->
      <div class="modal-body">

        <!-- Sección: datos personales -->
        <div class="modal-section">
          <p class="modal-sec-label">DATOS PERSONALES</p>
          <div class="edit-grid">
            <label class="ef-field">
              <span class="ef-label">Nombre completo</span>
              <input bind:value={draft.name} placeholder="Carlos Guerrero Almeyda" />
            </label>
            <label class="ef-field">
              <span class="ef-label">Rol / Cargo</span>
              <input bind:value={draft.role} placeholder="Propietario · Desarrollador Blockchain" />
            </label>
            <label class="ef-field">
              <span class="ef-label">Email</span>
              <input bind:value={draft.email} type="email" placeholder="tu@correo.pe" />
            </label>
            <label class="ef-field">
              <span class="ef-label">Teléfono</span>
              <input bind:value={draft.phoneNumber} type="tel" placeholder="+51 999 999 999" />
            </label>
            <label class="ef-field">
              <span class="ef-label">Ubicación</span>
              <input bind:value={draft.location} placeholder="Lima, Perú" />
            </label>
            <label class="ef-field ef-full">
              <span class="ef-label">Biografía</span>
              <textarea bind:value={draft.bio} rows="3" placeholder="Breve descripción profesional…"></textarea>
            </label>
          </div>
        </div>

        <!-- Sección: avatar -->
        <div class="modal-section">
          <p class="modal-sec-label">FOTO DE PERFIL</p>
          <div class="avatar-edit-row">
            <!-- Preview -->
            <div class="modal-avatar-lg">
              {#if avatarPreview}
                <img src={avatarPreview} alt="preview" class="avatar-img" on:error={() => avatarPreview = ''} />
              {:else}
                <span class="modal-avatar-initials-lg">{initials}</span>
              {/if}
              {#if avatarUploading}
                <div class="avatar-uploading-overlay">
                  <span class="g-spinner g-spinner-white"></span>
                </div>
              {/if}
            </div>

            <!-- Uploader -->
            <div class="avatar-upload-col">
              <!-- Input oculto -->
              <input
                bind:this={avatarFileInput}
                type="file"
                accept="image/jpeg,image/png,image/webp"
                class="avatar-file-input"
                id="avatar-file-input"
                on:change={handleAvatarFile}
                disabled={avatarUploading}
              />

              <!-- Zona de drop / botón -->
              <label for="avatar-file-input" class="avatar-dropzone" class:uploading={avatarUploading}>
                {#if avatarUploading}
                  <span class="g-spinner"></span>
                  <span class="adz-text">Subiendo… {avatarUploadProgress}%</span>
                {:else}
                  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" opacity="0.5"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><polyline points="17 8 12 3 7 8" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><line x1="12" y1="3" x2="12" y2="15" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
                  <span class="adz-text">Haz clic para seleccionar una imagen</span>
                  <span class="adz-hint">JPG, PNG o WebP · máx. 8 MB</span>
                {/if}
              </label>

              <!-- Barra de progreso -->
              {#if avatarUploading}
                <div class="avatar-progress-bar">
                  <div class="avatar-progress-fill" style="width:{avatarUploadProgress}%"></div>
                </div>
              {/if}

              <!-- Quitar foto actual -->
              {#if avatarPreview && !avatarUploading}
                <button class="avatar-remove-btn" type="button"
                  on:click={() => { draft.avatarUrl = ''; avatarPreview = ''; }}>
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                  Quitar foto
                </button>
              {/if}
            </div>
          </div>
        </div>

        <!-- Sección: redes -->
        <div class="modal-section">
          <p class="modal-sec-label">REDES SOCIALES</p>
          <div class="edit-grid">
            <label class="ef-field"><span class="ef-label">GitHub</span><input bind:value={draft.github} placeholder="tu_usuario" /></label>
            <label class="ef-field"><span class="ef-label">LinkedIn</span><input bind:value={draft.linkedin} placeholder="tu_perfil" /></label>
            <label class="ef-field"><span class="ef-label">YouTube</span><input bind:value={draft.youtube} placeholder="@tu_canal" /></label>
            <label class="ef-field"><span class="ef-label">Sitio web</span><input bind:value={draft.website} placeholder="alquilaperu.pe" /></label>
          </div>
        </div>

        <!-- Sección: notificaciones -->
        <div class="modal-section modal-section--last">
          <p class="modal-sec-label">NOTIFICACIONES</p>
          <div class="toggle-list">
            <div class="toggle-item">
              <div>
                <p class="toggle-label">Email</p>
                <p class="toggle-desc">Alertas de pagos y contratos por correo</p>
              </div>
              <button class="toggle-btn" class:active={draft.notifications?.email}
                on:click={() => draft.notifications = { ...draft.notifications, email: !draft.notifications?.email }}
                type="button" role="switch" aria-checked={draft.notifications?.email}>
                <span class="toggle-thumb"></span>
              </button>
            </div>
            <div class="toggle-item">
              <div>
                <p class="toggle-label">On-Chain</p>
                <p class="toggle-desc">Alertas de eventos registrados en blockchain</p>
              </div>
              <button class="toggle-btn" class:active={draft.notifications?.onChain}
                on:click={() => draft.notifications = { ...draft.notifications, onChain: !draft.notifications?.onChain }}
                type="button" role="switch" aria-checked={draft.notifications?.onChain}>
                <span class="toggle-thumb"></span>
              </button>
            </div>
          </div>
        </div>
      </div>

      <!-- Modal footer -->
      <div class="modal-footer">
        <button class="btn-cancel" on:click={closeModal} disabled={saving}>Cancelar</button>
        <button class="btn-save" on:click={handleSave} disabled={saving}>
          {#if saving}
            <span class="g-spinner"></span> Guardando…
          {:else}
            <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z" stroke="currentColor" stroke-width="2"/><polyline points="17,21 17,13 7,13 7,21" stroke="currentColor" stroke-width="2"/><polyline points="7,3 7,8 15,8" stroke="currentColor" stroke-width="2"/></svg>
            {isNewProfile ? 'Crear perfil' : 'Guardar cambios'}
          {/if}
        </button>
      </div>
    </div>
  </div>
{/if}

<!-- ══════════════════════════════════════════════════════════════════════════ -->
<style>
  .perfil-root { display:flex; flex-direction:column; gap:20px; }

  /* ── Cabecera ── */
  .page-hdr { display:flex; align-items:flex-start; justify-content:space-between; gap:12px; flex-wrap:wrap; }
  .page-label { font-size:10px; letter-spacing:.1em; text-transform:uppercase; color:var(--text-muted); margin-bottom:4px; }
  .page-title { font-size:26px; font-weight:900; letter-spacing:-.025em; color:var(--text-primary); margin:0; }
  .hdr-actions { display:flex; align-items:center; gap:10px; flex-wrap:wrap; }

  .verified-badge, .save-ok {
    display:inline-flex; align-items:center; gap:5px; font-size:11px; font-weight:600;
    color:var(--green); background:rgba(34,197,94,.08); border:1px solid rgba(34,197,94,.22);
    padding:5px 12px; border-radius:999px;
  }
  .load-error { font-size:12px; color:#f87171; }

  .btn-edit {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); font-size:13px; font-weight:500;
    padding:8px 18px; border-radius:var(--radius-md); cursor:pointer;
    transition:color .2s, border-color .2s, background .2s;
  }
  .btn-edit:hover { color:var(--green); border-color:rgba(34,197,94,.3); background:rgba(34,197,94,.04); }

  /* ── Layout ── */
  .perfil-layout { display:grid; grid-template-columns:1.5fr 1fr; gap:16px; align-items:start; }
  .left-col  { display:flex; flex-direction:column; gap:12px; }
  .right-col { display:flex; flex-direction:column; gap:12px; }

  /* ── Card base ── */
  .card { background:var(--bg-card); border:1px solid var(--border); border-radius:var(--radius-xl); padding:20px 22px; }
  .sec-label { font-size:9px; letter-spacing:.12em; text-transform:uppercase; color:var(--text-muted); margin-bottom:14px; display:block; }

  /* ── Hero ── */
  .profile-hero { padding:0; overflow:hidden; position:relative; }
  .hero-bg { position:absolute; inset:0; background:linear-gradient(135deg, rgba(34,197,94,.06) 0%, transparent 60%); pointer-events:none; }
  .hero-body { position:relative; z-index:1; display:flex; align-items:center; gap:20px; padding:24px; }
  .avatar-wrap { position:relative; flex-shrink:0; }

  /* Avatar convertido en botón clickeable */
  .avatar-btn {
    width:84px; height:84px; border-radius:50%; flex-shrink:0; cursor:pointer;
    background:linear-gradient(135deg, rgba(34,197,94,.25), rgba(34,197,94,.08));
    border:2px solid rgba(34,197,94,.35);
    display:flex; align-items:center; justify-content:center; overflow:hidden;
    box-shadow:0 0 0 4px rgba(34,197,94,.08);
    position:relative; padding:0; transition:box-shadow .2s, transform .2s;
  }
  .avatar-btn:hover { box-shadow:0 0 0 6px rgba(34,197,94,.18); transform:scale(1.03); }
  .avatar-btn:hover .avatar-zoom-hint { opacity:1; }

  /* Hint de zoom que aparece al hover */
  .avatar-zoom-hint {
    position:absolute; inset:0; border-radius:50%;
    background:rgba(0,0,0,.45);
    display:flex; align-items:center; justify-content:center;
    color:#fff; opacity:0; transition:opacity .2s;
  }
  .avatar-img { width:100%; height:100%; object-fit:cover; }
  .avatar-initials { font-size:28px; font-weight:900; color:var(--green); }
  .avatar-verified {
    position:absolute; bottom:2px; right:2px; width:20px; height:20px; border-radius:50%;
    background:var(--green); border:2px solid var(--bg-card);
    display:flex; align-items:center; justify-content:center;
  }
  .hero-info { display:flex; flex-direction:column; gap:5px; }
  .hero-name { font-size:20px; font-weight:800; letter-spacing:-.02em; color:var(--text-primary); margin:0; line-height:1.2; }
  .hero-role { font-size:12px; color:var(--green); font-weight:500; }
  .hero-loc  { display:inline-flex; align-items:center; gap:4px; font-size:12px; color:var(--text-muted); }
  .no-data   { font-size:13px; color:var(--text-muted); }
  .inline-link { background:none; border:none; color:var(--green); cursor:pointer; font-size:13px; padding:0; }

  /* ── Bio, Contacto, Notif ── */
  .bio-text { font-size:13px; color:var(--text-secondary); line-height:1.75; margin:0; }
  .contact-list { display:flex; flex-direction:column; gap:12px; }
  .contact-row  { display:flex; align-items:center; gap:12px; }
  .contact-icon {
    width:32px; height:32px; border-radius:var(--radius-md); flex-shrink:0;
    background:var(--bg-elevated); border:1px solid var(--border);
    display:flex; align-items:center; justify-content:center; color:var(--text-muted);
  }
  .contact-data { display:flex; flex-direction:column; gap:1px; }
  .contact-lbl  { font-size:10px; letter-spacing:.06em; text-transform:uppercase; color:var(--text-muted); }
  .contact-val  { font-size:13px; color:var(--text-primary); font-weight:500; }
  .empty-hint   { font-size:12px; color:var(--text-muted); }
  .social-sep   { height:1px; background:var(--border); margin:14px 0; }
  .social-row   { display:flex; gap:7px; flex-wrap:wrap; }
  .soc-pill {
    display:inline-flex; align-items:center; gap:6px; font-size:12px; font-weight:500;
    color:var(--text-secondary); background:var(--bg-elevated);
    border:1px solid var(--border); padding:5px 12px; border-radius:var(--radius-md);
    transition:color .2s, border-color .2s, background .2s;
  }
  .soc-pill:hover { color:var(--green); border-color:rgba(34,197,94,.3); background:rgba(34,197,94,.04); }
  .notif-list { display:flex; flex-direction:column; }
  .notif-row  { display:flex; align-items:center; justify-content:space-between; padding:10px 0; border-bottom:1px solid var(--border); }
  .notif-row:last-child { border-bottom:none; padding-bottom:0; }
  .notif-info { display:flex; align-items:center; gap:9px; color:var(--text-secondary); font-size:13px; }
  .notif-badge {
    font-size:11px; font-weight:600; padding:3px 10px; border-radius:999px;
    background:var(--bg-elevated); color:var(--text-muted); border:1px solid var(--border);
  }
  .notif-badge.on { background:rgba(34,197,94,.08); color:var(--green); border-color:rgba(34,197,94,.22); }

  /* ── Wallet Card mejorada ── */
  .wallet-card { display:flex; flex-direction:column; gap:0; padding:0; overflow:hidden; }

  .wc-header {
    display:flex; align-items:center; justify-content:space-between;
    padding:18px 20px 16px;
    background:linear-gradient(135deg, rgba(34,197,94,.07) 0%, transparent 70%);
    border-bottom:1px solid var(--border);
  }
  .wc-header-left { display:flex; align-items:center; gap:12px; }
  .wc-icon {
    width:40px; height:40px; border-radius:var(--radius-md); flex-shrink:0;
    background:rgba(34,197,94,.1); border:1px solid rgba(34,197,94,.22);
    display:flex; align-items:center; justify-content:center;
  }
  .wc-title    { font-size:14px; font-weight:700; color:var(--text-primary); margin:0 0 2px; }
  .wc-subtitle { font-size:11px; color:var(--text-muted); margin:0; }
  .wc-status   {
    display:inline-flex; align-items:center; gap:5px;
    font-size:11px; font-weight:600; color:var(--green);
    background:rgba(34,197,94,.08); border:1px solid rgba(34,197,94,.2);
    padding:4px 10px; border-radius:999px;
  }
  .nc-dot { width:6px; height:6px; border-radius:50%; background:var(--green); animation:pulse-green 2s infinite; flex-shrink:0; }

  .wc-addr-block { padding:16px 20px 0; }
  .wc-addr-lbl { font-size:9px; letter-spacing:.1em; text-transform:uppercase; color:var(--text-muted); margin-bottom:5px; }
  .wc-addr-row { display:flex; align-items:flex-start; gap:8px; }
  .wc-addr { font-size:11px; color:var(--text-primary); word-break:break-all; line-height:1.6; font-family:'Courier New',monospace; flex:1; }

  .icon-btn {
    background:var(--bg-elevated); border:1px solid var(--border); color:var(--text-muted);
    padding:6px; border-radius:var(--radius-sm); display:flex; align-items:center;
    cursor:pointer; transition:color .2s; flex-shrink:0;
  }
  .icon-btn:hover { color:var(--green); }

  .wc-net-block { padding:14px 20px 0; }
  .wc-net-row   { display:flex; align-items:flex-end; justify-content:space-between; gap:12px; }
  .wc-net-name  { font-size:14px; font-weight:700; color:var(--text-primary); margin:4px 0 0; }
  .wc-chain-id  {
    font-size:11px; color:var(--text-muted); font-family:'Courier New',monospace;
    background:var(--bg-elevated); border:1px solid var(--border);
    padding:3px 10px; border-radius:999px; white-space:nowrap;
  }

  .wc-sep { height:1px; background:var(--border); margin:16px 0 0; }

  .wc-balance-block {
    display:flex; align-items:center; justify-content:space-between; gap:12px;
    padding:16px 20px 20px;
  }
  .wc-balance-num { font-size:28px; font-weight:900; letter-spacing:-.03em; color:var(--text-primary); line-height:1; }
  .wc-balance-sym { font-size:11px; color:var(--text-muted); margin-top:4px; }
  .btn-refresh {
    display:inline-flex; align-items:center; gap:6px;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); font-size:12px;
    padding:8px 14px; border-radius:var(--radius-md); cursor:pointer; transition:color .2s, border-color .2s;
  }
  .btn-refresh:hover { color:var(--green); border-color:rgba(34,197,94,.3); }

  /* ── Explorador mejorado ── */
  .explorer-card { display:flex; flex-direction:column; gap:14px; padding:0; overflow:hidden; }

  .exp-header {
    display:flex; align-items:center; gap:12px;
    padding:18px 20px 16px;
    background:linear-gradient(135deg, rgba(167,139,250,.06) 0%, transparent 70%);
    border-bottom:1px solid var(--border);
  }
  .exp-icon {
    width:40px; height:40px; border-radius:var(--radius-md); flex-shrink:0;
    background:rgba(167,139,250,.1); border:1px solid rgba(167,139,250,.2);
    display:flex; align-items:center; justify-content:center;
  }
  .exp-title { font-size:14px; font-weight:700; color:var(--text-primary); margin:0 0 2px; }
  .exp-net   { font-size:11px; color:var(--text-muted); margin:0; }

  .exp-desc { font-size:12px; color:var(--text-muted); line-height:1.55; margin:0; padding:0 20px; }

  .exp-actions { display:flex; gap:8px; padding:0 20px 20px; flex-wrap:wrap; }
  .exp-btn {
    display:inline-flex; align-items:center; gap:6px; font-size:12px; font-weight:500;
    padding:8px 14px; border-radius:var(--radius-md);
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); transition:color .2s, border-color .2s, background .2s;
  }
  .exp-btn:hover { color:var(--text-primary); border-color:var(--border-light); }
  .exp-btn-primary {
    background:rgba(167,139,250,.08); border-color:rgba(167,139,250,.25); color:#a78bfa;
  }
  .exp-btn-primary:hover { background:rgba(167,139,250,.14); border-color:rgba(167,139,250,.4); color:#c4b5fd; }

  /* ══ MODAL ══ */
  .modal-overlay {
    position:fixed; inset:0; z-index:200;
    background:rgba(0,0,0,.72); backdrop-filter:blur(6px);
    display:flex; align-items:center; justify-content:center;
    padding:20px; animation:fadeIn .15s ease;
  }
  @keyframes fadeIn { from{opacity:0} to{opacity:1} }

  .modal {
    background:#141414; border:1px solid rgba(255,255,255,.08);
    border-radius:20px; width:100%; max-width:620px;
    max-height:90vh; display:flex; flex-direction:column;
    box-shadow:0 32px 80px rgba(0,0,0,.7);
    animation:slideUp .2s ease;
  }
  @keyframes slideUp { from{transform:translateY(16px);opacity:0} to{transform:translateY(0);opacity:1} }

  /* Header del modal */
  .modal-hdr {
    display:flex; align-items:center; justify-content:space-between; gap:14px;
    padding:20px 24px; border-bottom:1px solid rgba(255,255,255,.07);
    flex-shrink:0;
  }
  .modal-hdr-left { display:flex; align-items:center; gap:14px; }
  .modal-avatar {
    width:52px; height:52px; border-radius:50%; flex-shrink:0;
    background:linear-gradient(135deg, rgba(34,197,94,.25), rgba(34,197,94,.08));
    border:2px solid rgba(34,197,94,.3);
    display:flex; align-items:center; justify-content:center; overflow:hidden;
  }
  .modal-avatar-initials { font-size:18px; font-weight:900; color:var(--green); }
  .modal-title    { font-size:17px; font-weight:800; color:var(--text-primary); margin:0 0 2px; letter-spacing:-.01em; }
  .modal-subtitle { font-size:12px; color:var(--text-muted); margin:0; }
  .modal-close {
    width:32px; height:32px; border-radius:50%;
    background:rgba(255,255,255,.05); border:1px solid rgba(255,255,255,.1);
    color:var(--text-muted); display:flex; align-items:center; justify-content:center;
    cursor:pointer; flex-shrink:0; transition:color .2s, background .2s;
  }
  .modal-close:hover { color:var(--text-primary); background:rgba(255,255,255,.1); }

  /* Body con scroll */
  .modal-body { overflow-y:auto; flex:1; padding:0 24px; }
  .modal-body::-webkit-scrollbar { width:4px; }
  .modal-body::-webkit-scrollbar-thumb { background:rgba(255,255,255,.12); border-radius:2px; }

  .modal-section { padding:20px 0; border-bottom:1px solid rgba(255,255,255,.06); }
  .modal-section--last { border-bottom:none; }
  .modal-sec-label { font-size:9px; letter-spacing:.12em; text-transform:uppercase; color:var(--text-muted); margin-bottom:14px; display:block; }

  /* Footer fijo */
  .modal-footer {
    display:flex; align-items:center; justify-content:flex-end; gap:10px;
    padding:16px 24px; border-top:1px solid rgba(255,255,255,.07); flex-shrink:0;
  }

  /* ── Campos del formulario ── */
  .edit-grid  { display:grid; grid-template-columns:1fr 1fr; gap:12px; }
  .ef-field   { display:flex; flex-direction:column; gap:5px; }
  .ef-field.ef-full { grid-column:span 2; }
  .ef-label   { font-size:10px; letter-spacing:.06em; text-transform:uppercase; color:var(--text-muted); }
  .ef-hint    { font-size:11px; color:var(--text-muted); }
  .ef-field input, .ef-field textarea {
    background:rgba(255,255,255,.04); border:1px solid rgba(255,255,255,.1);
    color:var(--text-primary); font-family:inherit; font-size:13px;
    padding:9px 12px; border-radius:var(--radius-md); outline:none;
    transition:border-color .2s; resize:vertical;
  }
  .ef-field input:focus, .ef-field textarea:focus { border-color:rgba(34,197,94,.5); background:rgba(34,197,94,.03); }
  .ef-field input::placeholder, .ef-field textarea::placeholder { color:var(--text-faint); }

  .avatar-edit-row { display:flex; gap:16px; align-items:flex-start; }
  .modal-avatar-lg {
    width:72px; height:72px; border-radius:50%; flex-shrink:0;
    background:linear-gradient(135deg, rgba(34,197,94,.25), rgba(34,197,94,.08));
    border:2px solid rgba(34,197,94,.3);
    display:flex; align-items:center; justify-content:center; overflow:hidden;
    position:relative;
  }
  .modal-avatar-initials-lg { font-size:24px; font-weight:900; color:var(--green); }

  /* Overlay de carga sobre el avatar */
  .avatar-uploading-overlay {
    position:absolute; inset:0; border-radius:50%;
    background:rgba(0,0,0,.55);
    display:flex; align-items:center; justify-content:center;
  }

  /* Columna del uploader */
  .avatar-upload-col { flex:1; display:flex; flex-direction:column; gap:8px; }

  /* Input oculto */
  .avatar-file-input { display:none; }

  /* Zona clickeable */
  .avatar-dropzone {
    display:flex; flex-direction:column; align-items:center; justify-content:center; gap:6px;
    border:1.5px dashed rgba(255,255,255,.15); border-radius:var(--radius-lg);
    padding:20px 16px; cursor:pointer; text-align:center;
    background:rgba(255,255,255,.02);
    transition:border-color .2s, background .2s;
  }
  .avatar-dropzone:hover:not(.uploading) { border-color:rgba(34,197,94,.4); background:rgba(34,197,94,.04); }
  .avatar-dropzone.uploading { cursor:not-allowed; opacity:.7; }

  .adz-text { font-size:13px; color:var(--text-secondary); font-weight:500; }
  .adz-hint { font-size:11px; color:var(--text-muted); }

  /* Barra de progreso */
  .avatar-progress-bar {
    height:3px; border-radius:999px;
    background:rgba(255,255,255,.1); overflow:hidden;
  }
  .avatar-progress-fill {
    height:100%; background:var(--green); border-radius:999px;
    transition:width .2s ease;
  }

  /* Botón quitar foto */
  .avatar-remove-btn {
    display:inline-flex; align-items:center; gap:5px; align-self:flex-start;
    background:none; border:none; color:var(--text-muted);
    font-size:11px; cursor:pointer; padding:0;
    transition:color .2s;
  }
  .avatar-remove-btn:hover { color:#f87171; }

  /* Toggles */
  .toggle-list { display:flex; flex-direction:column; gap:0; }
  .toggle-item { display:flex; align-items:center; justify-content:space-between; gap:16px; padding:12px 0; border-bottom:1px solid rgba(255,255,255,.06); }
  .toggle-item:last-child { border-bottom:none; padding-bottom:0; }
  .toggle-label { font-size:13px; color:var(--text-primary); font-weight:500; margin:0 0 2px; }
  .toggle-desc  { font-size:11px; color:var(--text-muted); margin:0; }
  .toggle-btn {
    width:44px; height:24px; border-radius:999px; border:none; cursor:pointer;
    background:rgba(255,255,255,.12); position:relative; flex-shrink:0; transition:background .2s;
  }
  .toggle-btn.active { background:var(--green); }
  .toggle-thumb {
    position:absolute; top:3px; left:3px; width:18px; height:18px;
    border-radius:50%; background:#fff; transition:left .2s; box-shadow:0 1px 3px rgba(0,0,0,.3);
  }
  .toggle-btn.active .toggle-thumb { left:23px; }

  /* Botones del footer */
  .btn-save {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:700;
    padding:10px 22px; border-radius:var(--radius-md); border:none; cursor:pointer; transition:background .2s;
  }
  .btn-save:disabled { opacity:.6; cursor:not-allowed; }
  .btn-save:not(:disabled):hover { background:var(--green-light); }
  .btn-cancel {
    display:inline-flex; align-items:center;
    background:rgba(255,255,255,.05); border:1px solid rgba(255,255,255,.1);
    color:var(--text-secondary); font-size:13px;
    padding:10px 18px; border-radius:var(--radius-md); cursor:pointer; transition:color .2s, background .2s;
  }
  .btn-cancel:hover { color:var(--text-primary); background:rgba(255,255,255,.08); }
  .btn-cancel:disabled { opacity:.5; cursor:not-allowed; }

  .g-spinner {
    display:inline-block; width:13px; height:13px;
    border:2px solid rgba(0,0,0,.15); border-top-color:#000;
    border-radius:50%; animation:spin .7s linear infinite;
  }
  .g-spinner-white {
    border-color:rgba(255,255,255,.2); border-top-color:#fff;
  }
  @keyframes spin { to{transform:rotate(360deg)} }

  .mono { font-family:'Courier New',monospace; }

  /* ══ MODAL TARJETA DE PERFIL ══ */
  .pc-overlay {
    position:fixed; inset:0; z-index:300;
    background:rgba(0,0,0,.78); backdrop-filter:blur(8px);
    display:flex; align-items:center; justify-content:center;
    padding:20px; animation:fadeIn .15s ease;
  }

  .pc-modal {
    position:relative; overflow:hidden;
    background:#111; border:1px solid rgba(255,255,255,.09);
    border-radius:24px; width:100%; max-width:360px;
    display:flex; flex-direction:column; align-items:center;
    padding:40px 28px 28px;
    box-shadow:0 40px 100px rgba(0,0,0,.8);
    animation:slideUp .22s ease;
    text-align:center;
  }

  .pc-bg {
    position:absolute; top:-60px; left:50%; transform:translateX(-50%);
    width:280px; height:200px; border-radius:50%;
    background:radial-gradient(circle, rgba(34,197,94,.12) 0%, transparent 70%);
    pointer-events:none;
  }

  .pc-close {
    position:absolute; top:14px; right:14px;
    width:30px; height:30px; border-radius:50%;
    background:rgba(255,255,255,.06); border:1px solid rgba(255,255,255,.1);
    color:var(--text-muted); display:flex; align-items:center; justify-content:center;
    cursor:pointer; transition:color .2s, background .2s; z-index:1;
  }
  .pc-close:hover { color:var(--text-primary); background:rgba(255,255,255,.12); }

  .pc-avatar-wrap { position:relative; margin-bottom:16px; z-index:1; }
  .pc-avatar {
    width:110px; height:110px; border-radius:50%;
    background:linear-gradient(135deg, rgba(34,197,94,.3), rgba(34,197,94,.08));
    border:3px solid rgba(34,197,94,.4);
    display:flex; align-items:center; justify-content:center; overflow:hidden;
    box-shadow:0 0 0 6px rgba(34,197,94,.08), 0 16px 40px rgba(0,0,0,.5);
  }
  .pc-initials { font-size:40px; font-weight:900; color:var(--green); }
  .pc-verified {
    position:absolute; bottom:4px; right:4px;
    width:24px; height:24px; border-radius:50%;
    background:var(--green); border:2.5px solid #111;
    display:flex; align-items:center; justify-content:center;
  }

  .pc-identity { display:flex; flex-direction:column; align-items:center; gap:6px; z-index:1; width:100%; }
  .pc-name     { font-size:20px; font-weight:900; letter-spacing:-.02em; color:var(--text-primary); margin:0; line-height:1.2; }
  .pc-role     { font-size:13px; color:var(--green); font-weight:500; }
  .pc-loc      { display:inline-flex; align-items:center; gap:4px; font-size:12px; color:var(--text-muted); }

  .pc-bio {
    font-size:12.5px; color:var(--text-muted); line-height:1.65;
    margin:14px 0 0; max-width:300px; z-index:1;
  }

  .pc-details {
    width:100%; margin-top:18px;
    background:rgba(255,255,255,.04); border:1px solid rgba(255,255,255,.08);
    border-radius:var(--radius-lg); overflow:hidden; z-index:1;
  }
  .pc-detail-row {
    display:flex; align-items:center; gap:12px;
    padding:11px 16px; border-bottom:1px solid rgba(255,255,255,.06);
  }
  .pc-detail-row:last-child { border-bottom:none; }
  .pc-detail-icon {
    width:30px; height:30px; border-radius:var(--radius-sm); flex-shrink:0;
    background:rgba(255,255,255,.06); border:1px solid rgba(255,255,255,.08);
    display:flex; align-items:center; justify-content:center; color:var(--text-muted);
  }
  .pc-detail-data { display:flex; flex-direction:column; gap:1px; text-align:left; min-width:0; }
  .pc-detail-lbl  { font-size:9px; letter-spacing:.1em; text-transform:uppercase; color:var(--text-muted); }
  .pc-detail-val  { font-size:13px; color:var(--text-primary); font-weight:500; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
  .pc-addr        { font-size:11px !important; font-family:'Courier New',monospace; }

  .pc-socials { display:flex; align-items:center; gap:8px; margin-top:16px; z-index:1; }
  .pc-soc {
    width:36px; height:36px; border-radius:var(--radius-md);
    background:rgba(255,255,255,.06); border:1px solid rgba(255,255,255,.1);
    display:flex; align-items:center; justify-content:center;
    color:var(--text-muted); transition:color .2s, border-color .2s, background .2s;
  }
  .pc-soc:hover { color:var(--green); border-color:rgba(34,197,94,.3); background:rgba(34,197,94,.08); }

  .pc-actions { margin-top:18px; z-index:1; width:100%; }
  .pc-btn-edit {
    display:inline-flex; align-items:center; justify-content:center; gap:7px; width:100%;
    background:rgba(34,197,94,.1); border:1px solid rgba(34,197,94,.25);
    color:var(--green); font-size:13px; font-weight:600;
    padding:10px 20px; border-radius:var(--radius-md); cursor:pointer;
    transition:background .2s, border-color .2s;
  }
  .pc-btn-edit:hover { background:rgba(34,197,94,.18); border-color:rgba(34,197,94,.4); }

  /* Hover hint del avatar clickeable */
  .avatar-btn {
    width:84px; height:84px; border-radius:50%; flex-shrink:0; cursor:pointer;
    background:linear-gradient(135deg, rgba(34,197,94,.25), rgba(34,197,94,.08));
    border:2px solid rgba(34,197,94,.35);
    display:flex; align-items:center; justify-content:center; overflow:hidden;
    box-shadow:0 0 0 4px rgba(34,197,94,.08);
    position:relative; padding:0; transition:box-shadow .2s, transform .2s;
  }
  .avatar-btn:hover { box-shadow:0 0 0 6px rgba(34,197,94,.18); transform:scale(1.03); }
  .avatar-btn:hover .avatar-zoom-hint { opacity:1; }

  .avatar-zoom-hint {
    position:absolute; inset:0; border-radius:50%;
    background:rgba(0,0,0,.45);
    display:flex; align-items:center; justify-content:center;
    color:#fff; opacity:0; transition:opacity .2s;
  }

  @media (max-width:900px) {
    .perfil-layout { grid-template-columns:1fr; }
    .edit-grid { grid-template-columns:1fr; }
    .ef-field.ef-full { grid-column:1; }
    .avatar-edit-row { flex-direction:column; }
    .modal { max-width:100%; margin:0; border-radius:16px 16px 0 0; align-self:flex-end; max-height:95vh; }
    .pc-modal { max-width:100%; }
  }
</style>