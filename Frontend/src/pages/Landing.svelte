<script>
  import Navbar          from '../lib/Navbar.svelte';
  import WalletModal     from '../lib/WalletModal.svelte';
  import DisconnectModal from '../lib/DisconnectModal.svelte';
  import Hero            from '../lib/Hero.svelte';
  import Problema        from '../lib/Problema.svelte';
  import Objetivos       from '../lib/Objetivos.svelte';
  import Caracteristicas from '../lib/Caracteristicas.svelte';
  import Beneficios      from '../lib/Beneficios.svelte';
  import ComoFunciona    from '../lib/ComoFunciona.svelte';
  import SaldoConsulta   from '../lib/SaldoConsulta.svelte';
  import Desarrollador   from '../lib/Desarrollador.svelte';
  import Footer          from '../lib/Footer.svelte';
  import { walletState } from '../lib/stores/wallet.js';

  let showModal = false;
  const openModal  = () => (showModal = true);
  const closeModal = () => (showModal = false);
</script>

<Navbar onConnect={openModal} />

<main>
  <Hero            onConnect={openModal} />
  <Problema        />
  <Objetivos       />
  <Caracteristicas />
  <Beneficios      />
  <ComoFunciona    onConnect={openModal} />
  <SaldoConsulta   />
  <Desarrollador   />
</main>

<Footer />

{#if showModal}
  <WalletModal onClose={closeModal} />
{/if}

{#if $walletState.pendingDisconnect}
  <DisconnectModal />
{/if}

<style>
  main { width: 100%; }
</style>
