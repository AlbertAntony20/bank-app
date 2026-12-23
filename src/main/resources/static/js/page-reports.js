
import api from "../api/bankApi.js";
import ui from "./ui.js";
import { bootShell } from "./shell-boot.js";
import "../components/AppShell/AppShell.js";
import "../components/ReportToolbar/ReportToolbar.js";
import "../components/AccountsTable/AccountsTable.js";
import "../components/StatementLedger/StatementLedger.js";

bootShell();

const toolbar = document.getElementById("toolbar");
const highTbl = document.getElementById("high-value");
const topLedg = document.getElementById("top-tx");

highTbl.addEventListener("select-statement", (e) =>
  location.href = `account.html?account=${e.detail.accountNumber}`);

function renderBars(el, data) {
  const max = Math.max(...Object.values(data), 1);

  el.innerHTML = Object.entries(data).map(([type, v]) => `
    <div class="bar-row">
      <div>${type === "SAVINGS" ? "Savings" : "Current"}</div>
      <div class="bar-track">
        <div class="bar-fill ${type === "CURRENT" ? "alt" : ""}"
             style="width:${Math.round(v / max * 100)}%"></div>
      </div>
      <div class="right">${ui.money(v)}</div>
    </div>`).join("");
}

async function loadReports({ threshold = 5000, topN = 3 } = {}) {
  highTbl.setAttribute("loading", "");

  try {
    const [totals, deposits, high, top] = await Promise.all([
      api.reports.totalsByType(),
      api.reports.depositsByType(),
      api.reports.highValue(threshold),
      api.reports.topTransactions(topN),
    ]);

    renderBars(document.getElementById("bars-totals"), totals);
    renderBars(document.getElementById("bars-deposits"), deposits);

    highTbl.removeAttribute("loading");
    highTbl.accounts = high;
    topLedg.transactions = top;

  } catch (err) {
    highTbl.removeAttribute("loading");
    highTbl.setAttribute("error", err.message || "Failed to load reports.");
  }
}

toolbar.addEventListener("change", (e) => loadReports(e.detail));

loadReports();
