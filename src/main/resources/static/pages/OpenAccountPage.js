
/*
 * Phase 7 — Open Account Page
 *
 * Creates an account through the Phase 6 mock API.
 */

import api from "../api/bankApi.js";
import forms from "../js/forms.js";

export function OpenAccountPage({ outlet, router }) {
  outlet.innerHTML = `
    <a
      href="#/accounts"
      class="muted"
      style="font-size: 13px;"
    >
      ← Back to accounts
    </a>

    <h1 class="page-title" style="margin-top: 8px;">
      Open new account
    </h1>

    <div class="card" style="max-width: 640px;">
      <form class="form" id="open-form" novalidate>
        <div
          id="open-banner"
          class="banner"
          role="status"
          aria-live="polite"
          hidden
        ></div>

        <div class="grid grid-2">
          <div class="field">
            <label for="cid">Customer ID</label>
            <input
              id="cid"
              type="text"
              placeholder="C002"
              value="C002"
            />
          </div>

          <div class="field">
            <label for="cname">Customer name</label>
            <input
              id="cname"
              type="text"
              placeholder="Bob Smith"
              value="Bob Smith"
            />
          </div>
        </div>

        <div class="field">
          <label for="cemail">Email</label>
          <input
            id="cemail"
            type="email"
            placeholder="bob@mail.com"
            value="bob@mail.com"
          />
        </div>

        <div class="grid grid-2">
          <div class="field">
            <label for="type">Account type</label>
            <select id="type">
              <option value="SAVINGS">
                Savings (min $1,000)
              </option>
              <option value="CURRENT">
                Current (overdraft allowed)
              </option>
            </select>
          </div>

          <div class="field">
            <label for="initial">Initial deposit</label>
            <input
              id="initial"
              type="number"
              step="0.01"
              min="0"
              value="1000"
            />
          </div>
        </div>

        <div class="field" id="od-field" hidden>
          <label for="od">Overdraft limit</label>
          <input
            id="od"
            type="number"
            step="0.01"
            min="0"
            value="0"
          />
        </div>

        <button class="btn" type="submit">
          Open account
        </button>
      </form>
    </div>
  `;

  const form = outlet.querySelector("#open-form");
  const banner = outlet.querySelector("#open-banner");
  const type = outlet.querySelector("#type");
  const od = outlet.querySelector("#od");
  const odField = outlet.querySelector("#od-field");
  const initialInput = outlet.querySelector("#initial");
  const submit = form.querySelector("button[type=submit]");

  let navigationTimer = null;

  const onTypeChange = () => {
    odField.hidden = type.value !== "CURRENT";
  };

  type.addEventListener("change", onTypeChange);

  const onSubmit = async (event) => {
    event.preventDefault();

    forms.showBanner(banner, "error", "");

    const initial = parseFloat(initialInput.value);
    const typeValue = type.value;

    if (!Number.isFinite(initial) || initial <= 0) {
      return forms.showBanner(
        banner,
        "error",
        "Initial deposit must be positive."
      );
    }

    if (typeValue === "SAVINGS" && initial < 1000) {
      return forms.showBanner(
        banner,
        "error",
        "Savings requires at least $1,000."
      );
    }

    submit.disabled = true;
    submit.textContent = "Working…";

    try {
      const account = await api.accounts.create({
        customer: {
          id: outlet.querySelector("#cid").value.trim(),
          name: outlet.querySelector("#cname").value.trim(),
          email: outlet.querySelector("#cemail").value.trim(),
        },
        accountType: typeValue,
        initialDeposit: initial,
        overdraftLimit: parseFloat(od.value) || 0,
      });

      forms.showBanner(
        banner,
        "success",
        `Account ${account.accountNumber} created with balance ${account.balance}.`
      );

      navigationTimer = setTimeout(() => {
        router.navigate("/accounts");
      }, 600);
    } catch (error) {
      forms.showBanner(
        banner,
        "error",
        forms.messageFor(error.code, error.message)
      );
    } finally {
      submit.disabled = false;
      submit.textContent = "Open account";
    }
  };

  form.addEventListener("submit", onSubmit);

  return () => {
    form.removeEventListener("submit", onSubmit);
    type.removeEventListener("change", onTypeChange);

    if (navigationTimer !== null) {
      clearTimeout(navigationTimer);
    }
  };
}
