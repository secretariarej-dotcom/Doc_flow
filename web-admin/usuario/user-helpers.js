export const CONFIG_STORAGE_KEY = "docflow_web_admin_firebase_config_v1";
export const TEAM_BASE = ["teams", "rej-imoveis"];
export const ADMIN_EMAIL = "secretaria.rej@gmail.com";

export const DEFAULT_META = {
  authDomain: "gen-lang-client-0495927154.firebaseapp.com",
  projectId: "gen-lang-client-0495927154",
  databaseId: "ai-studio-android-docflow-ca6b3cea-fa73-42ce-b38c-4063fba480d1",
};

export const ALLOWED_MIMES = ["image/jpeg", "image/png", "application/pdf"];
export const MAX_FILE_BYTES = 6_000_000;
export const CHUNK_CHAR_SIZE = 420_000;
export const MAX_SIGNATURE_LEN = 59_000;

export function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function isSafeHttpUrl(raw) {
  const s = String(raw || "").trim();
  if (!s) return false;
  try {
    const u = new URL(s);
    return u.protocol === "https:" || u.protocol === "http:";
  } catch {
    return false;
  }
}

export function safeSigImg(base64) {
  const clean = String(base64 || "").trim();
  if (!clean || clean.length > 60000 || !/^[A-Za-z0-9+/=]+$/.test(clean)) return "";
  return `<img class="sig-preview-img" src="data:image/png;base64,${clean}" alt="Assinatura digital" />`;
}

export function formatBrl(num) {
  const n = Number(num || 0);
  return n.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

export function parseNumber(val) {
  if (typeof val === "number") return Number.isFinite(val) ? val : 0;
  const raw = String(val || "").replace(/[^\d.,-]/g, "");
  const normalized = raw.includes(",") ? raw.replace(/\./g, "").replace(",", ".") : raw;
  const n = parseFloat(normalized);
  return Number.isFinite(n) ? n : 0;
}

export function todayPtBr() {
  const d = new Date();
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}/${d.getFullYear()}`;
}

export function tsMillis(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return 0;
}

export function formatTsPtBr(ts) {
  const ms = tsMillis(ts);
  if (!ms) return "Agora";
  return new Date(ms).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function formatBytes(bytes) {
  const n = Number(bytes || 0);
  if (n <= 0) return "";
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${Math.round(n / 1024)} KB`;
  return `${(n / (1024 * 1024)).toFixed(1).replace(".", ",")} MB`;
}

export function digitsOnly(v) {
  return String(v || "").replace(/\D/g, "");
}

export function maskCpfOrCnpj(v) {
  const d = digitsOnly(v).slice(0, 14);
  if (d.length <= 11) {
    return d
      .replace(/^(\d{3})(\d)/, "$1.$2")
      .replace(/^(\d{3})\.(\d{3})(\d)/, "$1.$2.$3")
      .replace(/\.(\d{3})(\d)/, ".$1-$2");
  }
  return d
    .replace(/^(\d{2})(\d)/, "$1.$2")
    .replace(/^(\d{2})\.(\d{3})(\d)/, "$1.$2.$3")
    .replace(/\.(\d{3})(\d)/, ".$1/$2")
    .replace(/(\d{4})(\d)/, "$1-$2");
}

export function maskCep(v) {
  const d = digitsOnly(v).slice(0, 8);
  return d.length > 5 ? `${d.slice(0, 5)}-${d.slice(5)}` : d;
}

export function maskPhone(v) {
  const d = digitsOnly(v).slice(0, 11);
  if (d.length <= 2) return d ? `(${d}` : "";
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
}

export function sanitizeDatabaseId(raw) {
  const val = String(raw || "").trim();
  const invalid =
    !val ||
    val === "(default)" ||
    val.includes("firebasestorage.app") ||
    val.includes("appspot.com") ||
    val.includes("firebaseapp.com") ||
    val.includes("://") ||
    val.includes("/") ||
    val.includes(".");
  return invalid ? DEFAULT_META.databaseId : val;
}

