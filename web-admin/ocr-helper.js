import { ALLOWED_MIMES, MAX_FILE_BYTES, readFileAsBase64 } from "./usuario/user-helpers.js?v=20261227u1";

const OCR_KEY_STORAGE = "docflow_gemini_api_key";
const PRIMARY_MODEL = "gemini-3.5-flash-lite";
const FALLBACK_MODEL = "gemini-4-hydrogen";

const OCR_PROMPT = [
  "Faça a leitura OCR de documentos brasileiros (RG, CNH, CPF, CNPJ, Comprovante de Residência, Comprovante de Renda ou Ficha Cadastral).",
  "Retorne APENAS um JSON válido com as chaves (string, vazio se ausente):",
  "name, documentNumber, rgOrStateReg, phone, email, zipCode, street, number, neighborhood, city, state, monthlyIncome, enterprise, unit.",
  "NÃO invente dados que não estejam claramente visíveis no documento.",
].join(" ");

async function callGeminiOcr(modelName, mimeType, base64, apiKey) {
  const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelName)}:generateContent`;
  const generationConfig = {
    responseMimeType: "application/json",
    maxOutputTokens: 4096,
  };
  if (modelName === FALLBACK_MODEL) {
    generationConfig.thinkingConfig = { thinkingLevel: "LOW" };
  }

  const res = await fetch(endpoint, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": apiKey,
    },
    body: JSON.stringify({
      contents: [
        {
          parts: [
            { text: OCR_PROMPT },
            {
              inline_data: {
                mime_type: mimeType,
                data: base64,
              },
            },
          ],
        },
      ],
      generationConfig,
    }),
  });

  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const msg = data?.error?.message || `Erro HTTP ${res.status}`;
    const err = new Error(msg);
    err.status = res.status;
    throw err;
  }

  const parts = data?.candidates?.[0]?.content?.parts || [];
  const textPart = parts.find((p) => !p?.thought && typeof p?.text === "string");
  if (!textPart || !textPart.text.trim()) {
    throw new Error("O serviço de OCR retornou uma resposta vazia.");
  }

  const parsed = JSON.parse(textPart.text);
  return {
    name: String(parsed.name || "").trim(),
    documentNumber: String(parsed.documentNumber || "").trim(),
    rgOrStateReg: String(parsed.rgOrStateReg || "").trim(),
    phone: String(parsed.phone || "").trim(),
    email: String(parsed.email || "").trim(),
    zipCode: String(parsed.zipCode || "").trim(),
    street: String(parsed.street || "").trim(),
    number: String(parsed.number || "").trim(),
    neighborhood: String(parsed.neighborhood || "").trim(),
    city: String(parsed.city || "").trim(),
    state: String(parsed.state || "").trim().toUpperCase().slice(0, 2),
    monthlyIncome: String(parsed.monthlyIncome || "").trim(),
    enterprise: String(parsed.enterprise || "").trim(),
    unit: String(parsed.unit || "").trim(),
    rawText: textPart.text,
  };
}

export async function extractDocumentOcr(file, apiKey = "") {
  const cleanKey = String(apiKey || "").trim();
  if (!cleanKey) {
    throw new Error("Configure sua chave da API Gemini antes de usar o OCR.");
  }
  if (!ALLOWED_MIMES.includes(file.type)) {
    throw new Error(`Formato não suportado (${file.type || "desconhecido"}). Use PDF, JPG ou PNG.`);
  }
  if (file.size <= 0 || file.size > MAX_FILE_BYTES) {
    throw new Error("O arquivo deve ter entre 1 byte e 6 MB.");
  }

  const base64 = await readFileAsBase64(file);
  try {
    return await callGeminiOcr(PRIMARY_MODEL, file.type, base64, cleanKey);
  } catch (err) {
    // Only fail over on transient overload/rate-limit/server errors, never on auth/invalid key/bad request.
    const status = Number(err?.status || 0);
    const isTransient = status === 429 || status === 503 || status === 504;
    if (!isTransient) throw err;
    return await callGeminiOcr(FALLBACK_MODEL, file.type, base64, cleanKey);
  }
}

export function openOcrUploadModal(_modalRoot, onExtracted, showToast) {
  document.getElementById("ocr-modal-overlay")?.remove();
  const overlay = document.createElement("div");
  overlay.id = "ocr-modal-overlay";
  overlay.className = "modal-backdrop";
  overlay.style.zIndex = "150";
  overlay.setAttribute("role", "dialog");
  overlay.setAttribute("aria-modal", "true");
  document.body.appendChild(overlay);

  const renderModal = () => {
    const savedKey = (localStorage.getItem(OCR_KEY_STORAGE) || "").trim();
    overlay.innerHTML = `<div class="modal" style="max-width:480px;">
      <div class="modal-header">
        <h3>Leitura Inteligente por OCR</h3>
        <button type="button" class="btn btn-outline btn-sm" id="ocr-close">Fechar</button>
      </div>
      <div class="modal-body" style="display:grid;gap:14px;">
        <div style="font-size:13px;color:var(--text-muted);">
          Envie a foto ou PDF de um documento (RG, CNH, CPF, Comprovante de Renda/Residência ou Ficha Cadastral) para preenchimento automático via <strong>gemini-3.5-flash-lite</strong>.
        </div>
        <div id="ocr-error" class="status-banner error hidden" role="alert"></div>
        <label class="dropzone" for="ocr-file-picker">
          <strong style="color:var(--navy);">Clique para selecionar o arquivo</strong>
          <span style="font-size:12px;color:var(--text-subtle);">Suporta JPG, PNG ou PDF (até 6 MB)</span>
        </label>
        <input id="ocr-file-picker" type="file" accept="application/pdf,image/jpeg,image/png" class="hidden" />
        <div id="ocr-progress" class="hidden" style="text-align:center;padding:14px;color:var(--cerulean);font-weight:600;">
          Processando OCR e extraindo dados...
        </div>
        <details id="ocr-key-details" ${savedKey ? "" : "open"} style="border-top:1px solid var(--border);padding-top:10px;">
          <summary style="cursor:pointer;font-size:12.5px;font-weight:600;color:var(--navy);">Chave da API Gemini (${savedKey ? "configurada neste navegador" : "necessária"})</summary>
          <div style="display:grid;gap:8px;margin-top:8px;">
            <input id="ocr-api-key-input" type="password" placeholder="Cole sua chave da API Gemini" autocomplete="off" />
            <div style="display:flex;gap:8px;">
              <button type="button" class="btn btn-primary btn-sm" id="ocr-save-key">Salvar chave</button>
              ${savedKey ? `<button type="button" class="btn btn-danger btn-sm" id="ocr-clear-key">Remover</button>` : ""}
            </div>
            <span style="font-size:11.5px;color:var(--text-subtle);">A chave fica salva apenas neste navegador e é enviada somente no cabeçalho da requisição.</span>
          </div>
        </details>
      </div>
      <div class="modal-footer">
        <button type="button" class="btn btn-outline" id="ocr-cancel">Cancelar</button>
      </div>
    </div>`;

    const close = () => {
      overlay.remove();
    };

    const setError = (msg) => {
      const el = overlay.querySelector("#ocr-error");
      if (!el) return;
      if (!msg) {
        el.classList.add("hidden");
        el.textContent = "";
        return;
      }
      el.textContent = msg;
      el.classList.remove("hidden");
    };

    overlay.querySelector("#ocr-close")?.addEventListener("click", close);
    overlay.querySelector("#ocr-cancel")?.addEventListener("click", close);

    overlay.querySelector("#ocr-save-key")?.addEventListener("click", () => {
      const val = (overlay.querySelector("#ocr-api-key-input")?.value || "").trim();
      if (val.length < 10) {
        setError("Informe uma chave da API Gemini válida.");
        return;
      }
      localStorage.setItem(OCR_KEY_STORAGE, val);
      setError("");
      const details = overlay.querySelector("#ocr-key-details");
      if (details) details.open = false;
      showToast("Chave da API Gemini salva neste navegador.");
    });

    overlay.querySelector("#ocr-clear-key")?.addEventListener("click", () => {
      localStorage.removeItem(OCR_KEY_STORAGE);
      showToast("Chave removida deste navegador.");
      renderModal();
    });

    const fileInput = overlay.querySelector("#ocr-file-picker");
    fileInput?.addEventListener("change", async (e) => {
      const file = e.target.files?.[0];
      e.target.value = "";
      if (!file) return;
      setError("");
      const progress = overlay.querySelector("#ocr-progress");
      if (progress) progress.classList.remove("hidden");
      fileInput.disabled = true;

      try {
        const apiKey = (localStorage.getItem(OCR_KEY_STORAGE) || "").trim();
        const result = await extractDocumentOcr(file, apiKey);
        close();
        showToast("OCR concluído! Dados preenchidos com sucesso.");
        onExtracted(result, file);
      } catch (err) {
        if (progress) progress.classList.add("hidden");
        fileInput.disabled = false;
        const msg = err?.message || "tente novamente";
        setError(`Erro no OCR: ${msg}`);
        showToast(`Erro no OCR: ${msg}`);
      }
    });
  };

  renderModal();
}
