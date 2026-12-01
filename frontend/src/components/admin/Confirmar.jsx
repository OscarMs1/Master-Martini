import { useEffect, useId, useRef } from "react";

/** Diálogo de confirmación modal (con respaldo si el navegador no tiene showModal). */
export default function Confirmar({ abierto, titulo, children, textoConfirmar, peligro = true, busy, onConfirmar, onCancelar }) {
  const ref = useRef(null);
  const id = useId();
  useEffect(() => {
    const d = ref.current;
    if (!d) return;
    if (abierto && !d.open) {
      if (typeof d.showModal === "function") d.showModal();
      else d.setAttribute("open", "");
    } else if (!abierto && d.open) {
      if (typeof d.close === "function") d.close();
      else d.removeAttribute("open");
    }
  }, [abierto]);
  return (
    <dialog
      ref={ref}
      className="confirm-dialog"
      aria-labelledby={`${id}-titulo`}
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) onCancelar();
      }}
    >
      {abierto && (
        <>
          <h2 id={`${id}-titulo`}>{titulo}</h2>
          {children}
          <div className="d-flex gap-3 flex-wrap">
            <button type="button" className={`btn ${peligro ? "btn-danger" : "btn-primary"}`} disabled={busy} onClick={onConfirmar}>
              {busy ? "Procesando…" : textoConfirmar}
            </button>
            <button type="button" className="btn btn-outline-primary" disabled={busy} onClick={onCancelar}>
              Volver
            </button>
          </div>
        </>
      )}
    </dialog>
  );
}