export function loadConfig() {
  try {
    const raw = localStorage.getItem(CONFIG_STORAGE_KEY);
    if (!raw) return { ...DEFAULT_META, apiKey: "", appId: "" };
    const parsed = JSON.parse(raw) || {};
    const fixedDbId = sanitizeDatabaseId(parsed.databaseId);
    const cfg = {
      ...DEFAULT_META,
      ...parsed,
      projectId: String(parsed.projectId || "").trim() || DEFAULT_META.projectId,
      authDomain: String(parsed.authDomain || "").trim() || DEFAULT_META.authDomain,
      databaseId: fixedDbId,
    };
    if (parsed.databaseId !== fixedDbId) {
      localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
    }
    return cfg;
  } catch {
    return { ...DEFAULT_META, apiKey: "", appId: "" };
  }
}

export async function lookupViaCep(rawCep) {
  const digits = digitsOnly(rawCep);
  if (digits.length !== 8) return { error: "Informe um CEP com 8 dígitos." };
  const res = await fetch(`https://viacep.com.br/ws/${digits}/json/`);
  if (!res.ok) return { error: "Falha ao consultar ViaCEP." };
  const data = await res.json();
  if (data.erro) return { error: "CEP não encontrado." };
  return {
    street: data.logradouro || "",
    neighborhood: data.bairro || "",
    city: data.localidade || "",
    state: data.uf || "",
    zipCode: maskCep(digits),
  };
}

export function statusPill(status) {
  const s = String(status || "").toUpperCase();
  const labels = {
    RASCUNHO: "Rascunho",
    ENVIADA: "Enviada",
    ENVIADO: "Enviado",
    APROVADA: "Aprovada",
    APROVADO: "Aprovado",
    RECUSADA: "Recusada",
    PENDENTE: "Pendente",
    EM_ANALISE: "Em análise",
    AJUSTES: "Ajustes",
    FATURADA: "Faturada",
    PAGA: "Paga",
    CANCELADA: "Cancelada",
    MINUTA: "Minuta",
    EM_CONFERENCIA: "Em conferência",
    ASSINADO: "Assinado",
    REGISTRADO: "Registrado",
    CANCELADO: "Cancelado",
    AGUARDANDO: "Aguardando",
    LINK_ENVIADO: "Link enviado",
    PAGO: "Pago",
    VENCIDO: "Vencido",
    ESTORNADO: "Estornado",
    RECUSADO: "Recusado",
  };
  return `<span class="pill pill-${s.toLowerCase()}">${escapeHtml(labels[s] || s)}</span>`;
}

export function readFileAsBase64(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => {
      const result = String(reader.result || "");
      const idx = result.indexOf(",");
      resolve(idx >= 0 ? result.slice(idx + 1) : result);
    };
    reader.onerror = () => reject(new Error("Falha ao ler arquivo."));
    reader.readAsDataURL(file);
  });
}

export function splitBase64Chunks(b64, chunkSize = CHUNK_CHAR_SIZE) {
  const chunks = [];
  for (let i = 0; i < b64.length; i += chunkSize) {
    chunks.push(b64.slice(i, i + chunkSize));
  }
  return chunks;
}

export function reassembleAttachments(docs) {
  const groups = new Map();
  for (const raw of docs) {
    const key = `${raw.fileName || "arquivo"}__${raw.category || "DOC_ANEXO"}`;
    if (!groups.has(key)) {
      groups.set(key, {
        fileName: String(raw.fileName || "documento"),
        mimeType: ALLOWED_MIMES.includes(raw.mimeType) ? raw.mimeType : "application/pdf",
        category: String(raw.category || "DOC_ANEXO"),
        originalSizeBytes: Number(raw.originalSizeBytes || 0),
        chunks: [],
      });
    }
    groups.get(key).chunks.push({
      index: Number(raw.chunkIndex || 0),
      b64: String(raw.dataBase64 || ""),
    });
  }
  const files = [];
  for (const g of groups.values()) {
    g.chunks.sort((a, b) => a.index - b.index);
    const arrays = [];
    let valid = true;
    for (const ch of g.chunks) {
      if (!ch.b64 || !/^[A-Za-z0-9+/=]+$/.test(ch.b64)) { valid = false; break; }
      const bin = atob(ch.b64);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      arrays.push(bytes);
    }
    if (!valid || !arrays.length) continue;
    const blob = new Blob(arrays, { type: g.mimeType });
    files.push({
      fileName: g.fileName,
      mimeType: g.mimeType,
      category: g.category,
      originalSizeBytes: g.originalSizeBytes || blob.size,
      url: URL.createObjectURL(blob),
    });
  }
  return files;
}

