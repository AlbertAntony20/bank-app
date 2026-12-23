
import api from "../api/bankApi.js";
import { bootShell } from "./shell-boot.js";
import "../components/AppShell/AppShell.js";
import "../components/KpiCard/KpiCard.js";
import "../components/StatementLedger/StatementLedger.js";

bootShell();

const num = new URLSearchParams(location.search).get("account") || "ACC1001";
const ledger = document.getElementById("ledger");
const minCard = document.getElementById("acc-min");

async function load() {
  try {
    const [acc, txs] = await Promise.all([
      api.accounts.get(num),
      api.accounts.transactions(num),
    ]);

    document.getElementById("account-title").textContent =
      `${acc.accountType === "SAVINGS" ? "Savings" : "Current"} · ${acc.accountNumber}`;

    document.getElementById("acc-balance").data = {
      value: acc.balance,
      loading: false
    };

    document.getElementById("acc-owner").data = {
      value: acc.customerName,
      loading: false
    };

    if (acc.accountType === "SAVINGS") {
      minCard.setAttribute("label", "Minimum balance");
      minCard.data = {
        value: 1000,
        loading: false
      };
    } else {
      minCard.setAttribute("label", "Overdraft limit");
      minCard.data = {
        value: acc.overdraftLimit || 0,
        loading: false
      };
    }

    ledger.transactions = txs;

  } catch (err) {
    document.getElementById("account-title").textContent = "Account not found";

    document.getElementById("acc-balance").data = { loading: false };
    document.getElementById("acc-owner").data = { loading: false };

    minCard.data = { loading: false };
    ledger.transactions = [];
  }
}

load();
