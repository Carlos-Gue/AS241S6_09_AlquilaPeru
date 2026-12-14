<script>
  const dev = {
    name: 'Carlos Guerrero Almeyda',
    role: 'Desarrollador · Sistemas Distribuidos (SID)',
    bio: 'Proyecto de innovación blockchain desarrollado como actividad individual del curso, construido con Svelte, ethers.js y contratos sobre Polygon.',
    // ↓ Reemplaza cada href con tu URL real
    links: [
      { label: 'Github',   href: 'https://github.com/Carlos-Gue',              icon: `<svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M12 0C5.37 0 0 5.37 0 12c0 5.31 3.435 9.795 8.205 11.385.6.105.825-.255.825-.57 0-.285-.015-1.23-.015-2.235-3.015.555-3.795-.735-4.035-1.41-.135-.345-.72-1.41-1.23-1.695-.42-.225-1.02-.78-.015-.795.945-.015 1.62.87 1.845 1.23 1.08 1.815 2.805 1.305 3.495.99.105-.78.42-1.305.765-1.605-2.67-.3-5.46-1.335-5.46-5.925 0-1.305.465-2.385 1.23-3.225-.12-.3-.54-1.53.12-3.18 0 0 1.005-.315 3.3 1.23.96-.27 1.98-.405 3-.405s2.04.135 3 .405c2.295-1.56 3.3-1.23 3.3-1.23.66 1.65.24 2.88.12 3.18.765.84 1.23 1.905 1.23 3.225 0 4.605-2.805 5.625-5.475 5.925.435.375.81 1.095.81 2.22 0 1.605-.015 2.895-.015 3.3 0 .315.225.69.825.57A12.02 12.02 0 0 0 24 12c0-6.63-5.37-12-12-12z"/></svg>` },
      { label: 'Gitlab',   href: 'https://gitlab.com/carlos.guerrero4',              icon: `<svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M22.65 14.39L12 22.13 1.35 14.39a.84.84 0 0 1-.3-.94l1.22-3.78 2.44-7.51A.42.42 0 0 1 4.82 2a.43.43 0 0 1 .58 0 .42.42 0 0 1 .11.18l2.44 7.49h8.1l2.44-7.51A.42.42 0 0 1 18.6 2a.43.43 0 0 1 .58 0 .42.42 0 0 1 .11.18l2.44 7.51L23 13.45a.84.84 0 0 1-.35.94z"/></svg>` },
      { label: 'Youtube',  href: 'https://www.youtube.com/@CarlosG-d6q',              icon: `<svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"/></svg>` },
      { label: 'LinkedIn', href: 'https://www.linkedin.com/in/carlos-andres-guerrero-almeyda-10641720a/',          icon: `<svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor"><path d="M20.447 20.452h-3.554v-5.569c0-1.328-.027-3.037-1.852-3.037-1.853 0-2.136 1.445-2.136 2.939v5.667H9.351V9h3.414v1.561h.046c.477-.9 1.637-1.85 3.37-1.85 3.601 0 4.267 2.37 4.267 5.455v6.286zM5.337 7.433a2.062 2.062 0 0 1-2.063-2.065 2.064 2.064 0 1 1 2.063 2.065zm1.782 13.019H3.555V9h3.564v11.452zM22.225 0H1.771C.792 0 0 .774 0 1.729v20.542C0 23.227.792 24 1.771 24h20.451C23.2 24 24 23.227 24 22.271V1.729C24 .774 23.2 0 22.222 0h.003z"/></svg>` },
    ],
  };
</script>

<section class="section dev-section">
  <div class="container">
    <span class="section-label">Programador</span>

    <div class="dev-card">
      <!-- Avatar -->
      <div class="dev-avatar-wrap">
        <div class="dev-avatar">
          <!-- Pon tu foto en public/foto.jpg -->
          <img src="/foto.jpeg" alt="Carlos Guerrero Almeyda" class="avatar-img"
               on:error={(e) => e.target.style.display='none'} />
        </div>
      </div>

      <!-- Info -->
      <div class="dev-info">
        <h3 class="dev-name">{dev.name}</h3>
        <p class="dev-role">{dev.role}</p>
        <p class="dev-bio">{dev.bio}</p>
        <div class="dev-links">
          {#each dev.links as link}
            <a href={link.href} target="_blank" rel="noopener noreferrer" class="dev-link">
              {@html link.icon}
              {link.label}
            </a>
          {/each}
        </div>
      </div>
    </div>
  </div>
</section>

<style>
  .dev-section {
    background: var(--bg-secondary);
    border-top: 1px solid var(--border);
  }

  .dev-card {
    display: flex;
    align-items: center;
    gap: 28px;
    background: var(--bg-card);
    border: 1px solid var(--border-light);
    border-radius: var(--radius-xl);
    padding: 28px 32px;
    margin-top: 20px;
  }

  .dev-avatar-wrap {
    flex-shrink: 0;
  }

  .dev-avatar {
    width: 80px;
    height: 80px;
    border-radius: 50%;
    overflow: hidden;
    border: 2px solid rgba(34, 197, 94, 0.4);
    background: #111;
    box-shadow: 0 0 20px rgba(34, 197, 94, 0.2);
  }

  .avatar-img {
    width: 100%;
    height: 100%;
    object-fit: cover;
    object-position: center top;
  }

  .dev-name {
    font-size: 20px;
    font-weight: 700;
    color: var(--text-primary);
    letter-spacing: -0.02em;
    margin-bottom: 4px;
  }

  .dev-role {
    font-size: 13px;
    color: var(--green);
    font-weight: 500;
    margin-bottom: 10px;
  }

  .dev-bio {
    font-size: 13px;
    color: var(--text-secondary);
    line-height: 1.7;
    max-width: 520px;
    margin-bottom: 16px;
  }

  .dev-links {
    display: flex;
    align-items: center;
    gap: 12px;
    flex-wrap: wrap;
  }

  .dev-link {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 13px;
    color: var(--text-muted);
    padding: 4px 10px;
    border-radius: var(--radius-sm);
    border: 1px solid var(--border);
    background: var(--bg-elevated);
    transition: color 0.2s, border-color 0.2s;
  }

  .dev-link:hover {
    color: var(--green);
    border-color: rgba(34, 197, 94, 0.4);
  }

  @media (max-width: 640px) {
    .dev-card {
      flex-direction: column;
      align-items: flex-start;
      padding: 24px 20px;
    }
  }
</style>
