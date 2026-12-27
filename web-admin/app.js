import { initializeApp, getApps, deleteApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  addDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  orderBy,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

const CONFIG_STORAGE_KEY = "docflow_web_admin_firebase_config_v1";

const DEFAULT_META = {
  authDomain: "gen-lang-client-0495927154.firebaseapp.com",
  projectId: "gen-lang-client-0495927154",
  databaseId: "ai-studio-android-docflow-ca6b3cea-fa73-42ce-b38c-4063fba480d1",
};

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

const PURCHASE_GOALS = ["Investimento", "Filhos", "Moradia", "Outros"];
const MARITAL_OPTIONS = [
  "Solteiro(a)",
  "Casado(a) (separação total)",
  "Casado(a) (comunhão parcial)",
  "Casado(a) (comunhão universal)",
  "Separado(a) judicialmente",
  "Divorciado(a)",
  "Viúvo(a)",
];
const RESIDENCE_OPTIONS = ["Alugada", "Própria Quitada", "Própria Financiada", "Mora Com Parentes"];
const TERM_OPTIONS = ["240 meses", "300 meses", "360 meses", "420 meses", "Outro"];

const state = {
  app: null,
  auth: null,
  db: null,
  user: null,
  unsubscribers: [],
  view: "dashboard",
  proposals: [],
  forms: [],
  clients: [],
  proposalSearch: "",
  proposalStatus: "TODAS",
  formSearch: "",
  formStatus: "TODAS",
  clientSearch: "",
};

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function formatBrl(num) {
  const n = Number(num || 0);
  return n.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function parseNumber(val) {
  if (typeof val === "number") return Number.isFinite(val) ? val : 0;
  const clean = String(val || "").replace(/[^\d.,-]/g, "").replace(/\./g, "").replace(",", ".");
  const n = parseFloat(clean);
  return Number.isFinite(n) ? n : 0;
}

function todayPtBr() {
  const d = new Date();
  const dd = String(d.getDate()).padStart(2, "0");
  const mm = String(d.getMonth() + 1).padStart(2, "0");
  return `${dd}/${mm}/${d.getFullYear()}`;
}

function csvCell(value) {
  const s = String(value ?? "").replace(/\r?\n/g, " ");
  const safe = /^[=+\-@\t\r]/.test(s) ? `'${s}` : s;
  return `"${safe.replace(/"/g, '""')}"`;
}

let toastTimer = null;
function showToast(msg) {
  const el = $("#toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.add("hidden"), 3400);
}

function loadConfig() {
  try {
    const raw = localStorage.getItem(CONFIG_STORAGE_KEY);
    if (!raw) return { ...DEFAULT_META, apiKey: "", appId: "" };
    const parsed = JSON.parse(raw);
    return { ...DEFAULT_META, ...parsed };
  } catch {
    return { ...DEFAULT_META, apiKey: "", appId: "" };
  }
}

function fillConfigInputs(cfg) {
  $("#cfg-api-key").value = cfg.apiKey || "";
  $("#cfg-app-id").value = cfg.appId || "";
  $("#cfg-auth-domain").value = cfg.authDomain || DEFAULT_META.authDomain;
  $("#cfg-project-id").value = cfg.projectId || DEFAULT_META.projectId;
  $("#cfg-database-id").value = cfg.databaseId || DEFAULT_META.databaseId;
}

function showAuthError(msg) {
  const el = $("#auth-error");
  if (!msg) {
    el.classList.add("hidden");
    el.textContent = "";
  } else {
    el.textContent = msg;
    el.classList.remove("hidden");
  }
}

async function initFirebaseFromConfig(cfg) {
  if (!cfg.apiKey || !cfg.appId || !cfg.projectId || !cfg.databaseId) {
    $("#firebase-config-panel").open = true;
    showAuthError("Informe a API Key e o App ID do App Web no Console Firebase para conectar.");
    return false;
  }
  try {
    state.unsubscribers.forEach((u) => u());
    state.unsubscribers = [];
    for (const existing of getApps()) {
      await deleteApp(existing);
    }
    const app = initializeApp({
      apiKey: cfg.apiKey,
      authDomain: cfg.authDomain,
      projectId: cfg.projectId,
      appId: cfg.appId,
    });
    const auth = getAuth(app);
    const db = getFirestore(app, cfg.databaseId);
    state.app = app;
    state.auth = auth;
    state.db = db;
    showAuthError("");

    onAuthStateChanged(auth, (user) => {
      state.user = user;
      if (user) {
        $("#auth-screen").classList.add("hidden");
        $("#app-shell").classList.remove("hidden");
        $("#mobile-nav").classList.remove("hidden");
        $("#user-name").textContent = user.displayName || "Usuário";
        $("#user-email").textContent = user.email || "";
        subscribeCollections(user.uid);
      } else {
        unsubscribeAll();
        $("#auth-screen").classList.remove("hidden");
        $("#app-shell").classList.add("hidden");
        $("#mobile-nav").classList.add("hidden");
      }
    });
    return true;
  } catch (err) {
    showAuthError(`Falha ao inicializar Firebase: ${err.message || err}`);
    return false;
  }
}

function unsubscribeAll() {
  state.unsubscribers.forEach((fn) => fn());
  state.unsubscribers = [];
  state.proposals = [];
  state.forms = [];
  state.clients = [];
}

function subscribeCollections(uid) {
  unsubscribeAll();
  const base = (name) => query(collection(state.db, "users", uid, name), orderBy("updatedAt", "desc"));

  const onErr = (label) => (err) => {
    console.error(label, err);
    showToast(`Erro ao sincronizar ${label}: ${err.message || "verifique permissões"}`);
  };

  state.unsubscribers.push(
    onSnapshot(base("proposals"), (snap) => {
      state.proposals = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderAll();
    }, onErr("propostas")),
    onSnapshot(base("registrationForms"), (snap) => {
      state.forms = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderAll();
    }, onErr("fichas")),
    onSnapshot(base("clients"), (snap) => {
      state.clients = snap.docs.map((d) => ({ id: d.id, ...d.data() }));
      renderAll();
    }, onErr("clientes"))
  );
}

function statusPill(status) {
  const s = String(status || "").toUpperCase();
  const labels = {
    RASCUNHO: "Rascunho",
    ENVIADA: "Enviada",
    APROVADA: "Aprovada",
    RECUSADA: "Recusada",
    PENDENTE: "Pendente",
    EM_ANALISE: "Em análise",
    AJUSTES: "Ajustes",
  };
  const cls = `pill-${s.toLowerCase()}`;
  return `<span class="pill ${cls}">${escapeHtml(labels[s] || s)}</span>`;
}

function switchView(view) {
  state.view = view;
  const titles = {
    dashboard: ["Visão Geral", "Sincronização em tempo real com o Firestore do DocFlow"],
    proposals: ["Propostas Comerciais (REJ Imóveis)", "Gerencie, aprove e imprima o modelo oficial de 1 página A4"],
    forms: ["Fichas Cadastrais (Plano&Plano)", "Administre fichas completas de 4 páginas com compradores e procurador"],
    clients: ["Cadastro de Clientes", "Base unificada de clientes PF e PJ"],
  };
  const [t, sub] = titles[view] || titles.dashboard;
  $("#page-title").textContent = t;
  $("#page-subtitle").textContent = sub;

  ["dashboard", "proposals", "forms", "clients"].forEach((v) => {
    $(`#view-${v}`).classList.toggle("hidden", v !== view);
  });
  $$(".nav-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.view === view);
  });
}

function renderAll() {
  $("#nav-count-proposals").textContent = state.proposals.length;
  $("#nav-count-forms").textContent = state.forms.length;
  $("#nav-count-clients").textContent = state.clients.length;

  const approvedCount = state.proposals.filter((p) => p.status === "APROVADA").length;
  const totalVol = state.proposals.reduce((acc, p) => acc + Number(p.totalValue || 0), 0);
  const pendingForms = state.forms.filter((f) => f.status === "PENDENTE" || f.status === "EM_ANALISE").length;

  $("#kpi-proposals-count").textContent = state.proposals.length;
  $("#kpi-proposals-approved").textContent = `${approvedCount} aprovada(s)`;
  $("#kpi-proposals-value").textContent = formatBrl(totalVol);
  $("#kpi-forms-count").textContent = state.forms.length;
  $("#kpi-forms-pending").textContent = `${pendingForms} pendente(s) / em análise`;
  $("#kpi-clients-count").textContent = state.clients.length;

  renderDashboardTables();
  renderProposalsTable();
  renderFormsTable();
  renderClientsTable();
}

function renderDashboardTables() {
  const propRows = state.proposals.slice(0, 5);
  $("#dash-proposals-table").innerHTML = propRows.length
    ? `<table><thead><tr><th>Nº</th><th>Cliente / Imóvel</th><th>Total</th><th>Status</th></tr></thead><tbody>${propRows
        .map(
          (p) => `<tr>
            <td class="mono">${escapeHtml(p.proposalNumber)}</td>
            <td><strong>${escapeHtml(p.clientName)}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([p.enterprise, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • ") || p.title)}</div></td>
            <td class="mono">${escapeHtml(formatBrl(p.totalValue))}</td>
            <td>${statusPill(p.status)}</td>
          </tr>`
        )
        .join("")}</tbody></table>`
    : `<div class="empty-state">Nenhuma proposta cadastrada.</div>`;

  const formRows = state.forms.slice(0, 5);
  $("#dash-forms-table").innerHTML = formRows.length
    ? `<table><thead><tr><th>Comprador</th><th>Imóvel</th><th>Status</th></tr></thead><tbody>${formRows
        .map(
          (f) => `<tr>
            <td><strong>${escapeHtml(f.fullNameOrCompany)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(f.cpfOrCnpj)}</div></td>
            <td>${escapeHtml([f.enterprise, f.unit ? `Unid. ${f.unit}` : ""].filter(Boolean).join(" • ") || "—")}</td>
            <td>${statusPill(f.status)}</td>
          </tr>`
        )
        .join("")}</tbody></table>`
    : `<div class="empty-state">Nenhuma ficha cadastral encontrada.</div>`;
}

function renderProposalsTable() {
  const q = state.proposalSearch.trim().toLowerCase();
  const list = state.proposals.filter((p) => {
    const matchStatus = state.proposalStatus === "TODAS" || p.status === state.proposalStatus;
    const matchQ =
      !q ||
      [p.proposalNumber, p.clientName, p.title, p.enterprise, p.unit, p.broker1]
        .join(" ")
        .toLowerCase()
        .includes(q);
    return matchStatus && matchQ;
  });

  if (!list.length) {
    $("#proposals-table-wrap").innerHTML = `<div class="empty-state">Nenhuma proposta encontrada para os filtros atuais.</div>`;
    return;
  }

  $("#proposals-table-wrap").innerHTML = `
    <table>
      <thead>
        <tr>
          <th>Número / Data</th>
          <th>Empreendimento / Unidade</th>
          <th>Titular 01</th>
          <th>Corretor</th>
          <th>Valor Total</th>
          <th>Status</th>
          <th>Ações</th>
        </tr>
      </thead>
      <tbody>
        ${list
          .map(
            (p) => `<tr>
              <td><div class="mono" style="font-weight:600">${escapeHtml(p.proposalNumber)}</div><div style="font-size:11.5px;color:#64748b">${escapeHtml(p.proposalDate || "")}</div></td>
              <td><strong>${escapeHtml(p.enterprise || p.title)}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([p.towerBlock, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • "))}</div></td>
              <td><strong>${escapeHtml(p.proponent1?.fullName || p.clientName)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(p.proponent1?.cpf || p.clientDocument || "")}</div></td>
              <td>${escapeHtml(p.broker1 || "—")}</td>
              <td class="mono" style="font-weight:600;color:#059669">${escapeHtml(formatBrl(p.totalValue))}</td>
              <td>
                <select class="inline-status" data-kind="proposal" data-id="${escapeHtml(p.id)}" aria-label="Alterar status da proposta">
                  ${["RASCUNHO", "ENVIADA", "APROVADA", "RECUSADA"]
                    .map((s) => `<option value="${s}" ${p.status === s ? "selected" : ""}>${s}</option>`)
                    .join("")}
                </select>
              </td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-outline btn-sm" data-action="edit-proposal" data-id="${escapeHtml(p.id)}" type="button">Editar</button>
                  <button class="btn btn-outline btn-sm" data-action="print-proposal" data-id="${escapeHtml(p.id)}" type="button">PDF</button>
                  <button class="btn btn-danger btn-sm" data-action="delete-proposal" data-id="${escapeHtml(p.id)}" type="button">Excluir</button>
                </div>
              </td>
            </tr>`
          )
          .join("")}
      </tbody>
    </table>`;
}

function renderFormsTable() {
  const q = state.formSearch.trim().toLowerCase();
  const list = state.forms.filter((f) => {
    const matchStatus = state.formStatus === "TODAS" || f.status === state.formStatus;
    const matchQ =
      !q ||
      [f.fullNameOrCompany, f.cpfOrCnpj, f.enterprise, f.tower, f.unit, f.brokerName]
        .join(" ")
        .toLowerCase()
        .includes(q);
    return matchStatus && matchQ;
  });

  if (!list.length) {
    $("#forms-table-wrap").innerHTML = `<div class="empty-state">Nenhuma ficha cadastral encontrada.</div>`;
    return;
  }

  $("#forms-table-wrap").innerHTML = `
    <table>
      <thead>
        <tr>
          <th>1º Comprador</th>
          <th>2º Comprador</th>
          <th>Empreendimento / Unidade</th>
          <th>Objetivo</th>
          <th>Docs</th>
          <th>Status</th>
          <th>Ações</th>
        </tr>
      </thead>
      <tbody>
        ${list
          .map(
            (f) => `<tr>
              <td><strong>${escapeHtml(f.fullNameOrCompany)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(f.cpfOrCnpj)}</div></td>
              <td>${escapeHtml(f.buyer2?.fullName || "—")}</td>
              <td><strong>${escapeHtml(f.enterprise || "—")}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([f.tower, f.unit ? `Unid. ${f.unit}` : ""].filter(Boolean).join(" • "))}</div></td>
              <td>${escapeHtml(f.purchaseGoal || "—")}</td>
              <td><span class="pill pill-neutral">${(f.attachedDocs || []).length}/8</span></td>
              <td>
                <select class="inline-status" data-kind="form" data-id="${escapeHtml(f.id)}" aria-label="Alterar status da ficha">
                  ${["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"]
                    .map((s) => `<option value="${s}" ${f.status === s ? "selected" : ""}>${s}</option>`)
                    .join("")}
                </select>
              </td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-outline btn-sm" data-action="edit-form" data-id="${escapeHtml(f.id)}" type="button">Editar</button>
                  <button class="btn btn-outline btn-sm" data-action="print-form" data-id="${escapeHtml(f.id)}" type="button">PDF</button>
                  <button class="btn btn-danger btn-sm" data-action="delete-form" data-id="${escapeHtml(f.id)}" type="button">Excluir</button>
                </div>
              </td>
            </tr>`
          )
          .join("")}
      </tbody>
    </table>`;
}

function renderClientsTable() {
  const q = state.clientSearch.trim().toLowerCase();
  const list = state.clients.filter(
    (c) => !q || [c.name, c.documentNumber, c.email, c.phone, c.city].join(" ").toLowerCase().includes(q)
  );
  if (!list.length) {
    $("#clients-table-wrap").innerHTML = `<div class="empty-state">Nenhum cliente cadastrado.</div>`;
    return;
  }
  $("#clients-table-wrap").innerHTML = `
    <table>
      <thead>
        <tr>
          <th>Tipo</th>
          <th>Nome / Razão Social</th>
          <th>CPF / CNPJ</th>
          <th>Contato</th>
          <th>Cidade / UF</th>
          <th>Ações</th>
        </tr>
      </thead>
      <tbody>
        ${list
          .map(
            (c) => `<tr>
              <td><span class="pill pill-neutral">${escapeHtml(c.personType)}</span></td>
              <td><strong>${escapeHtml(c.name)}</strong></td>
              <td class="mono">${escapeHtml(c.documentNumber || "—")}</td>
              <td>${escapeHtml(c.phone || "")}<div style="font-size:12px;color:#64748b">${escapeHtml(c.email || "")}</div></td>
              <td>${escapeHtml([c.city, c.state].filter(Boolean).join("/") || "—")}</td>
              <td>
                <div class="row-actions">
                  <button class="btn btn-outline btn-sm" data-action="edit-client" data-id="${escapeHtml(c.id)}" type="button">Editar</button>
                  <button class="btn btn-danger btn-sm" data-action="delete-client" data-id="${escapeHtml(c.id)}" type="button">Excluir</button>
                </div>
              </td>
            </tr>`
          )
          .join("")}
      </tbody>
    </table>`;
}

function openModal(html) {
  const root = $("#modal-root");
  root.innerHTML = `<div class="modal">${html}</div>`;
  root.classList.remove("hidden");
  root.querySelectorAll("[data-close-modal]").forEach((el) => el.addEventListener("click", closeModal));
}

function closeModal() {
  const root = $("#modal-root");
  root.classList.add("hidden");
  root.innerHTML = "";
}

function fieldInput(label, name, value = "", type = "text", extra = "") {
  return `<label class="field">${escapeHtml(label)}<input type="${type}" name="${name}" value="${escapeHtml(value)}" ${extra} /></label>`;
}

function openProposalModal(existing = null) {
  const p = existing || {
    proposalNumber: `PROP-2026-${String(state.proposals.length + 1).padStart(3, "0")}`,
    proposalDate: todayPtBr(),
    status: "RASCUNHO",
    validityDays: 15,
    discount: 0,
    paymentTerms: "Conforme fluxo de pagamento",
    proponent1: {},
    proponent2: {},
    items: [{ description: "Ato / Sinal", quantity: 1, unitPrice: 0, dueDate: "" }],
  };
  let items = (p.items && p.items.length ? p.items : [{ description: "Ato / Sinal", quantity: 1, unitPrice: 0, dueDate: "" }]).map((i) => ({ ...i }));

  const renderItems = () => {
    const container = $("#proposal-items-list");
    container.innerHTML = items
      .map(
        (it, idx) => `<div class="item-row" data-idx="${idx}">
          <label class="field">Qtd<input type="number" step="0.01" min="0.01" data-item-field="quantity" value="${escapeHtml(it.quantity)}" /></label>
          <label class="field">Descrição da parcela<input type="text" data-item-field="description" value="${escapeHtml(it.description)}" /></label>
          <label class="field">Valor unit. (R$)<input type="number" step="0.01" min="0" data-item-field="unitPrice" value="${escapeHtml(it.unitPrice)}" /></label>
          <label class="field">Vencimento<input type="text" placeholder="dd/mm/aa" data-item-field="dueDate" value="${escapeHtml(it.dueDate || "")}" /></label>
          <button type="button" class="btn btn-danger btn-sm" data-remove-item="${idx}" title="Remover parcela">×</button>
        </div>`
      )
      .join("");
    container.querySelectorAll("input").forEach((inp) => {
      inp.addEventListener("input", (e) => {
        const idx = Number(e.target.closest(".item-row").dataset.idx);
        const field = e.target.dataset.itemField;
        items[idx][field] = field === "quantity" || field === "unitPrice" ? parseNumber(e.target.value) : e.target.value;
        updateTotals();
      });
    });
    container.querySelectorAll("[data-remove-item]").forEach((btn) => {
      btn.addEventListener("click", () => {
        if (items.length <= 1) return;
        items.splice(Number(btn.dataset.removeItem), 1);
        renderItems();
        updateTotals();
      });
    });
  };

  const updateTotals = () => {
    const sub = items.reduce((acc, it) => acc + Number(it.quantity || 0) * Number(it.unitPrice || 0), 0);
    const disc = Math.min(Math.max(parseNumber($("#prop-discount")?.value || 0), 0), sub);
    const total = Math.max(sub - disc, 0);
    $("#prop-subtotal-display").textContent = formatBrl(sub);
    $("#prop-total-display").textContent = formatBrl(total);
  };

  const p1 = p.proponent1 || {};
  const p2 = p.proponent2 || {};

  openModal(`
    <div class="modal-header">
      <div>
        <h3>${existing ? "Editar Proposta Comercial (REJ)" : "Nova Proposta Comercial (REJ)"}</h3>
        <div class="topbar-sub mono">${escapeHtml(p.proposalNumber)}</div>
      </div>
      <button class="btn btn-outline btn-sm" data-close-modal type="button">Fechar</button>
    </div>
    <form id="proposal-form" class="modal-body">
      <div class="form-grid">
        ${fieldInput("Número", "proposalNumber", p.proposalNumber, "text", "required")}
        ${fieldInput("Data da proposta", "proposalDate", p.proposalDate || todayPtBr())}
        ${fieldInput("Validade (dias)", "validityDays", p.validityDays || 15, "number", 'min="1" max="365"')}
        <label class="field">Status
          <select name="status">
            ${["RASCUNHO", "ENVIADA", "APROVADA", "RECUSADA"].map((s) => `<option value="${s}" ${p.status === s ? "selected" : ""}>${s}</option>`).join("")}
          </select>
        </label>
      </div>

      <div class="section-title">01 — Dados do Imóvel e Vendas</div>
      <div class="form-grid">
        ${fieldInput("Título / Identificação", "title", p.title || "")}
        ${fieldInput("Empreendimento", "enterprise", p.enterprise || "")}
        ${fieldInput("Unidade", "unit", p.unit || "")}
        ${fieldInput("Torre / Bloco", "towerBlock", p.towerBlock || "")}
        ${fieldInput("Corretor(a) 01", "broker1", p.broker1 || "")}
        ${fieldInput("Gerente 01", "manager1", p.manager1 || "")}
        ${fieldInput("Corretor(a) 02", "broker2", p.broker2 || "")}
        ${fieldInput("Equipe / Diretor", "teamDirector", p.teamDirector || "")}
      </div>

      <div class="section-title">02 — Titular 01</div>
      <div class="form-grid">
        ${fieldInput("Nome completo *", "p1_fullName", p1.fullName || p.clientName || "", "text", "required")}
        ${fieldInput("CPF", "p1_cpf", p1.cpf || p.clientDocument || "")}
        ${fieldInput("RG / Órgão", "p1_rgIssuer", p1.rgIssuer || "")}
        ${fieldInput("Telefone", "p1_phone", p1.phone || "")}
        ${fieldInput("E-mail", "p1_email", p1.email || "", "email")}
        ${fieldInput("Data nasc.", "p1_birthDate", p1.birthDate || "")}
        ${fieldInput("Estado civil", "p1_maritalStatus", p1.maritalStatus || "")}
        ${fieldInput("Profissão", "p1_profession", p1.profession || "")}
        ${fieldInput("Endereço", "p1_address", p1.address || "")}
        ${fieldInput("Nº / Compl.", "p1_numberComplement", p1.numberComplement || "")}
        ${fieldInput("Bairro", "p1_neighborhood", p1.neighborhood || "")}
        ${fieldInput("Cidade / UF", "p1_cityState", p1.cityState || "")}
        ${fieldInput("CEP", "p1_zipCode", p1.zipCode || "")}
      </div>

      <div class="section-title">02 — Titular 02 / Cônjuge (opcional)</div>
      <div class="form-grid">
        ${fieldInput("Nome completo", "p2_fullName", p2.fullName || "")}
        ${fieldInput("CPF", "p2_cpf", p2.cpf || "")}
        ${fieldInput("RG / Órgão", "p2_rgIssuer", p2.rgIssuer || "")}
        ${fieldInput("Telefone", "p2_phone", p2.phone || "")}
        ${fieldInput("E-mail", "p2_email", p2.email || "", "email")}
        ${fieldInput("Data nasc.", "p2_birthDate", p2.birthDate || "")}
        ${fieldInput("Estado civil", "p2_maritalStatus", p2.maritalStatus || "")}
        ${fieldInput("Profissão", "p2_profession", p2.profession || "")}
      </div>

      <div class="section-title" style="display:flex;justify-content:space-between;align-items:center;">
        <span>03 — Fluxo de Pagamento Detalhado</span>
        <button id="btn-add-item" class="btn btn-outline btn-sm" type="button">+ Parcela</button>
      </div>
      <div id="proposal-items-list" style="display:grid;gap:10px;"></div>

      <div class="total-banner">
        <div>
          <div style="font-size:12px;color:#075985">Subtotal: <strong id="prop-subtotal-display" class="mono">R$ 0,00</strong></div>
          <label class="field" style="margin-top:6px;max-width:200px;">Desconto (R$)
            <input id="prop-discount" name="discount" type="number" step="0.01" min="0" value="${escapeHtml(p.discount || 0)}" />
          </label>
        </div>
        <div style="text-align:right">
          <div style="font-size:11.5px;font-weight:700;color:#0f2942">VALOR TOTAL DA PROPOSTA</div>
          <div id="prop-total-display" class="mono" style="font-size:24px;font-weight:700;color:#059669">R$ 0,00</div>
        </div>
      </div>

      <div class="section-title">04 — Observações e Condições Especiais</div>
      ${fieldInput("Condições de pagamento", "paymentTerms", p.paymentTerms || "")}
      <label class="field">Observações
        <textarea name="notes">${escapeHtml(p.notes || "")}</textarea>
      </label>
    </form>
    <div class="modal-footer">
      <button class="btn btn-outline" data-close-modal type="button">Cancelar</button>
      <button class="btn btn-primary" form="proposal-form" type="submit">Salvar proposta</button>
    </div>
  `);

  renderItems();
  updateTotals();
  $("#prop-discount").addEventListener("input", updateTotals);
  $("#btn-add-item").addEventListener("click", () => {
    if (items.length >= 30) return showToast("Máximo de 30 parcelas.");
    items.push({ description: "", quantity: 1, unitPrice: 0, dueDate: "" });
    renderItems();
  });

  $("#proposal-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const cleanItems = items
      .filter((i) => String(i.description || "").trim())
      .slice(0, 30)
      .map((i) => ({
        description: String(i.description).trim().slice(0, 200),
        quantity: Math.max(Number(i.quantity || 1), 0.01),
        unitPrice: Math.max(Number(i.unitPrice || 0), 0),
        dueDate: String(i.dueDate || "").trim().slice(0, 30),
      }));
    const subtotal = cleanItems.reduce((a, b) => a + b.quantity * b.unitPrice, 0);
    const discount = Math.min(Math.max(parseNumber(fd.get("discount")), 0), subtotal);
    const totalValue = Math.max(subtotal - discount, 0);

    const prop1 = {
      fullName: String(fd.get("p1_fullName") || "").trim().slice(0, 160),
      cpf: String(fd.get("p1_cpf") || "").trim().slice(0, 32),
      rgIssuer: String(fd.get("p1_rgIssuer") || "").trim().slice(0, 60),
      phone: String(fd.get("p1_phone") || "").trim().slice(0, 40),
      email: String(fd.get("p1_email") || "").trim().slice(0, 160),
      birthDate: String(fd.get("p1_birthDate") || "").trim().slice(0, 30),
      maritalStatus: String(fd.get("p1_maritalStatus") || "").trim().slice(0, 60),
      profession: String(fd.get("p1_profession") || "").trim().slice(0, 100),
      address: String(fd.get("p1_address") || "").trim().slice(0, 200),
      numberComplement: String(fd.get("p1_numberComplement") || "").trim().slice(0, 80),
      neighborhood: String(fd.get("p1_neighborhood") || "").trim().slice(0, 100),
      cityState: String(fd.get("p1_cityState") || "").trim().slice(0, 100),
      zipCode: String(fd.get("p1_zipCode") || "").trim().slice(0, 20),
    };
    const prop2Name = String(fd.get("p2_fullName") || "").trim();
    const prop2 = {
      fullName: prop2Name.slice(0, 160),
      cpf: String(fd.get("p2_cpf") || "").trim().slice(0, 32),
      rgIssuer: String(fd.get("p2_rgIssuer") || "").trim().slice(0, 60),
      phone: String(fd.get("p2_phone") || "").trim().slice(0, 40),
      email: String(fd.get("p2_email") || "").trim().slice(0, 160),
      birthDate: String(fd.get("p2_birthDate") || "").trim().slice(0, 30),
      maritalStatus: String(fd.get("p2_maritalStatus") || "").trim().slice(0, 60),
      profession: String(fd.get("p2_profession") || "").trim().slice(0, 100),
    };

    const ent = String(fd.get("enterprise") || "").trim().slice(0, 160);
    const unit = String(fd.get("unit") || "").trim().slice(0, 60);
    const resolvedTitle =
      String(fd.get("title") || "").trim() ||
      [ent, unit ? `Unid. ${unit}` : ""].filter(Boolean).join(" — ") ||
      `Proposta — ${prop1.fullName}`;

    const payload = {
      proposalNumber: String(fd.get("proposalNumber") || "").trim().slice(0, 40),
      proposalDate: String(fd.get("proposalDate") || "").trim().slice(0, 30),
      clientName: prop1.fullName,
      clientDocument: prop1.cpf,
      title: resolvedTitle.slice(0, 200),
      enterprise: ent,
      unit,
      towerBlock: String(fd.get("towerBlock") || "").trim().slice(0, 60),
      broker1: String(fd.get("broker1") || "").trim().slice(0, 120),
      manager1: String(fd.get("manager1") || "").trim().slice(0, 120),
      broker2: String(fd.get("broker2") || "").trim().slice(0, 120),
      teamDirector: String(fd.get("teamDirector") || "").trim().slice(0, 120),
      proponent1: prop1,
      proponent2: prop2,
      items: cleanItems,
      subtotal,
      discount,
      totalValue,
      paymentTerms: String(fd.get("paymentTerms") || "").trim().slice(0, 200),
      validityDays: Math.min(Math.max(parseInt(fd.get("validityDays"), 10) || 15, 1), 365),
      status: String(fd.get("status") || "RASCUNHO"),
      notes: String(fd.get("notes") || "").trim().slice(0, 2000),
      syncStatus: "SYNCED",
      updatedAt: serverTimestamp(),
    };

    try {
      const colRef = collection(state.db, "users", state.user.uid, "proposals");
      if (existing) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Proposta atualizada com sucesso!");
      } else {
        await addDoc(colRef, { ...payload, userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Proposta criada com sucesso!");
      }
      closeModal();
    } catch (err) {
      showToast(`Erro ao salvar proposta: ${err.message}`);
    }
  });
}

function buyerFieldsHtml(prefix, b = {}, requiredName = false) {
  return `
    <div class="section-title">Dados Pessoais</div>
    <div class="form-grid">
      ${fieldInput(requiredName ? "Nome completo *" : "Nome completo", `${prefix}_fullName`, b.fullName || "", "text", requiredName ? "required" : "")}
      ${fieldInput("Filiação — Pai", `${prefix}_fatherName`, b.fatherName || "")}
      ${fieldInput("Filiação — Mãe", `${prefix}_motherName`, b.motherName || "")}
      ${fieldInput("Nacionalidade", `${prefix}_nationality`, b.nationality || "Brasileira")}
      ${fieldInput("Naturalidade", `${prefix}_birthplace`, b.birthplace || "")}
      ${fieldInput("Escolaridade", `${prefix}_education`, b.education || "")}
      ${fieldInput("Data nascimento", `${prefix}_birthDate`, b.birthDate || "")}
      <label class="field">Sexo
        <select name="${prefix}_gender">
          <option value="">Selecionar</option>
          <option value="Masculino" ${b.gender === "Masculino" ? "selected" : ""}>Masculino</option>
          <option value="Feminino" ${b.gender === "Feminino" ? "selected" : ""}>Feminino</option>
        </select>
      </label>
      ${fieldInput("Nº dependentes", `${prefix}_dependents`, b.dependents || "0")}
      ${fieldInput("Profissão", `${prefix}_profession`, b.profession || "")}
      <label class="field">Estado civil
        <select name="${prefix}_maritalStatus">
          <option value="">Selecionar</option>
          ${MARITAL_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.maritalStatus === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
    </div>

    <div class="section-title">Documentação &amp; Residência</div>
    <div class="form-grid">
      ${fieldInput("CPF", `${prefix}_cpf`, b.cpf || "")}
      ${fieldInput("RG", `${prefix}_rg`, b.rg || "")}
      ${fieldInput("Órgão expedidor", `${prefix}_rgIssuer`, b.rgIssuer || "")}
      ${fieldInput("Data emissão", `${prefix}_rgIssueDate`, b.rgIssueDate || "")}
      ${fieldInput("Cartório firma", `${prefix}_notaryOffice`, b.notaryOffice || "")}
      ${fieldInput("Endereço", `${prefix}_address`, b.address || "")}
      ${fieldInput("Nº", `${prefix}_number`, b.number || "")}
      ${fieldInput("Complemento", `${prefix}_complement`, b.complement || "")}
      ${fieldInput("Bairro", `${prefix}_neighborhood`, b.neighborhood || "")}
      ${fieldInput("Cidade", `${prefix}_city`, b.city || "")}
      ${fieldInput("UF", `${prefix}_state`, b.state || "")}
      ${fieldInput("CEP", `${prefix}_zipCode`, b.zipCode || "")}
      ${fieldInput("Reside desde", `${prefix}_residingSince`, b.residingSince || "")}
      <label class="field">Tipo residência
        <select name="${prefix}_residenceType">
          <option value="">Selecionar</option>
          ${RESIDENCE_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.residenceType === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
      ${fieldInput("Tel. residencial", `${prefix}_homePhone`, b.homePhone || "")}
      ${fieldInput("Celular", `${prefix}_mobilePhone`, b.mobilePhone || "")}
      ${fieldInput("E-mail", `${prefix}_email`, b.email || "", "email")}
    </div>

    <div class="section-title">Renda, FGTS &amp; Referências</div>
    <div class="form-grid">
      ${fieldInput("Empresa (formal)", `${prefix}_companyName`, b.companyName || "")}
      ${fieldInput("CNPJ empresa", `${prefix}_companyCnpj`, b.companyCnpj || "")}
      ${fieldInput("Admissão", `${prefix}_admissionDate`, b.admissionDate || "")}
      ${fieldInput("Cargo", `${prefix}_jobTitle`, b.jobTitle || "")}
      ${fieldInput("Renda bruta formal (R$)", `${prefix}_formalGrossIncome`, b.formalGrossIncome || "")}
      ${fieldInput("Comprovante renda", `${prefix}_formalProofDoc`, b.formalProofDoc || "Holerite")}
      ${fieldInput("Atividade informal", `${prefix}_informalActivityName`, b.informalActivityName || "")}
      ${fieldInput("Renda informal (R$)", `${prefix}_informalGrossIncome`, b.informalGrossIncome || "")}
      ${fieldInput("Valor FGTS (R$)", `${prefix}_fgtsValue`, b.fgtsValue || "")}
      <label class="field">3 anos contrib. FGTS?
        <select name="${prefix}_fgtsThreeYears">
          <option value="">Selecionar</option>
          <option value="Sim" ${b.fgtsThreeYears === "Sim" ? "selected" : ""}>Sim</option>
          <option value="Não" ${b.fgtsThreeYears === "Não" ? "selected" : ""}>Não</option>
        </select>
      </label>
      <label class="field">Prazo preferido
        <select name="${prefix}_preferredTerm">
          <option value="">Selecionar</option>
          ${TERM_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.preferredTerm === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
      ${fieldInput("Referência 1 (nome)", `${prefix}_ref1Name`, b.ref1Name || "")}
      ${fieldInput("Referência 1 (tel.)", `${prefix}_ref1Phone`, b.ref1Phone || "")}
      ${fieldInput("Referência 2 (nome)", `${prefix}_ref2Name`, b.ref2Name || "")}
      ${fieldInput("Referência 2 (tel.)", `${prefix}_ref2Phone`, b.ref2Phone || "")}
    </div>
  `;
}

function readBuyerFromForm(fd, prefix, fallback = {}) {
  const g = (k) => String(fd.get(`${prefix}_${k}`) || "").trim();
  return {
    ...fallback,
    fullName: g("fullName").slice(0, 160),
    fatherName: g("fatherName").slice(0, 140),
    motherName: g("motherName").slice(0, 140),
    nationality: (g("nationality") || "Brasileira").slice(0, 60),
    birthplace: g("birthplace").slice(0, 80),
    education: g("education").slice(0, 80),
    birthDate: g("birthDate").slice(0, 30),
    gender: g("gender").slice(0, 20),
    dependents: (g("dependents") || "0").slice(0, 10),
    profession: g("profession").slice(0, 100),
    maritalStatus: g("maritalStatus").slice(0, 60),
    cpf: g("cpf").slice(0, 32),
    rg: g("rg").slice(0, 40),
    rgIssuer: g("rgIssuer").slice(0, 40),
    rgIssueDate: g("rgIssueDate").slice(0, 30),
    notaryOffice: g("notaryOffice").slice(0, 120),
    address: g("address").slice(0, 200),
    number: g("number").slice(0, 20),
    complement: g("complement").slice(0, 80),
    neighborhood: g("neighborhood").slice(0, 100),
    city: g("city").slice(0, 80),
    state: g("state").toUpperCase().slice(0, 20),
    zipCode: g("zipCode").slice(0, 20),
    residingSince: g("residingSince").slice(0, 30),
    residenceType: g("residenceType").slice(0, 40),
    homePhone: g("homePhone").slice(0, 30),
    mobilePhone: g("mobilePhone").slice(0, 30),
    email: g("email").slice(0, 160),
    companyName: g("companyName").slice(0, 140),
    companyCnpj: g("companyCnpj").slice(0, 32),
    admissionDate: g("admissionDate").slice(0, 30),
    jobTitle: g("jobTitle").slice(0, 80),
    formalGrossIncome: g("formalGrossIncome").slice(0, 40),
    formalProofDoc: (g("formalProofDoc") || "Holerite").slice(0, 60),
    informalActivityName: g("informalActivityName").slice(0, 120),
    informalGrossIncome: g("informalGrossIncome").slice(0, 40),
    fgtsValue: g("fgtsValue").slice(0, 40),
    fgtsThreeYears: g("fgtsThreeYears").slice(0, 10),
    preferredTerm: g("preferredTerm").slice(0, 30),
    ref1Name: g("ref1Name").slice(0, 120),
    ref1Phone: g("ref1Phone").slice(0, 30),
    ref2Name: g("ref2Name").slice(0, 120),
    ref2Phone: g("ref2Phone").slice(0, 30),
  };
}

function openFormModal(existing = null) {
  const f = existing || {
    personType: "PF",
    status: "PENDENTE",
    purchaseGoal: "Moradia",
    attachedDocs: [],
    buyer1: { nationality: "Brasileira", dependents: "0", formalProofDoc: "Holerite" },
    buyer2: {},
    attorney: {},
  };
  const attached = new Set(f.attachedDocs || []);
  const at = f.attorney || {};

  openModal(`
    <div class="modal-header">
      <div>
        <h3>${existing ? "Editar Ficha Cadastral (Plano&Plano)" : "Nova Ficha Cadastral (Plano&Plano)"}</h3>
        <div class="topbar-sub">Modelo completo de 4 páginas A4</div>
      </div>
      <button class="btn btn-outline btn-sm" data-close-modal type="button">Fechar</button>
    </div>
    <div class="tabs">
      <button class="tab-btn active" data-ftab="0" type="button">Cabeçalho</button>
      <button class="tab-btn" data-ftab="1" type="button">1º Comprador</button>
      <button class="tab-btn" data-ftab="2" type="button">2º Comprador</button>
      <button class="tab-btn" data-ftab="3" type="button">Procurador</button>
    </div>
    <form id="reg-form" class="modal-body">
      <div data-fpanel="0" style="display:grid;gap:14px;">
        <div class="form-grid">
          <label class="field">Adquirente
            <select name="personType">
              <option value="PF" ${f.personType === "PF" ? "selected" : ""}>Pessoa Física</option>
              <option value="PJ" ${f.personType === "PJ" ? "selected" : ""}>Pessoa Jurídica</option>
            </select>
          </label>
          <label class="field">Status da análise
            <select name="status">
              ${["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"].map((s) => `<option value="${s}" ${f.status === s ? "selected" : ""}>${s}</option>`).join("")}
            </select>
          </label>
          <label class="field">Objetivo da compra
            <select name="purchaseGoal">
              ${PURCHASE_GOALS.map((g) => `<option value="${g}" ${f.purchaseGoal === g ? "selected" : ""}>${g}</option>`).join("")}
            </select>
          </label>
          ${fieldInput("Outro objetivo (se aplicável)", "purchaseGoalOther", f.purchaseGoalOther || "")}
          ${fieldInput("Como conheceu o empreendimento?", "howFoundEnterprise", f.howFoundEnterprise || "")}
          ${fieldInput("Empreendimento", "enterprise", f.enterprise || "")}
          ${fieldInput("Torre", "tower", f.tower || "")}
          ${fieldInput("Unidade", "unit", f.unit || "")}
          ${fieldInput("Empresa de vendas", "salesCompany", f.salesCompany || "")}
          ${fieldInput("Corretor", "brokerName", f.brokerName || "")}
          ${fieldInput("Tel. corretor", "brokerPhone", f.brokerPhone || "")}
          ${fieldInput("Gerente", "managerName", f.managerName || "")}
          ${fieldInput("Tel. gerente", "managerPhone", f.managerPhone || "")}
          ${fieldInput("Local e data de assinatura", "signatureDateText", f.signatureDateText || "")}
        </div>
        <div class="section-title">Documentos Anexos</div>
        <div class="checklist-grid">
          ${ATTACHED_DOCS.map(
            (docName) => `<label class="check-item"><input type="checkbox" name="attachedDocs" value="${escapeHtml(docName)}" ${attached.has(docName) ? "checked" : ""} /><span>${escapeHtml(docName)}</span></label>`
          ).join("")}
        </div>
        <label class="field">Observações / parecer
          <textarea name="observations">${escapeHtml(f.observations || "")}</textarea>
        </label>
      </div>

      <div data-fpanel="1" class="hidden" style="display:grid;gap:14px;">
        ${buyerFieldsHtml("b1", f.buyer1 || { fullName: f.fullNameOrCompany, cpf: f.cpfOrCnpj }, true)}
      </div>

      <div data-fpanel="2" class="hidden" style="display:grid;gap:14px;">
        ${buyerFieldsHtml("b2", f.buyer2 || {}, false)}
      </div>

      <div data-fpanel="3" class="hidden" style="display:grid;gap:14px;">
        <div class="section-title">Dados do Procurador (opcional)</div>
        <div class="form-grid">
          ${fieldInput("Nome completo", "at_fullName", at.fullName || "")}
          ${fieldInput("Pai", "at_fatherName", at.fatherName || "")}
          ${fieldInput("Mãe", "at_motherName", at.motherName || "")}
          ${fieldInput("Endereço", "at_address", at.address || "")}
          ${fieldInput("Nº", "at_number", at.number || "")}
          ${fieldInput("Complemento", "at_complement", at.complement || "")}
          ${fieldInput("Cidade", "at_city", at.city || "")}
          ${fieldInput("UF", "at_state", at.state || "")}
          ${fieldInput("Nacionalidade", "at_nationality", at.nationality || "")}
          ${fieldInput("Profissão", "at_profession", at.profession || "")}
          ${fieldInput("Data nascimento", "at_birthDate", at.birthDate || "")}
          ${fieldInput("Sexo", "at_gender", at.gender || "")}
          ${fieldInput("Tel. residencial", "at_homePhone", at.homePhone || "")}
          ${fieldInput("Celular", "at_mobilePhone", at.mobilePhone || "")}
          ${fieldInput("Tel. comercial", "at_workPhone", at.workPhone || "")}
          ${fieldInput("E-mail", "at_email", at.email || "", "email")}
        </div>
      </div>
    </form>
    <div class="modal-footer">
      <button class="btn btn-outline" data-close-modal type="button">Cancelar</button>
      <button class="btn btn-primary" form="reg-form" type="submit">Salvar ficha</button>
    </div>
  `);

  $$("[data-ftab]").forEach((tab) => {
    tab.addEventListener("click", () => {
      const idx = tab.dataset.ftab;
      $$("[data-ftab]").forEach((t) => t.classList.toggle("active", t === tab));
      $$("[data-fpanel]").forEach((panel) => panel.classList.toggle("hidden", panel.dataset.fpanel !== idx));
    });
  });

  $("#reg-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const buyer1 = readBuyerFromForm(fd, "b1", f.buyer1 || {});
    const buyer2 = readBuyerFromForm(fd, "b2", f.buyer2 || {});
    if (!buyer1.fullName) {
      showToast("Informe o nome completo do 1º Comprador.");
      $$("[data-ftab]")[1].click();
      return;
    }
    const attorney = {
      fullName: String(fd.get("at_fullName") || "").trim().slice(0, 160),
      fatherName: String(fd.get("at_fatherName") || "").trim().slice(0, 140),
      motherName: String(fd.get("at_motherName") || "").trim().slice(0, 140),
      address: String(fd.get("at_address") || "").trim().slice(0, 200),
      number: String(fd.get("at_number") || "").trim().slice(0, 20),
      complement: String(fd.get("at_complement") || "").trim().slice(0, 80),
      city: String(fd.get("at_city") || "").trim().slice(0, 80),
      state: String(fd.get("at_state") || "").trim().toUpperCase().slice(0, 20),
      nationality: String(fd.get("at_nationality") || "").trim().slice(0, 60),
      profession: String(fd.get("at_profession") || "").trim().slice(0, 100),
      birthDate: String(fd.get("at_birthDate") || "").trim().slice(0, 30),
      gender: String(fd.get("at_gender") || "").trim().slice(0, 20),
      homePhone: String(fd.get("at_homePhone") || "").trim().slice(0, 30),
      mobilePhone: String(fd.get("at_mobilePhone") || "").trim().slice(0, 30),
      workPhone: String(fd.get("at_workPhone") || "").trim().slice(0, 30),
      email: String(fd.get("at_email") || "").trim().slice(0, 160),
    };

    const payload = {
      personType: String(fd.get("personType") || "PF"),
      fullNameOrCompany: buyer1.fullName,
      cpfOrCnpj: buyer1.cpf,
      rgOrIe: [buyer1.rg, buyer1.rgIssuer].filter(Boolean).join(" ").slice(0, 60),
      birthOrFoundingDate: buyer1.birthDate,
      nationalityOrSegment: buyer1.nationality,
      maritalStatusOrTaxRegime: buyer1.maritalStatus,
      professionOrLegalNature: buyer1.profession,
      email: buyer1.email,
      phone: buyer1.mobilePhone || buyer1.homePhone,
      secondaryPhone: buyer1.homePhone,
      fullAddress: [buyer1.address, buyer1.number ? `nº ${buyer1.number}` : "", buyer1.complement, buyer1.neighborhood].filter(Boolean).join(", ").slice(0, 300),
      zipCode: buyer1.zipCode,
      cityState: [buyer1.city, buyer1.state].filter(Boolean).join("/"),
      monthlyIncomeOrRevenue: buyer1.formalGrossIncome || buyer1.informalGrossIncome,
      observations: String(fd.get("observations") || "").trim().slice(0, 2000),
      howFoundEnterprise: String(fd.get("howFoundEnterprise") || "").trim().slice(0, 200),
      purchaseGoal: String(fd.get("purchaseGoal") || "Moradia").slice(0, 40),
      purchaseGoalOther: String(fd.get("purchaseGoalOther") || "").trim().slice(0, 100),
      attachedDocs: fd.getAll("attachedDocs").map(String).slice(0, 16),
      enterprise: String(fd.get("enterprise") || "").trim().slice(0, 160),
      tower: String(fd.get("tower") || "").trim().slice(0, 60),
      unit: String(fd.get("unit") || "").trim().slice(0, 60),
      salesCompany: String(fd.get("salesCompany") || "").trim().slice(0, 140),
      brokerName: String(fd.get("brokerName") || "").trim().slice(0, 120),
      brokerPhone: String(fd.get("brokerPhone") || "").trim().slice(0, 40),
      managerName: String(fd.get("managerName") || "").trim().slice(0, 120),
      managerPhone: String(fd.get("managerPhone") || "").trim().slice(0, 40),
      signatureDateText: String(fd.get("signatureDateText") || "").trim().slice(0, 80),
      buyer1,
      buyer2,
      attorney,
      status: String(fd.get("status") || "PENDENTE"),
      syncStatus: "SYNCED",
      updatedAt: serverTimestamp(),
    };

    try {
      const colRef = collection(state.db, "users", state.user.uid, "registrationForms");
      if (existing) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Ficha atualizada com sucesso!");
      } else {
        await addDoc(colRef, { ...payload, userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Ficha criada com sucesso!");
      }
      closeModal();
    } catch (err) {
      showToast(`Erro ao salvar ficha: ${err.message}`);
    }
  });
}

function openClientModal(existing = null) {
  const c = existing || { personType: "PF", source: "MANUAL" };
  openModal(`
    <div class="modal-header">
      <h3>${existing ? "Editar Cliente" : "Novo Cliente"}</h3>
      <button class="btn btn-outline btn-sm" data-close-modal type="button">Fechar</button>
    </div>
    <form id="client-form" class="modal-body">
      <div class="form-grid">
        <label class="field">Tipo
          <select name="personType">
            <option value="PF" ${c.personType === "PF" ? "selected" : ""}>PF</option>
            <option value="PJ" ${c.personType === "PJ" ? "selected" : ""}>PJ</option>
          </select>
        </label>
        ${fieldInput("Nome / Razão Social *", "name", c.name || "", "text", "required")}
        ${fieldInput("Nome Fantasia", "tradeName", c.tradeName || "")}
        ${fieldInput("CPF / CNPJ", "documentNumber", c.documentNumber || "")}
        ${fieldInput("RG / IE", "rgOrStateReg", c.rgOrStateReg || "")}
        ${fieldInput("Telefone", "phone", c.phone || "")}
        ${fieldInput("E-mail", "email", c.email || "", "email")}
        ${fieldInput("Rua", "street", c.street || "")}
        ${fieldInput("Nº", "number", c.number || "")}
        ${fieldInput("Complemento", "complement", c.complement || "")}
        ${fieldInput("Bairro", "neighborhood", c.neighborhood || "")}
        ${fieldInput("Cidade", "city", c.city || "")}
        ${fieldInput("UF", "state", c.state || "")}
        ${fieldInput("CEP", "zipCode", c.zipCode || "")}
      </div>
      <label class="field">Observações
        <textarea name="notes">${escapeHtml(c.notes || "")}</textarea>
      </label>
    </form>
    <div class="modal-footer">
      <button class="btn btn-outline" data-close-modal type="button">Cancelar</button>
      <button class="btn btn-primary" form="client-form" type="submit">Salvar cliente</button>
    </div>
  `);

  $("#client-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const fd = new FormData(e.target);
    const payload = {
      personType: String(fd.get("personType") || "PF"),
      name: String(fd.get("name") || "").trim().slice(0, 160),
      tradeName: String(fd.get("tradeName") || "").trim().slice(0, 160),
      documentNumber: String(fd.get("documentNumber") || "").trim().slice(0, 32),
      rgOrStateReg: String(fd.get("rgOrStateReg") || "").trim().slice(0, 60),
      phone: String(fd.get("phone") || "").trim().slice(0, 40),
      email: String(fd.get("email") || "").trim().slice(0, 160),
      street: String(fd.get("street") || "").trim().slice(0, 200),
      number: String(fd.get("number") || "").trim().slice(0, 30),
      complement: String(fd.get("complement") || "").trim().slice(0, 100),
      neighborhood: String(fd.get("neighborhood") || "").trim().slice(0, 100),
      city: String(fd.get("city") || "").trim().slice(0, 100),
      state: String(fd.get("state") || "").trim().toUpperCase().slice(0, 40),
      zipCode: String(fd.get("zipCode") || "").trim().slice(0, 20),
      notes: String(fd.get("notes") || "").trim().slice(0, 2000),
      source: c.source || "MANUAL",
      syncStatus: "SYNCED",
      updatedAt: serverTimestamp(),
    };
    try {
      const colRef = collection(state.db, "users", state.user.uid, "clients");
      if (existing) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Cliente atualizado!");
      } else {
        await addDoc(colRef, { ...payload, userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Cliente cadastrado!");
      }
      closeModal();
    } catch (err) {
      showToast(`Erro ao salvar cliente: ${err.message}`);
    }
  });
}

function pdfBox(label, val) {
  return `<div class="pdf-box"><span>${escapeHtml(label)}</span><strong>${escapeHtml(val || "")}</strong></div>`;
}

function printProposal(p) {
  const p1 = p.proponent1 || {};
  const p2 = p.proponent2 || {};
  const propBlock = (title, d) => `
    <div>
      <div style="background:#0f2942;color:#fff;padding:4px 8px;font-weight:700;font-size:9px;margin-bottom:4px;">${title}</div>
      ${pdfBox("Nome Completo", d.fullName)}
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr;">${pdfBox("CPF", d.cpf)}${pdfBox("RG / Órgão", d.rgIssuer)}</div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1.3fr;">${pdfBox("Telefone", d.phone)}${pdfBox("E-mail", d.email)}</div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr 1fr;">${pdfBox("Data Nasc.", d.birthDate)}${pdfBox("Estado Civil", d.maritalStatus)}${pdfBox("Profissão", d.profession)}</div>
      <div class="pdf-grid" style="grid-template-columns:1.6fr 1fr;">${pdfBox("Endereço", d.address)}${pdfBox("Nº / Complemento", d.numberComplement)}</div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1.2fr 0.8fr;">${pdfBox("Bairro", d.neighborhood)}${pdfBox("Cidade / Estado", d.cityState)}${pdfBox("CEP", d.zipCode)}</div>
    </div>`;
  const rows = (p.items || [])
    .map(
      (it) => `<tr>
        <td>${escapeHtml(it.quantity)}</td>
        <td>${escapeHtml(it.description)}</td>
        <td>${escapeHtml(formatBrl(it.unitPrice))}</td>
        <td>${escapeHtml(it.dueDate || "")}</td>
        <td><strong>${escapeHtml(formatBrl(Number(it.quantity || 0) * Number(it.unitPrice || 0)))}</strong></td>
      </tr>`
    )
    .join("");

  $("#print-area").innerHTML = `
    <div class="pdf-page">
      <div class="pdf-header-rej">
        <div>
          <div style="font-size:15px;font-weight:800;color:#0f2942;">REJ IMÓVEIS</div>
          <div style="font-size:12px;font-weight:700;color:#115b97;">PROPOSTA COMERCIAL — FICHA CADASTRAL E FLUXO DE VENDA</div>
          <div style="font-size:8px;color:#475569;">${escapeHtml(p.proposalNumber)} • Status: ${escapeHtml(p.status)}</div>
        </div>
        <div style="width:120px;">${pdfBox("Data da Proposta", p.proposalDate)}</div>
      </div>
      <div class="pdf-bar">01 Dados do Imóvel e Vendas</div>
      <div class="pdf-grid" style="grid-template-columns:2fr 1fr 1fr;">
        ${pdfBox("Empreendimento", p.enterprise)}${pdfBox("Unidade", p.unit)}${pdfBox("Torre / Bloco", p.towerBlock)}
      </div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr;">
        ${pdfBox("Corretor(a) 01", p.broker1)}${pdfBox("Gerente 01", p.manager1)}
      </div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr;">
        ${pdfBox("Corretor(a) 02", p.broker2)}${pdfBox("Equipe / Diretor", p.teamDirector)}
      </div>
      <div class="pdf-bar">02 Dados dos Proponentes</div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr;gap:10px;">
        ${propBlock("TITULAR 01", p1.fullName ? p1 : { fullName: p.clientName, cpf: p.clientDocument })}
        ${propBlock("TITULAR 02 / CÔNJUGE", p2)}
      </div>
      <div class="pdf-bar">03 Fluxo de Pagamento Detalhado</div>
      <table class="pdf-table">
        <thead><tr><th>QTD</th><th>DESCRIÇÃO DA PARCELA</th><th>VALOR UNIT.</th><th>VENCIMENTO</th><th>SUBTOTAL</th></tr></thead>
        <tbody>${rows}</tbody>
      </table>
      <div style="display:flex;justify-content:flex-end;gap:16px;padding:8px;background:#f1f5f9;border:1px solid #cbd5e1;font-weight:700;">
        ${p.discount > 0 ? `<span>Desconto: -${escapeHtml(formatBrl(p.discount))}</span>` : ""}
        <span>VALOR TOTAL DA PROPOSTA: ${escapeHtml(formatBrl(p.totalValue))}</span>
      </div>
      <div class="pdf-bar">04 Observações e Condições Especiais</div>
      ${pdfBox("Condições / Observações", `${p.paymentTerms ? `Condições: ${p.paymentTerms} • Validade: ${p.validityDays} dias. ` : ""}${p.notes || ""}`)}
      <div class="pdf-sigs">
        <div>Assinatura do Proponente 01</div>
        <div>Assinatura do Proponente 02</div>
        <div>Corretor(a) Responsável</div>
      </div>
    </div>`;
  window.print();
}

function printBuyerSummary(title, b = {}) {
  return `
    <div class="plano-section">${escapeHtml(title)}</div>
    <div class="pdf-grid" style="grid-template-columns:2fr 1fr 1fr;">
      ${pdfBox("Nome Completo", b.fullName)}${pdfBox("CPF", b.cpf)}${pdfBox("RG / Órgão / Emissão", `${b.rg || ""} ${b.rgIssuer || ""} ${b.rgIssueDate || ""}`.trim())}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1fr 1fr;">
      ${pdfBox("Pai", b.fatherName)}${pdfBox("Mãe", b.motherName)}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1fr 1fr 1fr 1fr;">
      ${pdfBox("Nacionalidade", b.nationality)}${pdfBox("Naturalidade", b.birthplace)}${pdfBox("Nascimento", b.birthDate)}${pdfBox("Estado Civil", b.maritalStatus)}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1.5fr 0.6fr 1fr 1fr;">
      ${pdfBox("Endereço", b.address)}${pdfBox("Nº", b.number)}${pdfBox("Bairro", b.neighborhood)}${pdfBox("Cidade/UF", `${b.city || ""}/${b.state || ""}`)}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1fr 1fr 1fr 1fr;">
      ${pdfBox("CEP", b.zipCode)}${pdfBox("Residência", b.residenceType)}${pdfBox("Celular", b.mobilePhone)}${pdfBox("E-mail", b.email)}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1.4fr 1fr 1fr;">
      ${pdfBox("Empresa", b.companyName)}${pdfBox("Cargo", b.jobTitle)}${pdfBox("Renda Formal / Informal", `${b.formalGrossIncome || ""} ${b.informalGrossIncome ? `/ ${b.informalGrossIncome}` : ""}`.trim())}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1fr 1fr 1fr;">
      ${pdfBox("FGTS", b.fgtsValue)}${pdfBox("3 anos FGTS?", b.fgtsThreeYears)}${pdfBox("Prazo Preferido", b.preferredTerm)}
    </div>
    <div class="pdf-grid" style="grid-template-columns:1fr 1fr;">
      ${pdfBox("Referência 1", `${b.ref1Name || ""} ${b.ref1Phone || ""}`.trim())}${pdfBox("Referência 2", `${b.ref2Name || ""} ${b.ref2Phone || ""}`.trim())}
    </div>`;
}

function printForm(f) {
  const at = f.attorney || {};
  $("#print-area").innerHTML = `
    <div class="pdf-page">
      <div class="plano-top"><div class="plano-brand">PLANO&amp;PLANO</div><strong>FICHA CADASTRAL — ${escapeHtml(f.status)}</strong></div>
      <div class="pdf-grid" style="grid-template-columns:1.5fr 1fr 1fr;">
        ${pdfBox("Como conheceu?", f.howFoundEnterprise)}${pdfBox("Objetivo", `${f.purchaseGoal || ""} ${f.purchaseGoalOther || ""}`.trim())}${pdfBox("Adquirente", f.personType === "PJ" ? "Pessoa Jurídica" : "Pessoa Física")}
      </div>
      ${pdfBox("Documentos Anexos", (f.attachedDocs || []).join(" • "))}
      <div class="pdf-grid" style="grid-template-columns:2fr 1fr 1fr;">
        ${pdfBox("Empreendimento", f.enterprise)}${pdfBox("Torre", f.tower)}${pdfBox("Unidade", f.unit)}
      </div>
      <div class="pdf-grid" style="grid-template-columns:1fr 1fr 1fr;">
        ${pdfBox("Empresa Vendas", f.salesCompany)}${pdfBox("Corretor", `${f.brokerName || ""} ${f.brokerPhone || ""}`.trim())}${pdfBox("Gerente", `${f.managerName || ""} ${f.managerPhone || ""}`.trim())}
      </div>
      ${printBuyerSummary("PRIMEIRO COMPRADOR", f.buyer1 || { fullName: f.fullNameOrCompany, cpf: f.cpfOrCnpj })}
    </div>
    <div class="pdf-page">
      <div class="plano-top"><div class="plano-brand">PLANO&amp;PLANO</div><strong>SEGUNDO COMPRADOR, PROCURADOR E ASSINATURAS</strong></div>
      ${printBuyerSummary("SEGUNDO COMPRADOR", f.buyer2 || {})}
      <div class="plano-section">DADOS DO PROCURADOR</div>
      <div class="pdf-grid" style="grid-template-columns:2fr 1fr 1fr;">
        ${pdfBox("Nome Completo", at.fullName)}${pdfBox("Profissão", at.profession)}${pdfBox("E-mail", at.email)}
      </div>
      <div class="pdf-grid" style="grid-template-columns:1.5fr 1fr 1fr;">
        ${pdfBox("Endereço", `${at.address || ""} ${at.number || ""}`.trim())}${pdfBox("Cidade/UF", `${at.city || ""}/${at.state || ""}`)}${pdfBox("Celular", at.mobilePhone)}
      </div>
      <p style="margin-top:16px;font-size:8.5px;color:#475569;">Declaro que as informações contidas nesta ficha cadastral, de caráter confidencial, são exatas e de minha inteira responsabilidade sujeitando-me, se inverídicas, às penas estabelecidas no Código Penal Vigente.</p>
      <p style="margin-top:12px;">${escapeHtml(f.signatureDateText || "São Paulo, ____ de _______________ de 20____")}</p>
      <div class="pdf-sigs" style="grid-template-columns:1fr 1fr;margin-top:42px;">
        <div>Assinatura 1º Comprador</div>
        <div>Assinatura 2º Comprador</div>
      </div>
    </div>`;
  window.print();
}

function downloadFile(name, content, type) {
  const blob = new Blob([content], { type });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = name;
  a.click();
  URL.revokeObjectURL(a.href);
}

function exportCsv() {
  if (state.view === "forms") {
    const header = ["Nome", "CPF", "Empreendimento", "Torre", "Unidade", "Objetivo", "Corretor", "Status"];
    const rows = state.forms.map((f) => [f.fullNameOrCompany, f.cpfOrCnpj, f.enterprise, f.tower, f.unit, f.purchaseGoal, f.brokerName, f.status]);
    downloadFile("fichas_cadastrais.csv", [header, ...rows].map((r) => r.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
  } else {
    const header = ["Numero", "Data", "Empreendimento", "Unidade", "Cliente", "CPF", "Total", "Status"];
    const rows = state.proposals.map((p) => [p.proposalNumber, p.proposalDate, p.enterprise, p.unit, p.clientName, p.clientDocument, p.totalValue, p.status]);
    downloadFile("propostas_comerciais.csv", [header, ...rows].map((r) => r.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
  }
  showToast("CSV exportado com sucesso!");
}

function exportJson() {
  const data = { exportedAt: new Date().toISOString(), proposals: state.proposals, registrationForms: state.forms, clients: state.clients };
  downloadFile("docflow_backup.json", JSON.stringify(data, null, 2), "application/json;charset=utf-8");
  showToast("Backup JSON exportado!");
}

function bindEvents() {
  $("#btn-save-config").addEventListener("click", async () => {
    const cfg = {
      apiKey: $("#cfg-api-key").value.trim(),
      appId: $("#cfg-app-id").value.trim(),
      authDomain: $("#cfg-auth-domain").value.trim(),
      projectId: $("#cfg-project-id").value.trim(),
      databaseId: $("#cfg-database-id").value.trim(),
    };
    localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
    const ok = await initFirebaseFromConfig(cfg);
    if (ok) showToast("Configuração Firebase salva!");
  });

  $("#btn-google-login").addEventListener("click", async () => {
    if (!state.auth) {
      const ok = await initFirebaseFromConfig(loadConfig());
      if (!ok) return;
    }
    try {
      await signInWithPopup(state.auth, new GoogleAuthProvider());
    } catch (err) {
      showAuthError(`Erro no login Google: ${err.message || err}`);
    }
  });

  $("#btn-logout").addEventListener("click", () => state.auth && signOut(state.auth));
  $("#btn-export-csv").addEventListener("click", exportCsv);
  $("#btn-export-json").addEventListener("click", exportJson);

  $("#btn-new-proposal").addEventListener("click", () => openProposalModal());
  $("#btn-new-proposal-2").addEventListener("click", () => openProposalModal());
  $("#btn-new-form").addEventListener("click", () => openFormModal());
  $("#btn-new-form-2").addEventListener("click", () => openFormModal());
  $("#btn-new-client").addEventListener("click", () => openClientModal());

  $$(".nav-btn").forEach((b) => b.addEventListener("click", () => switchView(b.dataset.view)));
  $$("[data-goto]").forEach((b) => b.addEventListener("click", () => switchView(b.dataset.goto)));

  $("#proposal-search").addEventListener("input", (e) => { state.proposalSearch = e.target.value; renderProposalsTable(); });
  $("#proposal-status-filter").addEventListener("change", (e) => { state.proposalStatus = e.target.value; renderProposalsTable(); });
  $("#form-search").addEventListener("input", (e) => { state.formSearch = e.target.value; renderFormsTable(); });
  $("#form-status-filter").addEventListener("change", (e) => { state.formStatus = e.target.value; renderFormsTable(); });
  $("#client-search").addEventListener("input", (e) => { state.clientSearch = e.target.value; renderClientsTable(); });

  document.body.addEventListener("change", async (e) => {
    if (!e.target.classList.contains("inline-status")) return;
    const { kind, id } = e.target.dataset;
    const colName = kind === "proposal" ? "proposals" : "registrationForms";
    try {
      await updateDoc(doc(state.db, "users", state.user.uid, colName, id), {
        status: e.target.value,
        updatedAt: serverTimestamp(),
      });
      showToast("Status atualizado!");
    } catch (err) {
      showToast(`Erro ao atualizar status: ${err.message}`);
    }
  });

  document.body.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-action]");
    if (!btn) return;
    const { action, id } = btn.dataset;

    if (action === "edit-proposal") openProposalModal(state.proposals.find((p) => p.id === id));
    if (action === "print-proposal") printProposal(state.proposals.find((p) => p.id === id));
    try {
      if (action === "delete-proposal" && confirm("Excluir esta proposta comercial?")) {
        await deleteDoc(doc(state.db, "users", state.user.uid, "proposals", id));
        showToast("Proposta excluída.");
      }
      if (action === "delete-form" && confirm("Excluir esta ficha cadastral?")) {
        await deleteDoc(doc(state.db, "users", state.user.uid, "registrationForms", id));
        showToast("Ficha excluída.");
      }
      if (action === "delete-client" && confirm("Excluir este cliente?")) {
        await deleteDoc(doc(state.db, "users", state.user.uid, "clients", id));
        showToast("Cliente excluído.");
      }
    } catch (err) {
      showToast(`Erro ao excluir registro: ${err.message || "verifique sua conexão"}`);
    }
    if (action === "edit-form") openFormModal(state.forms.find((f) => f.id === id));
    if (action === "print-form") printForm(state.forms.find((f) => f.id === id));
    if (action === "edit-client") openClientModal(state.clients.find((c) => c.id === id));
  });
}

(function boot() {
  bindEvents();
  const cfg = loadConfig();
  fillConfigInputs(cfg);
  if (cfg.apiKey && cfg.appId) initFirebaseFromConfig(cfg);
})();
