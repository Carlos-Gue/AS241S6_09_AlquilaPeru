<script>
  /**
   * Modal.svelte — Componente modal reutilizable de AlquilaPeru
   *
   * Props:
   *   title        {string}   — Título del modal
   *   subtitle     {string?}  — Subtítulo opcional
   *   open         {boolean}  — Controla visibilidad (bind:open)
   *   dirty        {boolean}  — true si hay cambios sin guardar (activa confirmación al cerrar)
   *   maxWidth     {string}   — CSS max-width (default "620px")
   *   size         {string}   — 'sm'|'md'|'lg'|'xl' (alternativa a maxWidth)
   *   noPadding    {boolean}  — Elimina el padding del body (para contenido full-bleed)
   *   onClose      {function} — Callback cuando el modal se cierra definitivamente
   *
   * Slots:
   *   default      — Contenido del body
   *   footer       — Acciones (botones guardar/cancelar)
   *
   * El modal:
   *   - Cierra con ESC, botón X y clic en el overlay
   *   - Si dirty=true, muestra confirmación antes de cerrar
   *   - Atrapa el foco (Tab/Shift+Tab ciclan dentro del modal)
   *   - Scroll interno en el body
   *   - Responsive: full-screen en móvil
   *   - Respeta prefers-reduced-motion
   */

  import { createEventDispatcher, onMount, onDestroy, tick } from 'svelte';

  export let title    = '';
  export let subtitle = '';
  export let open     = false;
  export let dirty    = false;
  export let maxWidth = '';
  export let size     = 'md';    // 'sm'|'md'|'lg'|'xl'
  export let noPadding = false;
  export let onClose  = () => {};

  const dispatch = createEventDispatcher();

  // Mapa size → max-width
  const SIZE_MAP = { sm: '420px', md: '620px', lg: '780px', xl: '960px' };
  $: computedMaxWidth = maxWidth || SIZE_MAP[size] || SIZE_MAP.md;

  // Estado del diálogo de confirmación de cierre
  let confirmingClose = false;

  // Referencia al modal para atrapar el foco
  let modalEl;
  let previousFocus;

  // ─── Apertura/cierre reactivo ─────────────────────────────────────────────
  $: if (open) {
    tick().then(() => trapFocusOnOpen());
  }

  function trapFocusOnOpen() {
    previousFocus = document.activeElement;
    if (!modalEl) return;
    const first = getFocusable()[0];
    first?.focus();
  }

  function getFocusable() {
    if (!modalEl) return [];
    return Array.from(
      modalEl.querySelectorAll(
        'button:not([disabled]), [href], input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])'
      )
    );
  }

  // ─── Gestión de cierre ────────────────────────────────────────────────────
  function requestClose() {
    if (dirty) {
      confirmingClose = true;
    } else {
      closeNow();
    }
  }

  function closeNow() {
    confirmingClose = false;
    open = false;
    onClose();
    dispatch('close');
    // Restaurar foco al elemento que lo tenía antes de abrir
    if (previousFocus && typeof previousFocus.focus === 'function') {
      previousFocus.focus();
    }
  }

  function cancelConfirm() {
    confirmingClose = false;
  }

  // ─── Teclado ─────────────────────────────────────────────────────────────
  function handleKeydown(e) {
    if (!open) return;

    if (e.key === 'Escape') {
      e.preventDefault();
      e.stopPropagation();
      if (confirmingClose) {
        cancelConfirm();
      } else {
        requestClose();
      }
    }

    // Atrapar Tab dentro del modal
    if (e.key === 'Tab') {
      const focusable = getFocusable();
      if (!focusable.length) return;
      const first = focusable[0];
      const last  = focusable[focusable.length - 1];

      if (e.shiftKey) {
        if (document.activeElement === first) {
          e.preventDefault();
          last.focus();
        }
      } else {
        if (document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    }
  }

  // Bloquear scroll del body cuando el modal está abierto
  $: if (typeof document !== 'undefined') {
    if (open) {
      document.body.style.overflow = 'hidden';
    } else {
      document.body.style.overflow = '';
    }
  }

  onDestroy(() => {
    if (typeof document !== 'undefined') {
      document.body.style.overflow = '';
    }
  });
</script>

<svelte:window on:keydown={handleKeydown} />

{#if open}
  <!-- Overlay -->
  <!-- svelte-ignore a11y-click-events-have-key-events -->
  <!-- svelte-ignore a11y-no-static-element-interactions -->
  <div
    class="modal-overlay"
    on:click|self={requestClose}
    role="presentation"
  >
    <!-- Panel del modal -->
    <div
      class="modal-panel"
      style="max-width:{computedMaxWidth}"
      bind:this={modalEl}
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-title"
    >
      <!-- Header -->
      <div class="modal-header">
        <div class="modal-title-block">
          {#if title}
            <h2 class="modal-title" id="modal-title">{title}</h2>
          {/if}
          {#if subtitle}
            <p class="modal-subtitle">{subtitle}</p>
          {/if}
        </div>
        <button class="modal-close-btn" on:click={requestClose} aria-label="Cerrar modal">
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
          </svg>
        </button>
      </div>

      <!-- Body con scroll interno -->
      <div class="modal-body" class:no-padding={noPadding}>
        <slot />
      </div>

      <!-- Footer (acciones) -->
      {#if $$slots.footer}
        <div class="modal-footer">
          <slot name="footer" />
        </div>
      {/if}

      <!-- Diálogo de confirmación de cierre (overlay interno) -->
      {#if confirmingClose}
        <div class="confirm-overlay" role="alertdialog" aria-labelledby="confirm-title">
          <div class="confirm-box">
            <div class="confirm-icon">
              <svg width="22" height="22" viewBox="0 0 24 24" fill="none">
                <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"
                  stroke="#f59e0b" stroke-width="2" stroke-linejoin="round"/>
                <path d="M12 9v4M12 17h.01" stroke="#f59e0b" stroke-width="2" stroke-linecap="round"/>
              </svg>
            </div>
            <p id="confirm-title" class="confirm-title">¿Descartar cambios?</p>
            <p class="confirm-desc">Tienes cambios sin guardar. Si cierras, se perderán.</p>
            <div class="confirm-actions">
              <button class="confirm-cancel" on:click={cancelConfirm}>
                Seguir editando
              </button>
              <button class="confirm-discard" on:click={closeNow}>
                Descartar y cerrar
              </button>
            </div>
          </div>
        </div>
      {/if}
    </div>
  </div>
{/if}

<style>
  /* ── Overlay ── */
  .modal-overlay {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.75);
    backdrop-filter: blur(3px);
    z-index: 1000;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 20px;
    animation: overlay-in 0.15s ease both;
  }

  @keyframes overlay-in {
    from { opacity: 0; }
    to   { opacity: 1; }
  }

  @media (prefers-reduced-motion: reduce) {
    .modal-overlay { animation: none; }
    .modal-panel   { animation: none !important; }
  }

  /* ── Panel ── */
  .modal-panel {
    position: relative;
    background: var(--bg-card, #141414);
    border: 1px solid var(--border-light, #2e2e2e);
    border-radius: var(--radius-xl, 14px);
    width: 100%;
    max-height: calc(100vh - 48px);
    display: flex;
    flex-direction: column;
    box-shadow: 0 24px 60px rgba(0,0,0,0.6), 0 0 0 1px rgba(34,197,94,0.06);
    animation: panel-in 0.22s cubic-bezier(0.34, 1.4, 0.64, 1) both;
  }

  @keyframes panel-in {
    from { opacity: 0; transform: translateY(16px) scale(0.98); }
    to   { opacity: 1; transform: translateY(0)    scale(1);    }
  }

  /* ── Header ── */
  .modal-header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 16px;
    padding: 22px 24px 16px;
    border-bottom: 1px solid var(--border, #242424);
    flex-shrink: 0;
  }

  .modal-title-block { flex: 1; min-width: 0; }

  .modal-title {
    font-size: 17px;
    font-weight: 800;
    color: var(--text-primary, #f5f5f5);
    letter-spacing: -0.02em;
    line-height: 1.3;
  }

  .modal-subtitle {
    font-size: 12px;
    color: var(--text-muted, #888);
    margin-top: 4px;
    line-height: 1.5;
  }

  .modal-close-btn {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 30px;
    height: 30px;
    background: var(--bg-elevated, #1e1e1e);
    border: 1px solid var(--border, #242424);
    border-radius: var(--radius-sm, 6px);
    color: var(--text-muted, #888);
    flex-shrink: 0;
    transition: color 0.15s, background 0.15s, border-color 0.15s;
  }
  .modal-close-btn:hover {
    color: var(--text-primary, #f5f5f5);
    background: var(--border-light, #2e2e2e);
    border-color: var(--border-strong, #3a3a3a);
  }

  /* ── Body ── */
  .modal-body {
    flex: 1;
    overflow-y: auto;
    padding: 20px 24px;
    overscroll-behavior: contain;
  }

  .modal-body.no-padding {
    padding: 0;
  }

  /* Scrollbar personalizada */
  .modal-body::-webkit-scrollbar        { width: 5px; }
  .modal-body::-webkit-scrollbar-track  { background: transparent; }
  .modal-body::-webkit-scrollbar-thumb  { background: var(--border-light, #2e2e2e); border-radius: 3px; }

  /* ── Footer ── */
  .modal-footer {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    gap: 10px;
    padding: 14px 24px;
    border-top: 1px solid var(--border, #242424);
    flex-shrink: 0;
    flex-wrap: wrap;
  }

  /* ── Confirmación de cierre (overlay interno) ── */
  .confirm-overlay {
    position: absolute;
    inset: 0;
    background: rgba(0,0,0,0.80);
    backdrop-filter: blur(4px);
    border-radius: inherit;
    display: flex;
    align-items: center;
    justify-content: center;
    z-index: 10;
    padding: 24px;
    animation: overlay-in 0.15s ease both;
  }

  .confirm-box {
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 10px;
    text-align: center;
    max-width: 300px;
  }

  .confirm-icon {
    width: 48px;
    height: 48px;
    border-radius: 50%;
    background: rgba(245, 158, 11, 0.1);
    border: 1px solid rgba(245, 158, 11, 0.3);
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 4px;
  }

  .confirm-title {
    font-size: 15px;
    font-weight: 700;
    color: var(--text-primary, #f5f5f5);
  }

  .confirm-desc {
    font-size: 13px;
    color: var(--text-muted, #888);
    line-height: 1.5;
  }

  .confirm-actions {
    display: flex;
    gap: 10px;
    margin-top: 6px;
  }

  .confirm-cancel {
    padding: 9px 16px;
    background: var(--bg-elevated, #1e1e1e);
    border: 1px solid var(--border-light, #2e2e2e);
    border-radius: var(--radius-md, 8px);
    color: var(--text-secondary, #aaa);
    font-size: 13px;
    font-weight: 500;
    transition: background 0.15s, color 0.15s;
  }
  .confirm-cancel:hover { background: var(--border-light, #2e2e2e); color: var(--text-primary, #f5f5f5); }

  .confirm-discard {
    padding: 9px 16px;
    background: rgba(239, 68, 68, 0.1);
    border: 1px solid rgba(239, 68, 68, 0.35);
    border-radius: var(--radius-md, 8px);
    color: #f87171;
    font-size: 13px;
    font-weight: 600;
    transition: background 0.15s;
  }
  .confirm-discard:hover { background: rgba(239, 68, 68, 0.18); }

  /* ── Mobile full-screen ── */
  @media (max-width: 600px) {
    .modal-overlay {
      padding: 0;
      align-items: flex-end;
    }

    .modal-panel {
      border-radius: 16px 16px 0 0;
      max-height: 92vh;
      animation: panel-in-mobile 0.25s cubic-bezier(0.34, 1.2, 0.64, 1) both;
    }

    @keyframes panel-in-mobile {
      from { transform: translateY(100%); opacity: 0; }
      to   { transform: translateY(0);    opacity: 1; }
    }
  }
</style>
