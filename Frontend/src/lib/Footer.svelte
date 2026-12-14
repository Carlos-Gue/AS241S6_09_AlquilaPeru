<script>
  const year = new Date().getFullYear();
</script>

<footer class="footer">
  <div class="container footer-inner">
    <a href="#hero" class="logo">
      <span class="logo-icon">
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none">
          <rect x="2" y="10" width="20" height="12" rx="2" stroke="#22c55e" stroke-width="1.8"/>
          <path d="M12 2L2 10h20L12 2z" fill="#22c55e" opacity="0.8"/>
          <rect x="9" y="14" width="6" height="8" rx="1" fill="#22c55e" opacity="0.5"/>
        </svg>
      </span>
      <span class="logo-text">AlquilaPeru</span>
    </a>

    <p class="footer-copy">
      © {year} AlquilaPerú · Construido en Polygon
    </p>

    <div class="footer-links">
      <a href="https://polygonscan.com" target="_blank" rel="noopener noreferrer" class="footer-link">
        Polygonscan
      </a>
      <a href="#objetivos" class="footer-link">Objetivos</a>
      <a href="#beneficios" class="footer-link">Beneficios</a>
    </div>
  </div>
</footer>

<style>
  .footer {
    background: var(--bg-primary);
    border-top: 1px solid var(--border);
    padding: 28px 0;
  }

  .footer-inner {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 16px;
    flex-wrap: wrap;
  }

  .logo {
    display: flex;
    align-items: center;
    gap: 8px;
    font-weight: 700;
    font-size: 15px;
    color: var(--text-primary);
  }

  .logo-icon {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 30px;
    height: 30px;
    background: rgba(34, 197, 94, 0.1);
    border: 1px solid rgba(34, 197, 94, 0.25);
    border-radius: var(--radius-sm);
  }

  .footer-copy {
    font-size: 13px;
    color: var(--text-muted);
  }

  .footer-links {
    display: flex;
    gap: 16px;
  }

  .footer-link {
    font-size: 13px;
    color: var(--text-muted);
    transition: color 0.2s;
  }

  .footer-link:hover {
    color: var(--text-secondary);
  }

  @media (max-width: 640px) {
    .footer-inner {
      flex-direction: column;
      align-items: flex-start;
      gap: 12px;
    }
  }
</style>
