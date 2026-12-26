
import { Router } from "./router/Router.js";
import { routes } from "./router/routes.js";
import { AppShell } from "./shells/AppShell.js";
import { sessionStore } from "./auth/sessionStore.js";

const app = document.getElementById("app");

const shell = new AppShell(app, {
  onLogout: () => {
    sessionStore.clear();
    router.navigate("/login", { replace: true });
  },
});

const router = new Router({
  outlet: shell.outlet,
  shell,
  fallback: () =>
    sessionStore.isAuthenticated()
      ? "/accounts"
      : "/login",
});

router.routes(routes).start();

// Route transition logging for development.
router.onChange(({ path }) => {
  console.log(`[router] → ${path}`);
});
