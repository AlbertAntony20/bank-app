
/*
 * Phase 7 — Shared Application Shell
 *
 * Provides:
 * - Shared application header and navigation
 * - Role-based navigation visibility
 * - Role badge
 * - Logout handling
 * - Active route indication
 * - Access-denied banner
 */

import { sessionStore } from "../auth/sessionStore.js";

export class AppShell {
  #root;
  #onLogout;
  #outlet;
  #banner;

  constructor(root, { onLogout }) {
    this.#root = root;
    this.#onLogout = onLogout;

    this.#render();

    window.addEventListener("session-changed", () =>
      this.refreshAuthState()
    );
  }

  get outlet() {
    return this.#outlet;
  }

  #render() {
    this.#root.innerHTML = `
      <header class="app-header">
        <div class="container">
          <div class="brand">
            <span class="brand-mark">O</span>
            OOP Bank
          </div>

          <nav
            class="nav-desktop"
            id="nav-desktop"
            aria-label="Primary"
          ></nav>

          <details class="mobile-menu">
            <summary aria-label="Menu">☰</summary>
            <nav id="nav-mobile" aria-label="Mobile"></nav>
          </details>
        </div>
      </header>

      <div id="denial-banner" class="container"></div>

      <main class="container" id="outlet"></main>
    `;

    this.#outlet = this.#root.querySelector("#outlet");
    this.#banner = this.#root.querySelector("#denial-banner");

    this.refreshAuthState();
  }

  #navHtml() {
    const customer = sessionStore.getCustomer();

    if (!customer) {
      return "";
    }

    const allowed = ["ADMIN", "TELLER"].includes(customer.role);

    return `
      <a
        class="nav-link"
        href="#/accounts"
        data-route="accounts"
      >Accounts</a>

      ${
        allowed
          ? `
            <a
              class="nav-link"
              href="#/operations"
              data-route="operations"
            >Operations</a>

            <a
              class="nav-link"
              href="#/reports"
              data-route="reports"
            >Reports</a>
          `
          : ""
      }

      <span class="badge info" title="${customer.email}">
        ${customer.role}
      </span>

      <a
        class="nav-link logout"
        href="#"
        data-action="logout"
      >Logout</a>
    `;
  }

  refreshAuthState() {
    const html = this.#navHtml();

    for (const id of ["#nav-desktop", "#nav-mobile"]) {
      const element = this.#root.querySelector(id);

      if (!element) {
        continue;
      }

      element.innerHTML = html;

      element
        .querySelectorAll("[data-action=logout]")
        .forEach((link) => {
          link.addEventListener("click", (event) => {
            event.preventDefault();
            this.#onLogout();
          });
        });
    }
  }

  setActiveRoute(name) {
    this.#root.querySelectorAll("[data-route]").forEach((link) => {
      if (link.dataset.route === name) {
        link.setAttribute("aria-current", "page");
      } else {
        link.removeAttribute("aria-current");
      }
    });
  }

  showDenialBanner() {
    this.#banner.innerHTML = `
      <div
        class="banner banner--error"
        role="alert"
        style="margin-top: 16px;"
      >
        You don't have permission to access that page.
      </div>
    `;
  }

  hideBanner() {
    this.#banner.innerHTML = "";
  }
}
