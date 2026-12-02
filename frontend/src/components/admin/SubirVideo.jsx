import { useState } from "react";
import { api } from "../../services/api";

export const MAX_VIDEO_MB = 60;

/** Sube un video MP4 o WEBM (hasta 60 MB) al almacenamiento del backend y devuelve su URL. */
export default function SubirVideo({ onChange, onBusy, id = "archivo-video" }) {
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  async function subir(file) {
    if (!file) return;
    setError("");
    if (!/\.(mp4|webm)$/i.test(file.name)) {
      setError("Selecciona un video MP4 o WEBM.");
      return;
    }
    if (file.size > MAX_VIDEO_MB * 1024 * 1024) {
      setError(`El video supera los ${MAX_VIDEO_MB} MB. Comprímelo o pega una URL https.`);
      return;
    }
    setBusy(true);
    onBusy?.(true);
    try {
      const body = new FormData();
      body.append("archivo", file);
      const result = await api("/admin/videos/archivo", { method: "POST", body });
      onChange(result.url);
    } catch (e) {
      setError(e.status === 413 ? `El video supera el máximo permitido (${MAX_VIDEO_MB} MB).` : e.message);
    } finally {
      setBusy(false);
      onBusy?.(false);
    }
  }
  return (
    <div className="mb-2">
      <label className="form-label" htmlFor={id}>Subir video (MP4 o WEBM, hasta {MAX_VIDEO_MB} MB)</label>
      <input
        id={id}
        className="form-control"
        type="file"
        accept="video/mp4,video/webm"
        disabled={busy}
        onChange={(e) => subir(e.target.files[0])}
      />
      {busy && <p role="status">Subiendo video… puede tardar un poco.</p>}
      {error && <p role="alert" className="text-danger">{error}</p>}
    </div>
  );
}
