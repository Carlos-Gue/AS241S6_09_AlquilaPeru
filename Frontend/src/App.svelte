<script>
  import Router from 'svelte-spa-router';
  import { toast }   from './lib/stores/toast.js';
  import Landing     from './pages/Landing.svelte';
  import Dashboard   from './pages/Dashboard.svelte';
  import Toaster     from './lib/Toaster.svelte';

  const routes = {
    '/':          Landing,
    '/dashboard': Dashboard,
    '*':          Landing,
  };

  // Limpiar toasts al cambiar de ruta usando el evento routeLoaded del router
  function handleRouteLoaded() {
    toast.clear();
  }
</script>

<Toaster />
<Router {routes} on:routeLoaded={handleRouteLoaded} />
