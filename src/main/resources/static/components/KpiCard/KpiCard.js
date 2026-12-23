/* <kpi-card label="Total balance" value="14250" currency loading></kpi-card>
   Props: label, value, delta, loading, currency
   JS:     card.data = { label, value, delta, loading }
   Events: none.
*/

const STYLE = `
:host {
  display: block;
}

.card {
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: var(--radius-lg);
  padding: var(--space-4);
  box-shadow: var(--shadow-md);
}

.label {
  color: var(--color-muted);
  font-size: var(--text-xs);
  text-transform: uppercase;
  letter-spacing: .04em;
}

.value {
  font-size: 24px;
  font-weight: 700;
  margin-top: 4px;
}

.delta {
  font-size: var(--text-xs);
  margin-top: 4px;
}

.delta.up {
  color: var(--color-success);
}

.delta.down {
  color: var(--color-danger);
}

.skeleton {
  height: 24px;
  width: 60%;
  border-radius: var(--radius-sm);
  margin-top: 6px;
  background: var(--skeleton-bg);
  background-size: 400% 100%;
  animation: shimmer 1.2s infinite;
}

@keyframes shimmer {
  0% {
    background-position: 100% 0;
  }

  100% {
    background-position: -100% 0;
  }
}
`;

class KpiCard extends HTMLElement {
  static observedAttributes = [
    "label",
    "value",
    "delta",
    "loading",
    "currency"
  ];

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  set data({ label, value, delta, loading } = {}) {
    if (label !== undefined) {
      this.setAttribute("label", label);
    }

    if (value !== undefined) {
      this.setAttribute("value", value);
    }

    if (delta !== undefined) {
      this.setAttribute("delta", delta);
    }

    if (loading !== undefined) {
      this.toggleAttribute("loading", !!loading);
    }

    this.#render();
  }

  connectedCallback() {
    this.#render();
  }

  attributeChangedCallback() {
    if (this.isConnected) {
      this.#render();
    }
  }

  #fmt(v) {
    if (v === null || v === undefined || v === "") {
      return "—";
    }

    const n = Number(v);

    if (!isFinite(n)) {
      return String(v);
    }

    const cur = this.getAttribute("currency");

    if (!cur) {
      return n.toLocaleString("en-US");
    }

    return cur + n.toLocaleString("en-US", {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2
    });
  }

  #render() {
    const loading = this.hasAttribute("loading");
    const delta = this.getAttribute("delta");

    const deltaHtml = delta
      ? `<div class="delta ${delta.startsWith("-") ? "down" : "up"}">${delta}</div>`
      : "";

    this.shadowRoot.innerHTML = `
      <style>${STYLE}</style>

      <div class="card">
        <div class="label">${this.getAttribute("label") || ""}</div>

        ${
          loading
            ? `<div class="skeleton" aria-busy="true"></div>`
            : `<div class="value">${this.#fmt(this.getAttribute("value"))}</div>${deltaHtml}`
        }
      </div>
    `;
  }
}

customElements.define("kpi-card", KpiCard);