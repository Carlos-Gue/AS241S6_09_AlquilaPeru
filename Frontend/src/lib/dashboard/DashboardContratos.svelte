<script>
  import { onMount, onDestroy }         from 'svelte';
  import { walletState, getEip1193 }    from '../stores/wallet.js';
  import { toast }                      from '../stores/toast.js';
  import {
    getContracts, createContract, updateContractStatus,
    getProperties, createPayment, signContract,
    updateProperty, deleteContract,
  }                                     from '../services/backendApi.js';
  import { processAndUploadPdf, fileUrl, validatePdfFile } from '../services/fileService.js';
  import Modal                          from '../Modal.svelte';
  import { localDateToday, formatDate } from '../utils/dates.js';
  import {
    validateName, validateNumber, validateWallet,
    validateDateNotPast, validateDateRange, validateDueBetween,
    sanitizeName, sanitizeNumber,
  }                                     from '../utils/validators.js';
  import { getProfile }                 from '../services/backendApi.js';

  $: chainId = $walletState.chainId;
  $: address = $walletState.address;

  // ─── Estado ───────────────────────────────────────────────────────────────
  let contracts    = [];
  let properties   = [];
  let selected     = null;
  let loading      = true;
  let apiError     = '';
  let profileName  = '';
  let copied       = false;

  // Modal nuevo contrato
  let showForm     = false;
  let formDirty    = false;

  // Modal editar contrato
  let showEdit     = false;
  let editContract = null;

  // Modal eliminar/cancelar
  let showDelete   = false;
  let deletingId   = null;
  let deleting     = false;

  // Polling para ver cambios de la otra parte
  let pollInterval = null;

  const PROFILE_KEY = 'alquilaperu_profile';
  const TODAY = localDateToday();

  onMount(async () => {
    try {
      const prof = localStorage.getItem(PROFILE_KEY);
      if (prof) profileName = JSON.parse(prof).name ?? '';
    } catch (_) {}
    if (!profileName && address) {
      const p = await getProfile(address).catch(() => null);
      if (p?.name) profileName = p.name;
    }
    fOwner = profileName;
    await loadData();
    // Polling cada 10 s para actualización de firmas de la otra parte
    pollInterval = setInterval(async () => {
      if (!address) return;
      try {
        const fresh = await getContracts(address);
        contracts = fresh;
        if (selected) {
          const upd = fresh.find(c => c.contractId === selected.contractId);
          if (upd) selected = upd;
        }
      } catch (_) {}
    }, 10_000);
  });

  onDestroy(() => { if (pollInterval) clearInterval(pollInterval); });

  $: if (address) loadData();

  async function loadData() {
    if (!address) { loading = false; return; }
    loading = true; apiError = '';
    try {
      [contracts, properties] = await Promise.all([
        getContracts(address),
        getProperties(address),
      ]);
      selected = selected
        ? (contracts.find(c => c.contractId === selected.contractId) ?? contracts[0] ?? null)
        : (contracts[0] ?? null);
    } catch (e) {
      apiError = 'No se pudieron cargar los contratos.';
      console.error(e);
    } finally { loading = false; }
  }

  $: selectedProp = properties.find(p => p.propertyId === fPropId) ?? null;

  // ─── Status config ────────────────────────────────────────────────────────
  const CONTRACT_STATUS = {
    PENDING_SIGNATURE: { cls: 'badge-warning', label: 'Pendiente de firma', icon: '⏳' },
    PARTIALLY_SIGNED:  { cls: 'badge-info',    label: 'Firmado parcialmente', icon: '✍️' },
    ACTIVE:            { cls: 'badge-success', label: 'Activo',              icon: '✅' },
    TERMINATED:        { cls: 'badge-neutral', label: 'Finalizado',          icon: '🏁' },
    CANCELLED:         { cls: 'badge-danger',  label: 'Cancelado',           icon: '❌' },
    // legacy
    active:   { cls: 'badge-success', label: 'Activo',    icon: '✅' },
    pending:  { cls: 'badge-warning', label: 'Pendiente', icon: '⏳' },
    expired:  { cls: 'badge-neutral', label: 'Finalizado',icon: '🏁' },
  };
  const SCHEDULE_STATUS = {
    PENDING: { cls: 'sched-pending', label: 'Pendiente' },
    PAID:    { cls: 'sched-paid',    label: 'Pagado'    },
    OVERDUE: { cls: 'sched-pending', label: 'Vencido'   },
  };

  function contractStatus(c) { return CONTRACT_STATUS[c?.status] ?? CONTRACT_STATUS.pending; }

  $: schedulePaid    = (selected?.paymentSchedule ?? []).filter(s => s.status === 'PAID').length;
  $: scheduleTotal   = (selected?.paymentSchedule ?? []).length;
  $: schedulePaidPct = scheduleTotal > 0 ? Math.round((schedulePaid / scheduleTotal) * 100) : 0;

  // Rol del usuario en el contrato seleccionado
  $: isOwner  = selected && address &&
                selected.walletAddress?.toLowerCase() === address?.toLowerCase();
  $: isTenant = selected && address &&
                selected.tenantWallet?.toLowerCase() === address?.toLowerCase();
  $: ownerSigned  = !!selected?.ownerSignature;
  $: tenantSigned = !!selected?.tenantSignature;
  $: canOwnerSign  = isOwner  && !ownerSigned  && selected?.status !== 'ACTIVE';
  $: canTenantSign = isTenant && !tenantSigned && selected?.status !== 'ACTIVE';

  // ─── Helpers ─────────────────────────────────────────────────────────────
  function networkName(id) {
    const m = { 1:'Ethereum', 137:'Polygon', 80001:'Mumbai', 80002:'Amoy',
      11155111:'Sepolia', 560048:'Hoodi', 57057:'zkSYS', 97:'BSC Testnet' };
    return m[id] ?? `Chain ${id}`;
  }
  function getExplorerTx(network, hash) {
    const m = {
      'Ethereum':`https://etherscan.io/tx/${hash}`,
      'Polygon':`https://polygonscan.com/tx/${hash}`,
      'Sepolia':`https://sepolia.etherscan.io/tx/${hash}`,
      'Hoodi':`https://hoodi.etherscan.io/tx/${hash}`,
      'zkSYS':`https://explorer-zk.tanenbaum.io/tx/${hash}`,
      'zkSYS Testnet':`https://explorer-zk.tanenbaum.io/tx/${hash}`,
    };
    return m[network] ?? `https://blockscan.com/tx/${hash}`;
  }
  function qrUrl(hash, network) {
    return `https://api.qrserver.com/v1/create-qr-code/?size=120x120&bgcolor=ffffff&color=06210f&data=${encodeURIComponent(getExplorerTx(network ?? 'Polygon', hash))}`;
  }
  async function copyHash(text) {
    await navigator.clipboard.writeText(text ?? '');
    copied = true; setTimeout(() => (copied = false), 1800);
    toast.success('Copiado al portapapeles');
  }
  function fmtDate(dateStr) {
    if (!dateStr || dateStr === '—') return '—';
    return formatDate(dateStr);
  }

  // ══════════════════════════════════════════════════════════════════════════
  // FORM FIELDS — NUEVO CONTRATO (modal)
  // ══════════════════════════════════════════════════════════════════════════
  let fPropId        = '';
  let fOwner         = '';
  let fCounterparty  = '';
  let fTenantWallet  = '';
  let fType          = 'Alquiler';
  let fStart         = TODAY;
  let fEnd           = '';
  let fDue           = '';
  let fAmount        = '';
  let fDeposit       = '';
  let fContractFile  = '';
  let fFormError     = '';
  let fRegistering   = false;

  // PDF upload
  let pdfFile        = null;
  let pdfUploading   = false;
  let pdfProgress    = 0;
  let pdfFileId      = null;
  let pdfSha256      = null;
  let pdfError       = '';

  // Compraventa extras
  let fSalePrice     = '';
  let fAdvance       = '';
  let fPaymentMode   = 'Contado';
  let fInstallments  = '';

  $: isAlquiler = fType === 'Alquiler';
  $: lblCounterparty = isAlquiler ? 'Inquilino / Comprador' : 'Comprador';
  $: availableProps = properties.filter(p => p.status === 'available');

  // Auto-completar al elegir propiedad
  $: if (selectedProp) {
    fOwner = selectedProp.owner ?? profileName;
    if (selectedProp.modalidad === 'Alquiler') fType = 'Alquiler';
    if (selectedProp.modalidad === 'Compraventa') fType = 'Compraventa';
    if (fType === 'Alquiler') {
      if (selectedProp.priceUsd) fAmount = String(selectedProp.priceUsd);
      if (selectedProp.securityDeposit) fDeposit = String(selectedProp.securityDeposit);
      else if (selectedProp.priceUsd)   fDeposit = String(selectedProp.priceUsd * 2);
    } else {
      if (selectedProp.salePriceUsd) fSalePrice = String(selectedProp.salePriceUsd);
    }
    formDirty = true;
  }

  // Botón del formulario
  $: btnLabel = isAlquiler
      ? 'Registrar contrato + cronograma'
      : (fPaymentMode === 'Cuotas' ? 'Registrar compraventa + cronograma' : 'Registrar compraventa');

  function resetForm() {
    fPropId=''; fOwner=profileName; fCounterparty=''; fTenantWallet='';
    fType='Alquiler'; fStart=TODAY; fEnd=''; fDue=''; fAmount=''; fDeposit='';
    fContractFile=''; fFormError='';
    fSalePrice=''; fAdvance=''; fPaymentMode='Contado'; fInstallments='';
    pdfFile=null; pdfFileId=null; pdfSha256=null; pdfProgress=0; pdfError='';
    formDirty=false;
  }

  async function handlePdfSelect(file) {
    const err = validatePdfFile(file);
    if (err) { pdfError=err; toast.error('PDF no válido', err); return; }
    pdfFile=file; pdfError=''; pdfFileId=null; pdfSha256=null; formDirty=true;
  }

  async function uploadPdfNow() {
    if (!pdfFile || pdfFileId) return pdfFileId;
    pdfUploading=true; pdfProgress=0; pdfError='';
    try {
      const result = await processAndUploadPdf(pdfFile, (p) => { pdfProgress=p; });
      pdfFileId=result.id; pdfSha256=result.sha256;
      toast.success('Archivo cargado', pdfFile.name);
      return pdfFileId;
    } catch (e) {
      pdfError=e.message; toast.error('Error al subir el PDF', e.message);
      return null;
    } finally { pdfUploading=false; }
  }

  async function handleRegister() {
    fFormError = '';
    if (!fPropId)                            { fFormError = 'Selecciona una propiedad.'; return; }
    if (!String(fCounterparty??'').trim())   { fFormError = `El nombre del ${lblCounterparty.toLowerCase()} es obligatorio.`; return; }
    if (!fStart)                             { fFormError = 'La fecha de inicio es obligatoria.'; return; }
    if (fStart < TODAY)                      { fFormError = 'La fecha de inicio no puede ser anterior a hoy.'; return; }
    if (isAlquiler && !String(fAmount??'').trim()) { fFormError = 'El monto es obligatorio.'; return; }
    if (!isAlquiler && !String(fSalePrice??'').trim()) { fFormError = 'El precio de venta es obligatorio.'; return; }
    if (!address)                            { fFormError = 'Conecta tu wallet primero.'; return; }

    fRegistering = true;
    try {
      // Subir PDF si se seleccionó
      let pdfId   = pdfFileId;
      let pdfHash = pdfSha256;
      if (pdfFile && !pdfId) {
        pdfId   = await uploadPdfNow();
        pdfHash = pdfSha256;
        if (!pdfId) { fRegistering=false; return; }
      }

      const net       = networkName(chainId);
      const propObj   = selectedProp;
      const propLabel = propObj
        ? `${propObj.propertyId} · ${propObj.title} (${propObj.district})`
        : fPropId;

      const amountNum = isAlquiler ? Number(fAmount) : Number(fSalePrice);
      const depositNum = isAlquiler ? (Number(fDeposit)||0) : (Number(fAdvance)||0);

      const payload = {
        property:      fPropId,
        propertyLabel: propLabel,
        owner:         fOwner.trim() || profileName,
        walletAddress: address,
        counterparty:  fCounterparty.trim(),
        tenantWallet:  fTenantWallet.trim() || null,
        type:          fType,
        status:        'PENDING_SIGNATURE',
        start:         fmtDate(fStart),
        end:           fEnd ? fmtDate(fEnd) : '—',
        due:           fDue ? fmtDate(fDue) : '—',
        endRaw:        fEnd  || '',
        dueRaw:        fDue  || '',
        amount:        isAlquiler
                         ? `${amountNum} USDC / mes`
                         : `${amountNum} USDC`,
        amountNum,
        depositAmount: depositNum,
        pdfFileId:     pdfId  ?? null,
        pdfSha256:     pdfHash ?? null,
        contractFileUrl: fContractFile.trim() || null,
        network:       net,
      };

      const saved = await createContract(payload);
      contracts   = [saved, ...contracts];
      selected    = saved;

      // Crear primer pago si es Alquiler y tiene fecha de vencimiento
      if (isAlquiler && amountNum > 0 && fDue) {
        await createPayment({
          property:        fPropId,
          from:            fCounterparty.trim(),
          due:             fmtDate(fDue),
          dueIso:          fDue,
          amount:          amountNum,
          status:          'pending',
          network:         null,
          txHash:          null,
          contractId:      saved.contractId,
          walletAddress:   address,
          tenantWallet:    fTenantWallet.trim() || null,
          installmentIndex: 0,
        });
      }

      showForm = false;
      resetForm();
      toast.success('Contrato registrado con éxito', `ID: ${saved.contractId}`);
    } catch (e) {
      fFormError = 'Error al registrar: ' + e.message;
      toast.error('Error al registrar', e.message);
    } finally { fRegistering = false; }
  }

  // ══════════════════════════════════════════════════════════════════════════
  // FIRMA EIP-191 (real, con ecrecover en backend)
  // ══════════════════════════════════════════════════════════════════════════
  let signing = false;

  async function handleSign(part) {
    if (!selected || !address) return;
    const eip1193 = getEip1193();
    if (!eip1193) { toast.error('No se detectó ninguna wallet EVM.'); return; }
    signing = true;
    try {
      const msg = [
        'AlquilaPeru — Firma de contrato',
        `Contrato: ${selected.contractId}`,
        `Propiedad: ${selected.property}`,
        `Propietario: ${selected.walletAddress}`,
        `Inquilino/Comprador: ${selected.tenantWallet ?? 'pendiente'}`,
        `Tipo: ${selected.type}`,
        `Monto: ${selected.amount}`,
        `Inicio: ${selected.start}  Fin: ${selected.end}`,
        `Red: ${selected.network}`,
        `PDF SHA-256: ${selected.pdfSha256 ?? 'sin archivo'}`,
        `Hash contrato: ${selected.contractHash ?? ''}`,
        `Fecha firma: ${new Date().toISOString()}`,
      ].join('\n');

      await eip1193.request({ method: 'eth_requestAccounts' });
      const sig = await eip1193.request({
        method: 'personal_sign',
        params: [msg, address],
      });

      const updated = await signContract(selected.contractId, part, msg, sig, address);
      selected  = updated;
      contracts = contracts.map(c => c.contractId === updated.contractId ? updated : c);
      toast.success('Contrato firmado con éxito');
    } catch (e) {
      if (e?.code === 4001 || e?.message?.includes('rejected') || e?.message?.includes('denied')) {
        toast.warning('Firma cancelada', 'Cancelaste la firma en MetaMask.');
      } else if (e?.message?.includes('no coincide')) {
        toast.error('Wallet incorrecta', e.message);
      } else {
        toast.error('Error al firmar', e?.message ?? 'Error desconocido');
      }
    } finally { signing = false; }
  }

  // ══════════════════════════════════════════════════════════════════════════
  // ELIMINAR / CANCELAR CONTRATO
  // ══════════════════════════════════════════════════════════════════════════
  $: canDeleteSelected = selected && !ownerSigned && !tenantSigned;
  $: canCancelSelected = selected && (ownerSigned || tenantSigned || selected.status === 'ACTIVE');

  async function handleDeleteOrCancel() {
    if (!selected) return;
    deleting = true;
    try {
      await deleteContract(selected.contractId);
      contracts = contracts.filter(c => c.contractId !== selected.contractId);
      selected  = contracts[0] ?? null;
      showDelete = false;
      toast.success(canDeleteSelected ? 'Contrato eliminado' : 'Contrato cancelado');
    } catch (e) {
      toast.error('Error', e.message);
    } finally { deleting = false; }
  }
