(function () {
  const kpiTotal = document.getElementById("kpi-total");
  const kpiAccounts = document.getElementById("kpi-accounts");
  const grid = document.getElementById("accounts-grid");
  const recentBody = document.getElementById("recent-body");

  api.accounts.list().then(async (accounts) => {
    kpiTotal.textContent = ui.money(
      accounts.reduce((s, a) => s + a.balance, 0)
    );

    kpiAccounts.textContent = accounts.length;

    grid.innerHTML = accounts.map(a => `
      <div class="card">
        <div class="label">${ui.badgeLabel(a.accountType)} · ${a.accountNumber}</div>
        <div class="value">${ui.money(a.balance)}</div>
        <div class="muted" style="font-size:13px; margin-top:8px;">
          ${a.accountType === "SAVINGS"
            ? "Interest 4% p.a."
            : "Overdraft limit " + ui.money(a.overdraftLimit || 0)}
        </div>
        <a class="btn secondary"
           href="account.html?account=${a.accountNumber}"
           style="margin-top:12px;">View</a>
      </div>`).join("");

    const txs = (
      await Promise.all(
        accounts.map(a =>
          api.accounts.transactions(a.accountNumber)
        )
      )
    ).flat();

    const recent = txs
      .sort((x, y) =>
        new Date(y.createdAt) - new Date(x.createdAt)
      )
      .slice(0, 5);

    recentBody.innerHTML = recent.map(t => `
      <tr>
        <td data-label="Date">${ui.formatDate(t.createdAt)}</td>
        <td data-label="Account">${t.accountNumber}</td>
        <td data-label="Type">
          <span class="badge ${ui.badgeClass(t.type)}">${ui.badgeLabel(t.type)}</span>
        </td>
        <td data-label="Amount" class="right">${ui.isDebit(t.type) ? "−" : "+"}${ui.money(t.amount)}</td>
        <td data-label="Balance after" class="right">${ui.money(t.balanceAfter)}</td>
      </tr>`).join("");
  }).catch(err => {
    recentBody.innerHTML =
      `<tr><td colspan="5" class="muted">Failed to load: ${forms.messageFor(err.code, err.message)}</td></tr>`;
  });
})();