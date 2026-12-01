/**
 * Lista de textos editable (pasos, módulos, ingredientes): agregar, quitar y reordenar.
 * Cada ítem tiene su propia etiqueta accesible ("Paso 2", "Ingrediente 3"…).
 */
export default function ListaEditable({ id, titulo, singular, items, onChange, max, maxLength, multilinea, error }) {
  const cambiar = (i, valor) => onChange(items.map((x, j) => (j === i ? valor : x)));
  const quitar = (i) => onChange(items.filter((_, j) => j !== i));
  const mover = (i, d) => {
    const copia = [...items];
    [copia[i], copia[i + d]] = [copia[i + d], copia[i]];
    onChange(copia);
  };
  const Campo = multilinea ? "textarea" : "input";
  return (
    <fieldset className="mb-3" aria-describedby={error ? `${id}-error` : undefined}>
      <legend className="form-label fs-6">
        {titulo} <small className="text-muted">({items.length}/{max})</small>
      </legend>
      {!items.length && <p className="small text-muted">Sin elementos todavía.</p>}
      <ol className="ps-3">
        {items.map((valor, i) => (
          <li key={i} className="mb-2">
            <div className="d-flex gap-2 align-items-start">
              <label className="visually-hidden" htmlFor={`${id}-${i}`}>
                {singular} {i + 1}
              </label>
              <Campo
                id={`${id}-${i}`}
                className="form-control"
                rows={multilinea ? 2 : undefined}
                maxLength={maxLength}
                value={valor}
                onChange={(e) => cambiar(i, e.target.value)}
              />
              <div className="btn-group btn-group-sm" role="group" aria-label={`Acciones de ${singular.toLowerCase()} ${i + 1}`}>
                <button type="button" className="btn btn-outline-secondary" disabled={i === 0} onClick={() => mover(i, -1)} aria-label={`Subir ${singular.toLowerCase()} ${i + 1}`}>
                  ↑
                </button>
                <button type="button" className="btn btn-outline-secondary" disabled={i === items.length - 1} onClick={() => mover(i, 1)} aria-label={`Bajar ${singular.toLowerCase()} ${i + 1}`}>
                  ↓
                </button>
                <button type="button" className="btn btn-outline-danger" onClick={() => quitar(i)} aria-label={`Quitar ${singular.toLowerCase()} ${i + 1}`}>
                  ×
                </button>
              </div>
            </div>
          </li>
        ))}
      </ol>
      <button type="button" className="btn btn-sm btn-outline-primary" disabled={items.length >= max} onClick={() => onChange([...items, ""])}>
        + Agregar {singular.toLowerCase()}
      </button>
      {error && (
        <div id={`${id}-error`} className="text-danger small mt-1">
          {error}
        </div>
      )}
    </fieldset>
  );
}