</script>

<!-- ═══════════════════════════════════════════════════════════════════════ -->
<div class="dash-page">

  <!-- Header -->
  <div class="page-hdr">
    <div>
      <p class="dash-page-label">Verificación de contratos</p>
      <h2 class="dash-page-title">Contratos on-chain</h2>
      <p class="dash-page-sub">Gestiona acuerdos con cronograma de pagos, garantía y firma digital.</p>
    </div>
    <button class="btn-new" on:click={() => { resetForm(); showForm=true; }}>
      <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
      Nuevo contrato
    </button>
  </div>

  {#if apiError}<div class="api-error-banner">{apiError}</div>{/if}

  <!-- ── Layout principal ── -->
  {#if loading}
    <div class="empty-state"><span class="g-spinner lg"></span><p>Cargando contratos…</p></div>
  {:else}
    <div class="contracts-layout">

      <!-- Lista -->
      <div class="contracts-list">
        {#each contracts as c (c.contractId ?? c.id)}
          {@const st = contractStatus(c)}
          <button
            class="contract-btn"
            class:active={selected?.contractId === (c.contractId ?? c.id)}
            on:click={() => selected = c}
          >
            <div class="cb-top">
              <span class="cb-id mono">{c.contractId ?? c.id}</span>
              <span class="badge {st.cls}">{st.label}</span>
            </div>
            <div class="cb-property">{c.propertyLabel ?? c.property}</div>
            <div class="cb-meta">{c.type} · {c.counterparty}</div>
            {#if c.owner}<div class="cb-owner">Propietario: {c.owner}</div>{/if}
            <div class="cb-bottom">
              <span class="cb-amount mono">{c.amount}</span>
              {#if (c.depositAmount ?? 0) > 0}
                <span class="cb-deposit">Garantía: {c.depositAmount?.toLocaleString('es-PE')} USDC</span>
              {/if}
            </div>
            {#if (c.paymentSchedule?.length ?? 0) > 0}
              {@const paid  = c.paymentSchedule.filter(s => s.status === 'PAID').length}
              {@const total = c.paymentSchedule.length}
              <div class="mini-progress-wrap">
                <div class="mini-progress-bar" style="width:{Math.round(paid/total*100)}%"></div>
              </div>
              <div class="cb-schedule-hint">{paid}/{total} cuotas pagadas</div>
            {/if}
          </button>
        {/each}
        {#if contracts.length === 0}
          <p class="no-data-hint">No hay contratos registrados aún.</p>
        {/if}
      </div>

      <!-- Detalle -->
      {#if selected}
        {@const st = contractStatus(selected)}
        {@const ownerSig  = selected.ownerSignature}
        {@const tenantSig = selected.tenantSignature}
        {@const pdfSrc    = selected.pdfFileId ? fileUrl(selected.pdfFileId) : selected.contractFileUrl}
        <div class="contract-detail">

          <!-- Top: estado + QR -->
          <div class="detail-top">
            <div class="detail-title-block">
              <span class="badge {st.cls} badge-lg">{st.icon} {st.label}</span>
              <h3 class="detail-prop">{selected.propertyLabel ?? selected.property}</h3>
              <p class="detail-meta">{selected.type} · {selected.counterparty}</p>
              {#if selected.owner}
                <p class="detail-owner">
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round"/><circle cx="12" cy="7" r="4" stroke="#22c55e" stroke-width="1.8"/></svg>
                  Propietario: {selected.owner}
                </p>
              {/if}
              {#if selected.tenantWallet}
                <p class="detail-tenant-wallet mono">
                  <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="#60a5fa" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#60a5fa"/><path d="M2 10h20" stroke="#60a5fa" stroke-width="1.8"/></svg>
                  {selected.tenantWallet.slice(0,14)}…{selected.tenantWallet.slice(-8)}
                </p>
              {/if}
            </div>
            <div class="qr-wrap">
              <img src={qrUrl(selected.contractHash ?? selected.hash, selected.network)} alt="QR" class="qr-img" width="100" height="100" />
              <p class="qr-label">Escanea para verificar</p>
            </div>
          </div>

          <!-- Datos del contrato -->
          <div class="detail-grid">
            {#each [
              ['Propiedad',         selected.propertyLabel ?? selected.property],
              ['Inquilino',         selected.counterparty],
              ['Tipo',              selected.type],
              ['Inicio',            selected.start],
              ['Fin',               selected.end],
              ['Vencimiento cobro', selected.due ?? '—'],
              ['Monto',             selected.amount],
              ['Garantía',          (selected.depositAmount != null && selected.depositAmount > 0) ? `${Number(selected.depositAmount).toLocaleString('es-PE')} USDC` : '—'],
              ['Red',               selected.network ?? networkName(chainId)],
              ['Registrado',        selected.createdAt],
            ] as [k, v]}
              <div class="detail-field">
                <span class="df-key">{k}</span>
                <span class="df-val">{v ?? '—'}</span>
              </div>
            {/each}
          </div>

          <!-- Partes del contrato (propietario + inquilino con firma real) -->
          <div class="wallets-partes">
            <p class="wallets-title">Partes del contrato</p>

            <!-- Propietario -->
            <div class="wallet-parte-row">
              <div class="wallet-parte-info">
                <span class="wallet-parte-rol">{selected.type === 'Compraventa' ? 'Vendedor' : 'Propietario'}</span>
                <span class="wallet-parte-nombre">{selected.owner ?? '—'}</span>
                {#if selected.walletAddress}
                  <span class="wallet-parte-addr mono">{selected.walletAddress.slice(0,14)}…{selected.walletAddress.slice(-8)}</span>
                {/if}
              </div>
              <div class="wallet-parte-signs">
                {#if ownerSig}
                  <span class="sign-badge sign-done">
                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>
                    Firmado
                  </span>
                {:else}
                  <span class="sign-badge sign-pending">⏳ Pendiente</span>
                {/if}
                {#if selected.walletAddress}
                  <button class="icon-btn-sm" on:click={() => copyHash(selected.walletAddress)} title="Copiar wallet">
                    <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
                  </button>
                {/if}
              </div>
            </div>

            <!-- Inquilino / Comprador -->
            <div class="wallet-parte-row">
              <div class="wallet-parte-info">
                <span class="wallet-parte-rol">{selected.type === 'Compraventa' ? 'Comprador' : 'Inquilino'}</span>
                <span class="wallet-parte-nombre">{selected.counterparty ?? '—'}</span>
                {#if selected.tenantWallet}
                  <span class="wallet-parte-addr mono">{selected.tenantWallet.slice(0,14)}…{selected.tenantWallet.slice(-8)}</span>
                {/if}
              </div>
              <div class="wallet-parte-signs">
                {#if tenantSig}
                  <span class="sign-badge sign-done">
                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>
                    Firmado
                  </span>
                {:else}
                  <span class="sign-badge sign-pending">⏳ Pendiente</span>
                {/if}
                {#if selected.tenantWallet}
                  <button class="icon-btn-sm" on:click={() => copyHash(selected.tenantWallet)} title="Copiar wallet">
                    <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
                  </button>
                {/if}
              </div>
            </div>
          </div>

          <!-- PDF del contrato -->
          {#if pdfSrc}
            <div class="contract-file-row">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" stroke="#ef4444" stroke-width="1.8"/><polyline points="14,2 14,8 20,8" stroke="#ef4444" stroke-width="1.8"/></svg>
              <a href={pdfSrc} target="_blank" rel="noopener noreferrer" class="contract-file-link">
                Ver Contrato (IPFS / PDF) ↗
              </a>
            </div>
          {/if}

          <!-- Hash del contrato (SHA-256, no txHash on-chain) -->
          {#if selected.contractHash ?? selected.hash}
            <div class="hash-box">
              <p class="hash-box-label">Hash del contrato {selected.contractHash ? '(SHA-256)' : '(TX on-chain)'}</p>
              <div class="hash-row">
                <code class="hash-value mono">{selected.contractHash ?? selected.hash}</code>
                <button class="icon-btn" on:click={() => copyHash(selected.contractHash ?? selected.hash)} title="Copiar">
                  {#if copied}
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round"/></svg>
                  {:else}
                    <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="9" y="9" width="13" height="13" rx="2" stroke="currentColor" stroke-width="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" stroke="currentColor" stroke-width="2"/></svg>
                  {/if}
                </button>
              </div>
            </div>
          {/if}

          <!-- Cronograma de pagos -->
          {#if (selected.paymentSchedule?.length ?? 0) > 0}
            <div class="schedule-section">
              <div class="schedule-header">
                <div>
                  <p class="schedule-title">Cronograma de pagos</p>
                  <p class="schedule-sub">{schedulePaid} de {scheduleTotal} cuotas pagadas</p>
                </div>
                <div class="schedule-pct-badge" class:full={schedulePaidPct === 100}>
                  {schedulePaidPct}%
                </div>
              </div>
              <div class="progress-track">
                <div class="progress-fill" style="width:{schedulePaidPct}%"></div>
              </div>
              <div class="schedule-table-wrap">
                <table class="schedule-table">
                  <thead>
                    <tr><th>#</th><th>Vencimiento</th><th class="text-right">Monto</th><th>Estado</th></tr>
                  </thead>
                  <tbody>
                    {#each selected.paymentSchedule as entry}
                      {@const ss = SCHEDULE_STATUS[entry.status] ?? SCHEDULE_STATUS.PENDING}
                      <tr class:row-paid={entry.status === 'PAID'}>
                        <td class="mono muted">{entry.installment}</td>
                        <td>{entry.dueDate}</td>
                        <td class="text-right mono">{entry.amount?.toLocaleString('es-PE')} USDC</td>
                        <td>
                          <span class="sched-badge {ss.cls}">
                            {#if entry.status === 'PAID'}
                              <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>
                            {/if}
                            {ss.label}
                          </span>
                        </td>
                      </tr>
                    {/each}
                  </tbody>
                </table>
              </div>
            </div>
          {/if}

          <!-- Acciones -->
          <div class="detail-actions">
            {#if selected.network && (selected.contractHash ?? selected.hash)}
              <a href={getExplorerTx(selected.network, selected.contractHash ?? selected.hash)}
                 target="_blank" rel="noopener noreferrer" class="btn-explorer">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                Ver en Explorer
              </a>
            {/if}
            {#if canOwnerSign || canTenantSign}
              <button class="btn-sign" disabled={signing}
                on:click={() => handleSign(canOwnerSign ? 'owner' : 'tenant')}>
                {#if signing}<span class="g-spinner"></span> Firmando…
                {:else}
                  <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                  Firmar con wallet
                {/if}
              </button>
            {/if}
            <button class="btn-outline" on:click={() => copyHash(selected.contractHash ?? selected.hash)}>
              {copied ? '¡Copiado!' : 'Copiar hash'}
            </button>
            <!-- Editar / Cancelar / Eliminar (añadidos) -->
            {#if canDeleteSelected || canCancelSelected}
              <button class="btn-outline danger" on:click={() => showDelete=true}>
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><polyline points="3,6 5,6 21,6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                {canDeleteSelected ? 'Eliminar' : 'Cancelar contrato'}
              </button>
            {/if}
          </div>

        </div>
      {:else}
        <div class="detail-empty"><p>Selecciona un contrato para ver el detalle.</p></div>
      {/if}

    </div>
  {/if}

</div>

<!-- ══ MODAL NUEVO CONTRATO ═══════════════════════════════════════════════════ -->
<Modal
  title="Nuevo contrato"
  subtitle="Red: {networkName(chainId)}"
  bind:open={showForm}
  dirty={formDirty}
  size="lg"
  onClose={resetForm}
>
  <div class="form-modal-body">
    <p class="form-card-label">Nuevo contrato · {networkName(chainId)}</p>

    <!-- Propiedad -->
    <div class="form-section-title" style="margin-top:14px">Partes del contrato</div>
    <div class="form-grid">
      <label class="field-group fg-full">
        <span class="field-lbl">Propiedad *</span>
        {#if availableProps.length > 0}
          <select bind:value={fPropId} on:change={() => formDirty=true}>
            <option value="" disabled selected>Selecciona una propiedad…</option>
            {#each availableProps as p}<option value={p.propertyId}>{p.propertyId} · {p.title} — {p.district}</option>{/each}
          </select>
        {:else}
          <div class="no-props-hint">No hay propiedades disponibles. Registra una en <strong>Propiedades</strong>.</div>
        {/if}
      </label>
      <label class="field-group">
        <span class="field-lbl">{isAlquiler ? 'Propietario' : 'Vendedor'} (solo lectura)</span>
        <input bind:value={fOwner} readonly class="field-readonly" placeholder="Nombre del propietario" />
      </label>
      <label class="field-group">
        <span class="field-lbl">{lblCounterparty} *</span>
        <input bind:value={fCounterparty}
          on:input={() => { fCounterparty=sanitizeName(fCounterparty); formDirty=true; }}
          placeholder={`Nombre del ${lblCounterparty.toLowerCase()}`} />
      </label>
      <label class="field-group fg-full">
        <span class="field-lbl">Wallet del {lblCounterparty.toLowerCase()} (opcional — para firma)</span>
        <input bind:value={fTenantWallet}
          on:input={() => formDirty=true}
          placeholder="0x…" class="mono" />
      </label>
    </div>

    <!-- Condiciones económicas -->
    <div class="form-section-title" style="margin-top:16px">Condiciones económicas</div>
    <div class="form-grid">
      <label class="field-group">
        <span class="field-lbl">Tipo de contrato</span>
        <select bind:value={fType} on:change={() => formDirty=true}
          disabled={selectedProp?.modalidad === 'Alquiler' || selectedProp?.modalidad === 'Compraventa'}>
          <option value="Alquiler">Alquiler</option>
          <option value="Compraventa">Compraventa</option>
        </select>
      </label>
      {#if !isAlquiler}
        <label class="field-group">
          <span class="field-lbl">Forma de pago</span>
          <select bind:value={fPaymentMode} on:change={() => formDirty=true}>
            <option value="Contado">Contado (un solo pago)</option>
            <option value="Cuotas">En cuotas</option>
          </select>
        </label>
      {/if}
      {#if isAlquiler}
        <label class="field-group">
          <span class="field-lbl">Monto mensual (USDC) *</span>
          <input bind:value={fAmount} type="number" min="0"
            on:input={() => formDirty=true} placeholder="1200" />
        </label>
        <label class="field-group">
          <span class="field-lbl">Depósito de garantía (USDC)</span>
          <input bind:value={fDeposit} type="number" min="0"
            on:input={() => formDirty=true} placeholder="2400" />
        </label>
      {:else}
        <label class="field-group">
          <span class="field-lbl">Precio de venta total (USDC) *</span>
          <input bind:value={fSalePrice} type="number" min="0"
            on:input={() => formDirty=true} placeholder="95000" />
        </label>
        <label class="field-group">
          <span class="field-lbl">Anticipo / arras (USDC, opcional)</span>
          <input bind:value={fAdvance} type="number" min="0"
            on:input={() => formDirty=true} placeholder="0" />
        </label>
        {#if fPaymentMode === 'Cuotas'}
          <label class="field-group">
            <span class="field-lbl">Número de cuotas *</span>
            <input bind:value={fInstallments} type="number" min="1" max="120"
              on:input={() => formDirty=true} placeholder="12" />
          </label>
        {/if}
      {/if}
    </div>

    <!-- Fechas -->
    <div class="form-section-title" style="margin-top:16px">Fechas</div>
    <div class="form-grid">
      <label class="field-group">
        <span class="field-lbl">Inicio del contrato *</span>
        <input bind:value={fStart} type="date" min={TODAY}
          on:change={() => formDirty=true} />
      </label>
      <label class="field-group">
        <span class="field-lbl">{isAlquiler ? 'Fin del contrato' : 'Fecha de transferencia'}</span>
        <input bind:value={fEnd} type="date" min={fStart || TODAY}
          on:change={() => formDirty=true} />
      </label>
      <label class="field-group fg-full">
        <span class="field-lbl">
          {isAlquiler ? 'Vencimiento del 1er pago (genera cronograma automático)' : (fPaymentMode === 'Cuotas' ? 'Vencimiento del 1er pago (genera cronograma)' : 'Fecha de pago acordada')}
        </span>
        <input bind:value={fDue} type="date"
          min={fStart || TODAY}
          max={fEnd || undefined}
          on:change={() => formDirty=true} />
        {#if isAlquiler && fEnd && fDue}
          <span class="field-hint">Se generarán cuotas mensuales desde {fmtDate(fDue)} hasta {fmtDate(fEnd)}.</span>
        {/if}
      </label>
    </div>

    <!-- PDF -->
    <div class="form-section-title" style="margin-top:16px">Contrato PDF <span style="font-size:10px;color:var(--text-muted);text-transform:none;letter-spacing:0">máx 5 MB · solo .pdf</span></div>
    {#if pdfFile}
      <div class="pdf-selected">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6z" stroke="#ef4444" stroke-width="2" stroke-linejoin="round"/></svg>
        <span class="pdf-name">{pdfFile.name}</span>
        <span class="muted" style="font-size:11px">({(pdfFile.size/1024/1024).toFixed(2)} MB)</span>
        {#if pdfProgress > 0 && pdfProgress < 1}
          <div class="pdf-bar"><div class="pdf-bar-fill" style="width:{pdfProgress*100}%"></div></div>
        {/if}
        {#if pdfFileId}<span style="font-size:11px;color:var(--green)">✓ Subido</span>{/if}
        <button class="btn-cancel-sm" on:click={() => { pdfFile=null; pdfFileId=null; pdfSha256=null; pdfError=''; }}>Quitar</button>
      </div>
      {#if pdfError}<p class="form-error">{pdfError}</p>{/if}
    {:else}
      <!-- svelte-ignore a11y-click-events-have-key-events -->
      <!-- svelte-ignore a11y-no-static-element-interactions -->
      <div class="drop-zone-sm"
        on:click={() => document.getElementById('pdf-input-ctr').click()}
        on:dragover|preventDefault={() => {}}
        on:drop|preventDefault={(e) => { const f=e.dataTransfer.files[0]; if(f) handlePdfSelect(f); }}
      >
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" opacity="0.4"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6z" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"/></svg>
        <span style="font-size:13px;color:var(--text-muted)">Arrastra el PDF aquí o <span style="color:var(--green);font-weight:500">haz clic</span></span>
      </div>
      {#if pdfError}<p class="form-error" style="margin-top:4px">{pdfError}</p>{/if}
    {/if}
    <input id="pdf-input-ctr" type="file" accept="application/pdf" style="display:none"
      on:change={(e) => { const f=e.target.files[0]; if(f) handlePdfSelect(f); }} />

    <!-- URL manual (legado) -->
    <label class="field-group" style="margin-top:8px">
      <span class="field-lbl">URL del contrato (opcional, si ya tienes una URL/IPFS)</span>
      <input bind:value={fContractFile} on:input={() => formDirty=true} placeholder="https://... o ipfs://..." />
    </label>

    {#if fFormError}<p class="form-error">{fFormError}</p>{/if}
  </div>

  <svelte:fragment slot="footer">
    <button class="btn-cancel" on:click={() => showForm=false}>Cancelar</button>
    <button class="btn-confirm" on:click={handleRegister}
      disabled={fRegistering || pdfUploading || !fPropId || availableProps.length === 0}>
      {#if fRegistering || pdfUploading}
        <span class="g-spinner"></span> {pdfUploading ? 'Subiendo PDF…' : 'Guardando…'}
      {:else}
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M9 12l2 2 4-4m6 2a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        {btnLabel}
      {/if}
    </button>
  </svelte:fragment>
</Modal>

<!-- ══ MODAL ELIMINAR / CANCELAR ═════════════════════════════════════════════ -->
{#if showDelete && selected}
  <Modal
    title={canDeleteSelected ? `¿Eliminar ${selected.contractId}?` : `¿Cancelar ${selected.contractId}?`}
    bind:open={showDelete}
    size="sm"
  >
    <p style="font-size:13px;color:var(--text-secondary);line-height:1.6">
      {#if canDeleteSelected}
        No tiene firmas ni pagos. Se eliminará permanentemente y la propiedad volverá a <strong style="color:var(--text-primary)">Disponible</strong>.
      {:else}
        Ya tiene firmas o está activo. Se marcará como <strong style="color:var(--text-primary)">Cancelado</strong> y la propiedad volverá a Disponible.
      {/if}
    </p>
    <svelte:fragment slot="footer">
      <button class="btn-cancel" on:click={() => showDelete=false}>Volver</button>
      <button class="btn-delete" disabled={deleting} on:click={handleDeleteOrCancel}>
        {#if deleting}<span class="g-spinner"></span> Procesando…
        {:else}
          {canDeleteSelected ? 'Eliminar definitivamente' : 'Cancelar contrato'}
        {/if}
      </button>
    </svelte:fragment>
  </Modal>
{/if}

<style>
  .dash-page { display:flex; flex-direction:column; gap:20px; }
  .page-hdr  { display:flex; align-items:flex-start; justify-content:space-between; gap:12px; }

  .api-error-banner {
    font-size:13px; color:var(--color-danger);
    background:var(--color-danger-bg,rgba(239,68,68,.1));
    border:1px solid var(--color-danger-border,rgba(239,68,68,.3));
    padding:10px 14px; border-radius:var(--radius-md);
  }

  .btn-new {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:600;
    padding:9px 18px; border-radius:var(--radius-md); border:none;
    transition:background .2s; cursor:pointer; outline:none;
  }
  .btn-new:hover { background:var(--green-light); }
  .btn-new:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }

  /* Layout */
  .contracts-layout { display:grid; grid-template-columns:0.9fr 1.1fr; gap:16px; }

  /* Lista */
  .contracts-list { display:flex; flex-direction:column; gap:10px; }
  .contract-btn {
    width:100%; text-align:left;
    background:var(--bg-card); border:1px solid var(--border);
    border-radius:var(--radius-xl); padding:16px 18px;
    cursor:pointer; transition:border-color .2s, background .2s;
    display:flex; flex-direction:column; gap:5px; outline:none;
  }
  .contract-btn:hover { border-color:var(--border-strong); }
  .contract-btn.active { border-color:rgba(34,197,94,.5); background:rgba(34,197,94,.04); box-shadow:0 0 0 1px rgba(34,197,94,.15); }
  .cb-top      { display:flex; align-items:center; justify-content:space-between; }
  .cb-id       { font-family:'Courier New',monospace; font-size:11px; color:var(--text-faint); }
  .cb-property { font-size:15px; font-weight:700; color:var(--text-primary); line-height:1.3; }
  .cb-meta     { font-size:12px; color:var(--text-muted); }
  .cb-owner    { font-size:11px; color:var(--green); }
  .cb-bottom   { display:flex; align-items:center; gap:10px; flex-wrap:wrap; }
  .cb-amount   { font-family:'Courier New',monospace; font-size:13px; color:var(--green); }
  .cb-deposit  { font-size:11px; color:var(--text-muted); }
  .no-data-hint { font-size:13px; color:var(--text-muted); padding:20px; text-align:center; }

  .mini-progress-wrap { height:3px; background:var(--bg-elevated); border-radius:999px; overflow:hidden; margin-top:4px; }
  .mini-progress-bar  { height:100%; background:var(--green); border-radius:999px; transition:width .4s; }
  .cb-schedule-hint   { font-size:10px; color:var(--text-muted); }

  /* Detalle */
  .contract-detail {
    background:var(--bg-card); border:1px solid var(--border);
    border-radius:var(--radius-xl); padding:24px;
    display:flex; flex-direction:column; gap:18px;
    max-height:85vh; overflow-y:auto;
  }

  .detail-top         { display:flex; align-items:flex-start; justify-content:space-between; gap:16px; }
  .detail-title-block { flex:1; display:flex; flex-direction:column; gap:6px; }
  .badge-lg           { font-size:12px; padding:4px 12px; width:fit-content; display:inline-flex; align-items:center; gap:6px; }
  .detail-prop        { font-size:19px; font-weight:800; color:var(--text-primary); line-height:1.2; }
  .detail-meta        { font-size:13px; color:var(--text-muted); }
  .detail-owner       { display:flex; align-items:center; gap:5px; font-size:12px; color:var(--green); }
  .detail-tenant-wallet { font-size:11px; color:#60a5fa; display:flex; align-items:center; gap:5px; }

  .qr-wrap  { display:flex; flex-direction:column; align-items:center; gap:6px; flex-shrink:0; }
  .qr-img   { border-radius:var(--radius-md); background:#fff; padding:6px; width:100px; height:100px; object-fit:contain; }
  .qr-label { font-size:10px; color:var(--text-muted); text-align:center; }

  .detail-grid  { display:grid; grid-template-columns:1fr 1fr; gap:10px; }
  .detail-field { display:flex; flex-direction:column; gap:2px; border-bottom:1px solid var(--border); padding-bottom:6px; }
  .df-key { font-size:10px; font-family:'Courier New',monospace; text-transform:uppercase; letter-spacing:.08em; color:var(--text-faint); }
  .df-val { font-size:13px; color:var(--text-primary); }

  .contract-file-row {
    display:flex; align-items:center; gap:8px;
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:10px 14px;
  }
  .contract-file-link { font-size:13px; color:var(--green); transition:opacity .2s; }
  .contract-file-link:hover { opacity:.75; }

  .wallets-partes { display:flex; flex-direction:column; gap:10px; }
  .wallets-title  { font-size:10px; letter-spacing:.08em; text-transform:uppercase; color:var(--text-muted); margin-bottom:4px; }
  .wallet-parte-row {
    display:flex; align-items:center; justify-content:space-between; gap:12px;
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:10px 14px;
  }
  .wallet-parte-info   { display:flex; flex-direction:column; gap:2px; }
  .wallet-parte-rol    { font-size:10px; text-transform:uppercase; letter-spacing:.06em; color:var(--text-faint); }
  .wallet-parte-nombre { font-size:13px; font-weight:600; color:var(--text-primary); }
  .wallet-parte-addr   { font-size:11px; color:var(--text-muted); font-family:'Courier New',monospace; }
  .wallet-parte-signs  { display:flex; align-items:center; gap:8px; flex-shrink:0; }
  .sign-badge {
    display:inline-flex; align-items:center; gap:4px;
    font-size:11px; padding:3px 9px; border-radius:999px; font-weight:500;
  }
  .sign-done    { background:var(--color-success-bg); color:var(--color-success); border:1px solid var(--color-success-border); }
  .sign-pending { background:rgba(251,191,36,.1); color:#f59e0b; border:1px solid rgba(251,191,36,.3); }
  .icon-btn-sm {
    background:var(--bg-elevated-2); border:1px solid var(--border); color:var(--text-muted);
    padding:5px; border-radius:var(--radius-sm); display:flex; align-items:center;
    cursor:pointer; transition:color .2s; outline:none;
  }
  .icon-btn-sm:hover { color:var(--green); }

  .hash-box { background:var(--bg-elevated); border:1px solid var(--border); border-radius:var(--radius-md); padding:14px 16px; }
  .hash-box-label { font-size:10px; font-family:'Courier New',monospace; text-transform:uppercase; letter-spacing:.08em; color:var(--text-faint); margin-bottom:8px; }
  .hash-row   { display:flex; align-items:flex-start; gap:10px; }
  .hash-value { font-family:'Courier New',monospace; font-size:12px; color:var(--green); word-break:break-all; flex:1; line-height:1.6; }
  .icon-btn {
    background:var(--bg-elevated-2); border:1px solid var(--border); color:var(--text-muted);
    padding:6px; border-radius:var(--radius-sm); display:flex; align-items:center;
    cursor:pointer; transition:color .2s; flex-shrink:0; outline:none;
  }
  .icon-btn:hover { color:var(--green); }

  .schedule-section { display:flex; flex-direction:column; gap:12px; }
  .schedule-header  { display:flex; align-items:center; justify-content:space-between; }
  .schedule-title   { font-size:13px; font-weight:700; color:var(--text-primary); }
  .schedule-sub     { font-size:11px; color:var(--text-muted); margin-top:2px; }
  .schedule-pct-badge {
    font-size:14px; font-weight:800; color:var(--text-muted);
    background:var(--bg-elevated); border:1px solid var(--border);
    padding:4px 12px; border-radius:999px;
  }
  .schedule-pct-badge.full { color:var(--green); border-color:var(--color-success-border); background:var(--color-success-bg); }

  .progress-track { height:6px; background:var(--bg-elevated); border-radius:999px; overflow:hidden; }
  .progress-fill  { height:100%; background:var(--green); border-radius:999px; transition:width .5s ease; }

  .schedule-table-wrap { overflow-x:auto; border:1px solid var(--border); border-radius:var(--radius-md); }
  .schedule-table { width:100%; border-collapse:collapse; font-size:12px; }
  .schedule-table thead tr { border-bottom:1px solid var(--border); background:var(--bg-elevated); }
  .schedule-table th {
    padding:8px 14px; text-align:left; font-size:10px; font-weight:500;
    letter-spacing:.08em; text-transform:uppercase; color:var(--text-faint);
    font-family:'Courier New',monospace;
  }
  .schedule-table tbody tr { border-bottom:1px solid var(--border); transition:background .15s; }
  .schedule-table tbody tr:last-child { border-bottom:none; }
  .schedule-table tbody tr:hover { background:rgba(255,255,255,.02); }
  .schedule-table td { padding:10px 14px; }
  .row-paid td { color:var(--text-muted); }
  .sched-badge { display:inline-flex; align-items:center; gap:4px; font-size:11px; padding:2px 8px; border-radius:999px; font-weight:500; }
  .sched-pending { background:var(--color-warning-bg,rgba(251,191,36,.1)); color:#f59e0b; border:1px solid rgba(251,191,36,.3); }
  .sched-paid    { background:var(--color-success-bg); color:var(--color-success); border:1px solid var(--color-success-border); }

  /* Acciones detalle */
  .detail-actions { display:flex; gap:10px; flex-wrap:wrap; }
  .btn-explorer {
    flex:1; display:inline-flex; align-items:center; justify-content:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:600;
    padding:10px 18px; border-radius:var(--radius-md); border:none; transition:background .2s; cursor:pointer; outline:none;
  }
  .btn-explorer:hover { background:var(--green-light); }
  .btn-sign {
    flex:1; display:inline-flex; align-items:center; justify-content:center; gap:7px;
    background:rgba(96,165,250,.15); border:1px solid rgba(96,165,250,.4);
    color:#60a5fa; font-size:13px; font-weight:600;
    padding:10px 18px; border-radius:var(--radius-md); cursor:pointer; transition:background .2s; outline:none;
  }
  .btn-sign:disabled { opacity:.5; cursor:not-allowed; }
  .btn-sign:not(:disabled):hover { background:rgba(96,165,250,.25); }
  .btn-outline {
    flex:1; display:inline-flex; align-items:center; justify-content:center; gap:7px;
    background:transparent; border:1px solid var(--border);
    color:var(--text-secondary); font-size:13px;
    padding:10px 18px; border-radius:var(--radius-md); cursor:pointer; transition:color .2s, border-color .2s; outline:none;
  }
  .btn-outline:hover { color:var(--text-primary); border-color:var(--border-strong); }
  .btn-outline.danger { color:#f87171; border-color:rgba(239,68,68,.3); }
  .btn-outline.danger:hover { background:rgba(239,68,68,.07); }

  .btn-delete {
    display:inline-flex; align-items:center; gap:7px;
    background:rgba(239,68,68,.08); border:1px solid rgba(239,68,68,.35);
    color:#f87171; font-size:13px; font-weight:600;
    padding:9px 18px; border-radius:var(--radius-md); cursor:pointer; transition:background .2s; outline:none;
  }
  .btn-delete:disabled { opacity:.5; cursor:not-allowed; }
  .btn-delete:not(:disabled):hover { background:rgba(239,68,68,.15); }

  .detail-empty { padding:40px; text-align:center; color:var(--text-muted); font-size:14px; }
  .empty-state  { display:flex; flex-direction:column; align-items:center; gap:12px; padding:48px 0; color:var(--text-muted); font-size:14px; }

  /* Formulario en modal */
  .form-modal-body { display:flex; flex-direction:column; gap:12px; }
  .form-card-label { font-size:11px; letter-spacing:.08em; text-transform:uppercase; color:var(--text-muted); }
  .form-section-title { font-size:11px; letter-spacing:.08em; text-transform:uppercase; color:var(--text-muted); padding-bottom:8px; border-bottom:1px solid var(--border); }
  .form-grid  { display:grid; grid-template-columns:repeat(2,1fr); gap:14px; }
  .fg-full    { grid-column:span 2; }
  .field-group { display:flex; flex-direction:column; gap:6px; }
  .field-lbl   { font-size:11px; font-family:'Courier New',monospace; color:var(--text-muted); }
  .field-hint  { font-size:11px; color:var(--color-info,#3b82f6); margin-top:2px; }
  .field-group input, .field-group select {
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-primary); font-family:inherit; font-size:13px;
    padding:9px 12px; border-radius:var(--radius-md); outline:none; transition:border-color .2s;
  }
  .field-group input:focus, .field-group select:focus { border-color:rgba(34,197,94,.5); }
  .field-group input::placeholder { color:var(--text-faint); }
  .field-readonly { opacity:.6; cursor:not-allowed !important; }
  .form-error { font-size:12px; color:var(--color-danger,#ef4444); }

  .no-props-hint {
    font-size:12px; color:var(--color-warning,#f59e0b);
    background:rgba(245,158,11,.08); border:1px solid rgba(245,158,11,.3);
    padding:10px 12px; border-radius:var(--radius-md); line-height:1.5;
  }
  .no-props-hint strong { color:var(--text-primary); }

  /* PDF */
  .pdf-selected { display:flex; align-items:center; gap:8px; padding:10px 14px; background:var(--bg-elevated); border:1px solid var(--border); border-radius:var(--radius-md); flex-wrap:wrap; }
  .pdf-name     { font-size:12px; color:var(--text-primary); flex:1; }
  .pdf-bar      { flex-basis:100%; height:3px; background:var(--border); border-radius:2px; }
  .pdf-bar-fill { height:100%; background:var(--green); transition:width .2s; }
  .drop-zone-sm { border:1.5px dashed var(--border-light); border-radius:var(--radius-md); padding:18px; display:flex; align-items:center; gap:10px; cursor:pointer; transition:border-color .2s; }
  .drop-zone-sm:hover { border-color:var(--green); }

  .btn-confirm {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:600;
    padding:9px 18px; border-radius:var(--radius-md); border:none; cursor:pointer; transition:background .2s; outline:none;
  }
  .btn-confirm:disabled { opacity:.6; cursor:not-allowed; }
  .btn-confirm:not(:disabled):hover { background:var(--green-light); }
  .btn-cancel {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); font-size:13px;
    padding:9px 16px; border-radius:var(--radius-md); cursor:pointer; transition:color .2s; outline:none;
  }
  .btn-cancel:hover { color:var(--text-primary); }
  .btn-cancel-sm {
    background:none; border:1px solid var(--border); color:var(--text-muted); font-size:11px;
    padding:3px 8px; border-radius:var(--radius-sm); cursor:pointer; outline:none;
  }

  /* Badges — mismo estilo que Propiedades */
  .badge {
    display:inline-flex; align-items:center; gap:4px;
    font-size:11px; font-weight:700; padding:3px 10px; border-radius:999px;
  }
  .badge-success { background:rgba(34,197,94,.12); border:1px solid rgba(34,197,94,.35);  color:var(--green); }
  .badge-warning { background:rgba(245,158,11,.12); border:1px solid rgba(245,158,11,.35); color:#fbbf24; }
  .badge-info    { background:rgba(59,130,246,.12); border:1px solid rgba(59,130,246,.35); color:#60a5fa; }
  .badge-neutral { background:rgba(107,114,128,.12);border:1px solid rgba(107,114,128,.3); color:#9ca3af; }
  .badge-danger  { background:rgba(239,68,68,.12); border:1px solid rgba(239,68,68,.35);  color:#f87171; }

  .g-spinner { display:inline-block; width:14px; height:14px; border:2px solid rgba(34,197,94,.15); border-top-color:var(--green); border-radius:50%; animation:spin .7s linear infinite; }
  .g-spinner.lg { width:20px; height:20px; }
  @keyframes spin { to { transform:rotate(360deg); } }

  .mono { font-family:'Courier New',monospace; }
  .muted { color:var(--text-muted); }
  .text-right { text-align:right; }

  @media (max-width:900px) {
    .contracts-layout { grid-template-columns:1fr; }
    .detail-top { flex-direction:column-reverse; }
    .qr-wrap { align-self:flex-start; }
    .contract-detail { max-height:none; }
  }
  @media (max-width:640px) {
    .form-grid { grid-template-columns:1fr; }
    .fg-full   { grid-column:1; }
    .detail-grid { grid-template-columns:1fr; }
  }
</style>
