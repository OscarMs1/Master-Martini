// Estados de seguimiento de pedidos y de solicitudes de asesoría (ver contrato del equipo).
// Las reglas viven aquí para que el panel y "Mi cuenta" muestren lo mismo y se puedan probar.

export const ESTADOS_PEDIDO = {
  RECIBIDO: { etiqueta: "Recibido", clase: "text-bg-secondary" },
  EN_PREPARACION: { etiqueta: "En preparación", clase: "text-bg-warning" },
  EN_CAMINO: { etiqueta: "En camino", clase: "text-bg-info" },
  LISTO_PARA_RETIRO: { etiqueta: "Listo para retiro", clase: "text-bg-info" },
  ENTREGADO: { etiqueta: "Entregado", clase: "text-bg-success" },
  CANCELADO: { etiqueta: "Cancelado", clase: "text-bg-danger" },
};

const ORDEN_PEDIDO = ["RECIBIDO", "EN_PREPARACION", "EN_CAMINO", "LISTO_PARA_RETIRO", "ENTREGADO"];
const FINALES_PEDIDO = ["ENTREGADO", "CANCELADO"];

export const esRetiro = (pedido) => String(pedido?.entrega || "").toLowerCase() === "retiro";

/** Etapas que recorre un pedido según su tipo de entrega (sin CANCELADO). */
export function etapasPedido(pedido) {
  return ORDEN_PEDIDO.filter((e) => (esRetiro(pedido) ? e !== "EN_CAMINO" : e !== "LISTO_PARA_RETIRO"));
}

/**
 * Estados a los que el administrador puede mover el pedido: solo hacia adelante,
 * EN_CAMINO solo con despacho, LISTO_PARA_RETIRO solo con retiro y CANCELADO desde
 * cualquier estado no final. Pedidos rechazados (estadoPedido null) y finales: ninguno.
 */
export function transicionesPedido(pedido) {
  const actual = pedido?.estadoPedido;
  if (!actual || pedido.estado === "RECHAZADO" || FINALES_PEDIDO.includes(actual)) return [];
  const etapas = etapasPedido(pedido);
  const posicion = etapas.indexOf(actual);
  // Si el estado no corresponde al tipo de entrega (dato inconsistente), solo se ofrece cerrar o cancelar.
  const siguientes = posicion === -1 ? ["ENTREGADO"] : etapas.slice(posicion + 1);
  return [...siguientes, "CANCELADO"];
}

export const etiquetaPedido = (estado) => ESTADOS_PEDIDO[estado]?.etiqueta || estado || "Sin seguimiento";

export const ESTADOS_SOLICITUD = {
  PENDIENTE: { etiqueta: "Pendiente", clase: "text-bg-warning" },
  CONFIRMADA: { etiqueta: "Confirmada", clase: "text-bg-info" },
  REALIZADA: { etiqueta: "Realizada", clase: "text-bg-success" },
  CANCELADA: { etiqueta: "Cancelada", clase: "text-bg-danger" },
};

/** Transiciones de una solicitud: PENDIENTE → CONFIRMADA → REALIZADA; CANCELADA desde PENDIENTE o CONFIRMADA. */
export function transicionesSolicitud(estado) {
  if (estado === "PENDIENTE") return ["CONFIRMADA", "CANCELADA"];
  if (estado === "CONFIRMADA") return ["REALIZADA", "CANCELADA"];
  return [];
}

export const solicitudCancelable = (estado) => estado === "PENDIENTE" || estado === "CONFIRMADA";

export const MODALIDADES = { VIDEOLLAMADA: "Videollamada", PRESENCIAL: "Presencial", AMBAS: "Videollamada o presencial" };
export const HORARIOS = { MANANA: "Mañana", TARDE: "Tarde" };

export const fechaCorta = (iso) =>
  iso ? new Date(`${iso}T12:00:00`).toLocaleDateString("es-CL", { weekday: "short", day: "2-digit", month: "short", year: "numeric" }) : "";
