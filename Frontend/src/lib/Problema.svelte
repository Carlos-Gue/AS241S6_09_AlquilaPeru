<script>
  const problems = [
    {
      num: '01',
      title: 'Doble venta y fraude',
      desc: 'Una misma propiedad se ofrece a varios compradores a la vez, sin forma rápida de comprobar quién tiene el derecho real.',
    },
    {
      num: '02',
      title: 'Pagos sin respaldo',
      desc: 'Transferencias y depósitos en efectivo que nunca quedan registrados como prueba frente a un conflicto.',
    },
    {
      num: '03',
      title: 'Sin historial confiable',
      desc: 'Un buen inquilino o comprador no tiene forma de demostrar su historial de pagos ante un nuevo propietario.',
    },
  ];
</script>

<section class="section problema-section">
  <div class="container">
    <div class="problema-header">
      <h2 class="section-title">
        El alquiler informal le cuesta caro al<br>
        inquilino y al propietario
      </h2>
      <p class="section-subtitle" style="max-width: 400px;">
        En Perú, la mayoría de contratos de alquiler y compra-venta se manejan fuera de todo registro verificable.
      </p>
    </div>

    <div class="problems-grid">
      {#each problems as p}
        <div class="problem-card">
          <span class="problem-num">{p.num}</span>
          <h3 class="problem-title">{p.title}</h3>
          <p class="problem-desc">{p.desc}</p>
        </div>
      {/each}
    </div>
  </div>
</section>

<style>
  .problema-section {
    background: var(--bg-primary);
    border-top: 1px solid var(--border);
  }

  .problema-header {
    margin-bottom: 56px;
  }

  .problems-grid {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 24px;
  }

  .problem-card {
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-lg);
    padding: 28px 24px;
    transition: border-color 0.2s, background 0.2s;
  }

  .problem-card:hover {
    border-color: var(--border-light);
    background: var(--bg-card-hover);
  }

  .problem-num {
    display: block;
    font-size: 36px;
    font-weight: 900;
    color: var(--green);
    letter-spacing: -0.03em;
    opacity: 0.9;
    margin-bottom: 12px;
    line-height: 1;
  }

  .problem-title {
    font-size: 17px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 10px;
    line-height: 1.3;
  }

  .problem-desc {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.7;
  }

  @media (max-width: 768px) {
    .problems-grid {
      grid-template-columns: 1fr;
    }
  }

  @media (min-width: 769px) and (max-width: 960px) {
    .problems-grid {
      grid-template-columns: 1fr 1fr;
    }
  }
</style>
