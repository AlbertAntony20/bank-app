
/*
 * Phase 7 — Hash Router
 *
 * Features:
 * - Parameterized routes (/accounts/:id/statement)
 * - Async route guards
 * - Catch-all fallback
 * - Page lifecycle cleanup
 * - Route-change subscribers for shell updates
 */

export class Router {
  #routes = [];
  #outlet = null;
  #shell = null;
  #cleanup = null;
  #listeners = new Set();
  #fallback;
  #boundHashChange;

  constructor({ outlet, shell, fallback = () => null }) {
    this.#outlet = outlet;
    this.#shell = shell;
    this.#fallback = fallback;
    this.#boundHashChange = this.#onHashChange.bind(this);
  }

  routes(defs) {
    this.#routes = defs;
    return this;
  }

  start() {
    window.removeEventListener("hashchange", this.#boundHashChange);
    window.addEventListener("hashchange", this.#boundHashChange);

    if (
      !location.hash ||
      location.hash === "#" ||
      location.hash === "#/"
    ) {
      const to = this.#fallback();
      location.replace("#" + to);
    } else {
      this.#onHashChange();
    }
  }

  navigate(path, { replace = false, query = null } = {}) {
    const qs = query
      ? "?" + new URLSearchParams(query)
      : "";

    const target = "#" + path + qs;

    if (replace) {
      location.replace(target);
    } else {
      location.hash = target;
    }
  }

  onChange(fn) {
    this.#listeners.add(fn);
    return () => this.#listeners.delete(fn);
  }

  #emit(ctx) {
    this.#listeners.forEach((fn) => {
      try {
        fn(ctx);
      } catch (error) {
        console.error(error);
      }
    });
  }

  async #onHashChange() {
    const raw = location.hash.slice(1) || "/";
    const [path, qs = ""] = raw.split("?");
    const query = new URLSearchParams(qs);

    const match = this.#match(path);

    if (!match) {
      return location.replace("#" + this.#fallback());
    }

    const { route, params } = match;
    const ctx = { path, params, query };

    for (const guard of route.guards || []) {
      const result = await guard(ctx);

      if (result !== true) {
        return location.replace("#" + result);
      }
    }

    if (typeof this.#cleanup === "function") {
      try {
        this.#cleanup();
      } catch (error) {
        console.error("cleanup failed", error);
      }
    }

    this.#cleanup = null;

    this.#shell?.refreshAuthState?.();
    this.#shell?.setActiveRoute?.(route.name);

    if (query.get("denied") === "1") {
      this.#shell?.showDenialBanner?.();
    } else {
      this.#shell?.hideBanner?.();
    }

    try {
      this.#cleanup =
        (await route.component({
          outlet: this.#outlet,
          params,
          query,
          router: this,
        })) || null;
    } catch (error) {
      console.error(`render failed for ${path}:`, error);

      this.#outlet.innerHTML = `
        <div class="banner banner--error" role="alert">
          Failed to load view: ${error.message}
        </div>
      `;
    }

    this.#emit({ route, params, query, path });
  }

  #match(path) {
    for (const route of this.#routes) {
      const params = this.#matchPattern(route.path, path);

      if (params !== null) {
        return { route, params };
      }
    }

    return null;
  }

  #matchPattern(pattern, path) {
    const patternParts = pattern.split("/").filter(Boolean);
    const pathParts = path.split("/").filter(Boolean);

    if (patternParts.length !== pathParts.length) {
      return null;
    }

    const params = {};

    for (let i = 0; i < patternParts.length; i++) {
      if (patternParts[i].startsWith(":")) {
        params[patternParts[i].slice(1)] =
          decodeURIComponent(pathParts[i]);
      } else if (patternParts[i] !== pathParts[i]) {
        return null;
      }
    }

    return params;
  }
}
