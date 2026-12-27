const COMMISSION_STATUSES = ["PENDENTE", "FATURADA", "PAGA", "CANCELADA"];
const CONTRACT_TYPES = ["CCV", "FINANCIAMENTO", "PERMUTA", "DISTRATO", "ADITIVO"];
const CONTRACT_STATUSES = ["MINUTA", "EM_CONFERENCIA", "ASSINADO", "REGISTRADO", "CANCELADO"];
const WEBOPAY_CHARGE_TYPES = ["SINAL", "COMISSAO", "ATO", "MENSALIDADE", "INTERMEDIARIA", "REPASSE"];
const WEBOPAY_STATUSES = ["AGUARDANDO", "LINK_ENVIADO", "PAGO", "VENCIDO", "ESTORNADO"];
const SIGNATURE_DOC_TYPES = ["PROPOSTA", "FICHA_CADASTRAL", "CONTRATO", "DISTRATO", "ADITIVO", "OUTRO"];
const SIGNATURE_CHANNELS = ["APP_TELA", "WHATSAPP", "EMAIL", "PRESENCIAL", "CLICKSIGN", "DOCUSIGN"];
const SIGNATURE_STATUSES = ["PENDENTE", "ENVIADO", "ASSINADO", "RECUSADO"];

const LABELS = {
  PENDENTE: "Pendente",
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
  ENVIADO: "Enviado",
  RECUSADO: "Recusado",
  CCV: "CCV",
  FINANCIAMENTO: "Financiamento",
  PERMUTA: "Permuta",
  DISTRATO: "Distrato",
  ADITIVO: "Aditivo",
  SINAL: "Sinal",
  COMISSAO: "Comissão",
  ATO: "Ato",
  MENSALIDADE: "Mensalidade",
  INTERMEDIARIA: "Intermediária",
  REPASSE: "Repasse",
  PROPOSTA: "Proposta",
  FICHA_CADASTRAL: "Ficha Cadastral",
  CONTRATO: "Contrato",
  OUTRO: "Outro",
  APP_TELA: "No App",
  WHATSAPP: "WhatsApp",
  EMAIL: "E-mail",
  PRESENCIAL: "Presencial",
  CLICKSIGN: "ClickSign",
  DOCUSIGN: "DocuSign",
};

