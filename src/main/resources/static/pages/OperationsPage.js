
/*
 * Phase 7 — Operations Page
 *
 * Supports deposits, withdrawals, and transfers.
 * Uses the Phase 6 mock API and TransferFormCard component.
 */

import api from "../api/bankApi.js";
import forms from "../js/forms.js";

import "../components/TransferFormCard/TransferFormCard.js";

export function OperationsPage({ outlet }) {
  outlet.innerHTML = `
    <h1 class="page-title">Operations</h1>

    <section
      class="grid grid-2"
      style="margin-bottom: 20px;"
    >
      <div class="card">
        <h3>Deposit</h3>

        <form class="form" id="dep-form" novalidate>
          <div
            id="dep-banner"
            class="banner"
            role="status"
            aria-live="polite"
            hidden
          ></div>

          <div class="field">
            <label for="dep-acc">Account</label>
            <select id="dep-acc"></select>
          </div>

          <div class="field">
            <label for="dep-amt">Amount</label>
            <input
              id="dep-amt"
              type="number"
              step="0.01"
              min="0.01"
              placeholder="0.00"
            />
          </div>

          <button class="btn" type="submit">Deposit</button>
        </form>
      </div>

      <div class="card">
        <h3>Withdraw</h3>

        <form class="form" id="wd-form" novalidate>
          <div
            id="wd-banner"
            class="banner"
            role="status"
            aria-live="polite"
            hidden
          ></div>

          <div class="field">
            <label for="wd-acc">Account</label>
            <select id="wd-acc"></select>
          </div>

          <div class="field">
            <label for="wd-amt">Amount</label>
            <input
              id="wd-amt"
              type="number"
              step="0.01"
              min="0.01"
              placeholder="0.00"
            />
          </div>

          <button class="btn" type="submit">Withdraw</button>
        </form>
      </div>
    </section>

    <section class="card">
      <h3>Transfer</h3>
      <transfer-form-card id="transfer"></transfer-form-card>
    </section>
  `;

  const depForm = outlet.querySelector("#dep-form");
  const wdForm = outlet.querySelector("#wd-form");

  const depBanner = outlet.querySelector("#dep-banner");
  const wdBanner = outlet.querySelector("#wd-banner");

  const card = outlet.querySelector("#transfer");

  const fillSelects = (accounts) => {
    const options = accounts
      .map((account) => `
        <option value="${account.accountNumber}">
          ${
            account.accountType === "SAVINGS"
              ? "Savings"
              : "Current"
          }
          · ${account.accountNumber}
          · ${account.balance.toFixed(2)}
        </option>
      `)
      .join("");

    outlet.querySelector("#dep-acc").innerHTML = options;
    outlet.querySelector("#wd-acc").innerHTML = options;

    card.accounts = accounts;
  };

  const onDeposit = async (event) => {
    event.preventDefault();

    const account = outlet.querySelector("#dep-acc").value;
    const amount = parseFloat(
      outlet.querySelector("#dep-amt").value
    );

    forms.showBanner(depBanner, "", "");

    try {
      await api.transactions.deposit(account, amount);

      forms.showBanner(
        depBanner,
        "success",
        `Deposited ${amount.toFixed(2)} into ${account}.`
      );

      outlet.querySelector("#dep-amt").value = "";

      fillSelects(await api.accounts.list());
    } catch (error) {
      forms.showBanner(
        depBanner,
        "error",
        forms.messageFor(error.code, error.message)
      );
    }
  };

  const onWithdraw = async (event) => {
    event.preventDefault();

    const account = outlet.querySelector("#wd-acc").value;
    const amount = parseFloat(
      outlet.querySelector("#wd-amt").value
    );

    forms.showBanner(wdBanner, "", "");

    try {
      await api.transactions.withdraw(account, amount);

      forms.showBanner(
        wdBanner,
        "success",
        `Withdrew ${amount.toFixed(2)} from ${account}.`
      );

      outlet.querySelector("#wd-amt").value = "";

      fillSelects(await api.accounts.list());
    } catch (error) {
      forms.showBanner(
        wdBanner,
        "error",
        forms.messageFor(error.code, error.message)
      );
    }
  };

  const onTransferSuccess = async () => {
    fillSelects(await api.accounts.list());
  };

  depForm.addEventListener("submit", onDeposit);
  wdForm.addEventListener("submit", onWithdraw);

  card.addEventListener("transfer-success", onTransferSuccess);

  let disposed = false;

  api.accounts.list()
    .then((accounts) => {
      if (!disposed) {
        fillSelects(accounts);
      }
    })
    .catch((error) => {
      if (!disposed) {
        forms.showBanner(
          depBanner,
          "error",
          forms.messageFor(error.code, error.message)
        );
      }
    });

  return () => {
    disposed = true;

    depForm.removeEventListener("submit", onDeposit);
    wdForm.removeEventListener("submit", onWithdraw);

    card.removeEventListener(
      "transfer-success",
      onTransferSuccess
    );
  };
}
