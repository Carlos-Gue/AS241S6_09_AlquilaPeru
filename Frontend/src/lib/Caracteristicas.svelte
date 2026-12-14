<script>
  const features = [
    {
      icon: `<svg width="22" height="22" viewBox="0 0 24 24" fill="none">
        <path d="M9 12h6m-6 4h6M9 8h6M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2z" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round"/>
      </svg>`,
      title: 'Contratos on-chain',
      desc: 'Cada contrato de alquiler o compraventa se registra como smart contract con un hash público auditable en Polygon.',
    },
    {
      icon: `<svg width="22" height="22" viewBox="0 0 24 24" fill="none">
        <path d="M13 2L3 14h9l-1 8 10-12h-9l1-8z" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>`,
      title: 'Pagos en USDC',
      desc: 'Cobra y paga en stablecoin sobre una red de bajo costo, con liquidación instantánea y comisión mínima.',
    },
    {
      icon: `<svg width="22" height="22" viewBox="0 0 24 24" fill="none">
        <path d="M12 2v4M12 18v4M4.93 4.93l2.83 2.83M16.24 16.24l2.83 2.83M2 12h4M18 12h4M4.93 19.07l2.83-2.83M16.24 7.76l2.83-2.83" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round"/>
      </svg>`,
      title: 'Historial inmutable',
      desc: 'Hash, monto, estado y fecha de cada operación forman un historial crediticio verificable entre las partes.',
    },
    {
      icon: `<svg width="22" height="22" viewBox="0 0 24 24" fill="none">
        <path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
        <path d="M9 12l2 2 4-4" stroke="#22c55e" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>`,
      title: 'Identidad verificada',
      desc: 'La titularidad del inmueble y la identidad quedan vinculadas a la wallet, cerrando la puerta al fraude.',
    },
  ];
</script>

<section id="caracteristicas" class="section caract-section">
  <div class="container">
    <div class="caract-header">
      <span class="section-label">Características</span>
      <h2 class="section-title">
        Blockchain como el libro de registros<br>que nadie puede alterar
      </h2>
      <p class="section-subtitle">
        Cada acción relevante del alquiler o la venta queda escrita en la red, con hash público y verificable por cualquiera.
      </p>
    </div>

    <div class="features-grid">
      {#each features as feat}
        <div class="feat-card">
          <div class="feat-icon">
            {@html feat.icon}
          </div>
          <h3 class="feat-title">{feat.title}</h3>
          <p class="feat-desc">{feat.desc}</p>
        </div>
      {/each}
    </div>
  </div>
</section>

<style>
  .caract-section {
    background: var(--bg-primary);
    border-top: 1px solid var(--border);
  }

  .caract-header {
    margin-bottom: 48px;
    max-width: 700px;
  }

  .features-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 16px;
  }

  .feat-card {
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-lg);
    padding: 28px 24px;
    transition: border-color 0.2s, background 0.2s, transform 0.2s;
  }

  .feat-card:hover {
    border-color: rgba(34, 197, 94, 0.3);
    background: var(--bg-card-hover);
    transform: translateY(-2px);
  }

  .feat-icon {
    width: 44px;
    height: 44px;
    background: rgba(34, 197, 94, 0.1);
    border: 1px solid rgba(34, 197, 94, 0.2);
    border-radius: var(--radius-md);
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 16px;
  }

  .feat-title {
    font-size: 16px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 8px;
  }

  .feat-desc {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.7;
  }

  @media (max-width: 640px) {
    .features-grid { grid-template-columns: 1fr; }
  }
</style>
