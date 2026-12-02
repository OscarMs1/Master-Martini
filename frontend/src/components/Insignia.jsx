import { ESTADOS_PEDIDO, ESTADOS_SOLICITUD } from "../utils/estados";

/** Insignia de color para el estado de un pedido o de una solicitud de asesoría. */
export default function Insignia({ estado, tipo = "pedido" }) {
  const info = (tipo === "solicitud" ? ESTADOS_SOLICITUD : ESTADOS_PEDIDO)[estado];
  if (!info) return <span className="badge text-bg-light border">{estado || "Sin seguimiento"}</span>;
  return <span className={`badge ${info.clase}`}>{info.etiqueta}</span>;
}
