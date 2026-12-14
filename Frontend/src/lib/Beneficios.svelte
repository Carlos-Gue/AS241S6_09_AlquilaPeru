<script>
  const beneficios = [
    {
      role: 'Para el inquilino:',
      desc: 'nunca pierde su depósito de garantía sin justificación registrada.',
    },
    {
      role: 'Para el propietario:',
      desc: 'cobra sin depender de transferencias bancarias lentas ni cheques.',
    },
    {
      role: 'Para el comprador:',
      desc: 'confirma la titularidad real del inmueble antes de pagar cualquier adelanto.',
    },
    {
      role: 'Para ambas partes:',
      desc: 'un historial de pago verificable que facilita futuros contratos.',
    },
    {
      role: 'Para el mercado:',
      desc: 'menos intermediarios y comisiones más bajas que un canal tradicional.',
    },
    {
      role: 'Para todos:',
      desc: 'cualquier pago o contrato puede auditarse públicamente en Polygonscan.',
    },
  ];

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

<section id="como-funciona" class="section benef-section">
  <div class="container">

    <!-- Beneficios -->
    <div class="benef-header">
      <span class="section-label">Beneficios</span>
      <h2 class="section-title">Qué gana cada usuario con esto</h2>
    </div>

    <div class="benef-grid">
      {#each beneficios as b}
        <div class="benef-item">
          <div class="benef-check">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none">
              <path d="M20 6L9 17l-5-5" stroke="#22c55e" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
            </svg>
          </div>
          <p class="benef-text">
            <strong>{b.role}</strong> {b.desc}
          </p>
        </div>
      {/each}
    </div>

  </div>
</section>

<style>
  .benef-section {
    background: var(--bg-secondary);
    border-top: 1px solid var(--border);
  }

  .benef-header {
    margin-bottom: 36px;
  }

  .benef-grid {
    display: grid;
    grid-template-columns: repeat(2, 1fr);
    gap: 16px;
  }

  .benef-item {
    display: flex;
    align-items: flex-start;
    gap: 12px;
    padding: 16px 18px;
    background: var(--bg-card);
    border: 1px solid var(--border);
    border-radius: var(--radius-md);
    transition: border-color 0.2s;
  }

  .benef-item:hover {
    border-color: rgba(34, 197, 94, 0.3);
  }

  .benef-check {
    width: 22px;
    height: 22px;
    background: rgba(34, 197, 94, 0.1);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    margin-top: 1px;
  }

  .benef-text {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.6;
  }

  .benef-text strong {
    color: var(--text-primary);
    font-weight: 600;
  }

  @media (max-width: 640px) {
    .benef-grid { grid-template-columns: 1fr; }
  }
</style>
