/** Mensaje de resultado consistente en todo el panel: verde si salió bien, rojo si falló. */
export default function Aviso({ aviso, onCerrar }) {
  if (!aviso?.texto) return null;
  const ok = aviso.tipo !== "error";
  return (
    <div
      className={`alert ${ok ? "alert-success" : "alert-danger"} d-flex justify-content-between align-items-start gap-3`}
      role={ok ? "status" : "alert"}
    >
      <span>{aviso.texto}</span>
      {onCerrar && <button type="button" className="btn-close" aria-label="Cerrar mensaje" onClick={onCerrar} />}
    </div>
  );
}
