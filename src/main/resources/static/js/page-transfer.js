
(function () {
  const form = document.getElementById("transfer-form");
  const typeEl = document.getElementById("transaction-type");
  const fromEl = document.getElementById("from");
  const toEl = document.getElementById("to");
  const amtEl = document.getElementById("amount");
  const banner = document.getElementById("transfer-banner");
  const submit = document.getElementById("submit-button");

  const title = document.getElementById("transaction-title");
  const fromLabel = document.getElementById("from-label");
  const toField = document.getElementById("to-field");
  const noteField = document.getElementById("note-field");

  const sumFromLabel = document.getElementById("sum-from-label");
  const sumFrom = document.getElementById("sum-from");
  const sumToField = document.getElementById("sum-to-field");
  const sumTo = document.getElementById("sum-to");
  const sumAmt = document.getElementById("sum-amount");
  const description = document.getElementById("transaction-description");

  const params = new URLSearchParams(window.location.search);
  const requestedType = params.get("type");

  const validTypes = ["transfer", "deposit", "withdraw"];

  if (validTypes.includes(requestedType)) {
    typeEl.value = requestedType;
  }

  const idempotencyKeys = {
    transfer: forms.newIdempotencyKey(),
    deposit: forms.newIdempotencyKey(),
    withdraw: forms.newIdempotencyKey()
  };

  function currentType() {
    return typeEl.value;
  }

  function updateMode() {
    const type = currentType();

    const settings = {
      transfer: {
        title: "New transfer",
        fromLabel: "From account",
        submit: "Send transfer",
        showDestination: true,
        showNote: true,
        summaryFrom: "From",
        description:
          "A transfer is atomic: if the source account cannot cover the amount, no money moves."
      },
      deposit: {
        title: "Make a deposit",
        fromLabel: "Deposit into account",
        submit: "Deposit money",
        showDestination: false,
        showNote: false,
        summaryFrom: "Deposit account",
        description:
          "The deposit amount will be added to the selected account balance."
      },
      withdraw: {
        title: "Withdraw money",
        fromLabel: "Withdraw from account",
        submit: "Withdraw money",
        showDestination: false,
        showNote: false,
        summaryFrom: "Withdrawal account",
        description:
          "Withdrawal is subject to the account balance and applicable banking rules."
      }
    };

    const config = settings[type];

    title.textContent = config.title;
    fromLabel.textContent = config.fromLabel;
    submit.textContent = config.submit;

    toField.style.display = config.showDestination ? "" : "none";
    noteField.style.display = config.showNote ? "" : "none";
    sumToField.style.display = config.showDestination ? "" : "none";

    sumFromLabel.textContent = config.summaryFrom;
    description.textContent = config.description;

    refresh();
  }

  function loadAccounts() {
    return api.accounts.list().then(accounts => {
      fromEl.innerHTML = accounts.map(account =>
        `<option value="${account.accountNumber}">
          ${ui.badgeLabel(account.accountType)} ·
          ${account.accountNumber} · ${ui.money(account.balance)}
        </option>`
      ).join("");

      refresh();
    });
  }

  function refresh() {
    sumFrom.textContent = fromEl.value || "—";
    sumTo.textContent = toEl.value || "—";
    sumAmt.textContent = ui.money(parseFloat(amtEl.value) || 0);
  }

  typeEl.addEventListener("change", () => {
    forms.showBanner(banner, "error", "");
    updateMode();
  });

  [fromEl, toEl, amtEl].forEach(el => {
    el.addEventListener("input", refresh);
    el.addEventListener("change", refresh);
  });

  updateMode();

  loadAccounts().catch(err => {
    forms.showBanner(
      banner,
      "error",
      forms.messageFor(err.code, err.message)
    );
  });

  form.addEventListener("submit", async event => {
    event.preventDefault();

    const type = currentType();

    forms.showBanner(banner, "error", "");

    const fields = {
      fromAccount: fromEl,
      toAccount: toEl,
      amount: amtEl
    };

    Object.values(fields).forEach(field => {
      forms.setFieldError(field, null);
    });

    let valid = true;

    const fromError = forms.validateField(
      "accountNumber",
      fromEl.value
    );

    if (fromError) {
      forms.setFieldError(fromEl, fromError);
      valid = false;
    }

    if (type === "transfer") {
      const toError = forms.validateField(
        "accountNumber",
        toEl.value
      );

      if (toError) {
        forms.setFieldError(toEl, toError);
        valid = false;
      }
    }

    const amountError = forms.validateField(
      "amount",
      amtEl.value
    );

    if (amountError) {
      forms.setFieldError(amtEl, amountError);
      valid = false;
    }

    if (!valid) {
      forms.showBanner(
        banner,
        "error",
        "Fix the highlighted fields."
      );
      return;
    }

    forms.setLoading(submit, true);
    form.dataset.state = "loading";

    try {
      const amount = parseFloat(amtEl.value);
      const accountNumber = fromEl.value;

      if (type === "transfer") {
        await api.transactions.transfer(
          accountNumber,
          toEl.value,
          amount,
          idempotencyKeys.transfer
        );
      } else if (type === "deposit") {
        await api.transactions.deposit(
          accountNumber,
          amount
        );
      } else if (type === "withdraw") {
        await api.transactions.withdraw(
          accountNumber,
          amount
        );
      }

      form.dataset.state = "success";

      const messages = {
        transfer: "Transfer completed successfully.",
        deposit: "Deposit completed successfully.",
        withdraw: "Withdrawal completed successfully."
      };

      forms.showBanner(
        banner,
        "success",
        `${messages[type]} Amount: ${ui.money(amount)}`
      );

      amtEl.value = "";
      toEl.value = "";

      await loadAccounts();

    } catch (err) {
      form.dataset.state = "error";

      const message = err.code === "VALIDATION_ERROR"
        ? err.message
        : forms.messageFor(err.code, err.message);

      forms.showBanner(banner, "error", message);

      if (err.field && fields[err.field]) {
        forms.setFieldError(fields[err.field], message);
      }

    } finally {
      forms.setLoading(submit, false);
    }
  });
})();
