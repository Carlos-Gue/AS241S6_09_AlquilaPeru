<script>
  import { walletState }                      from '../stores/wallet.js';
  import { onMount }                          from 'svelte';
  import { toast }                            from '../stores/toast.js';
  import {
    getProperties, createProperty, updateProperty,
    updatePropertyStatus, deleteProperty, getContracts,
  }                                           from '../services/backendApi.js';
  import { getProfile }                       from '../services/backendApi.js';
  import {
    processAndUploadImage, fileUrl,
    MAX_IMAGES, validateImageFile,
  }                                           from '../services/fileService.js';
  import Modal                                from '../Modal.svelte';
  import {
    validateName, validateTitle, validateNumber,
    sanitizeName, sanitizeNumber, sanitizeText,
    validateSchema, isSchemaValid,
  }                                           from '../utils/validators.js';
  import { localDateToday }                   from '../utils/dates.js';

  $: chainId = $walletState.chainId;
  $: address = $walletState.address;

  // ─── Estado ───────────────────────────────────────────────────────────────
  let properties    = [];
  let contracts     = [];
  let filter        = 'all';
  let loading       = true;
  let apiError      = '';

  // Modal de detalle (original)
  let modalProp     = null;
  let modalImgIndex = 0;

  // Modal nueva propiedad
  let showNew       = false;
  let newDirty      = false;

  // Modal editar propiedad
  let showEdit      = false;
  let editProp      = null;
  let editDirty     = false;

  // Modal eliminar
  let showDelete    = false;
  let deleteProp    = null;
  let deleting      = false;

  function openDetailModal(prop) { modalProp = prop; modalImgIndex = 0; }
  function closeDetailModal()    { modalProp = null; }
  function handleKeydown(e) { if (e.key === 'Escape' && modalProp && !showNew && !showEdit) closeDetailModal(); }

  function modalImages(prop) {
    if (prop.images && prop.images.length > 0) return prop.images.map(fileUrl);
    if (prop.image) return [fileUrl(prop.image)];
    return ['https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?w=800&h=600&fit=crop&auto=format'];
  }

  // ─── Amenidades disponibles ───────────────────────────────────────────────
  const AMENITY_OPTIONS = [
    'Amoblado', 'Semi-amoblado', 'Sin muebles',
    'Mascotas permitidas', 'Seguridad 24/7', 'Portero',
    'Piscina', 'Gimnasio', 'Jardín', 'Terraza',
    'Ascensor', 'Generador', 'Cisterna',
    'Internet incluido', 'Calefacción', 'Aire acondicionado',
  ];

  // ─── Perfil ───────────────────────────────────────────────────────────────
  const PROFILE_KEY = 'alquilaperu_profile';
  let profileName = '';

  onMount(async () => {
    try {
      const prof = localStorage.getItem(PROFILE_KEY);
      if (prof) profileName = JSON.parse(prof).name ?? '';
    } catch (_) {}
    // Si no hay en localStorage, consultar API
    if (!profileName && address) {
      const p = await getProfile(address).catch(() => null);
      if (p?.name) profileName = p.name;
    }
    fOwner = profileName;
    await loadAll();
  });

  async function loadAll() {
    if (!address) { loading = false; return; }
    loading = true; apiError = '';
    try {
      [properties, contracts] = await Promise.all([
        getProperties(address),
        getContracts(address).catch(() => []),
      ]);
    } catch (e) {
      apiError = 'No se pudieron cargar las propiedades.';
      properties = [];
    } finally { loading = false; }
  }

  $: if (address) loadAll();

  // ─── Filtrado y conteos ───────────────────────────────────────────────────
  $: filtered   = filter === 'all' ? properties : properties.filter(p => p.status === filter);
  $: countAll   = properties.length;
  $: countAvail = properties.filter(p => p.status === 'available').length;
  $: countRent  = properties.filter(p => p.status === 'rented').length;

  // 7 estados + compatibilidad legada
  const STATUS_MAP = {
    available:  { cls: 'badge-success',    label: 'Disponible'      },
    reserved:   { cls: 'badge-warning',    label: 'Reservado'       },
    rented:     { cls: 'badge-info',       label: 'Alquilado'       },
    sold:       { cls: 'badge-neutral',    label: 'Vendido'         },
    repairing:  { cls: 'badge-danger',     label: 'En reparación'   },
    remodeling: { cls: 'badge-orange',     label: 'En remodelación' },
    paused:     { cls: 'badge-muted',      label: 'Pausada'         },
  };

  const FILTERS = [
    { value: 'all',        label: 'Todas'           },
    { value: 'available',  label: 'Disponibles'     },
    { value: 'reserved',   label: 'Reservadas'      },
    { value: 'rented',     label: 'Alquiladas'      },
    { value: 'sold',       label: 'Vendidas'        },
    { value: 'repairing',  label: 'En reparación'   },
    { value: 'remodeling', label: 'En remodelación' },
    { value: 'paused',     label: 'Pausadas'        },
  ];

  function statusCfg(s) { return STATUS_MAP[s] ?? STATUS_MAP.available; }

  // Propiedades con contrato activo
  function hasActiveContract(propId) {
    return contracts.some(c =>
      c.property === propId &&
      ['ACTIVE','PENDING_SIGNATURE','PARTIALLY_SIGNED'].includes(c.status)
    );
  }

  // ─── Helpers ─────────────────────────────────────────────────────────────
  function coverImage(prop) {
    if (prop.images && prop.images.length > 0) return fileUrl(prop.images[0]);
    if (prop.image) return fileUrl(prop.image);
    return 'https://images.unsplash.com/photo-1560448204-e02f11c3d0e2?w=800&h=600&fit=crop&auto=format';
  }

  function networkName(id) {
    const m = { 1:'Ethereum', 137:'Polygon', 11155111:'Sepolia', 560048:'Hoodi', 57057:'zkSYS', 80002:'Amoy' };
    return m[id] ?? `Chain ${id}`;
  }

  function getExplorerAddr(id, addr) {
    const m = {
      1:`https://etherscan.io/address/${addr}`,
      137:`https://polygonscan.com/address/${addr}`,
      11155111:`https://sepolia.etherscan.io/address/${addr}`,
      560048:`https://hoodi.etherscan.io/address/${addr}`,
      57057:`https://explorer-zk.tanenbaum.io/address/${addr}`,
    };
    return m[id] ?? `https://blockscan.com/address/${addr}`;
  }

  // ══════════════════════════════════════════════════════════════════════════
  // FORM FIELDS — NUEVA PROPIEDAD (modal)
  // ══════════════════════════════════════════════════════════════════════════
  let fTitle         = '';
  let fDistrict      = '';
  let fArea          = '';
  let fPrice         = '';
  let fType          = 'Departamento';
  let fModal         = 'Alquiler';
  let fStatus        = 'available';
  let fOwner         = '';
  let fDeposit       = '';
  let fBedrooms      = 0;
  let fBathrooms     = 0;
  let fParking       = 0;
  let fFloor         = 0;
  let fAmenities     = [];
  let fErrors        = {};
  let registering    = false;

  // Upload de imágenes (nueva)
  let nImageFiles    = [];   // { file, preview, progress, fileId, error }
  let nImageDragging = false;

  function resetNew() {
    fTitle=''; fDistrict=''; fArea=''; fPrice='';
    fType='Departamento'; fModal='Alquiler'; fStatus='available';
    fOwner=profileName; fDeposit='';
    fBedrooms=0; fBathrooms=0; fParking=0; fFloor=0;
    fAmenities=[]; fErrors={}; nImageFiles=[]; newDirty=false;
  }

  function openNew() { resetNew(); fOwner=profileName; showNew=true; }

  // Regla: nombre permite letras, acentos, ñ, espacios, guion, apóstrofe y PUNTO
  const RE_NAME_WITH_DOT = /^[a-zA-ZáéíóúÁÉÍÓÚüÜñÑ\s\-'.]+$/u;
  function validateOwnerName(v) {
    const s = (v ?? '').trim();
    if (!s) return 'El propietario es obligatorio.';
    if (s.length < 2) return 'Mínimo 2 caracteres.';
    if (s.length > 80) return 'Máximo 80 caracteres.';
    if (!RE_NAME_WITH_DOT.test(s)) return 'Solo letras, acentos, espacios, guion, apóstrofe y punto.';
    return null;
  }

  function validateNewForm() {
    fErrors = {
      title:    validateTitle(fTitle, 'El título'),
      district: validateTitle(fDistrict, 'El distrito'),
      area:     (() => { const v=String(fArea??'').trim(); return v ? null : 'El área es obligatoria.'; })(),
      price:    fModal !== 'Compraventa' ? validateNumber(fPrice,'El precio',{min:0.01}) : null,
      owner:    validateOwnerName(fOwner),
    };
    return isSchemaValid(fErrors);
  }

  function toggleAmenity(a) {
    fAmenities = fAmenities.includes(a)
      ? fAmenities.filter(x => x !== a)
      : [...fAmenities, a];
    newDirty = true;
  }

  async function handleImageSelect(files) {
    const remaining = MAX_IMAGES - nImageFiles.length;
    const toAdd = Array.from(files).slice(0, remaining);
    for (const file of toAdd) {
      const err = validateImageFile(file);
      if (err) { toast.error('Imagen no válida', err); continue; }
      const preview = URL.createObjectURL(file);
      nImageFiles = [...nImageFiles, { file, preview, progress: 0, fileId: null, error: null }];
      newDirty = true;
    }
  }

  function removeImage(idx) {
    URL.revokeObjectURL(nImageFiles[idx]?.preview);
    nImageFiles = nImageFiles.filter((_,i) => i !== idx);
    newDirty = true;
  }

  function moveImageFirst(idx) {
    const imgs = [...nImageFiles];
    const [item] = imgs.splice(idx, 1);
    imgs.unshift(item);
    nImageFiles = imgs;
    newDirty = true;
  }

  function onImageDrop(e) {
    e.preventDefault(); nImageDragging = false;
    handleImageSelect(e.dataTransfer.files);
  }

  async function handleRegister() {
    if (!validateNewForm()) {
      toast.error('Formulario incompleto', 'Corrige los errores antes de continuar.');
      return;
    }
    registering = true;
    try {
      // Subir imágenes
      const imageIds = [];
      for (let i = 0; i < nImageFiles.length; i++) {
        const item = nImageFiles[i];
        if (item.fileId) { imageIds.push(item.fileId); continue; }
        try {
          const result = await processAndUploadImage(item.file, (p) => {
            nImageFiles[i] = { ...nImageFiles[i], progress: p };
            nImageFiles = [...nImageFiles];
          });
          nImageFiles[i] = { ...nImageFiles[i], fileId: result.id, progress: 1 };
          nImageFiles = [...nImageFiles];
          imageIds.push(result.id);
        } catch (e) {
          nImageFiles[i] = { ...nImageFiles[i], error: e.message };
          nImageFiles = [...nImageFiles];
          toast.error('Error al subir imagen', e.message);
        }
      }

      const newProp = {
        title:         fTitle.trim(),
        district:      fDistrict.trim(),
        type:          fType,
        status:        fStatus,
        modalidad:     fModal,
        price:         `${fPrice} USDC${fModal === 'Alquiler' ? ' / mes' : ''}`,
        priceUsd:      Number(String(fPrice).replace(/[^0-9.]/g, '')) || 0,
        owner:         fOwner.trim() || profileName,
        area:          `${fArea} m²`,
        walletAddress: address,
        images:        imageIds.length > 0 ? imageIds : [],
        features:      { bedrooms:Number(fBedrooms)||0, bathrooms:Number(fBathrooms)||0, parkingSpaces:Number(fParking)||0, floor:Number(fFloor)||0 },
        amenities:     fAmenities,
        securityDeposit: Number(fDeposit) || 0,
      };

      const saved = await createProperty(newProp);
      properties  = [saved, ...properties];
      showNew     = false;
      resetNew();
      toast.success('Propiedad registrada con éxito', `ID: ${saved.propertyId}`);
    } catch (e) {
      toast.error('Error al registrar', e.message);
    } finally { registering = false; }
  }

  // ══════════════════════════════════════════════════════════════════════════
  // MODAL EDITAR PROPIEDAD
  // ══════════════════════════════════════════════════════════════════════════
  let ePrice     = '';
  let eSalePrice = '';
  let eModal     = '';
  let eStatus    = '';
  let eErrors    = {};
  let eSaving    = false;

  function openEdit(prop) {
    if (!prop) return;  // null guard
    editProp   = prop;
    ePrice     = String(prop.priceUsd    ?? '');
    eSalePrice = String(prop.salePriceUsd ?? '');
    eModal     = prop.modalidad ?? 'Alquiler';
    // Siempre cargar el estado actual de la propiedad
    eStatus    = prop.status ?? 'available';
    eErrors    = {}; editDirty = false;
    showEdit   = true;
  }

  async function handleUpdate() {
    eSaving = true;
    try {
      const locked = hasActiveContract(editProp.propertyId);
      const updated = await updateProperty(editProp.propertyId, {
        priceUsd:     eModal !== 'Compraventa' ? (Number(ePrice) || undefined) : undefined,
        salePriceUsd: eModal !== 'Alquiler'   ? (Number(eSalePrice) || undefined) : undefined,
        modalidad:    locked ? undefined : eModal,
        status:       locked ? undefined : eStatus,
      });
      properties = properties.map(p => p.propertyId === editProp.propertyId ? updated : p);
      if (modalProp?.propertyId === editProp.propertyId) modalProp = updated;
      showEdit = false;
      toast.success('Propiedad actualizada con éxito');
    } catch (e) {
      toast.error('Error al actualizar', e.message);
    } finally { eSaving = false; }
  }

  // ══════════════════════════════════════════════════════════════════════════
  // ELIMINAR PROPIEDAD
  // ══════════════════════════════════════════════════════════════════════════
  function openDelete(prop) {
    if (!prop) return;
    deleteProp = prop;
    showDelete = true;
  }

  async function handleDelete() {
    if (!deleteProp) return;
    deleting = true;
    try {
      await deleteProperty(deleteProp.propertyId);
      properties = properties.filter(p => p.propertyId !== deleteProp.propertyId);
      if (modalProp?.propertyId === deleteProp.propertyId) modalProp = null;
      showDelete = false;
      deleteProp = null;
      toast.success('Propiedad eliminada con éxito');
    } catch (e) {
      toast.error('No se pudo eliminar', e.message);
    } finally { deleting = false; }
  }
</script>

<!-- ═══════════════════════════════════════════════════════════════════════ -->
<svelte:window on:keydown={handleKeydown} />

<div class="dash-page">

  <!-- Header -->
  <div class="page-hdr">
    <div class="page-hdr-left">
      <p class="dash-page-label">Gestión de propiedades</p>
      <h2 class="dash-page-title">Mis inmuebles</h2>
      <p class="dash-page-sub">Registra, edita y controla el estado de tu cartera on-chain.</p>
    </div>
    <div class="page-hdr-right">
      <div class="stat-pills">
        <div class="stat-pill"><span class="sp-num">{countAll}</span><span class="sp-lbl">Total</span></div>
        <div class="stat-pill green"><span class="sp-num">{countAvail}</span><span class="sp-lbl">Disponibles</span></div>
        <div class="stat-pill blue"><span class="sp-num">{countRent}</span><span class="sp-lbl">Alquiladas</span></div>
      </div>
      <button class="btn-register" on:click={openNew}>
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M12 5v14M5 12h14" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        Registrar propiedad
      </button>
    </div>
  </div>

  {#if apiError}<div class="api-error-banner">{apiError}</div>{/if}

  <!-- Filtros — scroll horizontal para caber todos los estados -->
  <div class="filter-bar">
    <div class="pill-tabs-scroll">
      {#each FILTERS as f}
        <button class="pill-tab" class:active={filter === f.value} on:click={() => filter = f.value}>
          {f.label}
          <span class="pill-count">{f.value === 'all' ? properties.length : properties.filter(p => p.status === f.value).length}</span>
        </button>
      {/each}
    </div>
    <p class="filter-result">{filtered.length} propiedad{filtered.length !== 1 ? 'es' : ''}</p>
  </div>

  <!-- Grid de propiedades -->
  {#if loading}
    <div class="empty-state"><span class="g-spinner"></span><p>Cargando propiedades…</p></div>
  {:else if filtered.length === 0}
    <div class="empty-state">
      <svg width="40" height="40" viewBox="0 0 24 24" fill="none" opacity="0.2"><rect x="2" y="10" width="20" height="12" rx="2" stroke="white" stroke-width="1.5"/><path d="M12 2L2 10h20L12 2z" fill="white" opacity="0.8"/></svg>
      <p>No hay propiedades con este filtro.</p>
      <button class="btn-cancel" on:click={() => filter = 'all'}>Ver todas</button>
    </div>
  {:else}
    <div class="props-grid">
      {#each filtered as prop (prop.propertyId ?? prop.id)}
        {@const st = statusCfg(prop.status)}
        <div class="prop-card">

          <!-- Imagen -->
          <div class="prop-img-wrap">
            <img src={coverImage(prop)} alt={prop.title} class="prop-img" loading="lazy" />
            <div class="prop-overlay-badges">
              <span class="badge {st.cls}">{st.label}</span>
            </div>
            <!-- Contador de imágenes -->
            {#if (prop.images?.length ?? 0) > 1}
              <span class="img-count-badge">
                <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><rect x="3" y="3" width="18" height="18" rx="2" stroke="currentColor" stroke-width="2"/><circle cx="8.5" cy="8.5" r="1.5" fill="currentColor"/><path d="M21 15l-5-5L5 21" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                {prop.images.length}
              </span>
            {/if}
            <!-- Botón lápiz → abre modal editar (único cambio sobre el original) -->
            <button class="prop-edit-btn" title="Editar propiedad" on:click|stopPropagation={() => openEdit(prop)}>
              <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
            </button>
          </div>

          <!-- Cuerpo -->
          <div class="prop-body">
            <div class="prop-meta-row">
              <span class="prop-id mono">{prop.propertyId ?? prop.id}</span>
              <span class="prop-type">{prop.type}</span>
            </div>
            <h3 class="prop-title">{prop.title}</h3>

            <!-- Características técnicas -->
            <div class="prop-features">
              <span class="prop-feat" title="Habitaciones">
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" stroke="currentColor" stroke-width="1.8"/><polyline points="9,22 9,12 15,12 15,22" stroke="currentColor" stroke-width="1.8"/></svg>
                {prop.features?.bedrooms ?? 0} hab.
              </span>
              <span class="prop-feat" title="Baños">
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M4 12h16v4a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4v-4z" stroke="currentColor" stroke-width="1.8"/><path d="M4 12V6a2 2 0 0 1 2-2h2v8" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
                {prop.features?.bathrooms ?? 0} baños
              </span>
              {#if (prop.features?.parkingSpaces ?? 0) > 0}
                <span class="prop-feat" title="Estacionamientos">
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><rect x="1" y="3" width="15" height="13" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M16 8h4l3 3v5h-7V8z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/></svg>
                  {prop.features.parkingSpaces} est.
                </span>
              {/if}
              <span class="prop-feat" title="Área">
                <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M15 3h6v6M9 21H3v-6M21 3l-7 7M3 21l7-7" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
                {prop.area}
              </span>
            </div>

            <!-- Amenidades (max 3) -->
            {#if prop.amenities && prop.amenities.length > 0}
              <div class="prop-amenities">
                {#each prop.amenities.slice(0, 3) as a}
                  <span class="amenity-tag">{a}</span>
                {/each}
                {#if prop.amenities.length > 3}
                  <span class="amenity-tag muted">+{prop.amenities.length - 3}</span>
                {/if}
              </div>
            {/if}

            <!-- Distrito -->
            <div class="prop-location">
              <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M21 10c0 7-9 13-9 13s-9-6-9-13a9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="10" r="3" stroke="currentColor" stroke-width="1.8"/></svg>
              {prop.district}
            </div>

            <!-- Footer: precio + propietario -->
            <div class="prop-footer">
              <div>
                <span class="prop-price">{prop.price}</span>
                {#if (prop.securityDeposit ?? 0) > 0}
                  <span class="prop-deposit">Garantía: {prop.securityDeposit?.toLocaleString('es-PE')} USDC</span>
                {/if}
              </div>
              {#if prop.owner}
                <span class="prop-owner">
                  <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><circle cx="12" cy="7" r="4" stroke="currentColor" stroke-width="1.8"/></svg>
                  {prop.owner}
                </span>
              {/if}
            </div>

            {#if address}
              <a href={getExplorerAddr(chainId, address)} target="_blank" rel="noopener noreferrer" class="prop-explorer-link">Ver wallet en explorador ↗</a>
            {/if}
            <button class="btn-ver-detalle" on:click={() => openDetailModal(prop)}>
              <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><circle cx="11" cy="11" r="8" stroke="currentColor" stroke-width="2"/><path d="m21 21-4.35-4.35" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
              Ver detalle completo
            </button>
          </div>
        </div>
      {/each}
    </div>
  {/if}

</div>

<!-- ══ MODAL DETALLE (original exacto) ═══════════════════════════════════════ -->
{#if modalProp}
  {@const imgs = modalImages(modalProp)}
  {@const st   = statusCfg(modalProp.status)}
  <!-- svelte-ignore a11y-click-events-have-key-events -->
  <!-- svelte-ignore a11y-no-static-element-interactions -->
  <div class="modal-overlay" on:click|self={closeDetailModal} role="dialog" aria-modal="true" aria-label="Detalle de propiedad" tabindex="-1">
    <div class="modal-box">
      <!-- Header -->
      <div class="modal-header">
        <div>
          <span class="modal-title">{modalProp.title}</span>
          <div style="display:flex;gap:8px;align-items:center;margin-top:4px">
            <span class="badge {st.cls}">{st.label}</span>
            <span style="font-size:11px;color:var(--text-muted)">{modalProp.propertyId ?? modalProp.id} · {modalProp.type}</span>
          </div>
        </div>
        <button class="modal-close" on:click={closeDetailModal} aria-label="Cerrar">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        </button>
      </div>

      <div class="modal-body">
        <!-- Galería de imágenes -->
        <div>
          <div class="gallery-main">
            <img src={imgs[modalImgIndex]} alt={modalProp.title} class="gallery-main-img" />
            {#if imgs.length > 1}
              <button class="gallery-nav gallery-prev" on:click={() => modalImgIndex = (modalImgIndex - 1 + imgs.length) % imgs.length} aria-label="Anterior">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M15 18l-6-6 6-6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
              </button>
              <button class="gallery-nav gallery-next" on:click={() => modalImgIndex = (modalImgIndex + 1) % imgs.length} aria-label="Siguiente">
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M9 18l6-6-6-6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
              </button>
              <span class="gallery-counter">{modalImgIndex + 1} / {imgs.length}</span>
            {/if}
          </div>
          {#if imgs.length > 1}
            <div class="gallery-thumbs" style="margin-top:8px">
              {#each imgs as img, i}
                <!-- svelte-ignore a11y-click-events-have-key-events -->
                <!-- svelte-ignore a11y-no-static-element-interactions -->
                <div class="thumb" class:active-thumb={i === modalImgIndex}
                  on:click={() => modalImgIndex = i} role="button" tabindex="0"
                  on:keypress={() => modalImgIndex = i}>
                  <img src={img} alt="img {i+1}" />
                </div>
              {/each}
            </div>
          {/if}
        </div>

        <!-- Características técnicas -->
        <div>
          <p class="modal-section-title">Características técnicas</p>
          <div class="modal-features-grid">
            <div class="modal-feat-card">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" stroke="var(--green)" stroke-width="1.8"/><polyline points="9,22 9,12 15,12 15,22" stroke="var(--green)" stroke-width="1.8"/></svg>
              <span class="modal-feat-val">{modalProp.features?.bedrooms ?? 0}</span>
              <span class="modal-feat-lbl">Habitaciones</span>
            </div>
            <div class="modal-feat-card">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><path d="M4 12h16v4a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4v-4z" stroke="var(--green)" stroke-width="1.8"/><path d="M4 12V6a2 2 0 0 1 2-2h2v8" stroke="var(--green)" stroke-width="1.8" stroke-linecap="round"/></svg>
              <span class="modal-feat-val">{modalProp.features?.bathrooms ?? 0}</span>
              <span class="modal-feat-lbl">Baños</span>
            </div>
            <div class="modal-feat-card">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><rect x="1" y="3" width="15" height="13" rx="2" stroke="var(--green)" stroke-width="1.8"/><path d="M16 8h4l3 3v5h-7V8z" stroke="var(--green)" stroke-width="1.8" stroke-linejoin="round"/></svg>
              <span class="modal-feat-val">{modalProp.features?.parkingSpaces ?? 0}</span>
              <span class="modal-feat-lbl">Estacionamientos</span>
            </div>
            <div class="modal-feat-card">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none"><path d="M15 3h6v6M9 21H3v-6M21 3l-7 7M3 21l7-7" stroke="var(--green)" stroke-width="1.8" stroke-linecap="round"/></svg>
              <span class="modal-feat-val">{modalProp.area}</span>
              <span class="modal-feat-lbl">Área</span>
            </div>
          </div>
        </div>

        <!-- Amenidades -->
        {#if modalProp.amenities && modalProp.amenities.length > 0}
          <div>
            <p class="modal-section-title">Amenidades</p>
            <div class="modal-amenities">
              {#each modalProp.amenities as a}
                <span class="modal-amenity-tag">{a}</span>
              {/each}
            </div>
          </div>
        {/if}

        <!-- Datos económicos -->
        <div>
          <p class="modal-section-title">Datos económicos</p>
          <div class="modal-data-grid">
            <div class="modal-data-item">
              <span class="modal-data-key">Precio</span>
              <span class="modal-data-val" style="color:var(--green)">{modalProp.price}</span>
            </div>
            <div class="modal-data-item">
              <span class="modal-data-key">Depósito de garantía</span>
              <span class="modal-data-val">{(modalProp.securityDeposit ?? 0) > 0 ? `${modalProp.securityDeposit?.toLocaleString('es-PE')} USDC` : '—'}</span>
            </div>
            <div class="modal-data-item">
              <span class="modal-data-key">Estado</span>
              <span class="modal-data-val"><span class="badge {st.cls}">{st.label}</span></span>
            </div>
            <div class="modal-data-item">
              <span class="modal-data-key">Piso</span>
              <span class="modal-data-val">{modalProp.features?.floor ?? '—'}</span>
            </div>
            <div class="modal-data-item">
              <span class="modal-data-key">Tipo</span>
              <span class="modal-data-val">{modalProp.type ?? '—'}</span>
            </div>
            <div class="modal-data-item">
              <span class="modal-data-key">Distrito</span>
              <span class="modal-data-val">{modalProp.district}</span>
            </div>
          </div>
        </div>

        <!-- Propietario + explorador -->
        <div>
          <p class="modal-section-title">Propietario</p>
          <div class="modal-owner-row">
            <div>
              <p class="modal-owner-name">{modalProp.owner ?? '—'}</p>
              {#if address}
                <p style="font-size:11px;color:var(--text-muted);font-family:'Courier New',monospace;margin-top:3px">
                  {address.slice(0,14)}…{address.slice(-8)}
                </p>
              {/if}
            </div>
            {#if address}
              <a href={getExplorerAddr(chainId, address)} target="_blank" rel="noopener noreferrer" class="modal-explorer-link">
                <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                Ver en explorador ↗
              </a>
            {/if}
          </div>
        </div>

        <!-- Acciones del detalle (añadido: Editar + Eliminar) -->
        <div class="modal-detail-actions">
          <button class="btn-confirm" on:click={() => { closeDetailModal(); openEdit(modalProp); }}>
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
            Editar propiedad
          </button>
          <button class="btn-cancel" on:click={closeDetailModal}>Cerrar</button>
          <button class="btn-delete" on:click={() => { const p=modalProp; closeDetailModal(); openDelete(p); }}>
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><polyline points="3,6 5,6 21,6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
            Eliminar
          </button>
        </div>
      </div>
    </div>
  </div>
{/if}

<!-- ══ MODAL NUEVA PROPIEDAD ══════════════════════════════════════════════════ -->
<Modal
  title="Nueva propiedad"
  subtitle="Red: {networkName(chainId)}"
  bind:open={showNew}
  dirty={newDirty}
  size="lg"
  onClose={resetNew}
>
  <div class="form-modal-body">

    <div class="form-card-label">Nueva propiedad · {networkName(chainId)}</div>
    <p class="form-card-sub">Los datos se guardarán en MongoDB y se vincularán a tu wallet.</p>

    <!-- Sección 1: datos básicos -->
    <div class="form-section-title" style="margin-top:16px">Información básica</div>
    <div class="form-grid">
      <label class="field-group" class:field-err={fErrors.title}>
        <span class="field-lbl">Título *</span>
        <input bind:value={fTitle}
          on:input={() => { fTitle=sanitizeText(fTitle); newDirty=true; fErrors.title=validateTitle(fTitle,'El título'); }}
          placeholder="Depa dúplex frente al malecón" />
        {#if fErrors.title}<span class="form-error">{fErrors.title}</span>{/if}
      </label>
      <label class="field-group" class:field-err={fErrors.district}>
        <span class="field-lbl">Distrito *</span>
        <input bind:value={fDistrict}
          on:input={() => { fDistrict=sanitizeText(fDistrict); newDirty=true; fErrors.district=validateTitle(fDistrict,'El distrito'); }}
          placeholder="Miraflores, Lima" />
        {#if fErrors.district}<span class="form-error">{fErrors.district}</span>{/if}
      </label>
      <label class="field-group" class:field-err={fErrors.area}>
        <span class="field-lbl">Área (m²) *</span>
        <input bind:value={fArea} type="number" min="1"
          on:input={() => { newDirty=true; fErrors.area=null; }}
          placeholder="118" />
        {#if fErrors.area}<span class="form-error">{fErrors.area}</span>{/if}
      </label>
      <label class="field-group" class:field-err={fErrors.price}>
        <span class="field-lbl">Precio (USDC) *</span>
        <input bind:value={fPrice} type="number" min="0"
          on:input={() => { newDirty=true; fErrors.price=validateNumber(fPrice,'El precio',{min:0.01}); }}
          placeholder="1200" />
        {#if fErrors.price}<span class="form-error">{fErrors.price}</span>{/if}
      </label>
      <label class="field-group">
        <span class="field-lbl">Depósito de garantía (USDC)</span>
        <input bind:value={fDeposit} type="number" min="0"
          on:input={() => newDirty=true}
          placeholder="2400" />
      </label>
      <!-- Propietario: solo lectura, precargado — nunca muestra error -->
      <label class="field-group">
        <span class="field-lbl">Propietario</span>
        <input value={fOwner} readonly class="field-readonly" placeholder="Nombre del propietario" />
      </label>
      <label class="field-group">
        <span class="field-lbl">Tipo de inmueble</span>
        <select bind:value={fType} on:change={() => newDirty=true}>
          <option>Departamento</option><option>Casa</option>
          <option>Terreno</option><option>Oficina</option>
        </select>
      </label>
      <label class="field-group">
        <span class="field-lbl">Modalidad</span>
        <select bind:value={fModal} on:change={() => newDirty=true}>
          <option>Alquiler</option><option>Compraventa</option><option>Ambos</option>
        </select>
      </label>
      <label class="field-group">
        <span class="field-lbl">Estado inicial</span>
        <select bind:value={fStatus} on:change={() => newDirty=true}>
          <option value="available">Disponible</option>
          <option value="reserved">Reservado</option>
          <option value="paused">Pausada (no publicada)</option>
        </select>
      </label>
    </div>

    <!-- Sección 2: características técnicas (cards con íconos — igual que antes) -->
    <div class="form-section-title" style="margin-top:20px">Características técnicas</div>
    <div class="features-grid">
      <label class="feat-field">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" stroke="currentColor" stroke-width="1.8"/><polyline points="9,22 9,12 15,12 15,22" stroke="currentColor" stroke-width="1.8"/></svg>
        <span class="feat-lbl">Habitaciones</span>
        <input bind:value={fBedrooms} type="number" min="0" max="20" class="feat-input"
          on:change={() => newDirty=true}/>
      </label>
      <label class="feat-field">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M4 12h16v4a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4v-4z" stroke="currentColor" stroke-width="1.8"/><path d="M4 12V6a2 2 0 0 1 2-2h2v8" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
        <span class="feat-lbl">Baños</span>
        <input bind:value={fBathrooms} type="number" min="0" max="20" class="feat-input"
          on:change={() => newDirty=true}/>
      </label>
      <label class="feat-field">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><rect x="1" y="3" width="15" height="13" rx="2" stroke="currentColor" stroke-width="1.8"/><path d="M16 8h4l3 3v5h-7V8z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/><circle cx="5.5" cy="18.5" r="2.5" stroke="currentColor" stroke-width="1.8"/><circle cx="18.5" cy="18.5" r="2.5" stroke="currentColor" stroke-width="1.8"/></svg>
        <span class="feat-lbl">Estacionamientos</span>
        <input bind:value={fParking} type="number" min="0" max="10" class="feat-input"
          on:change={() => newDirty=true}/>
      </label>
      <label class="feat-field">
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none"><path d="M6 9l6-6 6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/><path d="M6 12l6-6 6 6M6 15l6-6 6 6" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg>
        <span class="feat-lbl">Piso</span>
        <input bind:value={fFloor} type="number" min="0" max="100" class="feat-input"
          on:change={() => newDirty=true}/>
      </label>
    </div>

    <!-- Sección 3: amenidades -->
    <div class="form-section-title" style="margin-top:20px">Amenidades</div>
    <div class="amenities-grid">
      {#each AMENITY_OPTIONS as a}
        <button type="button" class="amenity-chip" class:selected={fAmenities.includes(a)} on:click={() => toggleAmenity(a)}>
          {#if fAmenities.includes(a)}
            <svg width="11" height="11" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>
          {/if}
          {a}
        </button>
      {/each}
    </div>

    <!-- Sección 4: imágenes (zona drag & drop con upload Base64) -->
    <div class="form-section-title" style="margin-top:20px">
      Imágenes <span style="font-size:10px;color:var(--text-muted);text-transform:none;letter-spacing:0">JPG/PNG/WebP · máx {MAX_IMAGES} · se comprimen a WebP</span>
    </div>

    <!-- svelte-ignore a11y-click-events-have-key-events -->
    <!-- svelte-ignore a11y-no-static-element-interactions -->
    <div
      class="drop-zone"
      class:dragging={nImageDragging}
      on:dragover|preventDefault={() => nImageDragging=true}
      on:dragleave={() => nImageDragging=false}
      on:drop={onImageDrop}
      on:click={() => document.getElementById('img-input-new').click()}
    >
      <svg width="24" height="24" viewBox="0 0 24 24" fill="none" opacity="0.4"><rect x="3" y="3" width="18" height="18" rx="2" stroke="currentColor" stroke-width="1.5"/><circle cx="8.5" cy="8.5" r="1.5" stroke="currentColor" stroke-width="1.5"/><path d="M21 15l-5-5L5 21" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"/></svg>
      <p class="drop-text">Arrastra tus imágenes aquí o <span class="drop-link">haz clic para seleccionar</span></p>
      <p style="font-size:11px;color:var(--text-muted)">{nImageFiles.length}/{MAX_IMAGES} imágenes · La primera es la portada</p>
    </div>
    <input id="img-input-new" type="file" accept="image/jpeg,image/png,image/webp" multiple style="display:none"
      on:change={(e) => handleImageSelect(e.target.files)} />

    {#if nImageFiles.length > 0}
      <div class="thumbs-grid">
        {#each nImageFiles as img, i}
          <div class="thumb-item">
            <img src={img.preview} alt="preview" class="thumb-img" />
            {#if i === 0}
              <span class="thumb-cover-badge">Portada</span>
            {:else}
              <button class="thumb-cover-btn" title="Hacer portada"
                on:click|stopPropagation={() => moveImageFirst(i)}>★</button>
            {/if}
            <button class="thumb-del" title="Eliminar"
              on:click|stopPropagation={() => removeImage(i)}>✕</button>
            {#if img.progress > 0 && img.progress < 1}
              <div class="thumb-progress"><div class="thumb-progress-bar" style="width:{img.progress*100}%"></div></div>
            {/if}
            {#if img.error}
              <div class="thumb-error">{img.error}</div>
            {/if}
          </div>
        {/each}
      </div>
    {/if}

    <!-- Wallet strip -->
    <div class="wallet-strip" style="margin-top:20px">
      <svg width="13" height="13" viewBox="0 0 24 24" fill="none"><rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.8"/><path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/><path d="M2 10h20" stroke="#22c55e" stroke-width="1.8"/></svg>
      <span class="wallet-strip-text mono">{address ? `${address.slice(0,10)}…${address.slice(-8)}` : 'Sin wallet'}</span>
      <span class="wallet-strip-net">{networkName(chainId)}</span>
    </div>

  </div>

  <!-- Footer con padding extra para que las miniaturas no queden tapadas -->
  <svelte:fragment slot="footer">
    <button class="btn-cancel" on:click={() => showNew=false}>Cancelar</button>
    <button class="btn-confirm" on:click={handleRegister} disabled={registering}>
      {#if registering}<span class="g-spinner"></span> Guardando…
      {:else}
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none"><path d="M9 12l2 2 4-4m6 2a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        Registrar propiedad
      {/if}
    </button>
  </svelte:fragment>
</Modal>

<!-- ══ MODAL EDITAR PROPIEDAD ════════════════════════════════════════════════ -->
{#if editProp}
  {@const locked = hasActiveContract(editProp.propertyId)}
<Modal
  title="Editar propiedad"
  subtitle={editProp.propertyId}
  bind:open={showEdit}
  dirty={editDirty}
  size="md"
>
  <div class="form-modal-body">

    <!-- Campos bloqueados -->
    <div class="form-section-title">Datos fijos (no editables)</div>
    <div class="locked-grid">
      <div class="locked-field"><span class="locked-lbl">Código</span><span class="locked-val mono">{editProp.propertyId}</span></div>
      <div class="locked-field"><span class="locked-lbl">Título</span><span class="locked-val">{editProp.title}</span></div>
      <div class="locked-field"><span class="locked-lbl">Ubicación</span><span class="locked-val">{editProp.district}</span></div>
      <div class="locked-field"><span class="locked-lbl">Propietario</span><span class="locked-val">{editProp.owner}</span></div>
    </div>

    {#if locked}
      <div class="locked-warning" style="margin-top:12px">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" stroke="#f59e0b" stroke-width="2"/>
          <path d="M12 9v4M12 17h.01" stroke="#f59e0b" stroke-width="2" stroke-linecap="round"/>
        </svg>
        Esta propiedad tiene un contrato activo. Solo puedes editar los precios; el estado y la modalidad no se pueden cambiar hasta que el contrato finalice.
      </div>
    {/if}

    <!-- Campos editables -->
    <div class="form-section-title" style="margin-top:18px">Campos editables</div>
    <div class="form-grid">

      {#if editProp.modalidad !== 'Compraventa'}
        <label class="field-group">
          <span class="field-lbl">Precio alquiler (USDC/mes)</span>
          <input bind:value={ePrice} type="number" min="0"
            on:input={() => editDirty=true} />
        </label>
      {/if}

      {#if editProp.modalidad !== 'Alquiler'}
        <label class="field-group">
          <span class="field-lbl">Precio de venta (USDC)</span>
          <input bind:value={eSalePrice} type="number" min="0"
            on:input={() => editDirty=true} />
        </label>
      {/if}

      <label class="field-group" class:disabled={locked}>
        <span class="field-lbl">Modalidad {locked ? '(bloqueada)' : ''}</span>
        <select bind:value={eModal} disabled={locked} on:change={() => editDirty=true}>
          <option>Alquiler</option><option>Compraventa</option><option>Ambos</option>
        </select>
      </label>

      <!-- Estado: select editable con valor actual precargado -->
      <label class="field-group" class:disabled={locked}>
        <span class="field-lbl">Estado {locked ? '(bloqueado — contrato activo)' : ''}</span>
        {#if locked}
          <div class="badge-readonly">
            <span class="badge {statusCfg(eStatus).cls}">{statusCfg(eStatus).label}</span>
            <span style="font-size:11px;color:var(--text-muted);margin-left:8px">No editable mientras haya contrato activo</span>
          </div>
        {:else}
          <select bind:value={eStatus} on:change={() => editDirty=true}>
            <option value="available">Disponible</option>
            <option value="reserved">Reservado</option>
            <option value="repairing">En reparación</option>
            <option value="remodeling">En remodelación</option>
            <option value="paused">Pausada (no publicada)</option>
          </select>
        {/if}
      </label>

    </div>

    <!-- Eliminar (en el modal de edición también) -->
    <div style="margin-top:20px;padding-top:16px;border-top:1px solid var(--border)">
      <button class="btn-delete-sm" on:click={() => { showEdit=false; openDelete(editProp); }}>
        <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><polyline points="3,6 5,6 21,6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
        Eliminar propiedad…
      </button>
    </div>

  </div>

  <svelte:fragment slot="footer">
    <button class="btn-cancel" on:click={() => showEdit=false}>Cancelar</button>
    <button class="btn-confirm" disabled={eSaving} on:click={handleUpdate}>
      {#if eSaving}<span class="g-spinner"></span> Guardando…
      {:else}Guardar cambios{/if}
    </button>
  </svelte:fragment>
</Modal>
{/if}

<!-- ══ MODAL ELIMINAR ══════════════════════════════════════════════════════════ -->
{#if showDelete && deleteProp}
  <Modal
    title="¿Eliminar {deleteProp.propertyId}?"
    bind:open={showDelete}
    size="sm"
  >
    <p style="font-size:13px;color:var(--text-secondary);line-height:1.6">
      Estás a punto de eliminar <strong style="color:var(--text-primary)">{deleteProp.title}</strong>.<br>
      Esta acción no se puede deshacer.
    </p>
    <svelte:fragment slot="footer">
      <button class="btn-cancel" on:click={() => { showDelete=false; deleteProp=null; }}>Cancelar</button>
      <button class="btn-delete" disabled={deleting} on:click={handleDelete}>
        {#if deleting}<span class="g-spinner"></span> Eliminando…
        {:else}
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none"><polyline points="3,6 5,6 21,6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/><path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
          Eliminar definitivamente
        {/if}
      </button>
    </svelte:fragment>
  </Modal>
{/if}

<style>
  .dash-page { display:flex; flex-direction:column; gap:20px; }

  .page-hdr       { display:flex; align-items:flex-start; justify-content:space-between; gap:16px; flex-wrap:wrap; }
  .page-hdr-right { display:flex; align-items:center; gap:12px; flex-wrap:wrap; }

  .api-error-banner {
    font-size:13px; color:var(--color-danger);
    background:var(--color-danger-bg,rgba(239,68,68,.1));
    border:1px solid var(--color-danger-border,rgba(239,68,68,.3));
    padding:10px 14px; border-radius:var(--radius-md);
  }

  /* Stat pills */
  .stat-pills { display:flex; gap:8px; }
  .stat-pill {
    display:flex; flex-direction:column; align-items:center;
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:8px 14px; min-width:64px;
  }
  .stat-pill.green { border-color:var(--color-success-border); background:var(--color-success-bg); }
  .stat-pill.blue  { border-color:var(--color-info-border);    background:var(--color-info-bg); }
  .sp-num { font-size:20px; font-weight:800; color:var(--text-primary); line-height:1; }
  .stat-pill.green .sp-num { color:var(--color-success); }
  .stat-pill.blue  .sp-num { color:var(--color-info); }
  .sp-lbl { font-size:10px; color:var(--text-muted); margin-top:2px; }

  .btn-register {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:600;
    padding:9px 18px; border-radius:var(--radius-md); border:none;
    transition:background .2s, transform .1s; cursor:pointer;
    outline:none;
  }
  .btn-register:hover { background:var(--green-light); transform:translateY(-1px); }
  .btn-register:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }

  /* ── Filtros con scroll horizontal ── */
  .filter-bar { display:flex; align-items:center; justify-content:space-between; gap:12px; flex-wrap:wrap; }
  .pill-tabs-scroll { display:flex; gap:6px; overflow-x:auto; padding-bottom:2px; flex:1; }
  .pill-tabs-scroll::-webkit-scrollbar { height:3px; }
  .pill-tabs-scroll::-webkit-scrollbar-thumb { background:var(--border-light); border-radius:3px; }

  .pill-tab {
    display:inline-flex; align-items:center; gap:5px; white-space:nowrap;
    padding:6px 14px; border-radius:999px; font-size:12px; font-weight:500;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); cursor:pointer; transition:all .15s; flex-shrink:0;
    outline:none;
  }
  .pill-tab:hover   { color:var(--text-primary); border-color:var(--border-light); }
  .pill-tab.active  { background:rgba(34,197,94,.12); border-color:var(--green); color:var(--green); font-weight:700; }
  .pill-tab:focus-visible { outline:2px solid rgba(34,197,94,.5); }
  .pill-count {
    display:inline-flex; align-items:center; justify-content:center;
    min-width:18px; height:18px; padding:0 5px;
    background:var(--bg-elevated-2); border-radius:999px;
    font-size:10px; color:var(--text-muted); margin-left:5px;
  }
  .pill-tab.active .pill-count { background:rgba(34,197,94,.15); color:var(--green); }
  .filter-result { font-size:12px; color:var(--text-muted); white-space:nowrap; }

  /* Grid de cards */
  .props-grid { display:grid; grid-template-columns:repeat(3,1fr); gap:16px; }
  .prop-card {
    background:var(--bg-card); border:1px solid var(--border);
    border-radius:var(--radius-xl); overflow:hidden;
    transition:border-color .2s, transform .2s;
  }
  .prop-card:hover { border-color:var(--border-strong); transform:translateY(-2px); }

  .prop-img-wrap { position:relative; height:180px; overflow:hidden; background:var(--bg-elevated); }
  .prop-img { width:100%; height:100%; object-fit:cover; transition:transform .5s; }
  .prop-card:hover .prop-img { transform:scale(1.04); }

  /* Pills de estado — fondo oscuro translúcido con blur, legibles sobre cualquier foto */
  .prop-overlay-badges { position:absolute; top:10px; left:10px; }
  .badge {
    display:inline-flex; align-items:center; gap:4px;
    font-size:11px; font-weight:700; padding:3px 10px; border-radius:999px;
    backdrop-filter:blur(8px); -webkit-backdrop-filter:blur(8px);
  }
  /* Estados — todos con fondo oscuro semitransparente + borde + texto del color */
  .badge-success  { background:rgba(0,0,0,.55); border:1px solid rgba(34,197,94,.6);  color:#4ade80; }
  .badge-warning  { background:rgba(0,0,0,.55); border:1px solid rgba(245,158,11,.6); color:#fbbf24; }
  .badge-info     { background:rgba(0,0,0,.55); border:1px solid rgba(59,130,246,.6); color:#60a5fa; }
  .badge-neutral  { background:rgba(0,0,0,.55); border:1px solid rgba(139,92,246,.6); color:#a78bfa; }
  .badge-danger   { background:rgba(0,0,0,.55); border:1px solid rgba(239,68,68,.6);  color:#f87171; }
  .badge-orange   { background:rgba(0,0,0,.55); border:1px solid rgba(249,115,22,.6); color:#fb923c; }
  .badge-muted    { background:rgba(0,0,0,.55); border:1px solid rgba(107,114,128,.6);color:#9ca3af; }

  .img-count-badge {
    position:absolute; bottom:8px; right:8px;
    display:inline-flex; align-items:center; gap:4px;
    font-size:11px; background:rgba(0,0,0,.6); color:#fff;
    padding:3px 8px; border-radius:999px; backdrop-filter:blur(4px);
  }
  /* Botón lápiz (original: arriba derecha) */
  .prop-edit-btn {
    position:absolute; top:10px; right:10px;
    width:30px; height:30px;
    background:rgba(10,10,10,.75); backdrop-filter:blur(4px);
    border:1px solid var(--border); border-radius:var(--radius-sm);
    color:var(--text-muted); display:flex; align-items:center; justify-content:center;
    cursor:pointer; transition:color .2s; outline:none;
  }
  .prop-edit-btn:hover { color:var(--green); border-color:rgba(34,197,94,.4); }
  .prop-edit-btn:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }

  .prop-body { padding:16px; display:flex; flex-direction:column; gap:9px; }
  .prop-meta-row { display:flex; align-items:center; justify-content:space-between; }
  .prop-id   { font-family:'Courier New',monospace; font-size:11px; color:var(--text-faint); }
  .prop-type { font-size:11px; color:var(--text-muted); }
  .prop-title { font-size:15px; font-weight:700; color:var(--text-primary); line-height:1.3; }

  .prop-features { display:flex; gap:10px; flex-wrap:wrap; }
  .prop-feat {
    display:inline-flex; align-items:center; gap:4px;
    font-size:11px; color:var(--text-muted);
    background:var(--bg-elevated); border:1px solid var(--border);
    padding:3px 8px; border-radius:999px;
  }

  .prop-amenities { display:flex; gap:5px; flex-wrap:wrap; }
  .amenity-tag {
    font-size:10px; color:var(--text-muted);
    background:var(--bg-elevated); border:1px solid var(--border);
    padding:2px 7px; border-radius:999px;
  }
  .amenity-tag.muted { color:var(--text-faint); }

  .prop-location { display:flex; align-items:center; gap:4px; font-size:11px; color:var(--text-muted); }

  .prop-footer { display:flex; align-items:flex-end; justify-content:space-between; padding-top:8px; border-top:1px solid var(--border); }
  .prop-price   { font-family:'Courier New',monospace; font-size:13px; font-weight:700; color:var(--green); display:block; }
  .prop-deposit { font-size:10px; color:var(--text-muted); display:block; margin-top:2px; }
  .prop-owner   { font-size:11px; color:var(--text-faint); display:flex; align-items:center; gap:3px; }
  .prop-explorer-link { font-size:11px; color:var(--text-muted); transition:color .2s; }
  .prop-explorer-link:hover { color:var(--green); }
  .btn-ver-detalle {
    display:inline-flex; align-items:center; gap:6px; width:100%;
    justify-content:center; margin-top:4px;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); font-size:12px;
    padding:7px 12px; border-radius:var(--radius-md); cursor:pointer;
    transition:color .2s, border-color .2s; outline:none;
  }
  .btn-ver-detalle:hover { color:var(--green); border-color:rgba(34,197,94,.3); }

  .empty-state { display:flex; flex-direction:column; align-items:center; gap:12px; padding:48px 0; color:var(--text-muted); font-size:14px; }

  .mono { font-family:'Courier New',monospace; }
  .g-spinner {
    display:inline-block; width:16px; height:16px;
    border:2px solid rgba(34,197,94,.15); border-top-color:var(--green);
    border-radius:50%; animation:spin .7s linear infinite;
  }
  @keyframes spin { to { transform:rotate(360deg); } }

  /* ── Modal detalle (original) ── */
  .modal-overlay {
    position:fixed; inset:0; z-index:200;
    background:rgba(0,0,0,.75); backdrop-filter:blur(6px);
    display:flex; align-items:center; justify-content:center;
    padding:16px;
  }
  .modal-box {
    background:var(--bg-card); border:1px solid var(--border);
    border-radius:var(--radius-xl); width:100%; max-width:760px;
    max-height:90vh; overflow-y:auto;
    display:flex; flex-direction:column;
  }
  .modal-header {
    display:flex; align-items:center; justify-content:space-between;
    padding:18px 22px; border-bottom:1px solid var(--border); flex-shrink:0;
  }
  .modal-title { font-size:17px; font-weight:800; color:var(--text-primary); }
  .modal-close {
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-muted); width:32px; height:32px;
    border-radius:var(--radius-md); display:flex; align-items:center; justify-content:center;
    cursor:pointer; transition:color .2s; flex-shrink:0;
    outline:none; /* fix outline amarillo */
  }
  .modal-close:hover { color:var(--text-primary); }
  .modal-close:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }
  .modal-body { padding:22px; display:flex; flex-direction:column; gap:20px; }

  /* Galería */
  .gallery-main { position:relative; height:260px; border-radius:var(--radius-lg); overflow:hidden; background:var(--bg-elevated); }
  .gallery-main-img { width:100%; height:100%; object-fit:cover; }
  .gallery-nav {
    position:absolute; top:50%; transform:translateY(-50%);
    background:rgba(0,0,0,.6); border:1px solid rgba(255,255,255,.15);
    color:#fff; width:36px; height:36px; border-radius:50%;
    display:flex; align-items:center; justify-content:center;
    cursor:pointer; transition:background .2s; backdrop-filter:blur(4px); outline:none;
  }
  .gallery-nav:hover { background:rgba(0,0,0,.8); }
  .gallery-prev { left:10px; }
  .gallery-next { right:10px; }
  .gallery-counter {
    position:absolute; bottom:10px; right:10px;
    font-size:11px; background:rgba(0,0,0,.6);
    color:#fff; padding:3px 8px; border-radius:999px;
  }
  .gallery-thumbs { display:flex; gap:6px; flex-wrap:wrap; }
  .thumb {
    width:60px; height:44px; border-radius:var(--radius-sm); overflow:hidden;
    border:2px solid transparent; cursor:pointer; flex-shrink:0; transition:border-color .15s;
  }
  .thumb.active-thumb { border-color:var(--green); }
  .thumb img { width:100%; height:100%; object-fit:cover; }

  .modal-section-title {
    font-size:10px; letter-spacing:.1em; text-transform:uppercase;
    color:var(--text-muted); margin-bottom:10px;
  }
  .modal-features-grid { display:grid; grid-template-columns:repeat(4,1fr); gap:10px; }
  .modal-feat-card {
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:12px 8px;
    display:flex; flex-direction:column; align-items:center; gap:5px;
  }
  .modal-feat-val  { font-size:22px; font-weight:800; color:var(--text-primary); line-height:1; }
  .modal-feat-lbl  { font-size:10px; color:var(--text-muted); }

  .modal-amenities { display:flex; flex-wrap:wrap; gap:6px; }
  .modal-amenity-tag {
    font-size:12px; color:var(--green);
    background:rgba(34,197,94,.1); border:1px solid rgba(34,197,94,.25);
    padding:4px 10px; border-radius:999px;
  }

  .modal-data-grid { display:grid; grid-template-columns:1fr 1fr; gap:12px; }
  .modal-data-item { display:flex; flex-direction:column; gap:2px; }
  .modal-data-key  { font-size:10px; text-transform:uppercase; letter-spacing:.06em; color:var(--text-muted); }
  .modal-data-val  { font-size:13px; color:var(--text-primary); font-weight:500; }

  .modal-owner-row {
    display:flex; align-items:center; justify-content:space-between;
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:12px 16px;
  }
  .modal-owner-name { font-size:14px; font-weight:700; color:var(--text-primary); }
  .modal-explorer-link {
    display:inline-flex; align-items:center; gap:6px;
    font-size:12px; color:var(--green); transition:opacity .2s;
  }
  .modal-explorer-link:hover { opacity:.75; }

  /* Acciones del detalle (añadidas) */
  .modal-detail-actions { display:flex; gap:10px; flex-wrap:wrap; padding-top:8px; border-top:1px solid var(--border); }

  /* ── Formulario en modal ── */
  .form-modal-body { display:flex; flex-direction:column; gap:12px; }
  .form-card-label { font-size:11px; letter-spacing:.08em; text-transform:uppercase; color:var(--text-muted); }
  .form-card-sub   { font-size:12px; color:var(--text-secondary); }
  .form-section-title {
    font-size:11px; letter-spacing:.08em; text-transform:uppercase;
    color:var(--text-muted); padding-bottom:8px; border-bottom:1px solid var(--border);
  }
  .form-grid  { display:grid; grid-template-columns:repeat(2,1fr); gap:14px; }
  .field-group { display:flex; flex-direction:column; gap:6px; }
  .field-group.disabled select { opacity:.4; cursor:not-allowed; }
  .field-lbl   { font-size:11px; font-family:'Courier New',monospace; color:var(--text-muted); }
  .field-group input, .field-group select {
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-primary); font-size:13px; font-family:inherit;
    padding:9px 12px; border-radius:var(--radius-md); outline:none;
    transition:border-color .2s;
  }
  .field-group input:focus, .field-group select:focus { border-color:rgba(34,197,94,.5); }
  .field-group.field-err input { border-color:rgba(239,68,68,.5); }
  .field-readonly { opacity:.6; cursor:not-allowed !important; }
  .form-error { font-size:11px; color:var(--color-danger,#ef4444); }

  /* Características en el formulario */
  .features-grid { display:grid; grid-template-columns:repeat(4,1fr); gap:12px; }
  .feat-field {
    display:flex; flex-direction:column; align-items:center; gap:6px;
    background:var(--bg-elevated); border:1px solid var(--border);
    border-radius:var(--radius-md); padding:12px 8px; cursor:default;
  }
  .feat-lbl   { font-size:11px; color:var(--text-muted); text-align:center; }
  .feat-input {
    width:60px; background:var(--bg-card); border:1px solid var(--border);
    color:var(--text-primary); font-size:18px; font-weight:700;
    text-align:center; padding:4px; border-radius:var(--radius-sm); outline:none;
  }
  .feat-input:focus { border-color:rgba(34,197,94,.5); }

  /* Amenidades */
  .amenities-grid { display:flex; flex-wrap:wrap; gap:8px; }
  .amenity-chip {
    display:inline-flex; align-items:center; gap:5px;
    font-size:12px; color:var(--text-secondary);
    background:var(--bg-elevated); border:1px solid var(--border);
    padding:5px 12px; border-radius:999px; cursor:pointer; transition:all .15s; outline:none;
  }
  .amenity-chip:hover    { border-color:rgba(34,197,94,.4); color:var(--green); }
  .amenity-chip.selected { background:rgba(34,197,94,.12); border-color:var(--green); color:var(--green); font-weight:500; }

  /* Drop zone imágenes */
  .drop-zone {
    border:2px dashed var(--border-light); border-radius:var(--radius-lg);
    padding:24px; display:flex; flex-direction:column; align-items:center; gap:8px;
    cursor:pointer; transition:border-color .2s, background .2s;
  }
  .drop-zone:hover, .drop-zone.dragging { border-color:var(--green); background:rgba(34,197,94,.04); }
  .drop-text  { font-size:13px; color:var(--text-muted); text-align:center; }
  .drop-link  { color:var(--green); font-weight:500; }

  /* Miniaturas — padding inferior para no quedar tapadas por el footer */
  .thumbs-grid { display:flex; gap:8px; flex-wrap:wrap; padding-bottom:8px; }
  .thumb-item  { position:relative; width:80px; height:80px; border-radius:var(--radius-md); overflow:hidden; border:1px solid var(--border); }
  .thumb-img   { width:100%; height:100%; object-fit:cover; }
  .thumb-cover-badge { position:absolute; bottom:0; left:0; right:0; background:rgba(34,197,94,.85); color:#000; font-size:9px; font-weight:700; text-align:center; padding:2px; }
  .thumb-cover-btn   { position:absolute; bottom:0; left:0; right:0; background:rgba(0,0,0,.55); color:#fbbf24; font-size:12px; border:none; cursor:pointer; padding:2px; text-align:center; }
  .thumb-del   { position:absolute; top:2px; right:2px; background:rgba(0,0,0,.7); color:white; border:none; border-radius:50%; width:18px; height:18px; font-size:10px; display:flex; align-items:center; justify-content:center; cursor:pointer; outline:none; }
  .thumb-progress     { position:absolute; bottom:0; left:0; right:0; height:3px; background:var(--border); }
  .thumb-progress-bar { height:100%; background:var(--green); transition:width .2s; }
  .thumb-error { position:absolute; inset:0; background:rgba(239,68,68,.8); color:white; font-size:9px; display:flex; align-items:center; justify-content:center; text-align:center; padding:4px; }

  /* Wallet strip */
  .wallet-strip {
    display:flex; align-items:center; gap:8px;
    background:rgba(34,197,94,.05); border:1px solid rgba(34,197,94,.2);
    border-radius:var(--radius-md); padding:8px 14px;
  }
  .wallet-strip-text { font-size:12px; color:var(--text-secondary); font-family:'Courier New',monospace; flex:1; }
  .wallet-strip-net  {
    font-size:11px; color:var(--green);
    background:rgba(34,197,94,.1); border:1px solid rgba(34,197,94,.25);
    padding:2px 8px; border-radius:999px;
  }

  /* Botones */
  .btn-confirm {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--green); color:#000; font-size:13px; font-weight:600;
    padding:9px 20px; border-radius:var(--radius-md); border:none; cursor:pointer;
    transition:background .2s; outline:none;
  }
  .btn-confirm:disabled { opacity:.6; cursor:not-allowed; }
  .btn-confirm:not(:disabled):hover { background:var(--green-light); }
  .btn-confirm:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }

  .btn-cancel {
    display:inline-flex; align-items:center; gap:7px;
    background:var(--bg-elevated); border:1px solid var(--border);
    color:var(--text-secondary); font-size:13px;
    padding:9px 18px; border-radius:var(--radius-md); cursor:pointer;
    transition:color .2s; outline:none;
  }
  .btn-cancel:hover { color:var(--text-primary); }
  .btn-cancel:focus-visible { outline:2px solid rgba(34,197,94,.5); outline-offset:2px; }

  .btn-delete {
    display:inline-flex; align-items:center; gap:7px;
    background:rgba(239,68,68,.08); border:1px solid rgba(239,68,68,.35);
    color:#f87171; font-size:13px; font-weight:600;
    padding:9px 18px; border-radius:var(--radius-md); cursor:pointer;
    transition:background .2s; outline:none;
  }
  .btn-delete:hover:not(:disabled) { background:rgba(239,68,68,.15); }
  .btn-delete:disabled { opacity:.5; cursor:not-allowed; }
  .btn-delete:focus-visible { outline:2px solid rgba(239,68,68,.5); outline-offset:2px; }

  .btn-delete-sm {
    display:inline-flex; align-items:center; gap:6px;
    background:none; border:none; color:var(--color-danger,#ef4444);
    font-size:12px; cursor:pointer; padding:4px 0;
    transition:opacity .2s; outline:none;
  }
  .btn-delete-sm:hover { opacity:.75; }

  /* Campos bloqueados (editar) */
  .locked-grid  { display:grid; grid-template-columns:1fr 1fr; gap:10px; }
  .locked-field { display:flex; flex-direction:column; gap:3px; background:var(--bg-elevated); border:1px solid var(--border); border-radius:var(--radius-md); padding:10px 12px; }
  .locked-lbl   { font-size:10px; color:var(--text-muted); }
  .locked-val   { font-size:12px; color:var(--text-secondary); }
  .locked-warning {
    display:flex; gap:8px; align-items:flex-start;
    background:rgba(245,158,11,.07); border:1px solid rgba(245,158,11,.3);
    border-radius:var(--radius-md); padding:10px 14px;
    font-size:12px; color:#fbbf24; line-height:1.5;
  }
  .badge-readonly { display:flex; align-items:center; padding:9px 12px; background:var(--bg-elevated); border:1px solid var(--border); border-radius:var(--radius-md); }

  @media (max-width:1024px) {
    .props-grid { grid-template-columns:repeat(2,1fr); }
    .features-grid { grid-template-columns:repeat(2,1fr); }
  }
  @media (max-width:640px) {
    .props-grid { grid-template-columns:1fr; }
    .form-grid  { grid-template-columns:1fr; }
    .features-grid { grid-template-columns:repeat(2,1fr); }
    .page-hdr { flex-direction:column; }
    .modal-features-grid { grid-template-columns:repeat(2,1fr); }
    .modal-data-grid     { grid-template-columns:1fr; }
  }
</style>
