(function () {
  const num = ui.query("account") || "ACC1001";

  const title = document.getElementById("account-title");
  const balEl = document.getElementById("account-balance");
  const own = document.getElementById("account-owner");
  const mail = document.getElementById("account-email");
  const min = document.getElementById("account-min");
  const body = document.getElementById("tx-body");

  Promise.all([
    api.accounts.get(num),
    api.accounts.transactions(num)
  ]).then(([acc, txs]) => {
    title.textContent =
      `${ui.badgeLabel(acc.accountType)} · ${acc.accountNumber}`;

    balEl.textContent = ui.money(acc.balance);
    own.textContent = acc.customerName;
    mail.textContent =
      `${acc.customerId} · ${acc.customerEmail}`;

    min.textContent = acc.accountType === "SAVINGS"
      ? ui.money(1000)
      : "Overdraft " + ui.money(acc.overdraftLimit || 0);

    render(txs);

    document.querySelectorAll("[data-filter]").forEach(btn => {
      btn.addEventListener("click", () => {
        const f = btn.dataset.filter;
        render(
          f === "ALL"
            ? txs
            : txs.filter(t => t.type === f)
        );
      });
    });
  }).catch(err => {
    body.innerHTML =
      `<tr><td colspan="5" class="muted">Failed: ${forms.messageFor(err.code, err.message)}</td></tr>`;
  });

  function render(txs) {
    body.innerHTML = txs.map(t => `
      <tr>
        <td data-label="Date">${ui.formatDate(t.createdAt)}</td>
        <td data-label="Type">
          <span class="badge ${ui.badgeClass(t.type)}">${ui.badgeLabel(t.type)}</span>
        </td>
        <td data-label="Description">${t.description || ""}</td>
        <td data-label="Amount" class="right">${ui.isDebit(t.type) ? "−" : "+"}${ui.money(t.amount)}</td>
        <td data-label="Balance after" class="right">${ui.money(t.balanceAfter)}</td>
      </tr>`).join("")
      || `<tr><td colspan="5" class="muted">No transactions.</td></tr>`;
  }
})();