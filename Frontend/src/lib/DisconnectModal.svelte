<script>
  import { walletState, shortAddress, cancelDisconnect, disconnectWallet } from './stores/wallet.js';

  async function handleConfirmDisconnect() {
    await disconnectWallet();
  }

  function handleCancel() {
    cancelDisconnect();
  }

  function handleKeydown(e) {
    if (e.key === 'Escape') handleCancel();
  }
</script>

<svelte:window on:keydown={handleKeydown} />

<!-- svelte-ignore a11y-click-events-have-key-events -->
<!-- svelte-ignore a11y-no-static-element-interactions -->
<div class="overlay" on:click|self={handleCancel}>
  <div class="modal" role="dialog" aria-modal="true" aria-labelledby="dc-title">

    <!-- Icono -->
    <div class="icon-wrap">
      <svg width="26" height="26" viewBox="0 0 24 24" fill="none">
        <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" stroke="#ef4444" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
        <path d="M16 17l5-5-5-5M21 12H9" stroke="#ef4444" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>
    </div>

    <h3 id="dc-title" class="title">¿Cerrar sesión?</h3>

    <!-- Wallet activa -->
    <div class="wallet-pill">
      <span class="w-dot"></span>
      <span class="w-addr mono">{$shortAddress ?? '—'}</span>
      <span class="w-net">· Chain {$walletState.chainId ?? '—'}</span>
    </div>

    <p class="desc">
      Tu wallet se desvinculará de la dApp. Para volver a operar
      necesitarás conectarla de nuevo y confirmar el acceso.
    </p>

    <!-- Acciones: dos botones al mismo nivel -->
    <div class="actions">
      <button class="btn-cancel" on:click={handleCancel}>
        Cancelar
      </button>
      <button class="btn-confirm" on:click={handleConfirmDisconnect}>
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9"
            stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
        Desconectar
      </button>
    </div>

    <p class="footer-note">
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="#22c55e" stroke-width="2"/>
        <path d="M12 8v4m0 4h.01" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/>
      </svg>
      Nunca compartimos tus llaves privadas.
    </p>
  </div>
</div>

<style>
  .overlay {
    position: fixed;
    inset: 0;
    background: rgba(0, 0, 0, 0.75);
    backdrop-filter: blur(6px);
    z-index: 200;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 20px;
    animation: fadeIn 0.15s ease;
  }

  @keyframes fadeIn { from { opacity: 0; } to { opacity: 1; } }

  .modal {
    background: #141414;
    border: 1px solid rgba(255,255,255,0.08);
    border-radius: 20px;
    width: 100%;
    max-width: 380px;
    padding: 36px 28px 28px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 14px;
    box-shadow: 0 32px 80px rgba(0,0,0,0.7), 0 0 0 1px rgba(239,68,68,0.08);
    animation: slideUp 0.2s ease;
  }

  @keyframes slideUp {
    from { transform: translateY(14px); opacity: 0; }
    to   { transform: translateY(0);    opacity: 1; }
  }

  .icon-wrap {
    width: 60px;
    height: 60px;
    border-radius: 50%;
    background: rgba(239, 68, 68, 0.08);
    border: 1px solid rgba(239, 68, 68, 0.25);
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    margin-bottom: 2px;
  }

  .title {
    font-size: 21px;
    font-weight: 800;
    color: var(--text-primary);
    letter-spacing: -0.025em;
    text-align: center;
    margin: 0;
  }

  .wallet-pill {
    display: flex;
    align-items: center;
    gap: 8px;
    background: rgba(34, 197, 94, 0.07);
    border: 1px solid rgba(34, 197, 94, 0.2);
    border-radius: 999px;
    padding: 6px 16px;
  }

  .w-dot {
    width: 7px;
    height: 7px;
    border-radius: 50%;
    background: var(--green);
    flex-shrink: 0;
    animation: pulse-green 2s infinite;
  }

  .w-addr {
    font-size: 12px;
    color: var(--green);
    font-weight: 600;
  }

  .w-net {
    font-size: 11px;
    color: var(--text-muted);
  }

  .desc {
    font-size: 13px;
    color: var(--text-muted);
    text-align: center;
    line-height: 1.65;
    max-width: 300px;
    margin: 0;
  }

  /* Fila de acciones: Cancelar + Desconectar lado a lado */
  .actions {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 10px;
    width: 100%;
    margin-top: 4px;
  }

  .btn-cancel {
    padding: 12px;
    background: rgba(255,255,255,0.04);
    border: 1px solid rgba(255,255,255,0.1);
    border-radius: 12px;
    color: var(--text-secondary);
    font-size: 14px;
    font-weight: 600;
    cursor: pointer;
    transition: background 0.2s, color 0.2s, border-color 0.2s;
  }
  .btn-cancel:hover {
    background: rgba(255,255,255,0.08);
    color: var(--text-primary);
    border-color: rgba(255,255,255,0.18);
  }

  .btn-confirm {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 7px;
    padding: 12px;
    background: rgba(239, 68, 68, 0.1);
    border: 1px solid rgba(239, 68, 68, 0.4);
    border-radius: 12px;
    color: #f87171;
    font-size: 14px;
    font-weight: 700;
    cursor: pointer;
    transition: background 0.2s, border-color 0.2s;
  }
  .btn-confirm:hover {
    background: rgba(239, 68, 68, 0.18);
    border-color: rgba(239, 68, 68, 0.6);
  }

  .footer-note {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 11px;
    color: var(--text-muted);
    margin: 0;
    opacity: 0.7;
  }

  .mono { font-family: 'Courier New', monospace; }
</style>
