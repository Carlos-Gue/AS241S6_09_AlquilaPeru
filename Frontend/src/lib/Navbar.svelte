<script>
  import { walletState, shortAddress, requestDisconnect } from './stores/wallet.js';

  export let onConnect = () => {};

  let menuOpen = false;

  const navLinks = [
    { label: 'Propuesta',       href: '#propuesta'      },
    { label: 'Características', href: '#caracteristicas' },
    { label: 'Cómo funciona',   href: '#como-funciona'  },
    { label: 'Consultar saldo', href: '#consulta-saldo' },
  ];
</script>

<header class="navbar">
  <div class="container nav-inner">
    <!-- Logo texto animado -->
    <a href="#hero" class="logo">
      <span class="logo-text">
        <span class="logo-alquila">Alquila</span><span class="logo-peru">Peru</span><span class="logo-dot">.</span>
      </span>
    </a>

    <!-- Desktop nav -->
    <nav class="nav-links">
      {#each navLinks as link}
        <a href={link.href} class="nav-link">{link.label}</a>
      {/each}
    </nav>

    <!-- CTA / wallet info -->
    <div class="nav-cta">
      {#if $walletState.connected}
        <div class="wallet-info">
          <span class="wallet-dot"></span>
          <span class="wallet-addr">{$shortAddress}</span>
          <button class="disconnect-btn" on:click={requestDisconnect} title="Desconectar">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
              <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </button>
        </div>
      {:else}
        <button class="btn-primary" on:click={onConnect}>
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="2"/>
            <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/>
            <path d="M2 10h20" stroke="currentColor" stroke-width="2"/>
          </svg>
          Conectar Wallet
        </button>
      {/if}

      <!-- Hamburger -->
      <button class="hamburger" on:click={() => menuOpen = !menuOpen} aria-label="Menú">
        <span class:open={menuOpen}></span>
        <span class:open={menuOpen}></span>
        <span class:open={menuOpen}></span>
      </button>
    </div>
  </div>

  <!-- Mobile menu -->
  {#if menuOpen}
    <div class="mobile-menu">
      {#each navLinks as link}
        <a href={link.href} class="mobile-link" on:click={() => menuOpen = false}>{link.label}</a>
      {/each}
      {#if !$walletState.connected}
        <button class="btn-primary w-full" on:click={() => { onConnect(); menuOpen = false; }}>
          Conectar Wallet
        </button>
      {:else}
        <button class="btn-disconnect-mobile" on:click={() => { requestDisconnect(); menuOpen = false; }}>
          Desconectar {$shortAddress}
        </button>
      {/if}
    </div>
  {/if}
</header>

<style>
  .navbar {
    position: fixed;
    top: 0;
    left: 0;
    right: 0;
    z-index: 50;
    background: rgba(10, 10, 10, 0.85);
    backdrop-filter: blur(12px);
    border-bottom: 1px solid var(--border);
  }

  .nav-inner {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 64px;
  }

  .logo {
    display: flex;
    align-items: center;
    text-decoration: none;
  }

  /* ── Logo texto animado ── */
  .logo-text {
    font-size: 20px;
    font-weight: 900;
    letter-spacing: -.03em;
    line-height: 1;
    display: inline-flex;
    align-items: baseline;
  }

  .logo-alquila {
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
    font-size: 24px;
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

  .nav-links {
    display: flex;
    align-items: center;
    gap: 8px;
  }

  .nav-link {
    color: var(--text-secondary);
    font-size: 14px;
    font-weight: 500;
    padding: 6px 14px;
    border-radius: var(--radius-sm);
    transition: color 0.2s, background 0.2s;
  }

  .nav-link:hover {
    color: var(--text-primary);
    background: var(--bg-card);
  }

  .nav-cta {
    display: flex;
    align-items: center;
    gap: 12px;
  }

  /* Connected state */
  .wallet-info {
    display: flex;
    align-items: center;
    gap: 8px;
    background: rgba(34,197,94,0.08);
    border: 1px solid rgba(34,197,94,0.25);
    border-radius: var(--radius-md);
    padding: 7px 12px;
  }

  .wallet-dot {
    width: 8px;
    height: 8px;
    background: var(--green);
    border-radius: 50%;
    animation: pulse-green 2s infinite;
    flex-shrink: 0;
  }

  .wallet-addr {
    font-size: 13px;
    font-family: 'Courier New', monospace;
    color: var(--green);
    font-weight: 500;
  }

  .disconnect-btn {
    background: none;
    border: none;
    color: var(--text-muted);
    display: flex;
    align-items: center;
    padding: 2px;
    border-radius: 4px;
    transition: color 0.2s;
  }
  .disconnect-btn:hover { color: #ef4444; }

  .hamburger {
    display: none;
    flex-direction: column;
    gap: 5px;
    background: none;
    border: none;
    padding: 4px;
    cursor: pointer;
  }

  .hamburger span {
    display: block;
    width: 22px;
    height: 2px;
    background: var(--text-secondary);
    border-radius: 2px;
    transition: all 0.25s;
  }

  .mobile-menu {
    display: flex;
    flex-direction: column;
    gap: 4px;
    padding: 16px 24px 20px;
    border-top: 1px solid var(--border);
    background: var(--bg-primary);
  }

  .mobile-link {
    color: var(--text-secondary);
    font-size: 15px;
    font-weight: 500;
    padding: 10px 0;
    border-bottom: 1px solid var(--border);
    transition: color 0.2s;
  }

  .mobile-link:hover { color: var(--text-primary); }

  .w-full { width: 100%; justify-content: center; margin-top: 12px; }

  .btn-disconnect-mobile {
    background: rgba(239,68,68,0.08);
    border: 1px solid rgba(239,68,68,0.3);
    color: #f87171;
    font-size: 13px;
    padding: 10px 14px;
    border-radius: var(--radius-md);
    margin-top: 12px;
    font-family: 'Courier New', monospace;
    transition: background 0.2s;
  }

  @media (max-width: 768px) {
    .nav-links { display: none; }
    .hamburger { display: flex; }
    .nav-cta :global(.btn-primary),
    .nav-cta .wallet-info { display: none; }
  }
</style>
