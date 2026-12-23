
/*
 * <modal-drawer title="Open account" size="md" open>
 *   ...slotted content...
 * </modal-drawer>
 *
 * Props: open (boolean attribute / JS property), title, size (sm|md|lg)
 * Events: close (bubbles + composed)
 *
 * Uses native <dialog> for focus trapping, Escape handling,
 * and aria-modal support.
 */

const SIZES = {
  sm: "420px",
  md: "560px",
  lg: "720px"
};

const STYLE = `
:host {
  display: contents;
}

dialog {
  border: 0;
  border-radius: var(--radius-lg);
  padding: 0;
  width: min(92vw, var(--w));
  box-shadow: var(--shadow-md);
  color: var(--color-ink);
}

dialog::backdrop {
  background: rgba(17, 24, 39, .45);
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: var(--space-4);
  border-bottom: 1px solid var(--color-line);
}

h2 {
  margin: 0;
  font-size: var(--text-lg);
}

.x {
  background: none;
  border: 0;
  font-size: 20px;
  cursor: pointer;
  color: var(--color-muted);
}

.body {
  padding: var(--space-4);
}
`;

class ModalDrawer extends HTMLElement {
  static observedAttributes = [
    "open",
    "title",
    "size"
  ];

  #renderedTitle = null;

  constructor() {
    super();
    this.attachShadow({ mode: "open" });
  }

  set open(v) {
    this.toggleAttribute("open", !!v);
    this.#sync();
  }

  get open() {
    return this.hasAttribute("open");
  }

  connectedCallback() {
    this.#render();
    this.#sync();
  }

  attributeChangedCallback() {
    if (this.isConnected) {
      this.#render();
      this.#sync();
    }
  }

  #emitClose() {
    this.open = false;

    this.dispatchEvent(
      new CustomEvent("close", {
        bubbles: true,
        composed: true
      })
    );
  }

  #onCancel(e) {
    e.preventDefault();
    this.#emitClose();
  }

  #sync() {
    const dlg = this.shadowRoot.querySelector("dialog");

    if (!dlg) {
      return;
    }

    if (this.open && !dlg.open) {
      dlg.showModal();
    }

    if (!this.open && dlg.open) {
      dlg.close();
    }
  }

  #render() {
    const title = this.getAttribute("title") || "";

    if (
      this.shadowRoot.querySelector("dialog") &&
      this.#renderedTitle === title
    ) {
      return;
    }

    this.#renderedTitle = title;

    const size = SIZES[this.getAttribute("size") || "md"] || SIZES.md;

    this.shadowRoot.innerHTML = `
      <style>${STYLE.replace("var(--w)", size)}</style>

      <dialog
        role="dialog"
        aria-modal="true"
        aria-labelledby="modal-title">

        <div class="head">
          <h2 id="modal-title">${title}</h2>

          <button
            class="x"
            data-action="close"
            aria-label="Close">
            ×
          </button>
        </div>

        <div class="body">
          <slot></slot>
        </div>
      </dialog>
    `;

    const dlg = this.shadowRoot.querySelector("dialog");

    dlg.addEventListener("cancel", (e) => this.#onCancel(e));

    dlg.addEventListener("click", (e) => {
      if (e.target === dlg) {
        this.#emitClose();
      }

      if (e.target.matches("[data-action=close]")) {
        this.#emitClose();
      }
    });
  }
}

customElements.define("modal-drawer", ModalDrawer);
