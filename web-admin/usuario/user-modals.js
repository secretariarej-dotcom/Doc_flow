import {
  escapeHtml,
  safeSigImg,
  formatBrl,
  parseNumber,
  todayPtBr,
  maskCpfOrCnpj,
  maskCep,
  maskPhone,
  lookupViaCep,
  openSignaturePadDialog,
} from "./user-helpers.js?v=20261227u1";
import { openOcrUploadModal } from "../ocr-helper.js?v=20261228c";

const ATTACHED_DOCS = [
  "Documentos de Identidade",
  "CPF",
  "Comprovante de residência",
  "Certidão de estado civil",
  "Comprovante de Renda",
  "Extrato de FGTS",
  "Carteira de trabalho",
  "Declaração de Imposto de Renda",
];

function attr(v) {
  return String(v ?? "")
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

export function createUserModals(ctx) {
  const { state, $, modalRoot, teamCol, teamDoc, addDoc, updateDoc, serverTimestamp, showToast } = ctx;

  const cleanMap = (obj) => {
    const out = {};
    Object.entries(obj || {}).forEach(([k, v]) => {
      if (v === undefined) return;
      if (typeof v === "number" && !Number.isFinite(v)) return;
      if (Array.isArray(v)) {
        out[k] = v.map((item) => (item && typeof item === "object" ? cleanMap(item) : item)).filter((item) => item !== undefined);
      } else if (v && typeof v === "object") {
        out[k] = cleanMap(v);
      } else {
        out[k] = v;
      }
    });
    return out;
  };

  function openShell(title, bodyHtml, onSubmit) {
    modalRoot.innerHTML = `<div class="modal">
      <div class="modal-header">
        <h3>${escapeHtml(title)}</h3>
        <button type="button" class="btn btn-outline btn-sm" id="um-close">Fechar</button>
      </div>
      <form id="um-form" novalidate style="display:flex;flex-direction:column;min-height:0;flex:1;">
        <div class="modal-body">
          <div id="um-error" class="status-banner error hidden" role="alert"></div>
          ${bodyHtml}
        </div>
        <div class="modal-footer">
          <button type="button" class="btn btn-outline" id="um-cancel">Cancelar</button>
          <button type="submit" class="btn btn-primary" id="um-submit">Salvar</button>
        </div>
      </form>
    </div>`;
    modalRoot.classList.remove("hidden");
    const close = () => { modalRoot.classList.add("hidden"); modalRoot.innerHTML = ""; };
    const setErr = (msg) => {
      const el = modalRoot.querySelector("#um-error");
      if (!el) return;
      if (!msg) {
        el.classList.add("hidden");
        el.textContent = "";
        return;
      }
      el.textContent = msg;
      el.classList.remove("hidden");
      el.scrollIntoView({ behavior: "smooth", block: "nearest" });
    };
    modalRoot.querySelector("#um-close")?.addEventListener("click", close);
    modalRoot.querySelector("#um-cancel")?.addEventListener("click", close);
    modalRoot.querySelector("#um-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      setErr("");
      const btn = modalRoot.querySelector("#um-submit");
      if (btn) { btn.disabled = true; btn.textContent = "Salvando..."; }
      try {
        await onSubmit(close);
      } catch (err) {
        const msg = `Erro ao salvar: ${err?.message || "verifique os dados"}`;
        setErr(msg);
        showToast(msg);
      } finally {
        if (btn && document.body.contains(btn)) {
          btn.disabled = false;
          btn.textContent = "Salvar";
        }
      }
    });
    return close;
  }

  function openClientModal(existing = null) {
    let clientSource = existing?.source || "MANUAL";
    const c = { personType: "PF", source: clientSource, syncStatus: "SYNCED", ...(existing || {}) };
    openShell(existing ? "Editar Cliente" : "Novo Cliente", `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
        <span style="font-size:12.5px;color:var(--text-muted);">Preencha manualmente ou use IA para extrair dados de RG, CNH ou CPF.</span>
        <button type="button" class="btn btn-primary btn-sm" id="uc-ocr-btn">🤖 Ler com OCR</button>
      </div>
      <div class="form-grid">
        <label class="field">Tipo
          <select id="uc-type">
            <option value="PF" ${c.personType === "PF" ? "selected" : ""}>Pessoa Física (PF)</option>
            <option value="PJ" ${c.personType === "PJ" ? "selected" : ""}>Pessoa Jurídica (PJ)</option>
          </select>
        </label>
        <label class="field">CPF / CNPJ
          <input id="uc-doc" value="${attr(c.documentNumber || "")}" placeholder="000.000.000-00" />
        </label>
        <label class="field">Nome completo / Razão social *
          <input id="uc-name" required value="${attr(c.name || "")}" />
        </label>
        <label class="field">RG / IE
          <input id="uc-rg" value="${attr(c.rgOrStateReg || "")}" />
        </label>
        <label class="field">Telefone / WhatsApp
          <input id="uc-phone" value="${attr(c.phone || "")}" placeholder="(11) 99999-9999" />
        </label>
        <label class="field">E-mail
          <input id="uc-email" type="email" value="${attr(c.email || "")}" />
        </label>
        <label class="field">CEP (preenche endereço)
          <div style="display:flex;gap:6px;">
            <input id="uc-cep" value="${attr(c.zipCode || "")}" placeholder="00000-000" />
            <button type="button" class="btn btn-outline btn-sm" id="uc-cep-btn">Buscar</button>
          </div>
        </label>
        <label class="field">Cidade / UF
          <input id="uc-city" value="${attr(c.city || "")}" placeholder="São Paulo" />
        </label>
        <label class="field">Endereço
          <input id="uc-street" value="${attr(c.street || "")}" />
        </label>
        <label class="field">Número / Complemento
          <input id="uc-num" value="${attr(c.number || "")}" />
        </label>
        <label class="field">Bairro
          <input id="uc-neigh" value="${attr(c.neighborhood || "")}" />
        </label>
        <label class="field">UF
          <input id="uc-state" maxlength="2" value="${attr(c.state || "")}" />
        </label>
      </div>
      <label class="field">Observações
        <textarea id="uc-notes" rows="2">${escapeHtml(c.notes || "")}</textarea>
      </label>
    `, async (close) => {
      const payload = {
        personType: $("#uc-type").value,
        name: $("#uc-name").value.trim().slice(0, 160),
        documentNumber: $("#uc-doc").value.trim().slice(0, 32),
        rgOrStateReg: $("#uc-rg").value.trim().slice(0, 60),
        phone: $("#uc-phone").value.trim().slice(0, 40),
        email: $("#uc-email").value.trim().slice(0, 160),
        zipCode: $("#uc-cep").value.trim().slice(0, 20),
        street: $("#uc-street").value.trim().slice(0, 200),
        number: $("#uc-num").value.trim().slice(0, 30),
        neighborhood: $("#uc-neigh").value.trim().slice(0, 100),
        city: $("#uc-city").value.trim().slice(0, 100),
        state: $("#uc-state").value.trim().toUpperCase().slice(0, 40),
        notes: $("#uc-notes").value.trim().slice(0, 2000),
        source: clientSource,
        syncStatus: "SYNCED",
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("clients", existing.id), payload);
      } else {
        await addDoc(teamCol("clients"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Cliente salvo!");
    });

    $("#uc-doc")?.addEventListener("input", (e) => { e.target.value = maskCpfOrCnpj(e.target.value); });
    $("#uc-phone")?.addEventListener("input", (e) => { e.target.value = maskPhone(e.target.value); });
    $("#uc-cep")?.addEventListener("input", (e) => { e.target.value = maskCep(e.target.value); });
    $("#uc-cep-btn")?.addEventListener("click", async () => {
      const r = await lookupViaCep($("#uc-cep").value);
      if (r.error) return showToast(r.error);
      $("#uc-street").value = r.street;
      $("#uc-neigh").value = r.neighborhood;
      $("#uc-city").value = r.city;
      $("#uc-state").value = r.state;
      $("#uc-cep").value = r.zipCode;
    });
    $("#uc-ocr-btn")?.addEventListener("click", () => {
      openOcrUploadModal(modalRoot, (res, file) => {
        clientSource = "OCR";
        if ($("#uc-name") && res.name) $("#uc-name").value = res.name;
        if ($("#uc-doc") && res.documentNumber) $("#uc-doc").value = res.documentNumber;
        if ($("#uc-rg") && res.rgOrStateReg) $("#uc-rg").value = res.rgOrStateReg;
        if ($("#uc-phone") && res.phone) $("#uc-phone").value = res.phone;
        if ($("#uc-email") && res.email) $("#uc-email").value = res.email;
        if ($("#uc-cep") && res.zipCode) $("#uc-cep").value = res.zipCode;
        if ($("#uc-street") && res.street) $("#uc-street").value = res.street;
        if ($("#uc-num") && res.number) $("#uc-num").value = res.number;
        if ($("#uc-neigh") && res.neighborhood) $("#uc-neigh").value = res.neighborhood;
        if ($("#uc-city") && res.city) $("#uc-city").value = res.city;
        if ($("#uc-state") && res.state) $("#uc-state").value = res.state;
        ctx.onOcrExtracted?.(res, file, "CLIENT");
      }, showToast);
    });
  }

  function openProposalModal(existing = null, seed = {}) {
    const p = {
      proposalNumber: `PROP-2026-${String(state.proposals.length + 1).padStart(3, "0")}`,
      proposalDate: todayPtBr(),
      validityDays: 15,
      status: "ENVIADA",
      discount: 0,
      items: [{ description: "Sinal / Ato", quantity: 1, unitPrice: 0, dueDate: todayPtBr() }],
      ...seed,
      ...(existing || {}),
    };
    const firstItem = (p.items && p.items[0]) || { description: "Sinal / Ato", quantity: 1, unitPrice: p.totalValue || 0, dueDate: todayPtBr() };

    openShell(existing ? "Editar Proposta" : "Nova Proposta", `
      <div class="form-grid">
        <label class="field">Nº da Proposta *
          <input id="up-num" required value="${attr(p.proposalNumber || "")}" />
        </label>
        <label class="field">Data
          <input id="up-date" value="${attr(p.proposalDate || todayPtBr())}" />
        </label>
        <label class="field">Cliente *
          <input id="up-client" required value="${attr(p.clientName || "")}" />
        </label>
        <label class="field">CPF / CNPJ
          <input id="up-doc" value="${attr(p.clientDocument || "")}" />
        </label>
        <label class="field">Empreendimento *
          <input id="up-ent" required value="${attr(p.enterprise || p.title || "")}" />
        </label>
        <label class="field">Unidade / Torre
          <input id="up-unit" value="${attr(p.unit || "")}" placeholder="Ex.: 402" />
        </label>
        <label class="field">Valor da Proposta (R$) *
          <input id="up-total" type="number" step="0.01" min="0" value="${Number(p.totalValue || 0)}" />
        </label>
        <label class="field">Desconto (R$)
          <input id="up-disc" type="number" step="0.01" min="0" value="${Number(p.discount || 0)}" />
        </label>
        <label class="field">Telefone / WhatsApp
          <input id="up-phone" value="${attr(p.proponent1?.phone || "")}" />
        </label>
        <label class="field">E-mail
          <input id="up-email" type="email" value="${attr(p.proponent1?.email || "")}" />
        </label>
        <label class="field">Validade (dias)
          <input id="up-valid" type="number" min="1" max="365" value="${Number(p.validityDays || 15)}" />
        </label>
        <label class="field">Status
          <select id="up-status">
            ${["RASCUNHO", "ENVIADA", "APROVADA", "RECUSADA"].map((s) => `<option value="${s}" ${p.status === s ? "selected" : ""}>${s}</option>`).join("")}
          </select>
        </label>
      </div>
      <label class="field">Condições de pagamento
        <input id="up-terms" value="${attr(p.paymentTerms || firstItem.description || "Conforme fluxo")}" />
      </label>
      <label class="field">Observações
        <textarea id="up-notes" rows="2">${escapeHtml(p.notes || "")}</textarea>
      </label>
    `, async (close) => {
      const total = Math.max(0, parseNumber($("#up-total").value));
      const disc = Math.max(0, parseNumber($("#up-disc").value));
      const subtotal = total + disc;
      const ent = $("#up-ent").value.trim().slice(0, 160);
      const unit = $("#up-unit").value.trim().slice(0, 60);
      const clientName = $("#up-client").value.trim().slice(0, 160);
      const payload = {
        proposalNumber: $("#up-num").value.trim().slice(0, 40),
        proposalDate: $("#up-date").value.trim().slice(0, 30),
        clientId: String(p.clientId || "").slice(0, 128),
        clientName,
        clientDocument: $("#up-doc").value.trim().slice(0, 32),
        title: `${ent}${unit ? ` — Unid. ${unit}` : ""}`.slice(0, 200),
        enterprise: ent,
        unit,
        broker1: p.broker1 || String(state.user.displayName || "").slice(0, 120),
        proponent1: {
          ...(p.proponent1 || {}),
          fullName: clientName,
          cpf: $("#up-doc").value.trim().slice(0, 32),
          phone: $("#up-phone").value.trim().slice(0, 40),
          email: $("#up-email").value.trim().slice(0, 160),
        },
        items: [{ description: $("#up-terms").value.trim().slice(0, 80) || "Valor da proposta", quantity: 1, unitPrice: subtotal, dueDate: $("#up-date").value.trim().slice(0, 30) }],
        subtotal,
        discount: disc,
        totalValue: total,
        paymentTerms: $("#up-terms").value.trim().slice(0, 200),
        validityDays: Math.min(365, Math.max(1, parseInt($("#up-valid").value, 10) || 15)),
        status: $("#up-status").value,
        notes: $("#up-notes").value.trim().slice(0, 2000),
        syncStatus: "SYNCED",
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("proposals", existing.id), payload);
      } else {
        await addDoc(teamCol("proposals"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Proposta salva!");
    });
    $("#up-doc")?.addEventListener("input", (e) => { e.target.value = maskCpfOrCnpj(e.target.value); });
    $("#up-phone")?.addEventListener("input", (e) => { e.target.value = maskPhone(e.target.value); });
  }

  function openFormModal(existing = null, seed = {}) {
    const f = {
      personType: "PF",
      status: "PENDENTE",
      attachedDocs: [],
      buyer1: {},
      buyer2: {},
      creditAnalysis: {},
      ...seed,
      ...(existing || {}),
    };
    let sig1 = f.signatureBuyer1Base64 || "";
    let sig2 = f.signatureBuyer2Base64 || "";
    const ca = f.creditAnalysis || {};

    const renderSigSlots = () => {
      const s1 = $("#uf-sig1-preview");
      const s2 = $("#uf-sig2-preview");
      if (s1) s1.innerHTML = sig1 ? safeSigImg(sig1) : `<span style="font-size:12px;color:#64748b;">Não assinada</span>`;
      if (s2) s2.innerHTML = sig2 ? safeSigImg(sig2) : `<span style="font-size:12px;color:#64748b;">Opcional</span>`;
    };

    const formContent = () => `
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
        <span style="font-size:12.5px;color:var(--text-muted);">Preencha manualmente ou use IA para extrair dados da ficha ou RG.</span>
        <button type="button" class="btn btn-primary btn-sm" id="uf-ocr-btn">🤖 Ler com OCR</button>
      </div>
      <div class="section-title">01 • Primeiro Proponente</div>
      <div class="form-grid">
        <label class="field">Nome completo *
          <input id="uf-name" required value="${attr(f.fullNameOrCompany || f.buyer1?.fullName || "")}" />
        </label>
        <label class="field">CPF / CNPJ
          <input id="uf-cpf" value="${attr(f.cpfOrCnpj || f.buyer1?.cpf || "")}" />
        </label>
        <label class="field">RG
          <input id="uf-rg" value="${attr(f.rgOrIe || f.buyer1?.rg || "")}" />
        </label>
        <label class="field">Estado Civil
          <select id="uf-marital">
            ${["Solteiro(a)", "Casado(a)", "União Estável", "Divorciado(a)", "Viúvo(a)"].map((m) => `<option value="${m}" ${(f.buyer1?.maritalStatus || f.maritalStatusOrTaxRegime) === m ? "selected" : ""}>${m}</option>`).join("")}
          </select>
        </label>
        <label class="field">Celular / WhatsApp
          <input id="uf-phone" value="${attr(f.phone || f.buyer1?.mobilePhone || "")}" />
        </label>
        <label class="field">E-mail
          <input id="uf-email" type="email" value="${attr(f.email || f.buyer1?.email || "")}" />
        </label>
        <label class="field">Profissão
          <input id="uf-prof" value="${attr(f.professionOrLegalNature || f.buyer1?.profession || "")}" />
        </label>
        <label class="field">Renda Bruta (R$)
          <input id="uf-income" value="${attr(f.monthlyIncomeOrRevenue || f.buyer1?.formalGrossIncome || "")}" />
        </label>
      </div>

      <div class="section-title">02 • Segundo Proponente (Opcional)</div>
      <div class="form-grid">
        <label class="field">Nome completo
          <input id="uf-b2-name" value="${attr(f.buyer2?.fullName || "")}" />
        </label>
        <label class="field">CPF
          <input id="uf-b2-cpf" value="${attr(f.buyer2?.cpf || "")}" />
        </label>
      </div>

      <div class="section-title">03 • Imóvel e Valores da Operação</div>
      <div class="form-grid">
        <label class="field">Empreendimento / Endereço
          <input id="uf-ent" value="${attr(ca.propertyAddress || f.enterprise || "")}" />
        </label>
        <label class="field">Unidade / Complemento
          <input id="uf-unit" value="${attr(ca.propertyComplement || f.unit || "")}" />
        </label>
        <label class="field">Entrada (Rec. Próprios) R$
          <input id="uf-down" value="${attr(ca.downPayment || "")}" placeholder="0,00" />
        </label>
        <label class="field">FGTS a utilizar R$
          <input id="uf-fgts" value="${attr(ca.fgtsAmount || "")}" placeholder="0,00" />
        </label>
        <label class="field">Valor do Financiamento R$
          <input id="uf-fin" value="${attr(ca.financingAmount || "")}" placeholder="0,00" />
        </label>
        <label class="field">Valor de Venda (2+4+5) R$
          <input id="uf-sale" readonly value="${attr(ca.saleValue || "")}" style="background:#f1f5f9;font-weight:700;" />
        </label>
        <label class="field">Prazo (anos)
          <input id="uf-term" value="${attr(ca.termYears || "35")}" />
        </label>
        <label class="field">Amortização
          <select id="uf-amort">
            <option value="SAC" ${ca.amortizationSystem !== "Tabela Price" ? "selected" : ""}>SAC</option>
            <option value="Tabela Price" ${ca.amortizationSystem === "Tabela Price" ? "selected" : ""}>Tabela Price</option>
          </select>
        </label>
      </div>

      <div class="section-title">04 • Documentos Disponíveis</div>
      <div class="check-grid">
        ${ATTACHED_DOCS.map((doc) => `<label class="check-item"><input type="checkbox" name="uf-doccheck" value="${attr(doc)}" ${(f.attachedDocs || []).includes(doc) ? "checked" : ""} />${escapeHtml(doc)}</label>`).join("")}
      </div>

      <div class="section-title">05 • Assinaturas na Tela</div>
      <div class="form-grid">
        <div class="card" style="margin:0;padding:12px;">
          <strong style="font-size:12.5px;">1º Proponente</strong>
          <div id="uf-sig1-preview" style="margin:8px 0;"></div>
          <button type="button" class="btn btn-outline btn-sm btn-block" id="uf-sig1-btn">Assinar na tela</button>
        </div>
        <div class="card" style="margin:0;padding:12px;">
          <strong style="font-size:12.5px;">2º Proponente</strong>
          <div id="uf-sig2-preview" style="margin:8px 0;"></div>
          <button type="button" class="btn btn-outline btn-sm btn-block" id="uf-sig2-btn">Assinar na tela</button>
        </div>
      </div>

      <label class="field">Observações
        <textarea id="uf-obs" rows="2">${escapeHtml(f.observations || "")}</textarea>
      </label>
    `;

    const calcTotal = () => {
      const total = parseNumber($("#uf-down").value) + parseNumber($("#uf-fgts").value) + parseNumber($("#uf-fin").value);
      if (total > 0) $("#uf-sale").value = total.toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
    };

    // Note: Signature pad uses the same modalRoot, so capture snapshot before switching to pad
    const open = (snapshot = null) => {
      openShell(existing ? "Editar Ficha Cadastral" : "Nova Ficha Cadastral", formContent(), async (close) => {
        const name = $("#uf-name").value.trim().slice(0, 160);
        if (!name) {
          $("#uf-name")?.focus();
          throw new Error("Informe o nome completo do 1º proponente.");
        }
        if (sig1.length > 60000 || sig2.length > 60000) {
          throw new Error("Uma das assinaturas excede o tamanho permitido. Limpe e assine novamente.");
        }
        const cpf = $("#uf-cpf").value.trim().slice(0, 32);
        const checkedDocs = Array.from(modalRoot.querySelectorAll("input[name='uf-doccheck']:checked")).map((i) => String(i.value)).slice(0, 16);
        const nextCa = cleanMap({
          ...ca,
          propertyAddress: $("#uf-ent").value.trim(),
          propertyComplement: $("#uf-unit").value.trim(),
          downPayment: $("#uf-down").value.trim(),
          fgtsAmount: $("#uf-fgts").value.trim(),
          financingAmount: $("#uf-fin").value.trim(),
          saleValue: $("#uf-sale").value.trim(),
          termYears: $("#uf-term").value.trim(),
          amortizationSystem: $("#uf-amort").value,
          willUseFgts: parseNumber($("#uf-fgts").value) > 0 ? "Sim" : "Não",
          signatureDate: todayPtBr(),
        });
        const VALID_FORM_STATUSES = ["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"];
        const safeStatus = VALID_FORM_STATUSES.includes(existing?.status) ? existing.status : "PENDENTE";
        const payload = {
          personType: f.personType === "PJ" ? "PJ" : "PF",
          clientId: String(f.clientId || "").slice(0, 128),
          fullNameOrCompany: name,
          cpfOrCnpj: cpf,
          rgOrIe: $("#uf-rg").value.trim().slice(0, 60),
          maritalStatusOrTaxRegime: $("#uf-marital").value.slice(0, 80),
          professionOrLegalNature: $("#uf-prof").value.trim().slice(0, 120),
          email: $("#uf-email").value.trim().slice(0, 160),
          phone: $("#uf-phone").value.trim().slice(0, 40),
          monthlyIncomeOrRevenue: $("#uf-income").value.trim().slice(0, 60),
          enterprise: $("#uf-ent").value.trim().slice(0, 160),
          unit: $("#uf-unit").value.trim().slice(0, 60),
          brokerName: String(f.brokerName || state.user.displayName || "").trim().slice(0, 120),
          buyer1: cleanMap({
            ...(f.buyer1 || {}),
            fullName: name,
            cpf,
            rg: $("#uf-rg").value.trim(),
            maritalStatus: $("#uf-marital").value,
            mobilePhone: $("#uf-phone").value.trim(),
            email: $("#uf-email").value.trim(),
            profession: $("#uf-prof").value.trim(),
            formalGrossIncome: $("#uf-income").value.trim(),
          }),
          buyer2: cleanMap({
            ...(f.buyer2 || {}),
            fullName: $("#uf-b2-name").value.trim(),
            cpf: $("#uf-b2-cpf").value.trim(),
          }),
          creditAnalysis: nextCa,
          attachedDocs: checkedDocs,
          observations: $("#uf-obs").value.trim().slice(0, 2000),
          signatureBuyer1Base64: sig1,
          signatureBuyer2Base64: sig2,
          status: safeStatus,
          syncStatus: "SYNCED",
          updatedAt: serverTimestamp(),
        };
        if (existing) {
          await updateDoc(teamDoc("registrationForms", existing.id), payload);
        } else {
          await addDoc(teamCol("registrationForms"), {
            ...payload,
            userId: state.user.uid,
            createdByEmail: String(state.user.email || "").toLowerCase().slice(0, 160),
            createdByName: String(state.user.displayName || "").slice(0, 120),
            createdAt: serverTimestamp(),
          });
        }
        close();
        showToast("Ficha cadastral salva!");
      });

      if (snapshot) {
        Object.entries(snapshot).forEach(([id, val]) => {
          const el = $(id);
          if (el) el.value = val;
        });
      }
      renderSigSlots();
      $("#uf-cpf")?.addEventListener("input", (e) => { e.target.value = maskCpfOrCnpj(e.target.value); });
      $("#uf-b2-cpf")?.addEventListener("input", (e) => { e.target.value = maskCpfOrCnpj(e.target.value); });
      $("#uf-phone")?.addEventListener("input", (e) => { e.target.value = maskPhone(e.target.value); });
      ["#uf-down", "#uf-fgts", "#uf-fin"].forEach((sel) => $(sel)?.addEventListener("input", calcTotal));

      const takeSnapshot = () => ({
        "#uf-name": $("#uf-name").value,
        "#uf-cpf": $("#uf-cpf").value,
        "#uf-rg": $("#uf-rg").value,
        "#uf-marital": $("#uf-marital").value,
        "#uf-phone": $("#uf-phone").value,
        "#uf-email": $("#uf-email").value,
        "#uf-prof": $("#uf-prof").value,
        "#uf-income": $("#uf-income").value,
        "#uf-b2-name": $("#uf-b2-name").value,
        "#uf-b2-cpf": $("#uf-b2-cpf").value,
        "#uf-ent": $("#uf-ent").value,
        "#uf-unit": $("#uf-unit").value,
        "#uf-down": $("#uf-down").value,
        "#uf-fgts": $("#uf-fgts").value,
        "#uf-fin": $("#uf-fin").value,
        "#uf-sale": $("#uf-sale").value,
        "#uf-term": $("#uf-term").value,
        "#uf-amort": $("#uf-amort").value,
        "#uf-obs": $("#uf-obs").value,
      });

      $("#uf-sig1-btn")?.addEventListener("click", () => {
        const snap = takeSnapshot();
        openSignaturePadDialog("Assinatura do 1º Proponente", modalRoot, (b64) => {
          sig1 = b64;
          open(snap);
        });
      });
      $("#uf-sig2-btn")?.addEventListener("click", () => {
        const snap = takeSnapshot();
        openSignaturePadDialog("Assinatura do 2º Proponente", modalRoot, (b64) => {
          sig2 = b64;
          open(snap);
        });
      });
      $("#uf-ocr-btn")?.addEventListener("click", () => {
        openOcrUploadModal(modalRoot, (res, file) => {
          if ($("#uf-name") && res.name) $("#uf-name").value = res.name;
          if ($("#uf-cpf") && res.documentNumber) $("#uf-cpf").value = res.documentNumber;
          if ($("#uf-rg") && res.rgOrStateReg) $("#uf-rg").value = res.rgOrStateReg;
          if ($("#uf-phone") && res.phone) $("#uf-phone").value = res.phone;
          if ($("#uf-email") && res.email) $("#uf-email").value = res.email;
          if ($("#uf-income") && res.monthlyIncome) $("#uf-income").value = res.monthlyIncome;
          if ($("#uf-ent") && res.enterprise) $("#uf-ent").value = res.enterprise;
          if ($("#uf-unit") && res.unit) $("#uf-unit").value = res.unit;
          ctx.onOcrExtracted?.(res, file, "FORM");
        }, showToast);
      });
    };

    open();
  }

  function printProposal(p) {
    $("#print-area").innerHTML = `<div class="pdf-page">
      <div class="pdf-header">
        <img src="../assets/logo_rej_imoveis.png" alt="R&amp;J Imóveis" />
        <div>
          <strong style="font-size:15px;">PROPOSTA COMERCIAL — R&amp;J IMÓVEIS</strong>
          <div style="font-size:10px;color:#475569;">Nº ${escapeHtml(p.proposalNumber)} • Data: ${escapeHtml(p.proposalDate || todayPtBr())}</div>
        </div>
      </div>
      <div class="pdf-sec">DADOS DO CLIENTE E IMÓVEL</div>
      <div class="pdf-grid">
        <div class="pdf-box"><span>Cliente</span><strong>${escapeHtml(p.clientName)}</strong></div>
        <div class="pdf-box"><span>CPF/CNPJ</span><strong>${escapeHtml(p.clientDocument || "—")}</strong></div>
        <div class="pdf-box"><span>Empreendimento</span><strong>${escapeHtml(p.enterprise || p.title || "—")}</strong></div>
        <div class="pdf-box"><span>Unidade</span><strong>${escapeHtml(p.unit || "—")}</strong></div>
      </div>
      <div class="pdf-sec">RESUMO FINANCEIRO</div>
      <div class="pdf-grid">
        <div class="pdf-box"><span>Subtotal</span><strong>${formatBrl(p.subtotal || p.totalValue)}</strong></div>
        <div class="pdf-box"><span>Desconto</span><strong>${formatBrl(p.discount || 0)}</strong></div>
        <div class="pdf-box"><span>Valor Total</span><strong>${formatBrl(p.totalValue)}</strong></div>
        <div class="pdf-box"><span>Validade</span><strong>${escapeHtml(String(p.validityDays || 15))} dias</strong></div>
      </div>
      <div class="pdf-sec">CONDIÇÕES E OBSERVAÇÕES</div>
      <div class="pdf-box" style="min-height:48px;">${escapeHtml(p.paymentTerms || "—")}<br/>${escapeHtml(p.notes || "")}</div>
      <div class="pdf-sigs">
        <div>${safeSigImg(p.signatureProponent1Base64)}<div>PROPONENTE</div></div>
        <div>${safeSigImg(p.signatureBrokerBase64)}<div>CORRETOR(A)</div></div>
      </div>
    </div>`;
    window.print();
  }

  function printForm(f) {
    const ca = f.creditAnalysis || {};
    $("#print-area").innerHTML = `<div class="pdf-page">
      <div class="pdf-header">
        <img src="../assets/logo_rej_imoveis.png" alt="R&amp;J Imóveis" />
        <div>
          <strong style="font-size:15px;">FICHA CADASTRAL — R&amp;J IMÓVEIS</strong>
          <div style="font-size:10px;color:#475569;">Financiamento Imobiliário</div>
        </div>
      </div>
      <div class="pdf-sec">01 • PRIMEIRO PROPONENTE</div>
      <div class="pdf-grid">
        <div class="pdf-box"><span>Nome completo</span><strong>${escapeHtml(f.fullNameOrCompany)}</strong></div>
        <div class="pdf-box"><span>CPF / CNPJ</span><strong>${escapeHtml(f.cpfOrCnpj || "—")}</strong></div>
        <div class="pdf-box"><span>RG</span><strong>${escapeHtml(f.rgOrIe || "—")}</strong></div>
        <div class="pdf-box"><span>Estado Civil</span><strong>${escapeHtml(f.buyer1?.maritalStatus || f.maritalStatusOrTaxRegime || "—")}</strong></div>
        <div class="pdf-box"><span>Telefone</span><strong>${escapeHtml(f.phone || "—")}</strong></div>
        <div class="pdf-box"><span>E-mail</span><strong>${escapeHtml(f.email || "—")}</strong></div>
        <div class="pdf-box"><span>Profissão</span><strong>${escapeHtml(f.professionOrLegalNature || "—")}</strong></div>
        <div class="pdf-box"><span>Renda</span><strong>${escapeHtml(f.monthlyIncomeOrRevenue || "—")}</strong></div>
      </div>
      <div class="pdf-sec">02 • SEGUNDO PROPONENTE</div>
      <div class="pdf-grid">
        <div class="pdf-box"><span>Nome completo</span><strong>${escapeHtml(f.buyer2?.fullName || "—")}</strong></div>
        <div class="pdf-box"><span>CPF</span><strong>${escapeHtml(f.buyer2?.cpf || "—")}</strong></div>
      </div>
      <div class="pdf-sec">03 • VALORES DA OPERAÇÃO</div>
      <div class="pdf-grid">
        <div class="pdf-box"><span>Imóvel</span><strong>${escapeHtml(ca.propertyAddress || f.enterprise || "—")}</strong></div>
        <div class="pdf-box"><span>Unidade</span><strong>${escapeHtml(ca.propertyComplement || f.unit || "—")}</strong></div>
        <div class="pdf-box"><span>Valor de Venda</span><strong>${escapeHtml(ca.saleValue || "—")}</strong></div>
        <div class="pdf-box"><span>Entrada</span><strong>${escapeHtml(ca.downPayment || "—")}</strong></div>
        <div class="pdf-box"><span>FGTS</span><strong>${escapeHtml(ca.fgtsAmount || "—")}</strong></div>
        <div class="pdf-box"><span>Financiamento (${escapeHtml(ca.amortizationSystem || "SAC")})</span><strong>${escapeHtml(ca.financingAmount || "—")}</strong></div>
      </div>
      <div class="pdf-sec">04 • OBSERVAÇÕES</div>
      <div class="pdf-box" style="min-height:48px;">${escapeHtml(f.observations || "—")}</div>
      <div class="pdf-sigs">
        <div>${safeSigImg(f.signatureBuyer1Base64)}<div>1º PROPONENTE</div></div>
        <div>${safeSigImg(f.signatureBuyer2Base64)}<div>2º PROPONENTE</div></div>
      </div>
    </div>`;
    window.print();
  }

  return { openClientModal, openProposalModal, openFormModal, printProposal, printForm };
}