export function labelOf(key) {
  return LABELS[String(key || "").toUpperCase()] || String(key || "");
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

function statusSelect(kind, id, options, current) {
  return `<select class="inline-status" data-kind="${kind}" data-id="${escapeAttr(id)}" style="max-width:140px;padding:4px 8px;font-size:12px;">
    ${options.map((opt) => `<option value="${opt}" ${String(current).toUpperCase() === opt ? "selected" : ""}>${labelOf(opt)}</option>`).join("")}
  </select>`;
}

function escapeAttr(v) {
  return String(v ?? "")
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

function makeModalShell(title, bodyHtml, saveLabel = "Salvar") {
  return `<div class="modal" style="max-width:720px;">
    <div class="modal-header">
      <h3>${title}</h3>
      <button type="button" class="btn btn-outline btn-sm" id="sec-modal-close">Fechar</button>
    </div>
    <form id="sec-modal-form" class="modal-body" style="display:grid;gap:12px;">
      ${bodyHtml}
      <div class="modal-footer" style="padding:12px 0 0;border-top:1px solid var(--border);display:flex;justify-content:flex-end;gap:8px;">
        <button type="button" class="btn btn-outline" id="sec-modal-cancel">Cancelar</button>
        <button type="submit" class="btn btn-primary">${saveLabel}</button>
      </div>
    </form>
  </div>`;
}

export function createSecretaryModule(ctx) {
  const {
    state,
    $,
    $$,
    escapeHtml,
    safeSigImg,
    formatBrl,
    parseNumber,
    todayPtBr,
    statusPill,
    teamCol,
    teamDoc,
    addDoc,
    updateDoc,
    deleteDoc,
    serverTimestamp,
    showToast,
    csvCell,
    downloadFile,
  } = ctx;

  function openModalHtml(html, onSubmit) {
    const root = $("#modal-root");
    root.innerHTML = html;
    root.classList.remove("hidden");
    const close = () => {
      root.classList.add("hidden");
      root.innerHTML = "";
    };
    $("#sec-modal-close")?.addEventListener("click", close);
    $("#sec-modal-cancel")?.addEventListener("click", close);
    $("#sec-modal-form")?.addEventListener("submit", async (e) => {
      e.preventDefault();
      try {
        await onSubmit(close);
      } catch (err) {
        showToast(`Erro ao salvar: ${err?.message || "verifique suas permissões"}`);
      }
    });
  }

  function render() {
    const kpiOpenComm = state.commissions
      .filter((c) => c.status === "PENDENTE" || c.status === "FATURADA")
      .reduce((a, c) => a + Number(c.commissionValue || 0), 0);
    const kpiActiveCtr = state.contracts.filter((c) => c.status !== "CANCELADO").length;
    const kpiOpenWp = state.webopayRecords
      .filter((w) => ["AGUARDANDO", "LINK_ENVIADO", "VENCIDO"].includes(w.status))
      .reduce((a, w) => a + Number(w.amount || 0), 0);
    const kpiPendSig = state.signatureRequests.filter((s) => s.status === "PENDENTE" || s.status === "ENVIADO").length;

    const setTxt = (sel, txt) => { const el = $(sel); if (el) el.textContent = txt; };
    setTxt("#kpi-sec-commissions", formatBrl(kpiOpenComm));
    setTxt("#kpi-sec-contracts", String(kpiActiveCtr));
    setTxt("#kpi-sec-webopay", formatBrl(kpiOpenWp));
    setTxt("#kpi-sec-signatures", String(kpiPendSig));

    const badge = $("#nav-count-secretary");
    if (badge) {
      const pendingTotal = kpiPendSig + state.webopayRecords.filter((w) => w.status === "AGUARDANDO" || w.status === "VENCIDO").length;
      badge.textContent = String(pendingTotal);
      badge.classList.toggle("has-items", pendingTotal > 0);
    }

    $$(".subtab-btn").forEach((b) => b.classList.toggle("active", b.dataset.sectab === state.secretaryTab));

    const wrap = $("#secretary-content");
    if (!wrap) return;
    const q = String(state.secretarySearch || "").trim().toLowerCase();
    const newBtn = $("#btn-secretary-new");
    if (newBtn) {
      const btnLabels = {
        cadastro: "+ Nova Ficha",
        proposta: "+ Nova Proposta",
        comissao: "+ Nova Comissão",
        contratos: "+ Novo Contrato",
        webopay: "+ Nova Cobrança",
        assinaturas: "+ Nova Assinatura",
      };
      newBtn.textContent = btnLabels[state.secretaryTab] || "+ Novo";
    }

    if (state.secretaryTab === "cadastro") {
      const forms = state.forms.filter((f) => !q || `${f.fullNameOrCompany} ${f.cpfOrCnpj} ${f.enterprise}`.toLowerCase().includes(q));
      if (!forms.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhuma ficha cadastral encontrada.</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Proponente</th><th>CPF/CNPJ</th><th>Empreendimento</th><th>Corretor</th><th>Status</th><th>Ações</th>
      </tr></thead><tbody>${forms.map((f) => `<tr>
        <td><strong>${escapeHtml(f.fullNameOrCompany)}</strong></td>
        <td class="mono">${escapeHtml(f.cpfOrCnpj || "—")}</td>
        <td>${escapeHtml(f.enterprise || f.creditAnalysis?.propertyAddress || "—")}</td>
        <td>${escapeHtml(f.brokerName || f.createdByName || "—")}</td>
        <td>${statusPill(f.status)}</td>
        <td class="actions-cell">
          <button class="btn btn-outline btn-sm" data-action="edit-form" data-id="${escapeAttr(f.id)}">Abrir</button>
          <button class="btn btn-accent btn-sm" data-action="sec-sig-from-form" data-id="${escapeAttr(f.id)}">Assinatura</button>
        </td>
      </tr>`).join("")}</tbody></table>`;
      return;
    }

    if (state.secretaryTab === "proposta") {
      const props = state.proposals.filter((p) => !q || `${p.proposalNumber} ${p.clientName} ${p.enterprise}`.toLowerCase().includes(q));
      if (!props.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhuma proposta encontrada.</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Nº / Cliente</th><th>Empreendimento</th><th>Valor Total</th><th>Status</th><th>Gerar na Secretaria</th>
      </tr></thead><tbody>${props.map((p) => `<tr>
        <td><strong>${escapeHtml(p.proposalNumber)}</strong><div style="font-size:12px;color:#64748b;">${escapeHtml(p.clientName)}</div></td>
        <td>${escapeHtml([p.enterprise, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • ") || "—")}</td>
        <td class="mono">${formatBrl(p.totalValue)}</td>
        <td>${statusPill(p.status)}</td>
        <td class="actions-cell" style="flex-wrap:wrap;">
          <button class="btn btn-outline btn-sm" data-action="sec-comm-from-prop" data-id="${escapeAttr(p.id)}">Comissão</button>
          <button class="btn btn-outline btn-sm" data-action="sec-ctr-from-prop" data-id="${escapeAttr(p.id)}">Contrato</button>
          <button class="btn btn-outline btn-sm" data-action="sec-wp-from-prop" data-id="${escapeAttr(p.id)}">WeboPay</button>
          <button class="btn btn-accent btn-sm" data-action="sec-sig-from-prop" data-id="${escapeAttr(p.id)}">Assinatura</button>
        </td>
      </tr>`).join("")}</tbody></table>`;
      return;
    }

    if (state.secretaryTab === "comissao") {
      const rows = state.commissions.filter((c) => !q || `${c.clientName} ${c.proposalNumber} ${c.brokerName} ${c.enterprise}`.toLowerCase().includes(q));
      if (!rows.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhuma comissão registrada ainda. Converta uma proposta ou clique em "+ Nova Comissão".</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Cliente / Proposta</th><th>Venda</th><th>Comissão</th><th>Rateio (Corr./Ger./Imob.)</th><th>Previsão</th><th>Status</th><th>Ações</th>
      </tr></thead><tbody>${rows.map((c) => `<tr>
        <td><strong>${escapeHtml(c.clientName)}</strong><div style="font-size:12px;color:#64748b;">${escapeHtml([c.proposalNumber, c.enterprise, c.unit ? `Unid. ${c.unit}` : ""].filter(Boolean).join(" • "))}</div></td>
        <td class="mono">${formatBrl(c.saleValue)}</td>
        <td class="mono"><strong>${formatBrl(c.commissionValue)}</strong><div style="font-size:11px;color:#64748b;">${Number(c.commissionPercent || 0).toFixed(2).replace(".", ",")}%</div></td>
        <td style="font-size:12px;">${formatBrl(c.brokerShare)} / ${formatBrl(c.managerShare)} / ${formatBrl(c.agencyShare)}</td>
        <td>${escapeHtml(c.expectedPayDate || "—")}</td>
        <td>${statusSelect("commission", c.id, COMMISSION_STATUSES, c.status)}</td>
        <td class="actions-cell">
          <button class="btn btn-outline btn-sm" data-action="sec-edit-comm" data-id="${escapeAttr(c.id)}">Editar</button>
          <button class="btn btn-danger btn-sm" data-action="sec-del-comm" data-id="${escapeAttr(c.id)}">Excluir</button>
        </td>
      </tr>`).join("")}</tbody></table>`;
      return;
    }

    if (state.secretaryTab === "contratos") {
      const rows = state.contracts.filter((c) => !q || `${c.contractNumber} ${c.clientName} ${c.enterprise} ${c.contractType}`.toLowerCase().includes(q));
      if (!rows.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhum contrato cadastrado ainda.</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Contrato / Tipo</th><th>Cliente</th><th>Imóvel</th><th>Valor</th><th>Assinatura / Registro</th><th>Status</th><th>Ações</th>
      </tr></thead><tbody>${rows.map((c) => `<tr>
        <td><strong>${escapeHtml(c.contractNumber)}</strong><div style="font-size:12px;color:#64748b;">${escapeHtml(labelOf(c.contractType))}</div></td>
        <td>${escapeHtml(c.clientName)}<div style="font-size:11px;color:#64748b;" class="mono">${escapeHtml(c.clientDocument || "")}</div></td>
        <td>${escapeHtml([c.enterprise, c.unit ? `Unid. ${c.unit}` : ""].filter(Boolean).join(" • ") || "—")}</td>
        <td class="mono">${formatBrl(c.contractValue)}</td>
        <td style="font-size:12px;">Assin.: ${escapeHtml(c.signedDate || "—")}<br/>Reg.: ${escapeHtml(c.registryDate || "—")}</td>
        <td>${statusSelect("contract", c.id, CONTRACT_STATUSES, c.status)}</td>
        <td class="actions-cell">
          <button class="btn btn-outline btn-sm" data-action="sec-sig-from-ctr" data-id="${escapeAttr(c.id)}">Assinar</button>
          <button class="btn btn-outline btn-sm" data-action="sec-edit-ctr" data-id="${escapeAttr(c.id)}">Editar</button>
          <button class="btn btn-danger btn-sm" data-action="sec-del-ctr" data-id="${escapeAttr(c.id)}">Excluir</button>
        </td>
      </tr>`).join("")}</tbody></table>`;
      return;
    }

    if (state.secretaryTab === "webopay") {
      const rows = state.webopayRecords.filter((w) => !q || `${w.referenceCode} ${w.payerName} ${w.proposalNumber}`.toLowerCase().includes(q));
      if (!rows.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhuma cobrança WeboPay registrada ainda.</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Referência / Tipo</th><th>Pagador</th><th>Valor</th><th>Vencimento</th><th>Link WeboPay</th><th>Status</th><th>Ações</th>
      </tr></thead><tbody>${rows.map((w) => {
        const safeLink = isSafeHttpUrl(w.paymentLink) ? w.paymentLink.trim() : "";
        return `<tr>
          <td><strong>${escapeHtml(w.referenceCode)}</strong><div style="font-size:12px;color:#64748b;">${escapeHtml(labelOf(w.chargeType))}</div></td>
          <td>${escapeHtml(w.payerName)}<div style="font-size:11px;color:#64748b;">${escapeHtml(w.payerPhone || w.payerEmail || "")}</div></td>
          <td class="mono"><strong>${formatBrl(w.amount)}</strong></td>
          <td>${escapeHtml(w.dueDate || "—")}${w.paidDate ? `<div style="font-size:11px;color:#065f46;">Pago: ${escapeHtml(w.paidDate)}</div>` : ""}</td>
          <td>${safeLink ? `<a href="${escapeAttr(safeLink)}" target="_blank" rel="noopener noreferrer" class="btn btn-outline btn-sm">Abrir</a>` : "—"}</td>
          <td>${statusSelect("webopay", w.id, WEBOPAY_STATUSES, w.status)}</td>
          <td class="actions-cell">
            <button class="btn btn-accent btn-sm" data-action="sec-wa-wp" data-id="${escapeAttr(w.id)}">WhatsApp</button>
            <button class="btn btn-outline btn-sm" data-action="sec-edit-wp" data-id="${escapeAttr(w.id)}">Editar</button>
            <button class="btn btn-danger btn-sm" data-action="sec-del-wp" data-id="${escapeAttr(w.id)}">Excluir</button>
          </td>
        </tr>`;
      }).join("")}</tbody></table>`;
      return;
    }

    if (state.secretaryTab === "assinaturas") {
      const rows = state.signatureRequests.filter((s) => !q || `${s.documentTitle} ${s.signerName} ${s.documentType}`.toLowerCase().includes(q));
      if (!rows.length) {
        wrap.innerHTML = `<div class="empty-state">Nenhuma solicitação de assinatura cadastrada ainda.</div>`;
        return;
      }
      wrap.innerHTML = `<table><thead><tr>
        <th>Documento</th><th>Signatário</th><th>Canal</th><th>Assinatura</th><th>Status</th><th>Ações</th>
      </tr></thead><tbody>${rows.map((s) => {
        const sig = safeSigImg(s.signatureBase64);
        const safeUrl = isSafeHttpUrl(s.externalUrl) ? s.externalUrl.trim() : "";
        return `<tr>
          <td><strong>${escapeHtml(s.documentTitle)}</strong><div style="font-size:12px;color:#64748b;">${escapeHtml(labelOf(s.documentType))}</div></td>
          <td>${escapeHtml(s.signerName)}<div style="font-size:11px;color:#64748b;">${escapeHtml(s.signerPhone || s.signerEmail || "")}</div></td>
          <td>${escapeHtml(labelOf(s.channel))}${safeUrl ? ` • <a href="${escapeAttr(safeUrl)}" target="_blank" rel="noopener noreferrer">Link</a>` : ""}</td>
          <td>${sig || `<span style="color:#94a3b8;font-size:12px;">Aguardando</span>`}</td>
          <td>${statusSelect("signature", s.id, SIGNATURE_STATUSES, s.status)}</td>
          <td class="actions-cell">
            <button class="btn btn-accent btn-sm" data-action="sec-wa-sig" data-id="${escapeAttr(s.id)}">WhatsApp</button>
            <button class="btn btn-outline btn-sm" data-action="sec-edit-sig" data-id="${escapeAttr(s.id)}">Editar</button>
            <button class="btn btn-danger btn-sm" data-action="sec-del-sig" data-id="${escapeAttr(s.id)}">Excluir</button>
          </td>
        </tr>`;
      }).join("")}</tbody></table>`;
    }
  }

  function openCommissionModal(existing = null, seed = {}) {
    const rec = { status: "PENDENTE", commissionPercent: 5, ...seed, ...(existing || {}) };
    const html = makeModalShell(
      existing ? "Editar Comissão" : "Nova Comissão",
      `<div class="form-grid">
        <label class="field">Cliente *<input id="cm-client" required value="${escapeAttr(rec.clientName || "")}" /></label>
        <label class="field">Nº Proposta<input id="cm-prop" value="${escapeAttr(rec.proposalNumber || "")}" /></label>
        <label class="field">Empreendimento<input id="cm-ent" value="${escapeAttr(rec.enterprise || "")}" /></label>
        <label class="field">Unidade<input id="cm-unit" value="${escapeAttr(rec.unit || "")}" /></label>
        <label class="field">Valor da Venda (R$)<input id="cm-sale" type="number" step="0.01" min="0" value="${Number(rec.saleValue || 0)}" /></label>
        <label class="field">Percentual (%)<input id="cm-pct" type="number" step="0.01" min="0" max="100" value="${Number(rec.commissionPercent ?? 5)}" /></label>
        <label class="field">Total Comissão (R$)<input id="cm-total" type="number" step="0.01" min="0" value="${Number(rec.commissionValue || 0)}" /></label>
        <label class="field">Previsão Pagamento<input id="cm-date" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.expectedPayDate || "")}" /></label>
        <label class="field">Corretor(a)<input id="cm-broker" value="${escapeAttr(rec.brokerName || "")}" /></label>
        <label class="field">Parte Corretor (R$)<input id="cm-bshare" type="number" step="0.01" min="0" value="${Number(rec.brokerShare || 0)}" /></label>
        <label class="field">Gerente<input id="cm-mgr" value="${escapeAttr(rec.managerName || "")}" /></label>
        <label class="field">Parte Gerente (R$)<input id="cm-mshare" type="number" step="0.01" min="0" value="${Number(rec.managerShare || 0)}" /></label>
        <label class="field">Parte Imobiliária (R$)<input id="cm-ashare" type="number" step="0.01" min="0" value="${Number(rec.agencyShare || 0)}" /></label>
        <label class="field">Status<select id="cm-status">${COMMISSION_STATUSES.map((s) => `<option value="${s}" ${rec.status === s ? "selected" : ""}>${labelOf(s)}</option>`).join("")}</select></label>
      </div>
      <div style="display:flex;justify-content:flex-start;">
        <button type="button" class="btn btn-outline btn-sm" id="cm-autosplit">Calcular comissão e rateio (50/15/35)</button>
      </div>
      <label class="field">Observações<textarea id="cm-notes" rows="2">${escapeHtml(rec.notes || "")}</textarea></label>`
    );

    openModalHtml(html, async (close) => {
      const saleValue = Math.max(0, parseNumber($("#cm-sale").value));
      const commissionPercent = Math.min(100, Math.max(0, parseNumber($("#cm-pct").value)));
      const commissionValue = Math.max(0, parseNumber($("#cm-total").value) || (saleValue * commissionPercent) / 100);
      const payload = {
        proposalId: String(rec.proposalId || "").slice(0, 128),
        proposalNumber: $("#cm-prop").value.trim().slice(0, 40),
        clientName: $("#cm-client").value.trim().slice(0, 160),
        enterprise: $("#cm-ent").value.trim().slice(0, 160),
        unit: $("#cm-unit").value.trim().slice(0, 60),
        saleValue,
        commissionPercent,
        commissionValue,
        brokerName: $("#cm-broker").value.trim().slice(0, 120),
        brokerShare: Math.max(0, parseNumber($("#cm-bshare").value)),
        managerName: $("#cm-mgr").value.trim().slice(0, 120),
        managerShare: Math.max(0, parseNumber($("#cm-mshare").value)),
        agencyShare: Math.max(0, parseNumber($("#cm-ashare").value)),
        expectedPayDate: $("#cm-date").value.trim().slice(0, 30),
        status: $("#cm-status").value,
        notes: $("#cm-notes").value.trim().slice(0, 2000),
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("commissions", existing.id), payload);
      } else {
        await addDoc(teamCol("commissions"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Comissão salva!");
    });

    $("#cm-autosplit")?.addEventListener("click", () => {
      const total = (Math.max(0, parseNumber($("#cm-sale").value)) * Math.min(100, Math.max(0, parseNumber($("#cm-pct").value)))) / 100;
      $("#cm-total").value = total.toFixed(2);
      $("#cm-bshare").value = (total * 0.5).toFixed(2);
      $("#cm-mshare").value = (total * 0.15).toFixed(2);
      $("#cm-ashare").value = (total * 0.35).toFixed(2);
    });
  }

  function openContractModal(existing = null, seed = {}) {
    const rec = {
      contractNumber: `CTR-2026-${String(state.contracts.length + 1).padStart(3, "0")}`,
      contractType: "CCV",
      status: "MINUTA",
      ...seed,
      ...(existing || {}),
    };
    const html = makeModalShell(
      existing ? "Editar Contrato" : "Novo Contrato",
      `<div class="form-grid">
        <label class="field">Nº Contrato *<input id="ct-num" required value="${escapeAttr(rec.contractNumber || "")}" /></label>
        <label class="field">Tipo<select id="ct-type">${CONTRACT_TYPES.map((t) => `<option value="${t}" ${rec.contractType === t ? "selected" : ""}>${labelOf(t)}</option>`).join("")}</select></label>
        <label class="field">Cliente *<input id="ct-client" required value="${escapeAttr(rec.clientName || "")}" /></label>
        <label class="field">CPF / CNPJ<input id="ct-doc" value="${escapeAttr(rec.clientDocument || "")}" /></label>
        <label class="field">Empreendimento<input id="ct-ent" value="${escapeAttr(rec.enterprise || "")}" /></label>
        <label class="field">Unidade<input id="ct-unit" value="${escapeAttr(rec.unit || "")}" /></label>
        <label class="field">Valor (R$)<input id="ct-val" type="number" step="0.01" min="0" value="${Number(rec.contractValue || 0)}" /></label>
        <label class="field">Corretor(a)<input id="ct-broker" value="${escapeAttr(rec.brokerName || "")}" /></label>
        <label class="field">Data Assinatura<input id="ct-sign" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.signedDate || "")}" /></label>
        <label class="field">Data Registro<input id="ct-reg" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.registryDate || "")}" /></label>
        <label class="field">Nº Proposta<input id="ct-prop" value="${escapeAttr(rec.proposalNumber || "")}" /></label>
        <label class="field">Status<select id="ct-status">${CONTRACT_STATUSES.map((s) => `<option value="${s}" ${rec.status === s ? "selected" : ""}>${labelOf(s)}</option>`).join("")}</select></label>
      </div>
      <label class="field">Observações<textarea id="ct-notes" rows="2">${escapeHtml(rec.notes || "")}</textarea></label>`
    );

    openModalHtml(html, async (close) => {
      const payload = {
        proposalId: String(rec.proposalId || "").slice(0, 128),
        proposalNumber: $("#ct-prop").value.trim().slice(0, 40),
        formId: String(rec.formId || "").slice(0, 128),
        contractNumber: $("#ct-num").value.trim().slice(0, 60),
        contractType: $("#ct-type").value,
        clientName: $("#ct-client").value.trim().slice(0, 160),
        clientDocument: $("#ct-doc").value.trim().slice(0, 32),
        enterprise: $("#ct-ent").value.trim().slice(0, 160),
        unit: $("#ct-unit").value.trim().slice(0, 60),
        contractValue: Math.max(0, parseNumber($("#ct-val").value)),
        brokerName: $("#ct-broker").value.trim().slice(0, 120),
        signedDate: $("#ct-sign").value.trim().slice(0, 30),
        registryDate: $("#ct-reg").value.trim().slice(0, 30),
        status: $("#ct-status").value,
        notes: $("#ct-notes").value.trim().slice(0, 2000),
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("contracts", existing.id), payload);
      } else {
        await addDoc(teamCol("contracts"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Contrato salvo!");
    });
  }

  function openWeboPayModal(existing = null, seed = {}) {
    const rec = {
      referenceCode: `WP-2026-${String(state.webopayRecords.length + 1).padStart(4, "0")}`,
      chargeType: "SINAL",
      status: "AGUARDANDO",
      ...seed,
      ...(existing || {}),
    };
    const html = makeModalShell(
      existing ? "Editar Cobrança WeboPay" : "Nova Cobrança WeboPay",
      `<div class="form-grid">
        <label class="field">Referência *<input id="wp-ref" required value="${escapeAttr(rec.referenceCode || "")}" /></label>
        <label class="field">Tipo<select id="wp-type">${WEBOPAY_CHARGE_TYPES.map((t) => `<option value="${t}" ${rec.chargeType === t ? "selected" : ""}>${labelOf(t)}</option>`).join("")}</select></label>
        <label class="field">Pagador *<input id="wp-payer" required value="${escapeAttr(rec.payerName || "")}" /></label>
        <label class="field">CPF / CNPJ<input id="wp-doc" value="${escapeAttr(rec.payerDocument || "")}" /></label>
        <label class="field">E-mail<input id="wp-email" type="email" value="${escapeAttr(rec.payerEmail || "")}" /></label>
        <label class="field">WhatsApp<input id="wp-phone" value="${escapeAttr(rec.payerPhone || "")}" /></label>
        <label class="field">Valor (R$)<input id="wp-amt" type="number" step="0.01" min="0" value="${Number(rec.amount || 0)}" /></label>
        <label class="field">Vencimento<input id="wp-due" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.dueDate || "")}" /></label>
        <label class="field">Data Pagamento<input id="wp-paid" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.paidDate || "")}" /></label>
        <label class="field">Status<select id="wp-status">${WEBOPAY_STATUSES.map((s) => `<option value="${s}" ${rec.status === s ? "selected" : ""}>${labelOf(s)}</option>`).join("")}</select></label>
      </div>
      <label class="field">Link de Pagamento WeboPay (https://...)<input id="wp-link" type="url" placeholder="https://..." value="${escapeAttr(rec.paymentLink || "")}" /></label>
      <label class="field">Nº Proposta<input id="wp-prop" value="${escapeAttr(rec.proposalNumber || "")}" /></label>
      <label class="field">Observações<textarea id="wp-notes" rows="2">${escapeHtml(rec.notes || "")}</textarea></label>`
    );

    openModalHtml(html, async (close) => {
      const link = $("#wp-link").value.trim();
      if (link && !isSafeHttpUrl(link)) {
        showToast("Informe um link válido iniciando com https:// ou http://.");
        return;
      }
      const payload = {
        proposalId: String(rec.proposalId || "").slice(0, 128),
        proposalNumber: $("#wp-prop").value.trim().slice(0, 40),
        contractId: String(rec.contractId || "").slice(0, 128),
        referenceCode: $("#wp-ref").value.trim().slice(0, 60),
        chargeType: $("#wp-type").value,
        payerName: $("#wp-payer").value.trim().slice(0, 160),
        payerDocument: $("#wp-doc").value.trim().slice(0, 32),
        payerEmail: $("#wp-email").value.trim().slice(0, 160),
        payerPhone: $("#wp-phone").value.trim().slice(0, 40),
        amount: Math.max(0, parseNumber($("#wp-amt").value)),
        dueDate: $("#wp-due").value.trim().slice(0, 30),
        paidDate: $("#wp-paid").value.trim().slice(0, 30),
        paymentLink: link.slice(0, 500),
        status: $("#wp-status").value,
        notes: $("#wp-notes").value.trim().slice(0, 2000),
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("webopayRecords", existing.id), payload);
      } else {
        await addDoc(teamCol("webopayRecords"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Cobrança WeboPay salva!");
    });
  }

  function openSignatureModal(existing = null, seed = {}) {
    const rec = {
      documentType: "CONTRATO",
      channel: "WHATSAPP",
      status: "PENDENTE",
      sentDate: todayPtBr(),
      ...seed,
      ...(existing || {}),
    };
    const html = makeModalShell(
      existing ? "Editar Assinatura" : "Nova Solicitação de Assinatura",
      `<div class="form-grid">
        <label class="field">Tipo<select id="sg-type">${SIGNATURE_DOC_TYPES.map((t) => `<option value="${t}" ${rec.documentType === t ? "selected" : ""}>${labelOf(t)}</option>`).join("")}</select></label>
        <label class="field">Canal<select id="sg-chan">${SIGNATURE_CHANNELS.map((c) => `<option value="${c}" ${rec.channel === c ? "selected" : ""}>${labelOf(c)}</option>`).join("")}</select></label>
        <label class="field">Título do Documento *<input id="sg-title" required value="${escapeAttr(rec.documentTitle || "")}" /></label>
        <label class="field">Signatário *<input id="sg-signer" required value="${escapeAttr(rec.signerName || "")}" /></label>
        <label class="field">CPF / CNPJ<input id="sg-doc" value="${escapeAttr(rec.signerDocument || "")}" /></label>
        <label class="field">WhatsApp<input id="sg-phone" value="${escapeAttr(rec.signerPhone || "")}" /></label>
        <label class="field">E-mail<input id="sg-email" type="email" value="${escapeAttr(rec.signerEmail || "")}" /></label>
        <label class="field">Status<select id="sg-status">${SIGNATURE_STATUSES.map((s) => `<option value="${s}" ${rec.status === s ? "selected" : ""}>${labelOf(s)}</option>`).join("")}</select></label>
        <label class="field">Data Envio<input id="sg-sent" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.sentDate || "")}" /></label>
        <label class="field">Data Assinatura<input id="sg-signed" placeholder="dd/mm/aaaa" value="${escapeAttr(rec.signedDate || "")}" /></label>
      </div>
      <label class="field">Link Externo (ClickSign/DocuSign, opcional)<input id="sg-url" type="url" placeholder="https://..." value="${escapeAttr(rec.externalUrl || "")}" /></label>
      ${rec.signatureBase64 ? `<div><strong style="font-size:12px;">Assinatura coletada no app:</strong><div style="margin-top:6px;">${safeSigImg(rec.signatureBase64)}</div></div>` : ""}
      <label class="field">Observações<textarea id="sg-notes" rows="2">${escapeHtml(rec.notes || "")}</textarea></label>`
    );

    openModalHtml(html, async (close) => {
      const url = $("#sg-url").value.trim();
      if (url && !isSafeHttpUrl(url)) {
        showToast("Informe um link válido iniciando com https:// ou http://.");
        return;
      }
      const payload = {
        documentType: $("#sg-type").value,
        documentId: String(rec.documentId || "").slice(0, 128),
        documentTitle: $("#sg-title").value.trim().slice(0, 200),
        signerName: $("#sg-signer").value.trim().slice(0, 160),
        signerDocument: $("#sg-doc").value.trim().slice(0, 32),
        signerEmail: $("#sg-email").value.trim().slice(0, 160),
        signerPhone: $("#sg-phone").value.trim().slice(0, 40),
        channel: $("#sg-chan").value,
        externalUrl: url.slice(0, 500),
        signatureBase64: String(rec.signatureBase64 || ""),
        sentDate: $("#sg-sent").value.trim().slice(0, 30),
        signedDate: $("#sg-signed").value.trim().slice(0, 30),
        status: $("#sg-status").value,
        notes: $("#sg-notes").value.trim().slice(0, 2000),
        updatedAt: serverTimestamp(),
      };
      if (existing) {
        await updateDoc(teamDoc("signatureRequests", existing.id), payload);
      } else {
        await addDoc(teamCol("signatureRequests"), {
          ...payload,
          userId: state.user.uid,
          createdByEmail: String(state.user.email || "").toLowerCase(),
          createdByName: String(state.user.displayName || "").slice(0, 120),
          createdAt: serverTimestamp(),
        });
      }
      close();
      showToast("Assinatura salva!");
    });
  }

  async function handleAction(action, id) {
    if (action === "sec-comm-from-prop") {
      const p = state.proposals.find((x) => x.id === id);
      if (!p) return true;
      const sale = Number(p.totalValue || 0);
      const comm = sale * 0.05;
      state.secretaryTab = "comissao";
      render();
      openCommissionModal(null, {
        proposalId: p.id, proposalNumber: p.proposalNumber, clientName: p.clientName,
        enterprise: p.enterprise, unit: p.unit, saleValue: sale, commissionPercent: 5,
        commissionValue: comm, brokerName: p.broker1 || "", brokerShare: comm * 0.5,
        managerName: p.manager1 || "", managerShare: comm * 0.15, agencyShare: comm * 0.35,
      });
      return true;
    }
    if (action === "sec-ctr-from-prop") {
      const p = state.proposals.find((x) => x.id === id);
      if (!p) return true;
      state.secretaryTab = "contratos";
      render();
      openContractModal(null, {
        proposalId: p.id, proposalNumber: p.proposalNumber, clientName: p.clientName,
        clientDocument: p.clientDocument || "", enterprise: p.enterprise || "", unit: p.unit || "",
        contractValue: Number(p.totalValue || 0), brokerName: p.broker1 || "",
      });
      return true;
    }
    if (action === "sec-wp-from-prop") {
      const p = state.proposals.find((x) => x.id === id);
      if (!p) return true;
      state.secretaryTab = "webopay";
      render();
      openWeboPayModal(null, {
        proposalId: p.id, proposalNumber: p.proposalNumber, payerName: p.clientName,
        payerDocument: p.clientDocument || "", payerEmail: p.proponent1?.email || "",
        payerPhone: p.proponent1?.phone || "", amount: Number(p.totalValue || 0),
      });
      return true;
    }
    if (action === "sec-sig-from-prop") {
      const p = state.proposals.find((x) => x.id === id);
      if (!p) return true;
      state.secretaryTab = "assinaturas";
      render();
      openSignatureModal(null, {
        documentType: "PROPOSTA", documentId: p.id,
        documentTitle: `Proposta ${p.proposalNumber} — ${p.enterprise || p.title || ""}`.trim(),
        signerName: p.clientName, signerDocument: p.clientDocument || "",
        signerEmail: p.proponent1?.email || "", signerPhone: p.proponent1?.phone || "",
      });
      return true;
    }
    if (action === "sec-sig-from-form") {
      const f = state.forms.find((x) => x.id === id);
      if (!f) return true;
      state.secretaryTab = "assinaturas";
      render();
      openSignatureModal(null, {
        documentType: "FICHA_CADASTRAL", documentId: f.id,
        documentTitle: `Ficha Cadastral — ${f.fullNameOrCompany}`,
        signerName: f.fullNameOrCompany, signerDocument: f.cpfOrCnpj || "",
        signerEmail: f.email || "", signerPhone: f.phone || "",
      });
      return true;
    }
    if (action === "sec-sig-from-ctr") {
      const c = state.contracts.find((x) => x.id === id);
      if (!c) return true;
      state.secretaryTab = "assinaturas";
      render();
      openSignatureModal(null, {
        documentType: "CONTRATO", documentId: c.id,
        documentTitle: `${c.contractNumber} — ${c.enterprise || c.clientName}`,
        signerName: c.clientName, signerDocument: c.clientDocument || "",
      });
      return true;
    }
    if (action === "sec-edit-comm") { openCommissionModal(state.commissions.find((x) => x.id === id)); return true; }
    if (action === "sec-del-comm" && confirm("Excluir esta comissão?")) {
      await deleteDoc(teamDoc("commissions", id)); showToast("Comissão excluída."); return true;
    }
    if (action === "sec-edit-ctr") { openContractModal(state.contracts.find((x) => x.id === id)); return true; }
    if (action === "sec-del-ctr" && confirm("Excluir este contrato?")) {
      await deleteDoc(teamDoc("contracts", id)); showToast("Contrato excluído."); return true;
    }
    if (action === "sec-edit-wp") { openWeboPayModal(state.webopayRecords.find((x) => x.id === id)); return true; }
    if (action === "sec-del-wp" && confirm("Excluir esta cobrança WeboPay?")) {
      await deleteDoc(teamDoc("webopayRecords", id)); showToast("Cobrança excluída."); return true;
    }
    if (action === "sec-edit-sig") { openSignatureModal(state.signatureRequests.find((x) => x.id === id)); return true; }
    if (action === "sec-del-sig" && confirm("Excluir esta solicitação de assinatura?")) {
      await deleteDoc(teamDoc("signatureRequests", id)); showToast("Assinatura excluída."); return true;
    }
    if (action === "sec-wa-wp") {
      const w = state.webopayRecords.find((x) => x.id === id);
      if (!w) return true;
      const lines = [
        "*COBRANÇA WEBOPAY — R&J IMÓVEIS*",
        `Ref.: ${w.referenceCode} (${labelOf(w.chargeType)})`,
        `Pagador: ${w.payerName}`,
        `Valor: ${formatBrl(w.amount)}`,
        w.dueDate ? `Vencimento: ${w.dueDate}` : "",
        isSafeHttpUrl(w.paymentLink) ? `Link: ${w.paymentLink.trim()}` : "",
      ].filter(Boolean).join("\n");
      window.open(`https://wa.me/?text=${encodeURIComponent(lines)}`, "_blank", "noopener,noreferrer");
      return true;
    }
    if (action === "sec-wa-sig") {
      const s = state.signatureRequests.find((x) => x.id === id);
      if (!s) return true;
      const lines = [
        "*ASSINATURA DE DOCUMENTO — R&J IMÓVEIS*",
        `Olá, ${s.signerName}!`,
        `Documento: ${s.documentTitle}`,
        `Status: ${labelOf(s.status)}`,
        isSafeHttpUrl(s.externalUrl) ? `Link: ${s.externalUrl.trim()}` : "",
      ].filter(Boolean).join("\n");
      window.open(`https://wa.me/?text=${encodeURIComponent(lines)}`, "_blank", "noopener,noreferrer");
      return true;
    }
    return false;
  }

  function exportCsv() {
    if (state.secretaryTab === "comissao") {
      const h = ["Cliente", "Proposta", "Empreendimento", "Venda", "%", "Comissao", "Corretor", "Parte Corretor", "Gerente", "Parte Gerente", "Imobiliaria", "Previsao", "Status"];
      const r = state.commissions.map((c) => [c.clientName, c.proposalNumber, c.enterprise, c.saleValue, c.commissionPercent, c.commissionValue, c.brokerName, c.brokerShare, c.managerName, c.managerShare, c.agencyShare, c.expectedPayDate, c.status]);
      downloadFile("comissoes_rej.csv", [h, ...r].map((x) => x.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
      return true;
    }
    if (state.secretaryTab === "contratos") {
      const h = ["Numero", "Tipo", "Cliente", "CPF/CNPJ", "Empreendimento", "Unidade", "Valor", "Assinatura", "Registro", "Status"];
      const r = state.contracts.map((c) => [c.contractNumber, c.contractType, c.clientName, c.clientDocument, c.enterprise, c.unit, c.contractValue, c.signedDate, c.registryDate, c.status]);
      downloadFile("contratos_rej.csv", [h, ...r].map((x) => x.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
      return true;
    }
    if (state.secretaryTab === "webopay") {
      const h = ["Referencia", "Tipo", "Pagador", "CPF/CNPJ", "Valor", "Vencimento", "Pago em", "Link", "Status"];
      const r = state.webopayRecords.map((w) => [w.referenceCode, w.chargeType, w.payerName, w.payerDocument, w.amount, w.dueDate, w.paidDate, w.paymentLink, w.status]);
      downloadFile("webopay_rej.csv", [h, ...r].map((x) => x.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
      return true;
    }
    if (state.secretaryTab === "assinaturas") {
      const h = ["Documento", "Tipo", "Signatario", "Canal", "Envio", "Assinado em", "Status"];
      const r = state.signatureRequests.map((s) => [s.documentTitle, s.documentType, s.signerName, s.channel, s.sentDate, s.signedDate, s.status]);
      downloadFile("assinaturas_rej.csv", [h, ...r].map((x) => x.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
      return true;
    }
    return false;
  }

  return {
    render,
    handleAction,
    exportCsv,
    openCommissionModal,
    openContractModal,
    openWeboPayModal,
    openSignatureModal,
  };
}
