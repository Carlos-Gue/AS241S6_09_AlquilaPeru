<script>
  export let onConnect = () => {};

  const steps = [
    {
      num: '01',
      title: 'Conecta tu wallet',
      desc: 'Verificamos tu identidad y, si publicas una propiedad, la titularidad sobre el inmueble.',
    },
    {
      num: '02',
      title: 'Firma el contrato',
      desc: 'El contrato de alquiler o compra-venta se registra en la blockchain con un código de verificación único.',
      highlight: true,
    },
    {
      num: '03',
      title: 'Cobra o paga en USDC',
      desc: 'Cada pago queda registrado con su hash de transacción, visible en el historial de ambas partes.',
    },
  ];
</script>

<section class="section como-section">
  <div class="container">
    <div class="como-header">
      <h2 class="section-title">De publicar a cobrar, en tres pasos</h2>
      <p class="section-subtitle">
        El mismo flujo sirve para propietarios que alquilan y para quienes venden una propiedad.
      </p>
    </div>

    <div class="steps-row">
      {#each steps as step, i}
        <div class="step-card" class:highlight={step.highlight}>
          <div class="step-num-wrap" class:highlight={step.highlight}>
            <span class="step-num">{step.num}</span>
          </div>
          <h3 class="step-title">{step.title}</h3>
          <p class="step-desc">{step.desc}</p>
          {#if i < steps.length - 1}
            <div class="step-arrow" aria-hidden="true">
              <svg width="20" height="20" viewBox="0 0 24 24" fill="none">
                <path d="M5 12h14M12 5l7 7-7 7" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
            </div>
          {/if}
        </div>
      {/each}
    </div>

    <!-- CTA banner -->
    <div class="cta-banner">
      <div class="cta-text">
        <h3 class="cta-title">Publica tu propiedad con prueba verificable</h3>
        <p class="cta-sub">Conecta tu wallet y registra tu primer contrato en minutos, sin papeleo ni intermediarios.</p>
      </div>
      <button class="btn-primary" on:click={onConnect}>
        <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
          <rect x="2" y="6" width="20" height="14" rx="2" stroke="currentColor" stroke-width="2"/>
          <path d="M16 13a1 1 0 1 0 2 0 1 1 0 0 0-2 0z" fill="currentColor"/>
          <path d="M2 10h20" stroke="currentColor" stroke-width="2"/>
        </svg>
        Conectar Wallet
        <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
          <path d="M5 12h14M12 5l7 7-7 7" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
        </svg>
      </button>
    </div>
  </div>
</section>

<style>
  .como-section {
    background: var(--bg-primary);
    border-top: 1px solid var(--border);
  }

  .como-header {
    margin-bottom: 48px;
  }

  .steps-row {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 0;
    position: relative;
    margin-bottom: 48px;
  }

  .step-card {
    position: relative;
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-lg);
    padding: 28px 24px;
    transition: border-color 0.2s;
  }

  .step-card:not(:last-child) {
    margin-right: 16px;
  }

  .step-card.highlight {
    border-color: rgba(34, 197, 94, 0.4);
    background: rgba(34, 197, 94, 0.04);
  }

  .step-num-wrap {
    width: 44px;
    height: 44px;
    background: var(--bg-elevated);
    border: 1px solid var(--border-light);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 16px;
  }

  .step-num-wrap.highlight {
    background: rgba(34, 197, 94, 0.15);
    border-color: rgba(34, 197, 94, 0.4);
  }

  .step-num {
    font-size: 14px;
    font-weight: 800;
    color: var(--text-primary);
    letter-spacing: -0.02em;
  }

  .step-num-wrap.highlight .step-num {
    color: var(--green);
  }

  .step-title {
    font-size: 16px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 10px;
  }

  .step-desc {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.7;
  }

  .step-card.highlight .step-desc {
    color: var(--green-light);
    opacity: 0.9;
  }

  .step-arrow {
    display: none;
  }

  /* CTA Banner */
  .cta-banner {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    background: var(--bg-card);
    border: 1px solid rgba(34, 197, 94, 0.2);
    border-radius: var(--radius-xl);
    padding: 28px 32px;
  }

  .cta-title {
    font-size: 18px;
    font-weight: 700;
    color: var(--text-primary);
    margin-bottom: 6px;
  }

  .cta-sub {
    font-size: 13px;
    color: var(--text-muted);
    line-height: 1.6;
    max-width: 420px;
  }

  @media (max-width: 768px) {
    .steps-row {
      grid-template-columns: 1fr;
      gap: 16px;
    }

    .step-card:not(:last-child) {
      margin-right: 0;
    }

    .cta-banner {
      flex-direction: column;
      align-items: flex-start;
    }
  }
</style>