export function openSignaturePadDialog(title, modalRoot, onSaveBase64) {
  const strokes = [];
  let active = [];

  modalRoot.innerHTML = `<div class="modal" style="max-width:520px;">
    <div class="modal-header">
      <h3>${escapeHtml(title)}</h3>
      <button type="button" class="btn btn-outline btn-sm" id="sigp-close">Fechar</button>
    </div>
    <div class="modal-body">
      <div style="font-size:13px;color:var(--text-muted);">Assine com o dedo ou mouse dentro da área branca abaixo.</div>
      <div class="sig-canvas-wrap">
        <canvas id="sigp-canvas" width="420" height="140"></canvas>
      </div>
      <div style="display:flex;gap:8px;">
        <button type="button" class="btn btn-outline btn-sm" id="sigp-undo">Desfazer</button>
        <button type="button" class="btn btn-outline btn-sm" id="sigp-clear">Limpar</button>
      </div>
    </div>
    <div class="modal-footer">
      <button type="button" class="btn btn-outline" id="sigp-cancel">Cancelar</button>
      <button type="button" class="btn btn-primary" id="sigp-save">Salvar assinatura</button>
    </div>
  </div>`;
  modalRoot.classList.remove("hidden");

  const canvas = modalRoot.querySelector("#sigp-canvas");
  const ctx = canvas.getContext("2d");

  const redraw = () => {
    ctx.fillStyle = "#ffffff";
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.strokeStyle = "#cbd5e1";
    ctx.lineWidth = 1.5;
    ctx.beginPath();
    ctx.moveTo(20, canvas.height * 0.78);
    ctx.lineTo(canvas.width - 20, canvas.height * 0.78);
    ctx.stroke();

    ctx.strokeStyle = "#0f172a";
    ctx.fillStyle = "#0f172a";
    ctx.lineWidth = 3.2;
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    const all = active.length ? [...strokes, active] : strokes;
    for (const pts of all) {
      if (pts.length === 1) {
        ctx.beginPath();
        ctx.arc(pts[0].x, pts[0].y, 2, 0, Math.PI * 2);
        ctx.fill();
      } else if (pts.length > 1) {
        ctx.beginPath();
        ctx.moveTo(pts[0].x, pts[0].y);
        for (let i = 1; i < pts.length; i++) ctx.lineTo(pts[i].x, pts[i].y);
        ctx.stroke();
      }
    }
  };

  const getPos = (e) => {
    const r = canvas.getBoundingClientRect();
    return {
      x: ((e.clientX - r.left) / r.width) * canvas.width,
      y: ((e.clientY - r.top) / r.height) * canvas.height,
    };
  };

  let drawing = false;
  canvas.addEventListener("pointerdown", (e) => {
    drawing = true;
    canvas.setPointerCapture(e.pointerId);
    active = [getPos(e)];
    redraw();
  });
  canvas.addEventListener("pointermove", (e) => {
    if (!drawing) return;
    active.push(getPos(e));
    redraw();
  });
  const endStroke = () => {
    if (!drawing) return;
    drawing = false;
    if (active.length) strokes.push(active);
    active = [];
    redraw();
  };
  canvas.addEventListener("pointerup", endStroke);
  canvas.addEventListener("pointercancel", endStroke);

  const close = () => {
    modalRoot.classList.add("hidden");
    modalRoot.innerHTML = "";
  };

  modalRoot.querySelector("#sigp-undo").addEventListener("click", () => { strokes.pop(); redraw(); });
  modalRoot.querySelector("#sigp-clear").addEventListener("click", () => { strokes.length = 0; active = []; redraw(); });
  modalRoot.querySelector("#sigp-close").addEventListener("click", close);
  modalRoot.querySelector("#sigp-cancel").addEventListener("click", close);
  modalRoot.querySelector("#sigp-save").addEventListener("click", () => {
    if (!strokes.length) return;
    const dataUrl = canvas.toDataURL("image/png");
    const b64 = dataUrl.slice(dataUrl.indexOf(",") + 1);
    if (b64.length > MAX_SIGNATURE_LEN) {
      alert("Assinatura muito grande. Limpe e faça um traço mais simples.");
      return;
    }
    close();
    onSaveBase64(b64);
  });

  redraw();
}
