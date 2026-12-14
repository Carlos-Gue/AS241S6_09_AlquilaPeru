<script>
  import { walletState, getEip1193 }           from '../stores/wallet.js';
  import { onMount }                          from 'svelte';
  import { toast }                            from '../stores/toast.js';
  import { BrowserProvider, parseEther }      from 'ethers';
  import {
    getPayments, updatePaymentStatus,
    getProperties, getContracts, createPayment,
  }                                           from '../services/backendApi.js';
  import { localDateToday }                   from '../utils/dates.js';

  $: chainId  = $walletState.chainId;
  $: address  = $walletState.address;
  $: provider = $walletState.provider;

  // ─── Estado ───────────────────────────────────────────────────────────────
  let payments     = [];
  let properties   = [];
  let contracts    = [];
  let filterStatus = 'all';
  let cobrandoId   = null;
  let cobrError    = '';
  let loading      = true;
  let apiError     = '';

  // Filas expandidas (chevron por pago)
  let expanded = new Set();
  function toggleExpand(id) {
    const next = new Set(expanded);
    next.has(id) ? next.delete(id) : next.add(id);
    expanded = next;
  }

  const TODAY = localDateToday();

  onMount(async () => { await loadData(); });
  $: if (address) loadData();

  async function loadData() {
    if (!address) { loading = false; return; }
    loading = true; apiError = '';
    try {
      [payments, properties, contracts] = await Promise.all([
        getPayments(address),
        getProperties(address),
        getContracts(address).catch(() => []),
      ]);
    } catch (e) {
      apiError  = 'No se pudieron cargar los pagos.';
      payments  = [];
      console.error('loadData payments error:', e);
    } finally { loading = false; }
  }

  function propLabel(propId) {
    const p = properties.find(p => p.propertyId === propId);
    return p ? `${p.propertyId} · ${p.title}` : propId;
  }

  function propLabelShort(propId) {
    const p = properties.find(p => p.propertyId === propId);
    if (!p) return propId;
    const full = `${p.propertyId} · ${p.title}`;
    return full.length > 32 ? full.slice(0, 32) + '…' : full;
  }

  $: filtered = filterStatus === 'all'
    ? payments
    : payments.filter(p => p.status === filterStatus);

  $: collected = payments.filter(p => p.status === 'paid').reduce((s, p) => s + (p.amount ?? 0), 0);
  $: pending   = payments.filter(p => p.status === 'pending').reduce((s, p) => s + (p.amount ?? 0), 0);
  $: overdue   = payments.filter(p => p.status === 'overdue').reduce((s, p) => s + (p.amount ?? 0), 0);

  const STATUS_MAP = {
    paid:    { cls: 'badge-success', label: 'Pagado'    },
    pending: { cls: 'badge-warning', label: 'Pendiente' },
    overdue: { cls: 'badge-danger',  label: 'Vencido'   },
  };

  const FILTERS = [
    { value: 'all',     label: 'Todos'      },
    { value: 'pending', label: 'Pendientes' },
    { value: 'overdue', label: 'Vencidos'   },
    { value: 'paid',    label: 'Pagados'    },
  ];

  function networkName(id) {
    const m = { 1:'Ethereum', 137:'Polygon', 80001:'Mumbai', 80002:'Amoy',
      11155111:'Sepolia', 560048:'Hoodi', 57057:'zkSYS', 97:'BSC Testnet', 56:'BNB Chain' };
    return m[id] ?? `Chain ${id}`;
  }

  function getExplorerTx(network, hash) {
    const m = {
      'Ethereum': `https://etherscan.io/tx/${hash}`,
      'Polygon':  `https://polygonscan.com/tx/${hash}`,
      'Sepolia':  `https://sepolia.etherscan.io/tx/${hash}`,
      'Hoodi':    `https://hoodi.etherscan.io/tx/${hash}`,
      'zkSYS':    `https://explorer-zk.tanenbaum.io/tx/${hash}`,
      'zkSYS Testnet':`https://explorer-zk.tanenbaum.io/tx/${hash}`,
      'BNB Chain':`https://bscscan.com/tx/${hash}`,
    };
    return m[network] ?? `https://blockscan.com/tx/${hash}`;
  }

  // ─── Lógica de bloqueo de cuotas ─────────────────────────────────────────
  // Obtener el cronograma del contrato asociado a un pago
  function getSchedule(payment) {
    if (!payment.contractId) return [];
    const c = contracts.find(c => c.contractId === payment.contractId);
    return c?.paymentSchedule ?? [];
  }

  // Puede cobrar si: estado pendiente/vencido Y todas las anteriores están pagadas
  function canCobrar(payment) {
    if (payment.status === 'paid') return false;
    const schedule = getSchedule(payment);
    if (schedule.length === 0) return true; // sin cronograma → siempre cobrable
    const idx = payment.installmentIndex ?? 0;
    for (let i = 0; i < idx; i++) {
      if (schedule[i]?.status !== 'PAID') return false;
    }
    return true;
  }

  function isFuturePayment(payment) {
    const schedule = getSchedule(payment);
    const idx = payment.installmentIndex ?? 0;
    const entry = schedule[idx];
    if (!entry?.dueDateIso) return false;
    return entry.dueDateIso > TODAY;
  }

  function availableFromDate(payment) {
    const schedule = getSchedule(payment);
    const idx = payment.installmentIndex ?? 0;
    return schedule[idx]?.dueDate ?? payment.due ?? '—';
  }

  // ─── COBRAR ───────────────────────────────────────────────────────────────
  async function cobrar(payment) {
    if (!address || !provider) { toast.error('Wallet no conectada.'); return; }
    cobrandoId = payment.paymentId ?? payment.id;
    cobrError  = '';
    try {
      const eip1193 = getEip1193();
      const ethProvider = new BrowserProvider(eip1193);
      await eip1193.request({ method: 'eth_requestAccounts' });
      const signer = await ethProvider.getSigner();

      const conceptoHex = '0x' + Array.from(
        new TextEncoder().encode(`AlquilaPeru:${payment.paymentId ?? payment.id}`)
      ).map(b => b.toString(16).padStart(2, '0')).join('');

      const tx      = await signer.sendTransaction({ to: address, value: parseEther('0'), data: conceptoHex });
      const receipt = await tx.wait(1);
      const net     = networkName(chainId);

      // Actualizar en backend (con installmentIndex si existe)
      const updated = await updatePaymentStatus(
        payment.paymentId ?? payment.id,
        'paid', tx.hash, net,
        payment.installmentIndex
      );
      payments = payments.map(p =>
        (p.paymentId ?? p.id) === (payment.paymentId ?? payment.id) ? updated : p
      );

      // Guardar TX en historial local
      try {
        const TX_KEY = 'alquilaperu_tx_history';
        const hist   = JSON.parse(localStorage.getItem(TX_KEY) ?? '[]');
        hist.unshift({
          hash: tx.hash, from: address, to: address, valueEth: '0',
          concept: `Registro cobro ${payment.paymentId ?? payment.id} · ${payment.from}`,
          network: net, date: new Date().toLocaleString('es-PE'),
          confirmed: receipt.status === 1, block: receipt.blockNumber,
          explorerUrl: getExplorerTx(net, tx.hash), type: 'rent_receipt',
        });
        localStorage.setItem(TX_KEY, JSON.stringify(hist.slice(0, 50)));
      } catch (_) {}

      toast.success(
        'Cobro exitoso',
        `${payment.amount?.toLocaleString('es-PE')} USDC · Cuota ${(payment.installmentIndex ?? 0) + 1}`
      );
    } catch (e) {
      cobrError = e?.reason ?? e?.shortMessage ?? e?.message ?? 'Error desconocido';
      if (e?.code === 4001 || e?.message?.includes('rejected')) {
        toast.warning('Cobro cancelado', 'Cancelaste la transacción.');
      } else {
        toast.error(`Error al registrar cobro: ${cobrError}`);
      }
    } finally { cobrandoId = null; }
  }
