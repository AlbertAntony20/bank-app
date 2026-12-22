(function () {
  const barsT = document.getElementById("bars-totals");
  const barsD = document.getElementById("bars-deposits");
  const highB = document.getElementById("high-body");
  const topB = document.getElementById("top-body");

  function renderBars(container, data) {
    const max = Math.max(...Object.values(data), 1);

    container.innerHTML = Object.entries(data).map(([type, v]) => {
      const pct = Math.round((v / max) * 100);

      return `
        <div class="bar-row">
          <div>${ui.badgeLabel(type)}</div>
          <div class="bar-track">
            <div class="bar-fill ${type === "CURRENT" ? "alt" : ""}"
                 style="width:${pct}%"></div>
          </div>
          <div class="right">${ui.money(v)}</div>
        </div>`;
    }).join("");
  }

  Promise.all([
    api.reports.totalsByType(),
    api.reports.depositsByType(),
    api.reports.highValue(5000),
    api.reports.topTransactions(3)
  ]).then(([totals, deposits, high, top]) => {
    renderBars(barsT, totals);
    renderBars(barsD, deposits);

    highB.innerHTML = high.map(a => `
      <tr>
        <td data-label="Account">${a.accountNumber}</td>
        <td data-label="Type">
          <span class="badge ${a.accountType === "SAVINGS" ? "success" : "info"}">
            ${ui.badgeLabel(a.accountType)}
          </span>
        </td>
        <td data-label="Owner">${a.customerName}</td>
        <td data-label="Balance" class="right">${ui.money(a.balance)}</td>
      </tr>`).join("");

    topB.innerHTML = top.map(t => `
      <tr>
        <td data-label="Account">${t.accountNumber}</td>
        <td data-label="Type">
          <span class="badge ${ui.badgeClass(t.type)}">
            ${ui.badgeLabel(t.type)}
          </span>
        </td>
        <td data-label="Amount" class="right">${ui.money(t.amount)}</td>
        <td data-label="Date">${ui.formatDate(t.createdAt)}</td>
      </tr>`).join("");

  }).catch(err => {
    highB.innerHTML =
      `<tr><td colspan="4" class="muted">Failed: ${forms.messageFor(err.code, err.message)}</td></tr>`;
  });
})();