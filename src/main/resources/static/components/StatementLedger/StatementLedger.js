
/*
 * <statement-ledger currency="$" highlight-top="3"></statement-ledger>
 *
 * JS props:
 * transactions = [{
 *   id, type, amount, balanceAfter, description, createdAt
 * }]
 *
 * Events:
 * export-csv { count }
 * Events bubble and are composed.
 *
 * Renders chronological rows; top-N transactions by amount
 * receive a subtle highlight.
 */

import ui from "../../js/ui.js";
import "../AccountBadge/AccountBadge.js";

const STYLE = `
:host {
  display: block;
  min-width: 0;
  max-width: 100%;
}

* {
  box-sizing: border-box;
}

.bar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: var(--space-2);
}

.export {
  background: none;
  border: 1px solid var(--color-line);
  border-radius: var(--radius-md);
  padding: 8px 12px;
  cursor: pointer;
  font: inherit;
  font-size: var(--text-sm);
}

.wrap {
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-md);
  overflow: hidden;
  min-width: 0;
  max-width: 100%;
}

table {
  width: 100%;
  border-collapse: collapse;
  font-size: var(--text-base);
}

th,
td {
  text-align: left;
  padding: 10px 12px;
  border-bottom: 1px solid var(--color-line);
}

thead th {
  background: var(--color-bg);
  font-size: var(--text-xs);
  text-transform: uppercase;
  letter-spacing: .04em;
  color: var(--color-muted);
}

.right {
  text-align: right;
}

tr.top {
  background: #fffbeb;
}

.empty {
  padding: var(--space-5);
  text-align: center;
  color: var(--color-muted);
}

@media (max-width: 800px) {
  thead {
    display: none;
  }

  tr {
    display: block;
    border: 1px solid var(--color-line);
    border-radius: var(--radius-lg);
    margin: var(--space-3);
    min-width: 0;
  }

  td {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    gap: var(--space-3);
    border-bottom: 1px dashed var(--color-line);
    min-width: 0;
    overflow-wrap: anywhere;
    text-align: right;
  }

  td::before {
    content: attr(data-label);
    flex: 0 0 auto;
    font-weight: 600;
    color: var(--color-muted);
    font-size: var(--text-xs);
    text-transform: uppercase;
    text-align: left;
  }

  td:last-child {
    border-bottom: 0;
  }

  td.empty {
    display: block;
    text-align: center;
  }
}
`;

class StatementLedger extends HTMLElement {
  static observedAttributes = [
    "highlight-top",
    "currency"
  ];

  #txs = [];
  #topIds = new Set();

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  set transactions(v) {
    this.#txs = Array.isArray(v) ? v : [];
    this.#recomputeTop();
    this.#renderRows();
  }

  get transactions() {
    return this.#txs;
  }

  connectedCallback() {
    this.#render();
    this.#renderRows();
  }

  attributeChangedCallback() {
    if (this.isConnected) {
      this.#recomputeTop();
      this.#renderRows();
    }
  }

  #recomputeTop() {
    const n = parseInt(
      this.getAttribute("highlight-top") || "0",
      10
    );

    this.#topIds = new Set(
      n > 0
        ? [...this.#txs]
            .sort((a, b) => b.amount - a.amount)
            .slice(0, n)
            .map(t => t.id)
        : []
    );
  }

  #export() {
    const cur = this.getAttribute("currency") || "$";

    const esc = s =>
      `"${String(s ?? "").replace(/"/g, '""')}"`;

    const header = [
      "Date",
      "Type",
      "Description",
      `Amount (${cur})`,
      "Balance after"
    ];

    const lines = [header.map(esc).join(",")].concat(
      this.#txs.map(t => [
        ui.formatDate(t.createdAt),
        t.type,
        t.description || "",
        (ui.isDebit(t.type) ? "-" : "") + t.amount.toFixed(2),
        t.balanceAfter.toFixed(2)
      ].map(esc).join(","))
    );

    const blob = new Blob(
      [lines.join("\n")],
      { type: "text/csv;charset=utf-8" }
    );

    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "statement.csv";
    a.click();

    URL.revokeObjectURL(a.href);

    this.dispatchEvent(
      new CustomEvent("export-csv", {
        bubbles: true,
        composed: true,
        detail: { count: this.#txs.length }
      })
    );
  }

  #render() {
    this.shadowRoot.innerHTML = `
      <style>${STYLE}</style>

      <div class="bar">
        <button class="export" data-action="export">
          ⤓ Export CSV
        </button>
      </div>

      <div class="wrap">
        <table>
          <thead>
            <tr>
              <th>Date</th>
              <th>Type</th>
              <th>Description</th>
              <th class="right">Amount</th>
              <th class="right">Balance after</th>
            </tr>
          </thead>

          <tbody></tbody>
        </table>
      </div>
    `;

    this.shadowRoot
      .querySelector("[data-action=export]")
      .addEventListener("click", () => this.#export());
  }

  #renderRows() {
    const body = this.shadowRoot.querySelector("tbody");

    if (!body) {
      return;
    }

    body.innerHTML = this.#txs.length
      ? this.#txs.map(t => `
          <tr class="${this.#topIds.has(t.id) ? "top" : ""}">
            <td data-label="Date">
              ${ui.formatDate(t.createdAt)}
            </td>

            <td data-label="Type">
              <account-badge tx-type="${t.type}"></account-badge>
            </td>

            <td data-label="Description">
              ${t.description || ""}
            </td>

            <td data-label="Amount" class="right">
              ${ui.isDebit(t.type) ? "−" : "+"}${ui.money(t.amount)}
            </td>

            <td data-label="Balance after" class="right">
              ${ui.money(t.balanceAfter)}
            </td>
          </tr>
        `).join("")
      : `
          <tr>
            <td colspan="5" class="empty" data-label="">
              No transactions.
            </td>
          </tr>
        `;
  }
}

customElements.define("statement-ledger", StatementLedger);
