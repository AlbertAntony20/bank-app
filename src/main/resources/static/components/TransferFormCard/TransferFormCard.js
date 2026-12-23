/*
 * <transfer-form-card></transfer-form-card>
 *
 * JS props:
 * accounts = [{ accountNumber, accountType, balance, overdraftLimit }]
 * onSubmitTransfer = async ({ fromAccount, toAccount, amount }) => result
 * (optional override)
 *
 * Events:
 * transfer-success { result }
 * transfer-error { code, message }
 *
 * Events bubble and are composed.
 * Accessibility: aria-live banner, aria-invalid fields,
 * disabled button during submission, Idempotency-Key per submit cycle.
 */

import api from "../../api/bankApi.js";
import forms from "../../js/forms.js";
import ui from "../../js/ui.js";

const STYLE = `
:host {
  display: block;
}

* {
  box-sizing: border-box;
}

.form {
  display: flex;
  flex-direction: column;
  gap: var(--space-4);
}

.field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

label {
  font-size: var(--text-sm);
  font-weight: 600;
}

select,
input {
  padding: 10px 12px;
  border: 1px solid var(--color-line);
  border-radius: var(--radius-md);
  font: inherit;
  font-size: var(--text-base);
  background: var(--color-surface);
}

[aria-invalid="true"] {
  border-color: var(--color-danger);
}

.hint {
  font-size: var(--text-xs);
  color: var(--color-muted);
}

.err {
  color: var(--color-danger);
  font-size: var(--text-xs);
}

.banner {
  padding: var(--space-3) var(--space-4);
  border-radius: var(--radius-md);
  font-size: var(--text-base);
  font-weight: 500;
}

.banner.success {
  background: var(--color-success-bg);
  color: var(--color-success);
}

.banner.error {
  background: var(--color-danger-bg);
  color: var(--color-danger);
}

.btn {
  padding: 10px 16px;
  border: 0;
  border-radius: var(--radius-md);
  background: var(--color-primary);
  color: #fff;
  font-weight: 600;
  cursor: pointer;
  font-size: var(--text-base);
}

.btn:disabled {
  opacity: .65;
  cursor: progress;
}
`;

class TransferFormCard extends HTMLElement {
  #accounts = [];
  #idemKey = forms.newIdempotencyKey();

  onSubmitTransfer = null;

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  set accounts(v) {
    this.#accounts = Array.isArray(v) ? v : [];
    this.#renderOptions();
  }

  connectedCallback() {
    this.shadowRoot.innerHTML = `
      <style>${STYLE}</style>

      <form class="form" novalidate>
        <div
          class="banner"
          role="status"
          aria-live="polite"
          hidden>
        </div>

        <div class="field">
          <label for="from">From account</label>
          <select id="from" name="fromAccount"></select>
        </div>

        <div class="field">
          <label for="to">To account number</label>
          <input
            id="to"
            name="toAccount"
            type="text"
            placeholder="ACC1002"
            autocomplete="off">
        </div>

        <div class="field">
          <label for="amount">Amount</label>
          <input
            id="amount"
            name="amount"
            type="number"
            step="0.01"
            min="0.01"
            placeholder="0.00">

          <span class="hint">
            Minimum balance rules apply for savings accounts.
          </span>
        </div>

        <button class="btn" type="submit">
          Send transfer
        </button>
      </form>
    `;

    this.#renderOptions();

    this.shadowRoot.querySelector("form")
      .addEventListener("submit", (e) => this.#submit(e));
  }

  #renderOptions() {
    const sel = this.shadowRoot.querySelector("#from");

    if (!sel) {
      return;
    }

    sel.innerHTML = this.#accounts.map(a => `
      <option value="${a.accountNumber}">
        ${a.accountType === "SAVINGS" ? "Savings" : "Current"}
        · ${a.accountNumber} · ${ui.money(a.balance)}
      </option>
    `).join("");
  }

  #fieldError(input, msg) {
    const wrap = input.closest(".field");
    let el = wrap.querySelector(".err");

    if (!el) {
      el = document.createElement("div");
      el.className = "err";
      wrap.appendChild(el);
    }

    if (msg) {
      el.textContent = msg;
      input.setAttribute("aria-invalid", "true");
    } else {
      el.textContent = "";
      input.removeAttribute("aria-invalid");
    }
  }

  #banner(kind, text) {
    const b = this.shadowRoot.querySelector(".banner");

    b.className = "banner " + kind;
    b.textContent = text || "";
    b.hidden = !text;
  }

  async #submit(e) {
    e.preventDefault();

    const root = this.shadowRoot;

    const from = root.querySelector("#from");
    const to = root.querySelector("#to");
    const amt = root.querySelector("#amount");
    const btn = root.querySelector("button[type=submit]");

    [from, to, amt].forEach(i => this.#fieldError(i, null));
    this.#banner("", "");

    let ok = true;

    const errTo = forms.validateField(
      "accountNumber",
      to.value.trim()
    );

    if (errTo) {
      this.#fieldError(to, errTo);
      ok = false;
    }

    const errAmt = forms.validateField("amount", amt.value);

    if (errAmt) {
      this.#fieldError(amt, errAmt);
      ok = false;
    }

    if (from.value === to.value.trim()) {
      this.#fieldError(to, "Cannot transfer to the same account.");
      ok = false;
    }

    if (!ok) {
      this.#banner("error", "Fix the highlighted fields.");
      return;
    }

    const payload = {
      fromAccount: from.value,
      toAccount: to.value.trim(),
      amount: parseFloat(amt.value)
    };

    btn.disabled = true;
    btn.textContent = "Working…";

    try {
      const result = this.onSubmitTransfer
        ? await this.onSubmitTransfer(payload)
        : await api.transactions.transfer(
            payload.fromAccount,
            payload.toAccount,
            payload.amount,
            this.#idemKey
          );

      this.#banner(
        "success",
        `Transfer of ${ui.money(payload.amount)} sent.`
      );

      amt.value = "";

      // Generate a fresh key for the next transfer.
      this.#idemKey = forms.newIdempotencyKey();

      this.dispatchEvent(
        new CustomEvent("transfer-success", {
          bubbles: true,
          composed: true,
          detail: { result }
        })
      );

    } catch (err) {
      const msg = forms.messageFor(err.code, err.message);

      this.#banner("error", msg);

      if (err.field === "amount") {
        this.#fieldError(amt, msg);
      }

      if (err.field === "toAccount") {
        this.#fieldError(to, msg);
      }

      if (err.field === "fromAccount") {
        this.#fieldError(from, msg);
      }

      this.dispatchEvent(
        new CustomEvent("transfer-error", {
          bubbles: true,
          composed: true,
          detail: {
            code: err.code,
            message: msg
          }
        })
      );

    } finally {
      btn.disabled = false;
      btn.textContent = "Send transfer";
    }
  }
}

customElements.define("transfer-form-card", TransferFormCard);