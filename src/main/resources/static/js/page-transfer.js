
import api from "../api/bankApi.js";
import { bootShell } from "./shell-boot.js";
import "../components/AppShell/AppShell.js";
import "../components/TransferFormCard/TransferFormCard.js";

bootShell();

const card = document.getElementById("transfer");
const out = document.getElementById("last-transfer");

card.addEventListener("transfer-success", async (e) => {
  out.textContent =
    `✔ ${e.detail.result.txOut.description} — ${e.detail.result.txOut.amount}`;

  card.accounts = await api.accounts.list();
});

card.addEventListener("transfer-error", (e) => {
  out.textContent = `✖ ${e.detail.code}: ${e.detail.message}`;
});

api.accounts.list().then(accounts => {
  card.accounts = accounts;
});
