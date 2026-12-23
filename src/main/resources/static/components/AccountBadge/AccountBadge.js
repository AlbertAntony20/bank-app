/* <account-badge account-type="SAVINGS"> | <account-badge tx-type="WITHDRAW">
   Props: account-type | tx-type | status (success|danger|warn|info) | label
   Events: none. Pure presentational.
*/

const KINDS = {
  SAVINGS: { tone: "success", label: "Savings" },
  CURRENT: { tone: "info", label: "Current" },
  DEPOSIT: { tone: "success", label: "Deposit" },
  WITHDRAW: { tone: "danger", label: "Withdraw" },
  TRANSFER_IN: { tone: "info", label: "Transfer in" },
  TRANSFER_OUT: { tone: "warn", label: "Transfer out" },
  INTEREST: { tone: "warn", label: "Interest" }
};

const STYLE = `
:host {
  display: inline-block;
}

.pill {
  display: inline-block;
  padding: 2px 8px;
  border-radius: var(--radius-full);
  font-size: var(--text-xs);
  font-weight: 600;
}

.success {
  background: var(--badge-success-bg);
  color: var(--badge-success-ink);
}

.danger {
  background: var(--badge-danger-bg);
  color: var(--badge-danger-ink);
}

.warn {
  background: var(--badge-warning-bg);
  color: var(--badge-warning-ink);
}

.info {
  background: var(--badge-info-bg);
  color: var(--badge-info-ink);
}
`;

class AccountBadge extends HTMLElement {
  static observedAttributes = [
    "account-type",
    "tx-type",
    "status",
    "label"
  ];

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  connectedCallback() {
    this.#render();
  }

  attributeChangedCallback() {
    if (this.isConnected) {
      this.#render();
    }
  }

  #render() {
    const key = (
      this.getAttribute("account-type") ||
      this.getAttribute("tx-type") ||
      ""
    ).toUpperCase();

    const kind = KINDS[key];

    const tone = this.getAttribute("status") ||
      (kind ? kind.tone : "info");

    const label = this.getAttribute("label") ||
      (kind ? kind.label : key || "—");

    this.shadowRoot.innerHTML = `
      <style>${STYLE}</style>
      <span class="pill ${tone}">${label}</span>
    `;
  }
}

customElements.define("account-badge", AccountBadge);