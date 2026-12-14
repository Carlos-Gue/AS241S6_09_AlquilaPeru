<script>
  import { parseEther, isAddress } from 'ethers';
  import { walletState, refreshBalance } from './stores/wallet.js';

  // ─── Form state ────────────────────────────────────────────────────────────
  let toAddress = '';
  let amount    = '';

  // ─── TX state ──────────────────────────────────────────────────────────────
  let status   = 'idle';   // idle | pending | success | error
  let txHash   = '';
  let txError  = '';
  let receipt  = null;

  // ─── History (session) ─────────────────────────────────────────────────────
  let history = [];

  // ─── Derived ───────────────────────────────────────────────────────────────
  $: chainId   = $walletState.chainId;
  $: signer    = $walletState.signer;
  $: provider  = $walletState.provider;
  $: address   = $walletState.address;
  $: balance   = $walletState.balance;

  $: explorerBase = getExplorer(chainId);

  function getExplorer(id) {
    const map = {
      1:       'https://etherscan.io/tx/',
      137:     'https://polygonscan.com/tx/',
      80001:   'https://mumbai.polygonscan.com/tx/',
      80002:   'https://amoy.polygonscan.com/tx/',
      11155111:'https://sepolia.etherscan.io/tx/',
      97:      'https://testnet.bscscan.com/tx/',
    };
    return map[id] ?? `https://blockscan.com/tx/`;
  }

  function networkName(id) {
    const map = {
      1: 'Ethereum', 137: 'Polygon', 80001: 'Mumbai',
      80002: 'Amoy', 11155111: 'Sepolia', 97: 'BSC Testnet',
    };
    return map[id] ?? `Chain ${id}`;
  }

  // ─── Validation ────────────────────────────────────────────────────────────
  $: addrValid   = toAddress.length === 0 || isAddress(toAddress);
  $: amountValid = amount.length === 0 || (Number(amount) > 0 && !isNaN(Number(amount)));
  $: canSend     = isAddress(toAddress) && Number(amount) > 0 && status !== 'pending' && !!signer;

  // ─── Send TX ───────────────────────────────────────────────────────────────
  async function sendTransaction() {
    if (!canSend) return;

    status  = 'pending';
    txHash  = '';
    txError = '';
    receipt = null;

    try {
      const tx = await signer.sendTransaction({
        to:    toAddress,
        value: parseEther(amount),
      });

      txHash = tx.hash;
      status = 'pending';

      // Wait for confirmation
      receipt = await tx.wait(1);
      status  = 'success';

      // Save to history
      history = [
        {
          hash:    tx.hash,
          to:      toAddress,
          amount,
          network: networkName(chainId),
          explorer: explorerBase + tx.hash,
          time:    new Date().toLocaleTimeString('es-PE'),
          status:  receipt.status === 1 ? 'Confirmada' : 'Fallida',
        },
        ...history,
      ];

      // Refresh balance
      await refreshBalance(provider, address);

      // Reset form
      toAddress = '';
      amount    = '';

    } catch (err) {
      status  = 'error';
      txError = err?.reason ?? err?.shortMessage ?? err?.message ?? 'Error desconocido';
    }
  }

  function reset() {
    status  = 'idle';
    txHash  = '';
    txError = '';
  }

  function shortHash(h) {
    return h ? `${h.slice(0, 10)}…${h.slice(-8)}` : '';
  }

  function shortAddr(a) {
    return a ? `${a.slice(0, 8)}…${a.slice(-6)}` : '';
  }
</script>

