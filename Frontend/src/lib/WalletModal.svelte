<script>
  import { onMount } from 'svelte';
  import { connectWallet } from './stores/wallet.js';
  import { discoverProviders } from './services/walletProviders.js';

  export let onClose = () => {};

  let connecting   = false;
  let connectingId = null;
  let error        = '';
  let wallets      = [];
  let loading      = true;

  async function reload() {
    loading = true;
    try { wallets = await discoverProviders(); }
    catch { wallets = []; }
    loading = false;
  }

  async function connect(w) {
    connecting   = true;
    connectingId = w.id;
    error        = '';
    try {
      // Conectar con la wallet elegida; pide confirmación de acceso en la wallet
      await connectWallet(w.provider, { forceReprompt: true });
      onClose();
    } catch (e) {
      error = e?.message ?? 'Error al conectar';
    } finally {
      connecting   = false;
      connectingId = null;
    }
  }

  function handleKeydown(e) {
    if (e.key === 'Escape') onClose();
  }

  onMount(reload);
</script>

<svelte:window on:keydown={handleKeydown} />

<!-- svelte-ignore a11y-click-events-have-key-events -->
<!-- svelte-ignore a11y-no-static-element-interactions -->
<div class="modal-overlay" on:click|self={onClose}>
  <div class="modal">
    <div class="modal-header">
      <div>
        <h3 class="modal-title">Conectar wallet</h3>
        <p class="modal-sub">Elige una wallet instalada para operar en AlquilaPeru. Te pedirá confirmar el acceso.</p>
      </div>
      <button class="close-btn" on:click={onClose} aria-label="Cerrar">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
          <path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
        </svg>
      </button>
    </div>

    {#if error}
      <div class="error-banner">
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
          <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
        </svg>
        {error}
      </div>
    {/if}

    <div class="wallet-list">
      {#if loading}
        <p class="modal-sub">Buscando wallets…</p>
      {:else if wallets.length === 0}
        <div class="error-banner">
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
            <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
            <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
          </svg>
          No se detectó ninguna wallet EVM. Instala MetaMask o Pali Wallet.
        </div>
        <div class="wallet-list">
          <a class="wallet-option" href="https://metamask.io/download/" target="_blank" rel="noopener">
            <div class="wallet-info"><span class="wallet-name">Instalar MetaMask</span><span class="wallet-desc">metamask.io</span></div>
          </a>
          <a class="wallet-option" href="https://paliwallet.com/" target="_blank" rel="noopener">
            <div class="wallet-info"><span class="wallet-name">Instalar Pali Wallet</span><span class="wallet-desc">paliwallet.com</span></div>
          </a>
        </div>
      {:else}
        {#each wallets as wallet (wallet.id)}
          <button class="wallet-option" on:click={() => connect(wallet)} disabled={connecting}>
            <div class="wallet-icon">
              {#if wallet.icon}
                <img src={wallet.icon} alt={wallet.name} width="28" height="28" />
              {:else if wallet.isPali}
                <span style="font-weight:800;color:#06B6D4;">P</span>
              {:else if wallet.isMetaMask}
                <span style="font-weight:800;color:#E2761B;">M</span>
              {:else}
                <span style="font-weight:800;color:#22c55e;">W</span>
              {/if}
            </div>
            <div class="wallet-info">
              <span class="wallet-name">{wallet.name}</span>
              <span class="wallet-desc">{wallet.rdns || 'EVM'}</span>
            </div>
            {#if connecting && connectingId === wallet.id}
              <span class="mini-spinner"></span>
            {:else}
              <svg class="arrow" width="18" height="18" viewBox="0 0 24 24" fill="none">
                <path d="M9 18l6-6-6-6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
            {/if}
          </button>
        {/each}
      {/if}
    </div>

    <div class="modal-footer">
      <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
        <path d="M12 22c5.523 0 10-4.477 10-10S17.523 2 12 2 2 6.477 2 12s4.477 10 10 10z" stroke="#22c55e" stroke-width="2"/>
        <path d="M12 8v4m0 4h.01" stroke="#22c55e" stroke-width="2" stroke-linecap="round"/>
      </svg>
      <span>Conexión no custodial · nunca compartimos tus llaves.</span>
    </div>
  </div>
</div>

<style>
  .modal {
    background: #1a1a1a;
    border: 1px solid var(--border-light);
    border-radius: var(--radius-xl);
    width: 100%;
    max-width: 420px;
    padding: 28px;
    box-shadow: 0 24px 60px rgba(0,0,0,0.6), var(--shadow-green);
    animation: fadeUp 0.2s ease;
  }

  .modal-header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    margin-bottom: 20px;
  }

  .modal-title {
    font-size: 18px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 4px;
  }

  .modal-sub {
    font-size: 13px;
    color: var(--text-muted);
    line-height: 1.5;
    max-width: 280px;
  }

  .close-btn {
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    color: var(--text-secondary);
    width: 32px;
    height: 32px;
    border-radius: var(--radius-sm);
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    transition: background 0.2s, color 0.2s;
  }
  .close-btn:hover { background: var(--border-light); color: var(--text-primary); }

  .error-banner {
    display: flex;
    align-items: center;
    gap: 8px;
    background: rgba(239,68,68,0.07);
    border: 1px solid rgba(239,68,68,0.3);
    border-radius: var(--radius-md);
    padding: 10px 14px;
    font-size: 13px;
    color: #f87171;
    margin-bottom: 16px;
  }

  .wallet-list {
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .wallet-option {
    display: flex;
    align-items: center;
    gap: 14px;
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-md);
    padding: 14px 16px;
    transition: border-color 0.2s, background 0.2s;
    width: 100%;
    text-align: left;
  }
  .wallet-option:hover:not(:disabled) {
    border-color: var(--green);
    background: rgba(34, 197, 94, 0.05);
  }
  .wallet-option:disabled { opacity: 0.6; cursor: not-allowed; }

  .wallet-icon {
    width: 40px;
    height: 40px;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    border-radius: 8px;
    overflow: hidden;
  }

  .wallet-info {
    display: flex;
    flex-direction: column;
    gap: 2px;
    flex: 1;
  }

  .wallet-name {
    font-size: 14px;
    font-weight: 600;
    color: var(--text-primary);
  }

  .wallet-desc {
    font-size: 12px;
    color: var(--text-muted);
  }

  .arrow { color: var(--text-muted); flex-shrink: 0; }

  .mini-spinner {
    width: 18px;
    height: 18px;
    border: 2px solid rgba(34,197,94,0.2);
    border-top-color: var(--green);
    border-radius: 50%;
    animation: spin 0.7s linear infinite;
    flex-shrink: 0;
  }

  @keyframes spin { to { transform: rotate(360deg); } }

  .modal-footer {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-top: 20px;
    padding-top: 16px;
    border-top: 1px solid var(--border);
    font-size: 12px;
    color: var(--text-muted);
  }
</style>
