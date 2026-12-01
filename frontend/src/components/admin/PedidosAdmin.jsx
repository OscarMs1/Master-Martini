import { useState } from "react";
import { api } from "../../services/api";
import { dinero } from "../../utils/comercio";
import { ESTADOS_PEDIDO, esRetiro, etiquetaPedido, transicionesPedido } from "../../utils/estados";
import Insignia from "../Insignia";
import Aviso from "./Aviso";
import Confirmar from "./Confirmar";

const fecha = (iso) =>
  iso ? new Date(iso).toLocaleString("es-CL", { timeZone: "America/Santiago", dateStyle: "short", timeStyle: "short" }) : "";

/** Pestaña "Pedidos": seguimiento con filtros, búsqueda y cambio de estado. */
export default function PedidosAdmin({ pedidos, onActualizado, recargar }) {
  const [filtro, setFiltro] = useState(""),
    [buscar, setBuscar] = useState(""),
    [seleccion, setSeleccion] = useState({}),
    [busyId, setBusyId] = useState(null),
    [cancelando, setCancelando] = useState(null),
    [aviso, setAviso] = useState(null);

  const texto = buscar.trim().toLowerCase().replace(/^#/, "");
  const visibles = pedidos.filter((p) => {
    if (filtro === "RECHAZADO" ? p.estado !== "RECHAZADO" : filtro && p.estadoPedido !== filtro) return false;
    if (!texto) return true;
    return String(p.id) === texto || `${p.nombre || ""} ${p.email || ""}`.toLowerCase().includes(texto);
  });

  async function cambiar(pedido, estado) {
    setBusyId(pedido.id);
    setAviso(null);
    try {
      const actualizado = await api(`/admin/pedidos/${pedido.id}/estado`, { method: "PATCH", body: { estado } });
      onActualizado(actualizado || { ...pedido, estadoPedido: estado });
      setSeleccion((s) => ({ ...s, [pedido.id]: "" }));
      setAviso({ tipo: "ok", texto: `Pedido #${pedido.id} ahora está «${etiquetaPedido(estado)}».` });
    } catch (e) {
      setAviso({
        tipo: "error",
        texto:
          e.status === 409
            ? `${e.message || "El pedido ya no admite ese cambio."} Actualizamos la lista para mostrar su estado actual.`
            : e.message,
      });
      if (e.status === 409) recargar?.();
    } finally {
      setBusyId(null);
      setCancelando(null);
    }
  }

  function aplicar(pedido) {
    const estado = seleccion[pedido.id];
    if (!estado) return;
    if (estado === "CANCELADO") setCancelando(pedido);
    else cambiar(pedido, estado);
  }

  return (
    <>
      <div className="d-flex gap-3 flex-wrap mb-4 align-items-end">
        <div>
          <label className="form-label" htmlFor="filtro-pedidos">Estado</label>
          <select id="filtro-pedidos" className="form-select" value={filtro} onChange={(e) => setFiltro(e.target.value)}>
            <option value="">Todos</option>
            {Object.entries(ESTADOS_PEDIDO).map(([valor, { etiqueta }]) => (
              <option key={valor} value={valor}>{etiqueta}</option>
            ))}
            <option value="RECHAZADO">Pago rechazado</option>
          </select>
        </div>
        <div className="flex-grow-1">
          <label className="form-label" htmlFor="buscar-pedidos">Buscar por cliente o número</label>
          <input
            id="buscar-pedidos"
            className="form-control admin-search"
            type="search"
            placeholder="Nombre, correo o #número"
            value={buscar}
            onChange={(e) => setBuscar(e.target.value)}
          />
        </div>
        <p className="small text-muted mb-2" aria-live="polite">
          {visibles.length} de {pedidos.length} pedidos
        </p>
      </div>
      <Aviso aviso={aviso} onCerrar={() => setAviso(null)} />
      {!visibles.length ? (
        <p className="state-box">{pedidos.length ? "Ningún pedido coincide con el filtro." : "No hay pedidos todavía."}</p>
      ) : (
        <div className="table-responsive">
          <table className="table align-middle">
            <caption>Pedidos y su seguimiento</caption>
            <thead>
              <tr>
                {["N.º", "Cliente", "Pago", "Seguimiento", "Total", "Detalle", "Cambiar estado"].map((t) => (
                  <th scope="col" key={t}>{t}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {visibles.map((p) => {
                const opciones = transicionesPedido(p);
                const idSel = `estado-pedido-${p.id}`;
                return (
                  <tr key={p.id}>
                    <td>
                      #{p.id}
                      <small className="d-block">{fecha(p.fecha)}</small>
                    </td>
                    <td>
                      {p.nombre}
                      <small className="d-block">{p.email}</small>
                    </td>
                    <td>
                      {p.estado === "RECHAZADO" ? (
                        <span className="badge text-bg-dark">Rechazado</span>
                      ) : (
                        <span className="badge text-bg-light border">{p.estado === "APROBADO" ? "Aprobado" : p.estado}</span>
                      )}
                    </td>
                    <td>
                      {p.estado === "RECHAZADO" ? <small>Sin seguimiento</small> : <Insignia estado={p.estadoPedido} />}
                      {p.actualizado && <small className="d-block">Act. {fecha(p.actualizado)}</small>}
                    </td>
                    <td>{dinero(p.total)}</td>
                    <td>
                      <details>
                        <summary>Ver pedido</summary>
                        {(p.lineas || []).map((l) => (
                          <p key={l.productoId}>
                            {l.cantidad} × {l.nombre}
                          </p>
                        ))}
                        <p>
                          {p.direccion}, {p.comuna}
                          <br />
                          {esRetiro(p) ? "Retiro en tienda" : "Despacho a domicilio"}
                        </p>
                      </details>
                    </td>
                    <td>
                      {!opciones.length ? (
                        <small>{p.estado === "RECHAZADO" ? "Pago rechazado: no se gestiona" : "Estado final"}</small>
                      ) : (
                        <div className="d-flex gap-2 align-items-center">
                          <label className="visually-hidden" htmlFor={idSel}>
                            Nuevo estado del pedido #{p.id}
                          </label>
                          <select
                            id={idSel}
                            className="form-select form-select-sm"
                            value={seleccion[p.id] || ""}
                            disabled={busyId === p.id}
                            onChange={(e) => setSeleccion((s) => ({ ...s, [p.id]: e.target.value }))}
                          >
                            <option value="">Elegir…</option>
                            {opciones.map((o) => (
                              <option key={o} value={o}>{etiquetaPedido(o)}</option>
                            ))}
                          </select>
                          <button
                            type="button"
                            className="btn btn-sm btn-primary"
                            disabled={!seleccion[p.id] || busyId === p.id}
                            onClick={() => aplicar(p)}
                            aria-label={`Aplicar estado al pedido #${p.id}`}
                          >
                            {busyId === p.id ? "…" : "Aplicar"}
                          </button>
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
      <Confirmar
        abierto={!!cancelando}
        titulo="Cancelar pedido"
        textoConfirmar="Sí, cancelar pedido"
        busy={!!cancelando && busyId === cancelando.id}
        onConfirmar={() => cambiar(cancelando, "CANCELADO")}
        onCancelar={() => setCancelando(null)}
      >
        <p>
          ¿Quieres cancelar el pedido #{cancelando?.id} de {cancelando?.nombre}?
        </p>
        <p>Es un estado final: después no se podrá volver a cambiar.</p>
      </Confirmar>
    </>
  );
}
