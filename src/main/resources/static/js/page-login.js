(function () {
  const form = document.getElementById("login-form");
  const email = document.getElementById("email");
  const pass = document.getElementById("password");
  const banner = document.getElementById("form-error");
  const submit = form.querySelector("button[type=submit]");
  const fields = { email, password: pass };

  form.addEventListener("submit", async (e) => {
    e.preventDefault();

    forms.showBanner(banner, "error", "");
    Object.values(fields).forEach(i =>
      forms.setFieldError(i, null)
    );

    let ok = true;

    for (const [k, el] of Object.entries(fields)) {
      const err = forms.validateField(k, el.value);

      if (err) {
        forms.setFieldError(el, err);
        ok = false;
      }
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
      const res = await api.auth.login(email.value, pass.value);

      localStorage.setItem("BANK_TOKEN", res.token);
      localStorage.setItem(
        "BANK_CUSTOMER",
        JSON.stringify(res.customer)
      );

      form.dataset.state = "success";
      location.href = "dashboard.html";
    } catch (err) {
      form.dataset.state = "error";

      const msg = forms.messageFor(err.code, err.message);
      forms.showBanner(banner, "error", msg);

      if (err.field && fields[err.field]) {
        forms.setFieldError(fields[err.field], msg);
      }
    } finally {
      forms.setLoading(submit, false);
    }
  });
})();