
import api from "../api/bankApi.js";
import { bootShell } from "./shell-boot.js";
import "../components/AppShell/AppShell.js";
import "../components/KpiCard/KpiCard.js";
import "../components/AccountsTable/AccountsTable.js";
import "../components/ModalDrawer/ModalDrawer.js";

bootShell();

const customer = JSON.parse(localStorage.getItem("BANK_CUSTOMER") || "null");

document.getElementById("greeting").textContent =
  customer ? `Welcome back, ${customer.name.split(" ")[0]}` : "Welcome";

const table = document.getElementById("accounts");
const drawer = document.getElementById("create-drawer");

table.addEventListener("select-statement", (e) => {
  location.href = `account.html?account=${e.detail.accountNumber}`;
});

table.addEventListener("open-create", () => {
  drawer.open = true;
});

async function load() {
  table.setAttribute("loading", "");

  try {
    const accounts = await api.accounts.list();

    const total = accounts.reduce((s, a) => s + a.balance, 0);

    const savings = accounts
      .filter(a => a.accountType === "SAVINGS")
      .reduce((s, a) => s + a.balance, 0);

    document.getElementById("kpi-total").data = {
      value: total,
      loading: false
    };

    document.getElementById("kpi-accounts").data = {
      value: accounts.length,
      loading: false
    };

    document.getElementById("kpi-savings").data = {
      value: savings,
      loading: false
    };

    document.getElementById("kpi-current").data = {
      value: total - savings,
      loading: false
    };

    table.removeAttribute("loading");
    table.accounts = accounts;

  } catch (err) {
    ["kpi-total", "kpi-accounts", "kpi-savings", "kpi-current"]
      .forEach(id => {
        document.getElementById(id).data = { loading: false };
      });

    table.removeAttribute("loading");
    table.setAttribute("error", err.message || "Failed to load accounts.");
  }
}

load();
