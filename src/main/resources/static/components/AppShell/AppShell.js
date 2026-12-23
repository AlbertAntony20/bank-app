
/*
 * <app-shell brand="OOP Bank" active-route="dashboard"
 * user-role="CUSTOMER">...</app-shell>
 *
 * Props: brand, navItems (JS property), activeRoute, userRole
 * Events:
 *   navigate { route, href } (bubbles + composed, cancelable)
 *   logout (bubbles + composed)
 */

const sheet = new CSSStyleSheet();

sheet.replaceSync(
  await (await fetch(new URL("./AppShell.css", import.meta.url))).text()
);

const DEFAULT_NAV = [
  {
    route: "dashboard",
    label: "Dashboard",
    href: "dashboard.html"
  },
  {
    route: "account",
    label: "Accounts",
    href: "account.html"
  },
  {
    route: "transfer",
    label: "Transfer",
    href: "transfer.html"
  },
  {
    route: "reports",
    label: "Reports",
    href: "reports.html"
  }
];

class AppShell extends HTMLElement {
  static observedAttributes = [
    "brand",
    "active-route",
    "user-role"
  ];

  #items = DEFAULT_NAV;

  constructor() {
    super();

    this.attachShadow({ mode: "open" });
    this.shadowRoot.adoptedStyleSheets = [sheet];
  }

  set navItems(v) {
    this.#items = Array.isArray(v) && v.length
      ? v
      : DEFAULT_NAV;

    this.#render();
  }

  get navItems() {
    return this.#items;
  }

  set activeRoute(v) {
    this.setAttribute("active-route", v);
  }

  get activeRoute() {
    return this.getAttribute("active-route") || "";
  }

  connectedCallback() {
    this.shadowRoot.addEventListener("click", this.#onClick);
    this.#render();
  }

  disconnectedCallback() {
    this.shadowRoot.removeEventListener("click", this.#onClick);
  }

  attributeChangedCallback() {
    if (this.isConnected) {
      this.#render();
    }
  }

  #onClick = (e) => {
    const el = e.target.closest("[data-action], [data-route]");

    if (!el) {
      return;
    }

    if (el.dataset.action === "toggle") {
      this.toggleAttribute("drawer-open");
      this.#render();
      return;
    }

    if (el.dataset.action === "logout") {
      e.preventDefault();
      this.removeAttribute("drawer-open");

      this.dispatchEvent(
        new CustomEvent("logout", {
          bubbles: true,
          composed: true
        })
      );

      return;
    }

    if (el.dataset.route) {
      e.preventDefault();
      this.removeAttribute("drawer-open");

      const href = el.getAttribute("href");

      const ev = new CustomEvent("navigate", {
        bubbles: true,
        composed: true,
        cancelable: true,
        detail: {
          route: el.dataset.route,
          href
        }
      });

      if (this.dispatchEvent(ev)) {
        location.href = href;
      }
    }
  };

  #render() {
    const brand = this.getAttribute("brand") || "OOP Bank";
    const active = this.activeRoute;
    const role = this.getAttribute("user-role") || "CUSTOMER";

    const items = this.#items.filter(
      i => !i.roles || i.roles.includes(role)
    );

    const link = i =>
      `<a class="nav-link" href="${i.href}" data-route="${i.route}"
          ${i.route === active ? 'aria-current="page"' : ""}>${i.label}</a>`;

    const navHtml = items.map(link).join("") +
      `<a class="nav-link logout" href="index.html"
          data-action="logout">Logout</a>`;

    this.shadowRoot.innerHTML = `
      <header class="header">
        <div class="bar">
          <span class="brand">
            <span class="brand-mark">O</span>${brand}
          </span>

          <nav class="nav" aria-label="Primary">
            ${navHtml}
          </nav>

          <button class="toggle" data-action="toggle"
                  aria-expanded="${this.hasAttribute("drawer-open")}"
                  aria-controls="drawer">☰</button>

          <nav class="drawer" id="drawer" aria-label="Mobile">
            ${navHtml}
          </nav>
        </div>
      </header>

      <slot></slot>
    `;
  }
}

customElements.define("app-shell", AppShell);
