<script>
  export let onConnect = () => {};

  // Stats reales basados en lo que ofrece la plataforma
  const stats = [
    { value: '100%',    label: 'transacciones verificables' },
    { value: 'On-chain', label: 'contratos inmutables' },
    { value: '0 papel', label: 'todo en blockchain' },
  ];

  // Para animar la card de demo con datos que reflejan la propuesta real
  const demoNetwork = 'Sepolia · Testnet';
</script>

<section id="hero" class="hero">
  <div class="hero-glow" aria-hidden="true"></div>

  <div class="container hero-inner">
    <!-- Left: Copy -->
    <div class="hero-copy">
      <div class="tag" style="margin-bottom: 28px;">
        <span>
          <svg width="10" height="10" viewBox="0 0 24 24" fill="none">
            <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" fill="currentColor"/>
          </svg>
        </span>
        Para propietarios e inquilinos en Perú
      </div>

      <h1 class="hero-title">
        Alquila y vende<br>
        inmuebles <span class="highlight">con<br>trazabilidad</span><br>
        blockchain.
      </h1>

      <p class="hero-desc">
        AlquilaPeru es una DApp para propietarios, agentes e inquilinos peruanos.
        Registra contratos de alquiler y compra-venta directamente en la blockchain —
        sin depender de papeles ni intermediarios. Cada pago, contrato y cambio de
        estado queda escrito on-chain con un hash público que cualquiera puede verificar.
      </p>

      <!-- Para quién es -->
      <div class="target-pills">
        <span class="tp">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
            <rect x="2" y="10" width="20" height="12" rx="2" stroke="currentColor" stroke-width="1.8"/>
            <path d="M12 2L2 10h20L12 2z" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>
          </svg>
          Propietarios
        </span>
        <span class="tp">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
            <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
            <circle cx="12" cy="7" r="4" stroke="currentColor" stroke-width="1.8"/>
          </svg>
          Inquilinos
        </span>
        <span class="tp">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
            <path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0 1 12 2.944a11.955 11.955 0 0 1-8.618 3.04A12.02 12.02 0 0 0 3 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>
          </svg>
          Agentes inmobiliarios
        </span>
      </div>

      <div class="hero-actions">
        <button class="btn-primary" on:click={onConnect}>
          <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
            <rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="2"/>
            <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/>
            <path d="M2 10h20" stroke="currentColor" stroke-width="2"/>
          </svg>
          Conectar Wallet
        </button>
        <a href="#como-funciona" class="btn-ghost">
          Cómo funciona
          <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
            <path d="M5 12h14M12 5l7 7-7 7" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
          </svg>
        </a>
      </div>

      <div class="stats">
        {#each stats as stat}
          <div class="stat">
            <span class="stat-value">{stat.value}</span>
            <span class="stat-label">{stat.label}</span>
          </div>
        {/each}
      </div>
    </div>

    <!-- Right: UI preview card -->
    <div class="hero-card-wrap">
      <div class="hero-card">
        <div class="card-header">
          <div class="dots">
            <span></span><span></span><span></span>
          </div>
          <span class="card-url">alquilaperu · {demoNetwork}</span>
        </div>

        <div class="card-body">
          <!-- Contrato -->
          <div class="card-section-title">CONTRATO REGISTRADO</div>
          <div class="contract-row">
            <div class="contract-info">
              <span class="contract-name">Dpto. Miraflores 302</span>
              <span class="contract-sub">Alquiler · 12 meses · 1,200 USDC/mes</span>
            </div>
            <span class="badge badge-green">Verificado</span>
          </div>
          <div class="detail-row">
            <span class="detail-key">Hash on-chain</span>
            <span class="detail-val hash">0x27fb0…5381</span>
          </div>

          <!-- Separador -->
          <div class="card-divider"></div>

          <!-- Pago pendiente -->
          <div class="card-section-title">PAGO PENDIENTE</div>
          <div class="contract-row">
            <div class="contract-info">
              <span class="contract-name">Alquiler · Noviembre 2026</span>
              <span class="contract-sub">1,200 USDC</span>
            </div>
            <span class="badge badge-orange">Pendiente</span>
          </div>
          <div class="detail-row">
            <span class="detail-key">Vence</span>
            <span class="detail-val">01 Nov 2026</span>
          </div>

          <!-- Separador -->
          <div class="card-divider"></div>

          <!-- TX confirmada -->
          <div class="card-section-title">ÚLTIMA TRANSACCIÓN</div>
          <div class="tx-mini-row">
            <span class="tx-mini-badge inc">↙ Recibida</span>
            <span class="tx-mini-hash hash">0xa3f1…8c2d</span>
            <span class="tx-mini-amt">1,200 USDC</span>
            <span class="badge badge-green" style="font-size:10px">OK</span>
          </div>
        </div>
      </div>

      <div class="card-glow" aria-hidden="true"></div>
    </div>
  </div>
</section>

<style>
  .hero {
    position: relative;
    min-height: 100vh;
    display: flex;
    align-items: center;
    padding-top: 80px;
    overflow: hidden;
  }

  .hero-glow {
    position: absolute;
    top: -200px;
    left: -200px;
    width: 700px;
    height: 700px;
    background: radial-gradient(circle, rgba(34,197,94,0.07) 0%, transparent 65%);
    pointer-events: none;
  }

  .hero-inner {
    display: grid;
    grid-template-columns: 1fr 1fr;
    align-items: center;
    gap: 64px;
    padding-top: 48px;
    padding-bottom: 80px;
  }

  .hero-title {
    font-size: clamp(36px, 5vw, 58px);
    font-weight: 900;
    line-height: 1.08;
    letter-spacing: -0.03em;
    color: var(--text-primary);
    margin-bottom: 20px;
  }

  .highlight {
    color: var(--green);
  }

  .hero-desc {
    font-size: 14px;
    color: var(--text-secondary);
    line-height: 1.75;
    max-width: 480px;
    margin-bottom: 20px;
  }

  /* Pills de público objetivo */
  .target-pills {
    display: flex;
    gap: 8px;
    flex-wrap: wrap;
    margin-bottom: 24px;
  }

  .tp {
    display: inline-flex;
    align-items: center;
    gap: 5px;
    font-size: 12px;
    color: var(--text-secondary);
    background: var(--bg-elevated);
    border: 1px solid var(--border-light);
    padding: 4px 12px;
    border-radius: 999px;
    transition: color .2s, border-color .2s;
  }

  .hero-actions {
    display: flex;
    align-items: center;
    gap: 8px;
    flex-wrap: wrap;
    margin-bottom: 40px;
  }

  .stats {
    display: flex;
    gap: 40px;
    padding-top: 24px;
    border-top: 1px solid var(--border);
  }

  .stat {
    display: flex;
    flex-direction: column;
    gap: 2px;
  }

  .stat-value {
    font-size: 22px;
    font-weight: 800;
    color: var(--text-primary);
    letter-spacing: -0.02em;
  }

  .stat-label {
    font-size: 12px;
    color: var(--text-muted);
  }

  /* Card */
  .hero-card-wrap {
    position: relative;
    animation: float 4s ease-in-out infinite;
  }

  .hero-card {
    background: #181818;
    border: 1px solid var(--border-light);
    border-radius: var(--radius-xl);
    overflow: hidden;
    box-shadow: 0 24px 60px rgba(0,0,0,0.5), 0 0 0 1px rgba(34,197,94,0.1);
  }

  .card-header {
    display: flex;
    align-items: center;
    gap: 10px;
    padding: 14px 18px;
    background: #111;
    border-bottom: 1px solid var(--border);
  }

  .dots {
    display: flex;
    gap: 5px;
  }

  .dots span {
    width: 10px;
    height: 10px;
    border-radius: 50%;
    background: var(--border-light);
  }

  .card-url {
    font-size: 12px;
    color: var(--text-muted);
  }

  .card-body {
    padding: 20px 18px;
    display: flex;
    flex-direction: column;
    gap: 8px;
  }

  .contract-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    background: var(--bg-elevated);
    border-radius: var(--radius-sm);
    padding: 12px 14px;
  }

  .contract-name {
    display: block;
    font-size: 14px;
    font-weight: 600;
    color: var(--text-primary);
  }

  .contract-sub {
    font-size: 12px;
    color: var(--text-muted);
  }

  .badge {
    font-size: 11px;
    font-weight: 600;
    padding: 3px 10px;
    border-radius: 999px;
  }

  .badge-green {
    background: rgba(34, 197, 94, 0.15);
    color: var(--green);
    border: 1px solid rgba(34, 197, 94, 0.3);
  }

  .badge-orange {
    background: rgba(251, 146, 60, 0.15);
    color: #fb923c;
    border: 1px solid rgba(251, 146, 60, 0.3);
  }

  .detail-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 6px 14px;
  }

  .detail-key {
    font-size: 12px;
    color: var(--text-muted);
  }

  .detail-val {
    font-size: 12px;
    color: var(--text-secondary);
  }

  .hash {
    font-family: 'Courier New', monospace;
    color: var(--green);
    font-size: 11px;
  }

  .card-glow {
    position: absolute;
    bottom: -40px;
    left: 50%;
    transform: translateX(-50%);
    width: 80%;
    height: 80px;
    background: radial-gradient(ellipse, rgba(34,197,94,0.2) 0%, transparent 70%);
    filter: blur(10px);
    pointer-events: none;
  }

  .card-section-title {
    font-size: 9px;
    letter-spacing: .1em;
    text-transform: uppercase;
    color: var(--text-muted);
    padding: 0 2px 6px;
  }

  .card-divider {
    height: 1px;
    background: var(--border);
    margin: 8px 0;
  }

  .tx-mini-row {
    display: flex;
    align-items: center;
    gap: 8px;
    background: var(--bg-elevated);
    border-radius: var(--radius-sm);
    padding: 9px 12px;
    flex-wrap: wrap;
  }

  .tx-mini-badge {
    font-size: 10px;
    font-weight: 600;
    padding: 2px 7px;
    border-radius: 999px;
  }

  .tx-mini-badge.inc {
    background: rgba(34,197,94,.12);
    color: var(--green);
    border: 1px solid rgba(34,197,94,.25);
  }

  .tx-mini-hash {
    font-family: 'Courier New', monospace;
    font-size: 11px;
    color: var(--green);
    flex: 1;
  }

  .tx-mini-amt {
    font-size: 12px;
    font-weight: 600;
    color: var(--text-primary);
  }

  @media (max-width: 900px) {
    .hero-inner {
      grid-template-columns: 1fr;
      gap: 48px;
    }

    .hero-card-wrap {
      max-width: 440px;
      margin: 0 auto;
    }

    .stats { gap: 24px; }
  }
</style>
