<script>
  import { toast } from './stores/toast.js';

  const TYPE_CONFIG = {
    success: {
      color:  'var(--color-success)',
      bg:     'var(--color-success-bg)',
      border: 'var(--color-success-border)',
      role:   'status',
      icon: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
        <path d="M8 12l3 3 5-5" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>
      </svg>`,
    },
    error: {
      color:  'var(--color-danger)',
      bg:     'var(--color-danger-bg)',
      border: 'var(--color-danger-border)',
      role:   'alert',
      icon: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
        <path d="M15 9l-6 6M9 9l6 6" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
      </svg>`,
    },
    warning: {
      color:  'var(--color-warning)',
      bg:     'var(--color-warning-bg)',
      border: 'var(--color-warning-border)',
      role:   'status',
      icon: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none">
        <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" stroke="currentColor" stroke-width="2" stroke-linejoin="round"/>
        <path d="M12 9v4M12 17h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
      </svg>`,
    },
    info: {
      color:  '#3b82f6',
      bg:     'rgba(59,130,246,0.08)',
      border: 'rgba(59,130,246,0.25)',
      role:   'status',
      icon: `<svg width="16" height="16" viewBox="0 0 24 24" fill="none">
        <circle cx="12" cy="12" r="10" stroke="currentColor" stroke-width="2"/>
        <path d="M12 8v4M12 16h.01" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
      </svg>`,
    },
  };
</script>

<!-- Un solo Toaster montado en App.svelte -->
<div class="toaster" aria-live="polite" aria-label="Notificaciones">
  {#each $toast as t (t.id)}
    {@const cfg = TYPE_CONFIG[t.type] ?? TYPE_CONFIG.info}
    <div
      class="toast"
      role={cfg.role}
      style="--t-color:{cfg.color};--t-bg:{cfg.bg};--t-border:{cfg.border};--t-dur:{t.duration}ms;"
    >
      <!-- Acento lateral -->
      <div class="toast-accent"></div>

      <!-- Ícono -->
      <div class="toast-icon" style="color:{cfg.color}">
        {@html cfg.icon}
      </div>

      <!-- Contenido -->
      <div class="toast-body">
        <p class="toast-title">{t.title}</p>
        {#if t.detail}
          <p class="toast-detail">{t.detail}</p>
        {/if}
      </div>

      <!-- Botón cerrar -->
      <button class="toast-close" on:click={() => toast.dismiss(t.id)} aria-label="Cerrar">
        <svg width="13" height="13" viewBox="0 0 24 24" fill="none">
          <path d="M18 6L6 18M6 6l12 12" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>
        </svg>
      </button>

      <!-- Barra de progreso (se agota en t-dur ms) -->
      <div class="toast-progress"></div>
    </div>
  {/each}
</div>

<style>
  /* Colores para tipos */
  :global(:root) {
    --color-danger-border: rgba(239,68,68,0.25);
  }

  .toaster {
    position: fixed;
    bottom: 24px; right: 24px;
    z-index: 9999;
    display: flex; flex-direction: column; gap: 10px;
    width: 360px; max-width: calc(100vw - 32px);
    pointer-events: none;
  }

  .toast {
    position: relative;
    display: flex; align-items: flex-start; gap: 12px;
    padding: 14px 14px 14px 0;
    background: var(--bg-card, #141414);
    border: 1px solid var(--t-border);
    border-left: none;
    border-radius: var(--radius-lg, 10px);
    overflow: hidden;
    box-shadow: 0 4px 24px rgba(0,0,0,0.5), inset 0 0 40px var(--t-bg);
    pointer-events: all;
    animation: toast-in 0.25s cubic-bezier(0.34, 1.4, 0.64, 1) both;
  }

  @media (prefers-reduced-motion: reduce) {
    .toast { animation: none; }
    .toast-progress { animation: none !important; }
  }

  @keyframes toast-in {
    from { opacity: 0; transform: translateX(110%); }
    to   { opacity: 1; transform: translateX(0); }
  }

  .toast-accent {
    position: absolute; left: 0; top: 0; bottom: 0;
    width: 4px; background: var(--t-color);
    border-radius: 10px 0 0 10px;
  }

  .toast-icon {
    display: flex; align-items: center; justify-content: center;
    width: 32px; height: 32px; border-radius: 50%;
    background: var(--t-bg); border: 1px solid var(--t-border);
    flex-shrink: 0; margin-left: 12px;
  }

  .toast-body { flex: 1; min-width: 0; padding-top: 2px; }

  .toast-title {
    font-size: 13px; font-weight: 600;
    color: var(--text-primary, #f5f5f5);
    line-height: 1.4; word-break: break-word;
  }

  .toast-detail {
    font-size: 12px; color: var(--text-muted, #888);
    margin-top: 3px; line-height: 1.5; word-break: break-word;
  }

  .toast-close {
    display: flex; align-items: center; justify-content: center;
    background: none; border: none;
    color: var(--text-muted, #666); padding: 4px;
    border-radius: 4px; flex-shrink: 0; margin-top: 1px;
    cursor: pointer; transition: color .15s;
    outline: none;
  }
  .toast-close:hover { color: var(--text-primary, #f5f5f5); }

  /* Barra de progreso — se agota en t-dur ms, sin pausa */
  .toast-progress {
    position: absolute; bottom: 0; left: 0; right: 0;
    height: 2px; background: var(--t-color);
    transform-origin: left center;
    animation: progress-drain var(--t-dur, 4000ms) linear forwards;
    opacity: 0.5;
  }

  @keyframes progress-drain {
    from { transform: scaleX(1); }
    to   { transform: scaleX(0); }
  }

  /* Mobile */
  @media (max-width: 480px) {
    .toaster {
      bottom: 0; right: 0; left: 0;
      width: 100%; max-width: 100%; gap: 2px; padding: 0;
    }
    .toast { border-radius: 0; }
    .toast:first-child { border-top-left-radius: 12px; border-top-right-radius: 12px; }
  }
</style>