<section id="transferencia" class="section tx-section">
  <div class="container">

    <div class="tx-header">
      <span class="section-label">Transferencias</span>
      <h2 class="section-title">Enviar fondos on-chain</h2>
      <p class="section-subtitle">
        Envía ETH/MATIC de wallet a wallet. Cada transacción queda registrada en la red con un hash público verificable.
      </p>
    </div>

    <div class="tx-grid">

      <!-- ── Form card ─────────────────────────────────────────────────── -->
      <div class="card form-card">
        <div class="card-title-row">
          <span class="card-title">Nueva transferencia</span>
          {#if $walletState.connected}
            <div class="network-badge">
              <span class="net-dot"></span>
              {networkName(chainId)}
            </div>
          {/if}
        </div>

        {#if !$walletState.connected}
          <!-- Not connected state -->
          <div class="not-connected">
            <div class="nc-icon">
              <svg width="32" height="32" viewBox="0 0 24 24" fill="none">
                <rect x="2" y="6" width="20" height="14" rx="2" stroke="#22c55e" stroke-width="1.6"/>
                <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="#22c55e"/>
                <path d="M2 10h20" stroke="#22c55e" stroke-width="1.6"/>
              </svg>
            </div>
            <p class="nc-text">Conecta tu wallet para enviar transacciones</p>
          </div>

        {:else}
          <!-- Sender info -->
          <div class="sender-info">
            <div class="sender-row">
              <span class="sender-label">Desde</span>
              <span class="sender-addr">{shortAddr(address)}</span>
            </div>
            <div class="sender-row">
              <span class="sender-label">Saldo</span>
              <span class="sender-bal">{Number(balance).toFixed(6)} <span class="coin">MATIC / ETH</span></span>
            </div>
          </div>

          <!-- Form -->
          <form on:submit|preventDefault={sendTransaction} class="tx-form">

            <!-- To address -->
            <div class="field" class:error={!addrValid && toAddress.length > 0}>
              <label class="field-label" for="to-address">Dirección destino</label>
              <input
                id="to-address"
                bind:value={toAddress}
                placeholder="0x..."
                spellcheck="false"
                autocomplete="off"
                disabled={status === 'pending'}
                class="field-input mono"
              />
              {#if !addrValid && toAddress.length > 0}
                <span class="field-error">Dirección inválida</span>
              {/if}
            </div>

            <!-- Amount -->
            <div class="field" class:error={!amountValid && amount.length > 0}>
              <label class="field-label" for="amount">Monto</label>
              <div class="amount-wrap">
                <input
                  id="amount"
                  bind:value={amount}
                  type="number"
                  step="0.000001"
                  min="0"
                  placeholder="0.001"
                  disabled={status === 'pending'}
                  class="field-input"
                />
                <span class="coin-label">MATIC / ETH</span>
              </div>
              {#if !amountValid && amount.length > 0}
                <span class="field-error">Monto inválido</span>
              {/if}
            </div>

            <!-- Submit -->
            <button
              type="submit"
              class="btn-send"
              disabled={!canSend}
              class:loading={status === 'pending'}
            >
              {#if status === 'pending'}
                <span class="spinner"></span>
                Enviando…
              {:else}
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
                  <path d="M22 2L11 13M22 2L15 22l-4-9-9-4 20-7z" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
                Enviar transacción
              {/if}
            </button>
          </form>

          <!-- ── Status feedback ── -->
          {#if status === 'pending' && txHash}
            <div class="feedback pending">
              <div class="fb-header">
                <span class="spinner-sm"></span>
                <strong>Transacción enviada — esperando confirmación…</strong>
              </div>
              <div class="hash-row">
                <span class="hash-label">Hash</span>
                <a class="hash-link" href="{explorerBase}{txHash}" target="_blank" rel="noopener noreferrer">
                  <span class="mono">{shortHash(txHash)}</span>
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                </a>
              </div>
              <button class="copy-btn" on:click={() => navigator.clipboard.writeText(txHash)}>
                Copiar hash completo
              </button>
            </div>
          {/if}

          {#if status === 'success'}
            <div class="feedback success">
              <div class="fb-header">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
                  <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
                <strong>¡Transacción confirmada en bloque {receipt?.blockNumber}!</strong>
              </div>
              <div class="hash-row">
                <span class="hash-label">Hash</span>
                <a class="hash-link" href="{explorerBase}{txHash}" target="_blank" rel="noopener noreferrer">
                  <span class="mono">{shortHash(txHash)}</span>
                  <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                    <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                  </svg>
                </a>
              </div>
              <div class="hash-row">
                <span class="hash-label">Hash completo</span>
                <span class="mono small">{txHash}</span>
              </div>
              <button class="copy-btn" on:click={() => navigator.clipboard.writeText(txHash)}>
                Copiar hash
              </button>
              <button class="reset-btn" on:click={reset}>Nueva transferencia</button>
            </div>
          {/if}

          {#if status === 'error'}
            <div class="feedback error-fb">
              <div class="fb-header">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
                  <circle cx="12" cy="12" r="10" stroke="#ef4444" stroke-width="2"/>
                  <path d="M15 9l-6 6M9 9l6 6" stroke="#ef4444" stroke-width="2" stroke-linecap="round"/>
                </svg>
                <strong>Transacción rechazada</strong>
              </div>
              <p class="error-msg">{txError}</p>
              <button class="reset-btn" on:click={reset}>Intentar de nuevo</button>
            </div>
          {/if}

        {/if}
      </div>

      <!-- ── History card ──────────────────────────────────────────────── -->
      <div class="card history-card">
        <span class="card-title">Historial de sesión</span>

        {#if history.length === 0}
          <div class="empty-history">
            <svg width="36" height="36" viewBox="0 0 24 24" fill="none" opacity="0.3">
              <path d="M12 8v4l3 3m6-3a9 9 0 1 1-18 0 9 9 0 0 1 18 0z" stroke="white" stroke-width="1.5" stroke-linecap="round"/>
            </svg>
            <p>Aún no hay transacciones en esta sesión</p>
          </div>
        {:else}
          <div class="history-list">
            {#each history as tx}
              <div class="history-item">
                <div class="hi-top">
                  <div class="hi-left">
                    <span class="hi-network">{tx.network}</span>
                    <span class="hi-time">{tx.time}</span>
                  </div>
                  <span class="hi-badge" class:confirmed={tx.status === 'Confirmada'}>{tx.status}</span>
                </div>
                <div class="hi-detail">
                  <span class="hi-label">Para</span>
                  <span class="hi-val mono">{shortAddr(tx.to)}</span>
                </div>
                <div class="hi-detail">
                  <span class="hi-label">Monto</span>
                  <span class="hi-val">{tx.amount} MATIC / ETH</span>
                </div>
                <div class="hi-detail">
                  <span class="hi-label">Hash</span>
                  <a class="hash-link small" href={tx.explorer} target="_blank" rel="noopener noreferrer">
                    <span class="mono">{shortHash(tx.hash)}</span>
                    <svg width="11" height="11" viewBox="0 0 24 24" fill="none">
                      <path d="M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6M15 3h6v6M10 14L21 3" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                    </svg>
                  </a>
                </div>
              </div>
            {/each}
          </div>
        {/if}
      </div>

    </div>
  </div>
</section>

<style>
  .tx-section {
    background: var(--bg-secondary);
    border-top: 1px solid var(--border);
  }

  .tx-header {
    margin-bottom: 48px;
  }

  .tx-grid {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 20px;
    align-items: start;
  }

  /* ── Card base ── */
  .card {
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-xl);
    padding: 28px 24px;
  }

  .card-title-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 20px;
  }

  .card-title {
    font-size: 15px;
    font-weight: 700;
    color: var(--text-primary);
  }

  .history-card .card-title {
    display: block;
    margin-bottom: 20px;
  }

  /* ── Network badge ── */
  .network-badge {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 12px;
    color: var(--green);
    background: rgba(34,197,94,0.1);
    border: 1px solid rgba(34,197,94,0.25);
    padding: 3px 10px;
    border-radius: 999px;
  }

  .net-dot {
    width: 7px;
    height: 7px;
    background: var(--green);
    border-radius: 50%;
    animation: pulse-green 2s infinite;
  }

  /* ── Not connected ── */
  .not-connected {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 16px;
    padding: 40px 0;
    color: var(--text-muted);
    font-size: 14px;
    text-align: center;
  }

  .nc-icon {
    width: 64px;
    height: 64px;
    background: rgba(34,197,94,0.08);
    border: 1px solid rgba(34,197,94,0.2);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
  }

  /* ── Sender info ── */
  .sender-info {
    display: flex;
    flex-direction: column;
    gap: 6px;
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-md);
    padding: 12px 16px;
    margin-bottom: 20px;
  }

  .sender-row {
    display: flex;
    justify-content: space-between;
    align-items: center;
  }

  .sender-label {
    font-size: 12px;
    color: var(--text-muted);
  }

  .sender-addr {
    font-size: 13px;
    font-family: 'Courier New', monospace;
    color: var(--text-secondary);
  }

  .sender-bal {
    font-size: 14px;
    font-weight: 600;
    color: var(--text-primary);
  }

  .coin {
    font-size: 11px;
    color: var(--text-muted);
    font-weight: 400;
  }

  /* ── Form ── */
  .tx-form {
    display: flex;
    flex-direction: column;
    gap: 16px;
  }

  .field {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .field-label {
    font-size: 12px;
    font-weight: 500;
    color: var(--text-secondary);
    letter-spacing: 0.02em;
  }

  .field-input {
    background: var(--bg-elevated);
    border: 1px solid var(--border-light);
    color: var(--text-primary);
    font-size: 14px;
    padding: 10px 14px;
    border-radius: var(--radius-md);
    outline: none;
    font-family: var(--font);
    transition: border-color 0.2s;
    width: 100%;
  }

  .field-input:focus {
    border-color: var(--green);
  }

  .field-input:disabled {
    opacity: 0.5;
    cursor: not-allowed;
  }

  .field.error .field-input {
    border-color: #ef4444;
  }

  .field-error {
    font-size: 11px;
    color: #ef4444;
  }

  .mono { font-family: 'Courier New', monospace; }

  .amount-wrap {
    position: relative;
  }

  .coin-label {
    position: absolute;
    right: 12px;
    top: 50%;
    transform: translateY(-50%);
    font-size: 12px;
    color: var(--text-muted);
    pointer-events: none;
  }

  .amount-wrap .field-input {
    padding-right: 100px;
  }

  /* Remove number input arrows */
  .field-input[type='number']::-webkit-inner-spin-button,
  .field-input[type='number']::-webkit-outer-spin-button { -webkit-appearance: none; }
  .field-input[type='number'] { -moz-appearance: textfield; }

  /* ── Send button ── */
  .btn-send {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8px;
    background: var(--green);
    color: #000;
    font-weight: 700;
    font-size: 14px;
    padding: 12px 20px;
    border-radius: var(--radius-md);
    border: none;
    transition: background 0.2s, opacity 0.2s;
    margin-top: 4px;
  }

  .btn-send:hover:not(:disabled) { background: var(--green-light); }
  .btn-send:disabled { opacity: 0.4; cursor: not-allowed; }

  /* ── Spinner ── */
  .spinner {
    width: 16px;
    height: 16px;
    border: 2px solid rgba(0,0,0,0.2);
    border-top-color: #000;
    border-radius: 50%;
    animation: spin 0.7s linear infinite;
    flex-shrink: 0;
  }

  .spinner-sm {
    display: inline-block;
    width: 14px;
    height: 14px;
    border: 2px solid rgba(251,191,36,0.3);
    border-top-color: #fbbf24;
    border-radius: 50%;
    animation: spin 0.7s linear infinite;
    flex-shrink: 0;
  }

  @keyframes spin {
    to { transform: rotate(360deg); }
  }

  /* ── Feedback boxes ── */
  .feedback {
    margin-top: 16px;
    border-radius: var(--radius-md);
    padding: 16px;
    display: flex;
    flex-direction: column;
    gap: 10px;
    font-size: 13px;
  }

  .feedback.pending {
    background: rgba(251,191,36,0.07);
    border: 1px solid rgba(251,191,36,0.3);
  }

  .feedback.success {
    background: rgba(34,197,94,0.07);
    border: 1px solid rgba(34,197,94,0.3);
  }

  .feedback.error-fb {
    background: rgba(239,68,68,0.07);
    border: 1px solid rgba(239,68,68,0.3);
  }

  .fb-header {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 13px;
    color: var(--text-primary);
  }

  .feedback.pending .fb-header strong { color: #fbbf24; }
  .feedback.success .fb-header strong { color: var(--green); }
  .feedback.error-fb .fb-header strong { color: #ef4444; }

  .hash-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    flex-wrap: wrap;
  }

  .hash-label {
    font-size: 11px;
    color: var(--text-muted);
    flex-shrink: 0;
  }

  .hash-link {
    display: inline-flex;
    align-items: center;
    gap: 4px;
    color: var(--green);
    font-size: 12px;
    transition: opacity 0.2s;
  }
  .hash-link:hover { opacity: 0.75; }
  .hash-link.small { font-size: 11px; }

  .small { font-size: 11px; }

  .error-msg {
    color: #f87171;
    font-size: 12px;
    line-height: 1.5;
  }

  .copy-btn, .reset-btn {
    align-self: flex-start;
    background: var(--bg-elevated);
    border: 1px solid var(--border-light);
    color: var(--text-secondary);
    font-size: 12px;
    padding: 5px 12px;
    border-radius: var(--radius-sm);
    transition: color 0.2s, border-color 0.2s;
  }
  .copy-btn:hover, .reset-btn:hover {
    color: var(--text-primary);
    border-color: var(--border-light);
  }

  /* ── History ── */
  .empty-history {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    gap: 12px;
    padding: 40px 0;
    color: var(--text-muted);
    font-size: 13px;
    text-align: center;
  }

  .history-list {
    display: flex;
    flex-direction: column;
    gap: 12px;
    max-height: 520px;
    overflow-y: auto;
  }

  .history-item {
    background: var(--bg-elevated);
    border: 1px solid var(--border);
    border-radius: var(--radius-md);
    padding: 14px 16px;
    display: flex;
    flex-direction: column;
    gap: 7px;
    transition: border-color 0.2s;
  }

  .history-item:hover { border-color: rgba(34,197,94,0.3); }

  .hi-top {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 4px;
  }

  .hi-left {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .hi-network {
    font-size: 12px;
    font-weight: 600;
    color: var(--text-primary);
  }

  .hi-time {
    font-size: 11px;
    color: var(--text-muted);
  }

  .hi-badge {
    font-size: 11px;
    font-weight: 600;
    padding: 2px 8px;
    border-radius: 999px;
    background: rgba(239,68,68,0.15);
    color: #f87171;
    border: 1px solid rgba(239,68,68,0.3);
  }

  .hi-badge.confirmed {
    background: rgba(34,197,94,0.1);
    color: var(--green);
    border-color: rgba(34,197,94,0.3);
  }

  .hi-detail {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }

  .hi-label {
    font-size: 11px;
    color: var(--text-muted);
    flex-shrink: 0;
  }

  .hi-val {
    font-size: 12px;
    color: var(--text-secondary);
  }

  @media (max-width: 768px) {
    .tx-grid { grid-template-columns: 1fr; }
  }
</style>
