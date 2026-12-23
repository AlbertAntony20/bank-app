/*
 * <report-toolbar threshold="5000" top-n="3"></report-toolbar>
 *
 * Events: change { threshold, topN } (bubbles + composed)
 * Slots: actions (extra buttons)
 */

const STYLE = `
:host {
  display: block;
}

* {
  box-sizing: border-box;
}

.row {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-3);
  align-items: end;
  margin-bottom: var(--space-4);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

label {
  font-size: var(--text-xs);
  font-weight: 600;
  color: var(--color-muted);
  text-transform: uppercase;
  letter-spacing: .04em;
}

input,
select {
  padding: 8px 10px;
  border: 1px solid var(--color-line);
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-base);
}
`;

class ReportToolbar extends HTMLElement {
  static observedAttributes = [
    "threshold",
    "top-n"
  ];

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  connectedCallback() {
    this.#render();
  }

  #emit() {
    const root = this.shadowRoot;

    this.dispatchEvent(
      new CustomEvent("change", {
        bubbles: true,
        composed: true,
        detail: {
          threshold:
            parseFloat(root.querySelector("#threshold").value) || 0,
          topN:
            parseInt(root.querySelector("#topn").value, 10) || 3
        }
      })
    );
  }

  #render() {
    const th = this.getAttribute("threshold") || "5000";
    const n = this.getAttribute("top-n") || "3";

    this.shadowRoot.innerHTML = `
      <style>${STYLE}</style>

      <div class="row">
        <div class="field">
          <label for="threshold">High-value threshold</label>
          <input
            id="threshold"
            type="number"
            min="0"
            step="100"
            value="${th}">
        </div>

        <div class="field">
          <label for="topn">Top transactions</label>
          <select id="topn">
            ${[3, 5, 10].map(v =>
              `<option value="${v}" ${String(v) === n ? "selected" : ""}>Top ${v}</option>`
            ).join("")}
          </select>
        </div>

        <slot name="actions"></slot>
      </div>
    `;

    this.shadowRoot
      .querySelector("#threshold")
      .addEventListener("change", () => this.#emit());

    this.shadowRoot
      .querySelector("#topn")
      .addEventListener("change", () => this.#emit());
  }
}

customElements.define("report-toolbar", ReportToolbar);