</script>

<!-- ═══════════════════════════════════════════════════════════════════════ -->
<div class="dash-page">

  <!-- Header -->
  <div class="dash-page-header">
    <p class="dash-page-label">Gestión de pagos</p>
    <h2 class="dash-page-title">Pagos & Ingresos</h2>
    <p class="dash-page-sub">Cobra y registra on-chain los pagos de alquiler de tus inmuebles.</p>
  </div>

  {#if apiError}
    <div class="api-error-banner">{apiError}</div>
  {/if}

  {#if payments.length === 0 && !loading}
    <div class="info-banner">
      <svg width="16" height="16" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="#3b82f6" stroke-width="1.8"/>
        <path d="M12 8v4M12 16h.01" stroke="#3b82f6" stroke-width="2" stroke-linecap="round"/>
      </svg>
      <div>
        <p class="ib-title">Los pagos se generan desde Contratos</p>
        <p class="ib-sub">
          Ve a <strong>Inmuebles → Contratos</strong>, registra un contrato de alquiler
          y automáticamente aparecerá aquí un pago pendiente listo para cobrar.
        </p>
      </div>
    </div>
  {/if}

  <!-- KPIs -->
  <div class="kpi-grid">
    <div class="kpi-card">
      <p class="kpi-label">Cobrado (total)</p>
      <p class="kpi-value">{collected.toLocaleString('es-PE')} <span class="kpi-coin">USDC</span></p>
      <p class="kpi-delta ok">{payments.filter(p => p.status === 'paid').length} pagos liquidados</p>
    </div>
    <div class="kpi-card warn">
      <p class="kpi-label">Por cobrar</p>
      <p class="kpi-value">{pending.toLocaleString('es-PE')} <span class="kpi-coin">USDC</span></p>
      <p class="kpi-delta warn">{payments.filter(p => p.status === 'pending').length} pendientes</p>
    </div>
    <div class="kpi-card danger">
      <p class="kpi-label">Vencido</p>
      <p class="kpi-value">{overdue.toLocaleString('es-PE')} <span class="kpi-coin">USDC</span></p>
      <p class="kpi-delta danger">{payments.filter(p => p.status === 'overdue').length} atrasados</p>
    </div>
    <div class="kpi-card">
      <p class="kpi-label">Comisión plataforma</p>
      <p class="kpi-value">{(collected * 0.005).toFixed(2)} <span class="kpi-coin">USDC</span></p>
      <p class="kpi-delta">0.5% por transacción</p>
    </div>
  </div>

  <!-- Últimos cobrados -->
  {#if payments.filter(p => p.status === 'paid').length > 0}
    <div class="chart-card">
      <div class="chart-header">
        <div>
          <p class="chart-label">Total cobrado (acumulado)</p>
          <p class="chart-total">{collected.toLocaleString('es-PE')} <span class="chart-period">USDC · {payments.filter(p => p.status === 'paid').length} pagos</span></p>
        </div>
        <span class="live-badge"><span class="live-dot"></span> datos reales</span>
      </div>
      <div class="recent-paid">
        {#each payments.filter(p => p.status === 'paid').slice(0, 5) as p}
          <div class="rp-row">
            <div class="rp-left">
              <span class="rp-id mono">{p.paymentId ?? p.id}</span>
              <span class="rp-prop">{p.property} · {p.from}</span>
            </div>
            <span class="rp-amount mono">{(p.amount ?? 0).toLocaleString('es-PE')} USDC</span>
          </div>
        {/each}
      </div>
    </div>
  {/if}

  <!-- Tabla de pagos -->
  <div class="table-card">
    <div class="table-header">
      <div class="pill-tabs">
        {#each FILTERS as f}
          <button class="pill-tab" class:active={filterStatus === f.value} on:click={() => filterStatus = f.value}>
            {f.label}
          </button>
        {/each}
      </div>
    </div>

    {#if loading}
      <div class="table-empty"><span class="g-spinner"></span> Cargando pagos…</div>
    {:else}
      <div class="table-scroll">
        <table class="payments-table">
          <thead>
            <tr>
              <th></th><!-- chevron -->
              <th>ID</th>
              <th>Inquilino</th>
              <th>Propiedad</th>
              <th>Vencimiento</th>
              <th class="text-right">Monto</th>
              <th>Estado</th>
              <th>Red / TX</th>
              <th class="text-right">Acción</th>
            </tr>
          </thead>
          <tbody>
            {#each filtered as p (p.paymentId ?? p.id)}
              {@const st      = STATUS_MAP[p.status] ?? STATUS_MAP.pending}
              {@const payId   = p.paymentId ?? p.id}
              {@const isOpen  = expanded.has(payId)}
              {@const schedule = getSchedule(p)}
              {@const cobrable = canCobrar(p)}
              {@const future  = isFuturePayment(p)}
              {@const isCobrando = cobrandoId === payId}

              <!-- Fila principal -->
              <tr class:row-expanded={isOpen}>
                <!-- Chevron expandir cronograma -->
                <td class="chevron-cell">
                  {#if schedule.length > 0}
                    <button class="chevron-btn" class:open={isOpen}
                      on:click={() => toggleExpand(payId)}
                      title={isOpen ? 'Ocultar cronograma' : 'Ver cronograma'}>
                      <svg width="12" height="12" viewBox="0 0 24 24" fill="none">
                        <path d="M6 9l6 6 6-6" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
                      </svg>
                    </button>
                  {/if}
                </td>
                <td class="mono muted small">{payId}</td>
                <td class="fw-medium">{p.from}</td>
                <td class="prop-cell" title={propLabel(p.property)}>
                  <span class="prop-cell-text">{propLabelShort(p.property)}</span>
                </td>
                <td class="muted">{p.due}</td>
                <td class="text-right mono fw-medium">
                  {(p.amount ?? 0).toLocaleString('es-PE')} <span class="coin-sm">USDC</span>
                </td>
                <td><span class="badge {st.cls}">{st.label}</span></td>
                <td>
                  {#if p.txHash}
                    <a href={getExplorerTx(p.network, p.txHash)} target="_blank" rel="noopener noreferrer"
                       class="tx-link mono" title={p.txHash}>
                      {p.network} · {p.txHash.slice(0,10)}… ↗
                    </a>
                  {:else}
                    <span class="muted small">—</span>
                  {/if}
                </td>
                <td class="text-right">
                  {#if p.status === 'paid'}
                    {#if p.txHash}
                      <a href={getExplorerTx(p.network, p.txHash)} target="_blank"
                         rel="noopener noreferrer" class="link-green small">ver tx ↗</a>
                    {:else}
                      <span class="badge badge-success">Pagado</span>
                    {/if}
                  {:else if future && !cobrable}
                    <!-- Cuota futura bloqueada -->
                    <div class="locked-btn" title="Disponible desde {availableFromDate(p)}">
                      <svg width="11" height="11" viewBox="0 0 24 24" fill="none">
                        <rect x="3" y="11" width="18" height="11" rx="2" stroke="currentColor" stroke-width="2"/>
                        <path d="M7 11V7a5 5 0 0 1 10 0v4" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
                      </svg>
                      <span class="small muted">{availableFromDate(p)}</span>
                    </div>
                  {:else}
                    <button
                      class="btn-cobrar"
                      class:loading={isCobrando}
                      disabled={cobrandoId !== null || !cobrable}
                      on:click={() => cobrar(p)}
                    >
                      {#if isCobrando}
                        <span class="g-spinner"></span> Cobrando…
                      {:else}
                        Cobrar
                      {/if}
                    </button>
                  {/if}
                </td>
              </tr>

              <!-- Fila expandida: cronograma del contrato -->
              {#if isOpen && schedule.length > 0}
                <tr class="schedule-row">
                  <td colspan="9" class="schedule-cell">
                    <div class="inner-schedule">
                      <p class="inner-sched-title">Cronograma · {p.contractId}</p>
                      <table class="inner-sched-table">
                        <thead>
                          <tr>
                            <th>#</th><th>Vencimiento</th><th class="text-right">Monto</th>
                            <th>Estado</th><th>TX</th><th class="text-right">Acción</th>
                          </tr>
                        </thead>
                        <tbody>
                          {#each schedule as s, si}
                            {@const sSt = s.status === 'PAID' ? 'sched-paid' : (s.dueDateIso && s.dueDateIso < TODAY ? 'sched-overdue' : 'sched-pending')}
                            {@const sLabel = s.status === 'PAID' ? 'Pagado' : (s.dueDateIso && s.dueDateIso < TODAY ? 'Vencido' : 'Pendiente')}
                            <!-- Encontrar el Payment para esta cuota -->
                            {@const linkedPay = payments.find(x => x.contractId === p.contractId && x.installmentIndex === si)}
                            {@const sFuture = s.dueDateIso && s.dueDateIso > TODAY}
                            {@const sCobrable = s.status !== 'PAID' && !sFuture &&
                              schedule.slice(0, si).every(prev => prev.status === 'PAID')}
                            <tr class:row-paid={s.status === 'PAID'}>
                              <td class="mono muted small">{s.installment}</td>
                              <td class="muted small">{s.dueDate}</td>
                              <td class="text-right mono small">{s.amount?.toLocaleString('es-PE')} USDC</td>
                              <td>
                                <span class="sched-badge {sSt}">
                                  {#if s.status === 'PAID'}<svg width="9" height="9" viewBox="0 0 24 24" fill="none"><path d="M20 6L9 17l-5-5" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"/></svg>{/if}
                                  {sLabel}
                                </span>
                              </td>
                              <td>
                                {#if s.txHash}
                                  <a href={getExplorerTx(s.network ?? p.network, s.txHash)}
                                     target="_blank" rel="noopener noreferrer"
                                     class="tx-link mono small">{(s.network??'').slice(0,6)} · {s.txHash.slice(0,8)}… ↗</a>
                                {:else}
                                  <span class="muted small">—</span>
                                {/if}
                              </td>
                              <td class="text-right">
                                {#if s.status === 'PAID'}
                                  {#if s.txHash}
                                    <a href={getExplorerTx(s.network, s.txHash)} target="_blank"
                                       rel="noopener noreferrer" class="link-green small">ver tx ↗</a>
                                  {:else}
                                    <span class="badge badge-success small-badge">✓</span>
                                  {/if}
                                {:else if sFuture}
                                  <div class="locked-btn" title="Disponible desde {s.dueDate}">
                                    <svg width="10" height="10" viewBox="0 0 24 24" fill="none"><rect x="3" y="11" width="18" height="11" rx="2" stroke="currentColor" stroke-width="2"/><path d="M7 11V7a5 5 0 0 1 10 0v4" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg>
                                  </div>
                                {:else if sCobrable && linkedPay}
                                  <button
                                    class="btn-cobrar btn-cobrar-sm"
                                    disabled={cobrandoId !== null}
                                    on:click={() => cobrar(linkedPay)}
                                  >
                                    {cobrandoId === (linkedPay.paymentId??linkedPay.id)
                                      ? '…' : 'Cobrar'}
                                  </button>
                                {/if}
                              </td>
                            </tr>
                          {/each}
                        </tbody>
                      </table>
                    </div>
                  </td>
                </tr>
              {/if}
            {/each}
          </tbody>
        </table>
      </div>

      {#if filtered.length === 0}
        <div class="table-empty"><p>No hay pagos con este filtro.</p></div>
      {/if}
    {/if}
  </div>

</div>

<style>
  .dash-page { display: flex; flex-direction: column; gap: 20px; }

  .api-error-banner {
    font-size: 13px; color: var(--color-danger);
    background: var(--color-danger-bg, rgba(239,68,68,.1));
    border: 1px solid var(--color-danger-border, rgba(239,68,68,.3));
    padding: 10px 14px; border-radius: var(--radius-md);
  }

  .info-banner {
    display: flex; gap: 14px; align-items: flex-start;
    background: var(--color-info-bg); border: 1px solid var(--color-info-border);
    border-radius: var(--radius-lg); padding: 16px 18px;
  }
  .ib-title { font-size: 13px; font-weight: 600; color: var(--color-info); margin-bottom: 4px; }
  .ib-sub   { font-size: 12px; color: var(--text-secondary); line-height: 1.5; }
  .ib-sub strong { color: var(--text-primary); }

  .kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 12px; }
  .kpi-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 18px 20px;
    display: flex; flex-direction: column; gap: 4px;
  }
  .kpi-card.warn   { border-color: var(--color-warning-border); }
  .kpi-card.danger { border-color: var(--color-danger-border);  }
  .kpi-label { font-size: 11px; color: var(--text-muted); letter-spacing: .04em; }
  .kpi-value { font-size: 26px; font-weight: 800; letter-spacing: -.03em; color: var(--text-primary); line-height: 1.1; margin: 4px 0; }
  .kpi-coin  { font-size: 13px; font-weight: 400; color: var(--text-muted); }
  .kpi-delta { font-size: 11px; color: var(--text-muted); }
  .kpi-delta.ok     { color: var(--color-success); }
  .kpi-delta.warn   { color: var(--color-warning); }
  .kpi-delta.danger { color: var(--color-danger); }

  .chart-card {
    background: var(--bg-card); border: 1px solid var(--border);
    border-radius: var(--radius-xl); padding: 22px 24px;
  }
  .chart-header { display: flex; align-items: flex-start; justify-content: space-between; margin-bottom: 24px; }
  .chart-label  { font-size: 10px; letter-spacing: .08em; text-transform: uppercase; color: var(--text-muted); margin-bottom: 4px; }
  .chart-total  { font-size: 22px; font-weight: 800; letter-spacing: -.02em; color: var(--text-primary); }
  .chart-period { font-size: 13px; font-weight: 400; color: var(--text-muted); }
  .live-badge {
    display: flex; align-items: center; gap: 6px;
    background: var(--color-success-bg); border: 1px solid var(--color-success-border);
    color: var(--color-success); font-size: 11px;
    padding: 4px 10px; border-radius: 999px;
  }
  .live-dot {
    width: 6px; height: 6px; background: var(--color-success); border-radius: 50%;
    animation: pulse-green 2s infinite;
  }

  .recent-paid { display: flex; flex-direction: column; gap: 6px; }
  .rp-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 8px 0; border-bottom: 1px solid var(--border); }
  .rp-row:last-child { border-bottom: none; }
  .rp-left   { display: flex; flex-direction: column; gap: 2px; }
  .rp-id     { font-size: 11px; color: var(--text-muted); }
  .rp-prop   { font-size: 13px; color: var(--text-secondary); }
  .rp-amount { font-size: 13px; font-weight: 700; color: var(--color-success); }

  .table-card   { background: var(--bg-card); border: 1px solid var(--border); border-radius: var(--radius-xl); overflow: hidden; }
  .table-header { display: flex; align-items: center; justify-content: space-between; padding: 14px 20px; border-bottom: 1px solid var(--border); }
  .table-scroll { overflow-x: auto; }

  .payments-table { width: 100%; border-collapse: collapse; font-size: 13px; }
  .payments-table thead tr { border-bottom: 1px solid var(--border); }
  .payments-table th {
    padding: 10px 18px; text-align: left;
    font-size: 10px; font-weight: 500; letter-spacing: .08em;
    text-transform: uppercase; color: var(--text-faint);
    font-family: 'Courier New', monospace;
  }
  .payments-table tbody tr { border-bottom: 1px solid var(--border); transition: background .15s; }
  .payments-table tbody tr:last-child { border-bottom: none; }
  .payments-table tbody tr:hover { background: rgba(255,255,255,.02); }
  .payments-table td { padding: 12px 18px; }
  .payments-table tr.row-expanded { background: rgba(34,197,94,.03); }
  .payments-table tr.row-paid td  { opacity: .7; }

  /* Chevron */
  .chevron-cell { width: 36px; padding: 12px 8px 12px 18px !important; }
  .chevron-btn {
    display: flex; align-items: center; justify-content: center;
    width: 22px; height: 22px; border-radius: 4px;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-muted); cursor: pointer; transition: color .15s, transform .2s;
    outline: none;
  }
  .chevron-btn:hover { color: var(--green); border-color: rgba(34,197,94,.3); }
  .chevron-btn.open { transform: rotate(180deg); color: var(--green); }

  /* Fila expandida con cronograma */
  .schedule-row { background: var(--bg-secondary) !important; }
  .schedule-cell { padding: 0 !important; border-bottom: 2px solid var(--border) !important; }
  .inner-schedule { padding: 16px 24px 20px 56px; }
  .inner-sched-title { font-size: 10px; letter-spacing: .08em; text-transform: uppercase; color: var(--text-muted); margin-bottom: 10px; }
  .inner-sched-table { width: 100%; border-collapse: collapse; font-size: 12px; }
  .inner-sched-table th {
    padding: 6px 12px; text-align: left; font-size: 9px; font-weight: 500;
    letter-spacing: .08em; text-transform: uppercase; color: var(--text-faint);
    border-bottom: 1px solid var(--border);
  }
  .inner-sched-table td { padding: 7px 12px; border-bottom: 1px solid var(--border); }
  .inner-sched-table tr:last-child td { border-bottom: none; }
  .inner-sched-table tr.row-paid td { opacity: .6; }

  .sched-badge { display: inline-flex; align-items: center; gap: 3px; font-size: 10px; padding: 2px 7px; border-radius: 999px; font-weight: 500; }
  .sched-paid    { background: var(--color-success-bg); color: var(--color-success); border: 1px solid var(--color-success-border); }
  .sched-pending { background: rgba(251,191,36,.1); color: #f59e0b; border: 1px solid rgba(251,191,36,.3); }
  .sched-overdue { background: rgba(239,68,68,.1); color: #f87171; border: 1px solid rgba(239,68,68,.3); }

  /* Candado cuotas futuras */
  .locked-btn {
    display: inline-flex; align-items: center; gap: 5px;
    font-size: 10px; color: var(--text-muted); cursor: default;
    background: var(--bg-elevated); border: 1px solid var(--border);
    padding: 3px 8px; border-radius: var(--radius-sm);
  }

  /* Misc */
  .mono      { font-family: 'Courier New', monospace; }
  .muted     { color: var(--text-muted); }
  .small     { font-size: 12px; }
  .small-badge { font-size: 9px; }
  .fw-medium { font-weight: 500; }
  .text-right { text-align: right; }
  .coin-sm   { font-size: 11px; color: var(--text-muted); }

  .tx-link { font-size: 11px; color: var(--green); transition: opacity .2s; white-space: nowrap; }
  .tx-link:hover { opacity: .75; }
  .link-green { font-size: 12px; color: var(--green); transition: opacity .2s; }
  .link-green:hover { opacity: .75; }

  .btn-cobrar {
    display: inline-flex; align-items: center; gap: 6px;
    background: var(--green); color: #000;
    font-size: 12px; font-weight: 600;
    padding: 5px 14px; border-radius: var(--radius-sm); border: none;
    cursor: pointer; transition: background .2s, opacity .2s; white-space: nowrap; outline: none;
  }
  .btn-cobrar:hover:not(:disabled) { background: var(--green-light); }
  .btn-cobrar:disabled { opacity: .4; cursor: not-allowed; }
  .btn-cobrar.loading { background: var(--bg-elevated); color: var(--text-secondary); }
  .btn-cobrar-sm { font-size: 11px; padding: 3px 10px; }

  .badge { display: inline-flex; align-items: center; gap: 4px; font-size: 11px; font-weight: 700; padding: 3px 10px; border-radius: 999px; }
  .badge-success { background: rgba(34,197,94,.12); border: 1px solid rgba(34,197,94,.35); color: var(--green); }
  .badge-warning { background: rgba(245,158,11,.12); border: 1px solid rgba(245,158,11,.35); color: #fbbf24; }
  .badge-danger  { background: rgba(239,68,68,.12);  border: 1px solid rgba(239,68,68,.35);  color: #f87171; }

  /* Pill tabs */
  .pill-tabs { display: flex; gap: 6px; }
  .pill-tab {
    padding: 6px 14px; border-radius: 999px; font-size: 12px; font-weight: 500;
    background: var(--bg-elevated); border: 1px solid var(--border);
    color: var(--text-secondary); cursor: pointer; transition: all .15s; outline: none;
  }
  .pill-tab:hover   { color: var(--text-primary); }
  .pill-tab.active  { background: rgba(34,197,94,.12); border-color: var(--green); color: var(--green); font-weight: 700; }

  .table-empty { padding: 32px; text-align: center; color: var(--text-muted); font-size: 13px; display: flex; align-items: center; justify-content: center; gap: 10px; }

  .prop-cell { max-width: 180px; }
  .prop-cell-text { display: block; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; font-size: 12px; color: var(--text-muted); font-family: 'Courier New', monospace; }

  .g-spinner { display: inline-block; width: 13px; height: 13px; border: 2px solid rgba(34,197,94,.15); border-top-color: var(--green); border-radius: 50%; animation: spin .7s linear infinite; }
  @keyframes spin { to { transform: rotate(360deg); } }
  @keyframes pulse-green { 0%,100% { box-shadow: 0 0 0 0 rgba(34,197,94,.4); } 50% { box-shadow: 0 0 0 6px rgba(34,197,94,0); } }

  @media (max-width: 1024px) { .kpi-grid { grid-template-columns: repeat(2, 1fr); } }
  @media (max-width: 640px)  { .kpi-grid { grid-template-columns: 1fr 1fr; } }
</style>
