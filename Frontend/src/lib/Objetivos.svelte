<script>
  const objetivos = [
    {
      title: 'Eliminar el fraude por doble venta',
      desc: 'Que la titularidad de una propiedad quede verificada en blockchain antes de publicarse, para que no pueda ofrecerse dos veces al mismo tiempo.',
    },
    {
      title: 'Dar respaldo verificable a cada pago',
      desc: 'Que cada pago de alquiler o cuota de compra-venta quede registrado con su hash, disponible como prueba ante cualquier conflicto.',
    },
    {
      title: 'Construir un historial crediticio on-chain',
      desc: 'Que un buen historial de pagos acompañe al inquilino o comprador entre distintos contratos y propietarios.',
    },
    {
      title: 'Reducir costos de intermediación',
      desc: 'Que propietarios e inquilinos puedan operar directamente, con menos comisiones que las de un canal tradicional.',
    },
  ];
</script>

<section id="propuesta" class="section objetivos-section">
  <div class="container">
    <div class="obj-header">
      <span class="section-label">Objetivo</span>
      <h2 class="section-title">Qué buscamos con AlquilaPeru</h2>
    </div>

    <div class="obj-list">
      {#each objetivos as obj}
        <div class="obj-item">
          <div class="obj-check">
            <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
              <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </div>
          <div class="obj-content">
            <h3 class="obj-title">{obj.title}</h3>
            <p class="obj-desc">{obj.desc}</p>
          </div>
        </div>
      {/each}
    </div>
  </div>
</section>

<style>
  .objetivos-section {
    background: var(--bg-primary);
    border-top: 1px solid var(--border);
  }

  .obj-header {
    margin-bottom: 32px;
  }

  .obj-list {
    border: 1px solid var(--border);
    border-radius: var(--radius-xl);
    overflow: hidden;
    background: var(--bg-card);
  }

  .obj-item {
    display: flex;
    align-items: flex-start;
    gap: 16px;
    padding: 24px 28px;
    border-bottom: 1px solid var(--border);
    transition: background 0.2s;
  }

  .obj-item:last-child {
    border-bottom: none;
  }

  .obj-item:hover {
    background: var(--bg-card-hover);
  }

  .obj-check {
    width: 28px;
    height: 28px;
    background: rgba(34, 197, 94, 0.1);
    border: 1px solid rgba(34, 197, 94, 0.3);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    margin-top: 2px;
  }

  .obj-title {
    font-size: 15px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 6px;
  }

  .obj-desc {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.7;
    max-width: 560px;
  }

  @media (max-width: 600px) {
    .obj-item { padding: 20px 18px; }
  }
</style>
