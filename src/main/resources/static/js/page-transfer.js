
(function () {
  const form = document.getElementById("transfer-form");
  const fromEl = document.getElementById("from");
  const toEl = document.getElementById("to");
  const amtEl = document.getElementById("amount");
  const banner = document.getElementById("transfer-banner");
  const submit = form.querySelector("button[type=submit]");
  const sumFrom = document.getElementById("sum-from");
  const sumTo = document.getElementById("sum-to");
  const sumAmt = document.getElementById("sum-amount");

  // One idempotency key per page load — replays return the same result.
  const idempotencyKey = forms.newIdempotencyKey();

  function loadAccounts() {
    return api.accounts.list().then(accounts => {
      fromEl.innerHTML = accounts.map(a =>
        `<option value="${a.accountNumber}">${ui.badgeLabel(a.accountType)} · ${a.accountNumber} · ${ui.money(a.balance)}</option>`
      ).join("");

      refresh();
    });
  }

  function refresh() {
    sumFrom.textContent = fromEl.value || "—";
    sumTo.textContent = toEl.value || "—";
    sumAmt.textContent = ui.money(parseFloat(amtEl.value) || 0);
  }

  [fromEl, toEl, amtEl].forEach(el =>
    el.addEventListener("input", refresh)
  );

  loadAccounts().catch(err =>
    forms.showBanner(
      banner,
      "error",
      forms.messageFor(err.code, err.message)
    )
  );

  form.addEventListener("submit", async (e) => {
    e.preventDefault();

    forms.showBanner(banner, "error", "");

    const fields = {
      fromAccount: fromEl,
      toAccount: toEl,
      amount: amtEl
    };

    Object.values(fields).forEach(i =>
      forms.setFieldError(i, null)
    );

    let ok = true;

    const fromErr = forms.validateField(
      "accountNumber",
      fromEl.value
    );

    if (fromErr) {
      forms.setFieldError(fromEl, fromErr);
      ok = false;
    }

    const toErr = forms.validateField(
      "accountNumber",
      toEl.value
    );

    if (toErr) {
      forms.setFieldError(toEl, toErr);
      ok = false;
    }

    const amtErr = forms.validateField(
      "amount",
      amtEl.value
    );

    if (amtErr) {
      forms.setFieldError(amtEl, amtErr);
      ok = false;
    }

    if (!ok) {
      return forms.showBanner(
        banner,
        "error",
        "Fix the highlighted fields."
      );
    }

    form.dataset.state = "loading";
    forms.setLoading(submit, true);

    try {
      await api.transactions.transfer(
        fromEl.value,
        toEl.value,
        parseFloat(amtEl.value),
        idempotencyKey
      );

      form.dataset.state = "success";

      forms.showBanner(
        banner,
        "success",
        `Transfer of ${ui.money(amtEl.value)} sent.`
      );

      amtEl.value = "";
      await loadAccounts();

    } catch (err) {
      form.dataset.state = "error";

      const msg = err.code === "VALIDATION_ERROR"
        ? err.message
        : forms.messageFor(err.code, err.message);

      forms.showBanner(banner, "error", msg);

      if (err.field && fields[err.field]) {
        forms.setFieldError(fields[err.field], msg);
      }

    } finally {
      forms.setLoading(submit, false);
    }
  });
})();
