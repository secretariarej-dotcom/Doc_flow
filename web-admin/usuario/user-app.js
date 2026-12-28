import { initializeApp, getApps, deleteApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signOut,
  onAuthStateChanged,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  initializeFirestore,
  collection,
  doc,
  addDoc,
  setDoc,
  getDoc,
  updateDoc,
  deleteDoc,
  writeBatch,
  getDocsFromServer,
  onSnapshot,
  query,
  where,
  serverTimestamp,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import {
  CONFIG_STORAGE_KEY,
  TEAM_BASE,
  ADMIN_EMAIL,
  DEFAULT_META,
  ALLOWED_MIMES,
  MAX_FILE_BYTES,
  CHUNK_CHAR_SIZE,
  escapeHtml,
  isSafeHttpUrl,
  safeSigImg,
  formatBrl,
  todayPtBr,
  tsMillis,
  formatTsPtBr,
  formatBytes,
  digitsOnly,
  maskCpfOrCnpj,
  sanitizeDatabaseId,
  loadConfig,
  statusPill,
  readFileAsBase64,
  splitBase64Chunks,
  reassembleAttachments,
  openSignaturePadDialog,
} from "./user-helpers.js?v=20261227u1";
import { createUserModals } from "./user-modals.js?v=20261228c";
import { openOcrUploadModal } from "../ocr-helper.js?v=20261228c";

const VIEW_META = {
  home: { title: "Início", subtitle: "Seus registros pessoais sincronizados" },
  send: { title: "Enviar Dossiê", subtitle: "Envie proposta, ficha e anexos para a secretaria" },
  proposals: { title: "Propostas", subtitle: "Suas propostas comerciais em andamento" },
  forms: { title: "Fichas Cadastrais", subtitle: "Preenchimento digital com assinatura na tela" },
  clients: { title: "Clientes", subtitle: "Sua carteira de clientes PF e PJ" },
  secretary: { title: "Secretaria de Vendas", subtitle: "Comissões, contratos, WeboPay e assinaturas" },
};

const DOC_TYPE_LABELS = {
  PROPOSTA: "Proposta",
  FICHA_CADASTRAL: "Ficha Cadastral",
  CONTRATO: "Contrato",
  DISTRATO: "Distrato",
  ADITIVO: "Aditivo",
  OUTRO: "Outro",
};

const CONTRACT_TYPE_LABELS = {
  CCV: "Compra e Venda (CCV)",
  FINANCIAMENTO: "Financiamento",
  PERMUTA: "Permuta",
  DISTRATO: "Distrato",
  ADITIVO: "Aditivo",
};

const CHARGE_TYPE_LABELS = {
  SINAL: "Sinal",
  COMISSAO: "Comissão",
  ATO: "Ato",
  MENSALIDADE: "Mensalidade",
  INTERMEDIARIA: "Intermediária",
  REPASSE: "Repasse",
};

const CHANNEL_LABELS = {
  APP_TELA: "Na tela",
  WHATSAPP: "WhatsApp",
  EMAIL: "E-mail",
  PRESENCIAL: "Presencial",
  CLICKSIGN: "ClickSign",
  DOCUSIGN: "DocuSign",
};

const CATEGORY_LABELS = {
  PROPOSTA_PDF: "Proposta PDF",
  FICHA_PDF: "Ficha PDF",
  RG_CNH: "RG / CNH",
  CPF: "CPF",
  COMPROVANTE_RESIDENCIA: "Comprovante de residência",
  COMPROVANTE_RENDA: "Comprovante de renda",
  DOC_ANEXO: "Documento anexo",
  OUTRO: "Outro",
};

const state = {
  app: null,
  auth: null,
  db: null,
  user: null,
  isAdmin: false,
  accessReady: false,
  myInvite: null,
  myRequest: null,
  pendingInviteToken: "",
  inviteErrorMsg: "",
  redeemingToken: false,
  view: "home",
  secTab: "comissoes",
  pendingFiles: [],
  clients: [],
  proposals: [],
  forms: [],
  submissions: [],
  commissions: [],
  contracts: [],
  webopayRecords: [],
  signatureRequests: [],
  proposalsSearch: "",
  formsSearch: "",
  clientsSearch: "",
  syncErrors: {},
  dataUnsubscribers: [],
  accessUnsubscribers: [],
  activeDatabaseId: DEFAULT_META.databaseId,
  activeProjectId: DEFAULT_META.projectId,
  toastTimer: null,
  activeObjectUrls: [],
};

const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

function teamCol(name) {
  return collection(state.db, ...TEAM_BASE, name);
}

function teamDoc(name, id) {
  return doc(state.db, ...TEAM_BASE, name, id);
}

function showToast(msg) {
  const el = $("#toast");
  if (!el) return;
  el.textContent = String(msg || "");
  el.classList.remove("hidden");
  clearTimeout(state.toastTimer);
  state.toastTimer = setTimeout(() => el.classList.add("hidden"), 3200);
}

function showAuthError(msg) {
  const el = $("#auth-error");
  if (!el) return;
  if (!msg) {
    el.classList.add("hidden");
    el.textContent = "";
    return;
  }
  el.textContent = msg;
  el.classList.remove("hidden");
}

function showSyncBanner(msg, isError = false) {
  const el = $("#sync-banner");
  if (!el) return;
  if (!msg) {
    el.classList.add("hidden");
    el.textContent = "";
    el.classList.remove("error");
    return;
  }
  el.textContent = msg;
  el.classList.toggle("error", isError);
  el.classList.remove("hidden");
}

function renderSyncErrors() {
  const entries = Object.entries(state.syncErrors).filter(([, v]) => Boolean(v));
  if (!entries.length) {
    showSyncBanner("");
    return;
  }
  const summary = entries.map(([k, v]) => `${k}: ${v}`).join(" • ");
  showSyncBanner(`Aviso de sincronização — ${summary}`, true);
}

function revokeActiveUrls() {
  while (state.activeObjectUrls.length) {
    try { URL.revokeObjectURL(state.activeObjectUrls.pop()); } catch { /* noop */ }
  }
}

function clearUnsubscribers(list) {
  while (list.length) {
    const fn = list.pop();
    try { fn(); } catch { /* noop */ }
  }
}

function resetUserData() {
  state.clients = [];
  state.proposals = [];
  state.forms = [];
  state.submissions = [];
  state.commissions = [];
  state.contracts = [];
  state.webopayRecords = [];
  state.signatureRequests = [];
  state.syncErrors = {};
  state.pendingFiles = [];
  renderFilesPreview();
  showSyncBanner("");
}

function sortByRecent(items) {
  return [...items].sort((a, b) => (tsMillis(b.updatedAt) || tsMillis(b.createdAt)) - (tsMillis(a.updatedAt) || tsMillis(a.createdAt)));
}

function buildWhatsAppLink(phone, text) {
  const digits = digitsOnly(phone);
  const full = digits ? (digits.startsWith("55") || digits.length > 11 ? digits : `55${digits}`) : "";
  const encoded = encodeURIComponent(text);
  return full ? `https://wa.me/${full}?text=${encoded}` : `https://wa.me/?text=${encoded}`;
}

function withTimeout(promise, ms = 12000) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("Tempo limite excedido ao consultar o servidor.")), ms);
    promise.then(
      (res) => { clearTimeout(timer); resolve(res); },
      (err) => { clearTimeout(timer); reject(err); },
    );
  });
}

function applyConfigToInputs(cfg) {
  if ($("#cfg-api-key")) $("#cfg-api-key").value = cfg.apiKey || "";
  if ($("#cfg-app-id")) $("#cfg-app-id").value = cfg.appId || "";
  if ($("#cfg-auth-domain")) $("#cfg-auth-domain").value = cfg.authDomain || DEFAULT_META.authDomain;
  if ($("#cfg-project-id")) $("#cfg-project-id").value = cfg.projectId || DEFAULT_META.projectId;
  if ($("#cfg-database-id")) $("#cfg-database-id").value = cfg.databaseId || DEFAULT_META.databaseId;
  const panel = $("#firebase-config-panel");
  if (panel && (!cfg.apiKey || !cfg.appId)) panel.open = true;
}

function saveConfigFromInputs() {
  const cfg = {
    apiKey: ($("#cfg-api-key")?.value || "").trim(),
    appId: ($("#cfg-app-id")?.value || "").trim(),
    authDomain: ($("#cfg-auth-domain")?.value || "").trim() || DEFAULT_META.authDomain,
    projectId: ($("#cfg-project-id")?.value || "").trim() || DEFAULT_META.projectId,
    databaseId: sanitizeDatabaseId($("#cfg-database-id")?.value),
  };
  if (!cfg.apiKey || !cfg.appId) {
    showAuthError("Preencha API Key e App ID do Firebase Web App para conectar.");
    return null;
  }
  localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
  if ($("#cfg-database-id")) $("#cfg-database-id").value = cfg.databaseId;
  showAuthError("");
  return cfg;
}

async function initFirebase() {
  const cfg = loadConfig();
  applyConfigToInputs(cfg);
  state.activeDatabaseId = cfg.databaseId;
  state.activeProjectId = cfg.projectId;

  if (!cfg.apiKey || !cfg.appId) {
    showAuthError("Configure a API Key e o App ID do Firebase Web abaixo para entrar.");
    return false;
  }

  for (const existingApp of getApps()) {
    try { await deleteApp(existingApp); } catch { /* noop */ }
  }

  const app = initializeApp({
    apiKey: cfg.apiKey,
    appId: cfg.appId,
    authDomain: cfg.authDomain,
    projectId: cfg.projectId,
  });
  state.app = app;
  state.auth = getAuth(app);
  state.db = initializeFirestore(app, { experimentalAutoDetectLongPolling: true }, cfg.databaseId);

  onAuthStateChanged(state.auth, handleAuthChange);
  return true;
}

function showScreen(name) {
  $("#auth-screen")?.classList.toggle("hidden", name !== "auth");
  $("#access-gate-screen")?.classList.toggle("hidden", name !== "gate");
  $("#user-shell")?.classList.toggle("hidden", name !== "app");
  $("#mobile-nav")?.classList.toggle("hidden", name !== "app");
}

function handleAuthChange(user) {
  clearUnsubscribers(state.accessUnsubscribers);
  clearUnsubscribers(state.dataUnsubscribers);
  resetUserData();
  state.user = user || null;
  state.isAdmin = false;
  state.accessReady = false;
  state.myInvite = null;
  state.myRequest = null;

  if (!user) {
    showScreen("auth");
    return;
  }

  const emailLower = String(user.email || "").toLowerCase();
  const displayName = user.displayName || emailLower.split("@")[0] || "Usuário";
  state.isAdmin = emailLower === ADMIN_EMAIL && user.emailVerified !== false;

  if ($("#rail-user-name")) $("#rail-user-name").textContent = displayName;
  if ($("#rail-user-email")) $("#rail-user-email").textContent = emailLower;
  if ($("#gate-user-email")) $("#gate-user-email").textContent = emailLower;
  if ($("#home-greeting")) $("#home-greeting").textContent = `Olá, ${displayName.split(" ")[0]}!`;
  $("#link-admin-panel")?.classList.toggle("hidden", !state.isAdmin);

  if (state.isAdmin) {
    state.pendingInviteToken = "";
    state.inviteErrorMsg = "";
    enterAppWorkspace();
    return;
  }

  watchBrokerAccess(user, emailLower);
}

const INVITE_TOKEN_RE = /^[A-Za-z0-9_-]{16,64}$/;

function captureInviteTokenFromUrl() {
  try {
    const url = new URL(window.location.href);
    const raw = (url.searchParams.get("convite") || "").trim();
    if (!raw) return;
    if (INVITE_TOKEN_RE.test(raw)) {
      state.pendingInviteToken = raw;
      const banner = $("#auth-invite-banner");
      if (banner) {
        banner.textContent = "Convite de usuário detectado! Entre com sua conta Google para ativar seu acesso exclusivo de usuário.";
        banner.classList.remove("hidden");
      }
    }
    url.searchParams.delete("convite");
    const clean = url.pathname + (url.search ? url.search : "") + (url.hash || "");
    window.history.replaceState({}, "", clean);
  } catch { /* noop */ }
}

async function redeemInviteToken(user, emailLower, token) {
  if (state.redeemingToken || !token || !state.db) return;
  state.redeemingToken = true;
  state.inviteErrorMsg = "";
  updateGateUi();

  try {
    if (user.emailVerified === false) {
      throw new Error("Verifique seu e-mail Google antes de usar o link de convite.");
    }
    const linkRef = teamDoc("userInviteLinks", token);
    const linkSnap = await getDoc(linkRef);
    if (!linkSnap.exists()) {
      throw new Error("Este link de convite é inválido ou foi removido pela secretaria.");
    }
    const lnk = linkSnap.data() || {};
    if (!lnk.active) {
      throw new Error("Este link de convite foi desativado pela secretaria.");
    }
    if (lnk.role !== "BROKER") {
      throw new Error("Este link não é válido para acesso de usuário.");
    }
    const expMs = lnk.expiresAt && typeof lnk.expiresAt.toMillis === "function"
      ? lnk.expiresAt.toMillis()
      : (lnk.expiresAt?.seconds ? lnk.expiresAt.seconds * 1000 : 0);
    if (expMs && expMs <= Date.now()) {
      throw new Error("Este link de convite expirou. Solicite um novo à secretaria.");
    }
    const usedCount = Number(lnk.usedCount || 0);
    const maxUses = Number(lnk.maxUses || 1);
    if (usedCount >= maxUses) {
      throw new Error("Este link de convite já atingiu o limite de usos.");
    }
    const expectedEmail = String(lnk.expectedEmail || "").trim().toLowerCase();
    if (expectedEmail && expectedEmail !== emailLower) {
      throw new Error(`Este link foi restrito a outro e-mail (${expectedEmail}).`);
    }

    const batch = writeBatch(state.db);
    batch.set(teamDoc("invites", emailLower), {
      email: emailLower,
      displayName: String(user.displayName || lnk.label || emailLower.split("@")[0]).slice(0, 120),
      role: "BROKER",
      active: true,
      inviteToken: token,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    batch.update(linkRef, {
      usedCount: usedCount + 1,
      lastUsedByEmail: emailLower,
      lastUsedByUid: user.uid,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await batch.commit();

    state.pendingInviteToken = "";
    state.inviteErrorMsg = "";
    showToast("Acesso de usuário ativado com sucesso!");
  } catch (err) {
    state.pendingInviteToken = "";
    state.inviteErrorMsg = err?.message || "Não foi possível ativar o link de convite.";
    updateGateUi();
  } finally {
    state.redeemingToken = false;
  }
}

function watchBrokerAccess(user, emailLower) {
  showScreen("gate");
  updateGateUi();

  const invUnsub = onSnapshot(
    teamDoc("invites", emailLower),
    (snap) => {
      state.myInvite = snap.exists() ? snap.data() : null;
      if (state.myInvite && state.myInvite.active === true) {
        state.pendingInviteToken = "";
        state.inviteErrorMsg = "";
        if (!state.accessReady) enterAppWorkspace();
      } else {
        if (!snap.exists() && state.pendingInviteToken && !state.redeemingToken) {
          redeemInviteToken(user, emailLower, state.pendingInviteToken);
          return;
        }
        clearUnsubscribers(state.dataUnsubscribers);
        state.accessReady = false;
        showScreen("gate");
        updateGateUi();
      }
    },
    () => {
      state.myInvite = null;
      updateGateUi();
    },
  );

  const reqUnsub = onSnapshot(
    teamDoc("accessRequests", user.uid),
    (snap) => {
      state.myRequest = snap.exists() ? snap.data() : null;
      updateGateUi();
    },
    () => {
      state.myRequest = null;
      updateGateUi();
    },
  );

  state.accessUnsubscribers.push(invUnsub, reqUnsub);
}

function updateGateUi() {
  const titleEl = $("#gate-title");
  const msgEl = $("#gate-message");
  const badgeEl = $("#gate-status-badge");
  const btnReq = $("#btn-request-access");

  if (state.redeemingToken) {
    if (titleEl) titleEl.textContent = "Ativando seu acesso...";
    if (msgEl) msgEl.textContent = "Validando seu link de convite de usuário.";
    if (badgeEl) badgeEl.classList.add("hidden");
    if (btnReq) btnReq.classList.add("hidden");
    return;
  }

  if (state.inviteErrorMsg) {
    if (titleEl) titleEl.textContent = "Link de convite não utilizado";
    if (msgEl) msgEl.textContent = state.inviteErrorMsg;
    if (badgeEl) { badgeEl.innerHTML = statusPill("RECUSADO"); badgeEl.classList.remove("hidden"); }
    if (btnReq) { btnReq.textContent = "Solicitar acesso à secretaria"; btnReq.disabled = false; btnReq.classList.remove("hidden"); }
    return;
  }

  if (state.myInvite && state.myInvite.active === false) {
    if (titleEl) titleEl.textContent = "Acesso suspenso";
    if (msgEl) msgEl.textContent = "Seu acesso está temporariamente inativo. Fale com a secretaria da R&J Imóveis.";
    if (badgeEl) { badgeEl.innerHTML = statusPill("RECUSADO"); badgeEl.classList.remove("hidden"); }
    if (btnReq) btnReq.classList.add("hidden");
    return;
  }

  const reqStatus = state.myRequest?.status;
  if (reqStatus === "PENDING") {
    if (titleEl) titleEl.textContent = "Solicitação enviada";
    if (msgEl) msgEl.textContent = "Aguarde a aprovação da secretaria. Assim que liberado, o portal abrirá automaticamente.";
    if (badgeEl) { badgeEl.innerHTML = statusPill("PENDENTE"); badgeEl.classList.remove("hidden"); }
    if (btnReq) { btnReq.textContent = "Solicitação em análise"; btnReq.disabled = true; btnReq.classList.remove("hidden"); }
    return;
  }

  if (reqStatus === "REJECTED") {
    if (titleEl) titleEl.textContent = "Solicitação não aprovada";
    if (msgEl) msgEl.textContent = "Entre em contato com a secretaria para verificar seu cadastro.";
    if (badgeEl) { badgeEl.innerHTML = statusPill("RECUSADO"); badgeEl.classList.remove("hidden"); }
    if (btnReq) { btnReq.classList.add("hidden"); }
    return;
  }

  if (titleEl) titleEl.textContent = "Acesso restrito";
  if (msgEl) msgEl.textContent = "Sua conta ainda não foi liberada pela secretaria. Solicite seu acesso abaixo para começar a usar o DocFlow.";
  if (badgeEl) badgeEl.classList.add("hidden");
  if (btnReq) { btnReq.textContent = "Solicitar acesso à secretaria"; btnReq.disabled = false; btnReq.classList.remove("hidden"); }
}

async function requestAccess() {
  if (!state.user || !state.db) return;
  const btn = $("#btn-request-access");
  if (btn) btn.disabled = true;
  try {
    await setDoc(teamDoc("accessRequests", state.user.uid), {
      uid: state.user.uid,
      email: String(state.user.email || "").toLowerCase().slice(0, 160),
      displayName: String(state.user.displayName || "").slice(0, 120),
      status: "PENDING",
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    showToast("Solicitação enviada para a secretaria!");
  } catch (err) {
    showToast(`Erro ao solicitar acesso: ${err?.message || "verifique seu e-mail verificado"}`);
    if (btn) btn.disabled = false;
  }
}

function enterAppWorkspace() {
  state.accessReady = true;
  showScreen("app");
  setView(state.view);
  attachUserListeners();
  forceServerSync(false);
}

// Always scoped to current user's UID so even an admin sees their personal workspace here.
function userQuery(colName) {
  return query(teamCol(colName), where("userId", "==", state.user.uid));
}

function attachUserListeners() {
  clearUnsubscribers(state.dataUnsubscribers);
  const bindings = [
    ["clients", "clients"],
    ["proposals", "proposals"],
    ["registrationForms", "forms"],
    ["submissions", "submissions"],
    ["commissions", "commissions"],
    ["contracts", "contracts"],
    ["webopayRecords", "webopayRecords"],
    ["signatureRequests", "signatureRequests"],
  ];

  for (const [colName, key] of bindings) {
    const unsub = onSnapshot(
      userQuery(colName),
      (snap) => {
        state[key] = sortByRecent(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        delete state.syncErrors[colName];
        renderSyncErrors();
        renderAll();
      },
      (err) => {
        state.syncErrors[colName] = err?.code || err?.message || "erro";
        renderSyncErrors();
      },
    );
    state.dataUnsubscribers.push(unsub);
  }
}

async function forceServerSync(showFeedback = true) {
  if (!state.user || !state.db) return;
  const btn = $("#btn-sync");
  if (btn) { btn.disabled = true; btn.textContent = "Atualizando..."; }
  if (showFeedback) showSyncBanner("Sincronizando com o servidor...");

  const bindings = [
    ["clients", "clients"],
    ["proposals", "proposals"],
    ["registrationForms", "forms"],
    ["submissions", "submissions"],
    ["commissions", "commissions"],
    ["contracts", "contracts"],
    ["webopayRecords", "webopayRecords"],
    ["signatureRequests", "signatureRequests"],
  ];

  let okCount = 0;
  await Promise.all(
    bindings.map(async ([colName, key]) => {
      try {
        const snap = await withTimeout(getDocsFromServer(userQuery(colName)), 12000);
        state[key] = sortByRecent(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        delete state.syncErrors[colName];
        okCount += 1;
      } catch (err) {
        state.syncErrors[colName] = err?.code || err?.message || "timeout";
      }
    }),
  );

  renderAll();
  renderSyncErrors();
  if (btn) { btn.disabled = false; btn.textContent = "Atualizar"; }
  if (showFeedback) {
    if (okCount === bindings.length) showToast("Dados atualizados!");
    else showToast(`Atualizado (${okCount}/${bindings.length}). Verifique avisos.`);
  }
}

function setView(viewName) {
  const valid = VIEW_META[viewName] ? viewName : "home";
  state.view = valid;

  Object.keys(VIEW_META).forEach((v) => {
    $(`#view-${v}`)?.classList.toggle("hidden", v !== valid);
  });

  $$(".nav-btn[data-view]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.view === valid);
  });

  const meta = VIEW_META[valid];
  if ($("#page-title")) $("#page-title").textContent = meta.title;
  if ($("#page-subtitle")) $("#page-subtitle").textContent = meta.subtitle;
  window.scrollTo({ top: 0, behavior: "instant" });
}

function renderAll() {
  renderKpis();
  renderHomeSubmissions();
  renderSendSelects();
  renderSubmissionsList();
  renderProposals();
  renderForms();
  renderClients();
  renderSecretary();
}

function renderKpis() {
  const approvedProp = state.proposals.filter((p) => p.status === "APROVADA").length;
  const analyzingForms = state.forms.filter((f) => f.status === "EM_ANALISE" || f.status === "PENDENTE").length;
  const pendingSubs = state.submissions.filter((s) => s.status === "ENVIADO" || s.status === "EM_ANALISE").length;

  if ($("#kpi-clients")) $("#kpi-clients").textContent = String(state.clients.length);
  if ($("#kpi-proposals")) $("#kpi-proposals").textContent = String(state.proposals.length);
  if ($("#kpi-proposals-meta")) $("#kpi-proposals-meta").textContent = `${approvedProp} aprovada(s)`;
  if ($("#kpi-forms")) $("#kpi-forms").textContent = String(state.forms.length);
  if ($("#kpi-forms-meta")) $("#kpi-forms-meta").textContent = `${analyzingForms} em andamento`;
  if ($("#kpi-submissions")) $("#kpi-submissions").textContent = String(state.submissions.length);
  if ($("#kpi-submissions-meta")) {
    $("#kpi-submissions-meta").textContent = pendingSubs ? `${pendingSubs} na secretaria` : "Acompanhe aqui";
  }
}

function submissionCardHtml(s) {
  const tags = [
    s.hasProposal ? "Proposta" : "",
    s.hasForm ? "Ficha" : "",
    Number(s.attachmentCount || 0) > 0 ? `${s.attachmentCount} anexo(s)` : "",
  ].filter(Boolean).join(" • ");

  return `<article class="record-card">
    <div class="record-top">
      <div style="min-width:0;">
        <div class="record-title">${escapeHtml(s.title || s.clientName || "Dossiê")}</div>
        <div class="record-sub">${escapeHtml(s.clientName || "")}${s.enterprise ? ` • ${escapeHtml(s.enterprise)}` : ""}${s.unit ? ` — Unid. ${escapeHtml(s.unit)}` : ""}</div>
        <div class="record-sub">${escapeHtml(tags || "Sem anexos")} • ${escapeHtml(formatTsPtBr(s.sentAt || s.createdAt))}</div>
      </div>
      ${statusPill(s.status || "ENVIADO")}
    </div>
    ${s.notes ? `<div class="record-sub" style="background:#f8fafc;padding:8px 10px;border-radius:10px;">${escapeHtml(s.notes)}</div>` : ""}
    <div class="record-actions">
      <button class="btn btn-outline btn-sm" data-sub-view="${escapeHtml(s.id)}" type="button">Ver anexos</button>
      <button class="btn btn-danger btn-sm" data-sub-del="${escapeHtml(s.id)}" type="button">Excluir</button>
    </div>
  </article>`;
}

function renderHomeSubmissions() {
  const el = $("#home-submissions-list");
  if (!el) return;
  const recent = state.submissions.slice(0, 3);
  if (!recent.length) {
    el.innerHTML = `<div class="empty-state">Você ainda não enviou nenhum dossiê. Toque em <strong>Enviar documentos</strong> para começar.</div>`;
    return;
  }
  el.innerHTML = recent.map(submissionCardHtml).join("");
}

function renderSubmissionsList() {
  const el = $("#submissions-list");
  if (!el) return;
  if (!state.submissions.length) {
    el.innerHTML = `<div class="empty-state">Nenhum envio realizado ainda. Preencha o formulário acima para enviar à secretaria.</div>`;
    return;
  }
  el.innerHTML = state.submissions.map(submissionCardHtml).join("");
}

function renderSendSelects() {
  const propSel = $("#send-proposal-select");
  const formSel = $("#send-form-select");
  if (propSel) {
    const cur = propSel.value;
    propSel.innerHTML = `<option value="">Nenhuma selecionada</option>` +
      state.proposals.map((p) =>
        `<option value="${escapeHtml(p.id)}" ${p.id === cur ? "selected" : ""}>${escapeHtml(p.proposalNumber)} — ${escapeHtml(p.clientName)} (${formatBrl(p.totalValue)})</option>`,
      ).join("");
  }
  if (formSel) {
    const cur = formSel.value;
    formSel.innerHTML = `<option value="">Nenhuma selecionada</option>` +
      state.forms.map((f) =>
        `<option value="${escapeHtml(f.id)}" ${f.id === cur ? "selected" : ""}>${escapeHtml(f.fullNameOrCompany)}${f.enterprise ? ` — ${escapeHtml(f.enterprise)}` : ""}</option>`,
      ).join("");
  }
}

function renderFilesPreview() {
  const el = $("#send-files-preview");
  if (!el) return;
  if (!state.pendingFiles.length) {
    el.innerHTML = "";
    return;
  }
  el.innerHTML = state.pendingFiles.map((file, idx) => `
    <div class="file-chip">
      <div style="min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">
        <strong>${escapeHtml(file.name)}</strong>
        <span style="color:var(--text-subtle);margin-left:6px;">${escapeHtml(formatBytes(file.size))}</span>
      </div>
      <button class="btn btn-danger btn-sm" type="button" data-rm-file="${idx}" aria-label="Remover arquivo">Remover</button>
    </div>
  `).join("");
}

function renderProposals() {
  const el = $("#proposals-list");
  if (!el) return;
  const q = state.proposalsSearch.trim().toLowerCase();
  const list = state.proposals.filter((p) => {
    if (!q) return true;
    return [p.proposalNumber, p.clientName, p.clientDocument, p.enterprise, p.title, p.unit]
      .some((v) => String(v || "").toLowerCase().includes(q));
  });
  if (!list.length) {
    el.innerHTML = `<div class="empty-state">${q ? "Nenhuma proposta encontrada." : "Você ainda não criou propostas. Clique em + Nova Proposta."}</div>`;
    return;
  }
  el.innerHTML = list.map((p) => {
    const waText = `Olá! Segue a proposta ${p.proposalNumber} para ${p.enterprise || p.title || "o imóvel"} no valor de ${formatBrl(p.totalValue)}.`;
    return `<article class="record-card">
      <div class="record-top">
        <div style="min-width:0;">
          <div class="record-title">${escapeHtml(p.clientName)}</div>
          <div class="record-sub">${escapeHtml(p.proposalNumber)} • ${escapeHtml(p.enterprise || p.title || "—")}${p.unit ? ` • Unid. ${escapeHtml(p.unit)}` : ""}</div>
          <div class="record-highlight">${formatBrl(p.totalValue)}</div>
        </div>
        ${statusPill(p.status)}
      </div>
      <div class="record-actions">
        <button class="btn btn-outline btn-sm" data-prop-edit="${escapeHtml(p.id)}" type="button">Editar</button>
        <button class="btn btn-outline btn-sm" data-prop-print="${escapeHtml(p.id)}" type="button">Imprimir / PDF</button>
        <button class="btn btn-accent btn-sm" data-prop-send="${escapeHtml(p.id)}" type="button">Enviar</button>
        <a class="btn btn-success btn-sm" href="${escapeHtml(buildWhatsAppLink(p.proponent1?.phone || "", waText))}" target="_blank" rel="noopener noreferrer">WhatsApp</a>
        <button class="btn btn-danger btn-sm" data-prop-del="${escapeHtml(p.id)}" type="button">Excluir</button>
      </div>
    </article>`;
  }).join("");
}

function renderForms() {
  const el = $("#forms-list");
  if (!el) return;
  const q = state.formsSearch.trim().toLowerCase();
  const list = state.forms.filter((f) => {
    if (!q) return true;
    return [f.fullNameOrCompany, f.cpfOrCnpj, f.enterprise, f.unit, f.phone, f.email]
      .some((v) => String(v || "").toLowerCase().includes(q));
  });
  if (!list.length) {
    el.innerHTML = `<div class="empty-state">${q ? "Nenhuma ficha encontrada." : "Você ainda não criou fichas cadastrais. Clique em + Nova Ficha."}</div>`;
    return;
  }
  el.innerHTML = list.map((f) => {
    const sigBadge = f.signatureBuyer1Base64
      ? `<span class="pill pill-assinado">Assinada</span>`
      : `<span class="pill pill-pendente">Sem assinatura</span>`;
    const sale = f.creditAnalysis?.saleValue;
    return `<article class="record-card">
      <div class="record-top">
        <div style="min-width:0;">
          <div class="record-title">${escapeHtml(f.fullNameOrCompany)}</div>
          <div class="record-sub">${escapeHtml(f.cpfOrCnpj || "CPF pendente")}${f.enterprise ? ` • ${escapeHtml(f.enterprise)}` : ""}${f.unit ? ` — Unid. ${escapeHtml(f.unit)}` : ""}</div>
          ${sale ? `<div class="record-highlight">Venda: R$ ${escapeHtml(sale)}</div>` : ""}
        </div>
        <div style="display:flex;flex-direction:column;align-items:flex-end;gap:4px;">
          ${statusPill(f.status)}
          ${sigBadge}
        </div>
      </div>
      <div class="record-actions">
        <button class="btn btn-outline btn-sm" data-form-edit="${escapeHtml(f.id)}" type="button">Editar / Assinar</button>
        <button class="btn btn-outline btn-sm" data-form-print="${escapeHtml(f.id)}" type="button">Imprimir / PDF</button>
        <button class="btn btn-accent btn-sm" data-form-send="${escapeHtml(f.id)}" type="button">Enviar</button>
        <button class="btn btn-danger btn-sm" data-form-del="${escapeHtml(f.id)}" type="button">Excluir</button>
      </div>
    </article>`;
  }).join("");
}

function renderClients() {
  const el = $("#clients-list");
  if (!el) return;
  const q = state.clientsSearch.trim().toLowerCase();
  const list = state.clients.filter((c) => {
    if (!q) return true;
    return [c.name, c.documentNumber, c.phone, c.email, c.city]
      .some((v) => String(v || "").toLowerCase().includes(q));
  });
  if (!list.length) {
    el.innerHTML = `<div class="empty-state">${q ? "Nenhum cliente encontrado." : "Você ainda não cadastrou clientes. Clique em + Novo Cliente."}</div>`;
    return;
  }
  el.innerHTML = list.map((c) => {
    const waHref = c.phone ? buildWhatsAppLink(c.phone, `Olá, ${c.name}!`) : "";
    return `<article class="record-card">
      <div class="record-top">
        <div style="min-width:0;">
          <div class="record-title">${escapeHtml(c.name)}</div>
          <div class="record-sub">${escapeHtml(c.personType)} • ${escapeHtml(c.documentNumber || "Sem documento")}</div>
          <div class="record-sub">${escapeHtml(c.phone || "Sem telefone")}${c.email ? ` • ${escapeHtml(c.email)}` : ""}${c.city ? ` • ${escapeHtml(c.city)}${c.state ? `/${escapeHtml(c.state)}` : ""}` : ""}</div>
        </div>
      </div>
      <div class="record-actions">
        <button class="btn btn-outline btn-sm" data-cli-edit="${escapeHtml(c.id)}" type="button">Editar</button>
        <button class="btn btn-accent btn-sm" data-cli-prop="${escapeHtml(c.id)}" type="button">+ Proposta</button>
        <button class="btn btn-primary btn-sm" data-cli-form="${escapeHtml(c.id)}" type="button">+ Ficha</button>
        ${waHref ? `<a class="btn btn-success btn-sm" href="${escapeHtml(waHref)}" target="_blank" rel="noopener noreferrer">WhatsApp</a>` : ""}
        <button class="btn btn-danger btn-sm" data-cli-del="${escapeHtml(c.id)}" type="button">Excluir</button>
      </div>
    </article>`;
  }).join("");
}

function renderSecretary() {
  const el = $("#secretary-list");
  if (!el) return;

  $$(".subtab-btn[data-sectab]").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.sectab === state.secTab);
  });

  if (state.secTab === "comissoes") {
    if (!state.commissions.length) {
      el.innerHTML = `<div class="empty-state">Nenhuma comissão registrada para sua conta ainda.</div>`;
      return;
    }
    el.innerHTML = state.commissions.map((c) => `
      <article class="record-card">
        <div class="record-top">
          <div style="min-width:0;">
            <div class="record-title">${escapeHtml(c.clientName)}</div>
            <div class="record-sub">${escapeHtml(c.enterprise || "—")}${c.unit ? ` • Unid. ${escapeHtml(c.unit)}` : ""}${c.proposalNumber ? ` • ${escapeHtml(c.proposalNumber)}` : ""}</div>
            <div class="record-highlight">Comissão: ${formatBrl(c.commissionValue)} (${Number(c.commissionPercent || 0)}%)</div>
            <div class="record-sub">Venda: ${formatBrl(c.saleValue)}${c.brokerShare ? ` • Corretor: ${formatBrl(c.brokerShare)}` : ""}${c.expectedPayDate ? ` • Prev.: ${escapeHtml(c.expectedPayDate)}` : ""}</div>
          </div>
          ${statusPill(c.status)}
        </div>
        ${c.notes ? `<div class="record-sub">${escapeHtml(c.notes)}</div>` : ""}
      </article>
    `).join("");
    return;
  }

  if (state.secTab === "contratos") {
    if (!state.contracts.length) {
      el.innerHTML = `<div class="empty-state">Nenhum contrato registrado para sua conta ainda.</div>`;
      return;
    }
    el.innerHTML = state.contracts.map((c) => `
      <article class="record-card">
        <div class="record-top">
          <div style="min-width:0;">
            <div class="record-title">${escapeHtml(c.contractNumber)} — ${escapeHtml(c.clientName)}</div>
            <div class="record-sub">${escapeHtml(CONTRACT_TYPE_LABELS[c.contractType] || c.contractType)}${c.enterprise ? ` • ${escapeHtml(c.enterprise)}` : ""}${c.unit ? ` — Unid. ${escapeHtml(c.unit)}` : ""}</div>
            <div class="record-highlight">${formatBrl(c.contractValue)}</div>
            <div class="record-sub">${c.signedDate ? `Assinado: ${escapeHtml(c.signedDate)}` : "Aguardando assinatura"}${c.registryDate ? ` • Registro: ${escapeHtml(c.registryDate)}` : ""}</div>
          </div>
          ${statusPill(c.status)}
        </div>
        ${c.notes ? `<div class="record-sub">${escapeHtml(c.notes)}</div>` : ""}
      </article>
    `).join("");
    return;
  }

  if (state.secTab === "webopay") {
    if (!state.webopayRecords.length) {
      el.innerHTML = `<div class="empty-state">Nenhuma cobrança WeboPay registrada para sua conta ainda.</div>`;
      return;
    }
    el.innerHTML = state.webopayRecords.map((w) => {
      const safeLink = isSafeHttpUrl(w.paymentLink) ? w.paymentLink.trim() : "";
      const waText = `Olá ${w.payerName}, segue cobrança ${w.referenceCode} no valor de ${formatBrl(w.amount)}${safeLink ? `: ${safeLink}` : "."}`;
      return `<article class="record-card">
        <div class="record-top">
          <div style="min-width:0;">
            <div class="record-title">${escapeHtml(w.referenceCode)} — ${escapeHtml(w.payerName)}</div>
            <div class="record-sub">${escapeHtml(CHARGE_TYPE_LABELS[w.chargeType] || w.chargeType)}${w.dueDate ? ` • Venc.: ${escapeHtml(w.dueDate)}` : ""}${w.paidDate ? ` • Pago em ${escapeHtml(w.paidDate)}` : ""}</div>
            <div class="record-highlight">${formatBrl(w.amount)}</div>
          </div>
          ${statusPill(w.status)}
        </div>
        <div class="record-actions">
          ${safeLink ? `<a class="btn btn-accent btn-sm" href="${escapeHtml(safeLink)}" target="_blank" rel="noopener noreferrer">Abrir link</a>` : ""}
          <a class="btn btn-success btn-sm" href="${escapeHtml(buildWhatsAppLink(w.payerPhone || "", waText))}" target="_blank" rel="noopener noreferrer">WhatsApp</a>
        </div>
      </article>`;
    }).join("");
    return;
  }

  // assinaturas
  if (!state.signatureRequests.length) {
    el.innerHTML = `<div class="empty-state">Nenhuma assinatura solicitada para sua conta ainda.</div>`;
    return;
  }
  el.innerHTML = state.signatureRequests.map((sr) => {
    const safeExt = isSafeHttpUrl(sr.externalUrl) ? sr.externalUrl.trim() : "";
    const sigHtml = sr.signatureBase64 ? safeSigImg(sr.signatureBase64) : "";
    const waText = `Olá ${sr.signerName}, por favor assine "${sr.documentTitle}"${safeExt ? `: ${safeExt}` : "."}`;
    return `<article class="record-card">
      <div class="record-top">
        <div style="min-width:0;">
          <div class="record-title">${escapeHtml(sr.documentTitle)}</div>
          <div class="record-sub">${escapeHtml(DOC_TYPE_LABELS[sr.documentType] || sr.documentType)} • Signatário: ${escapeHtml(sr.signerName)}</div>
          <div class="record-sub">Canal: ${escapeHtml(CHANNEL_LABELS[sr.channel] || sr.channel)}${sr.signedDate ? ` • Assinado em ${escapeHtml(sr.signedDate)}` : ""}</div>
        </div>
        ${statusPill(sr.status)}
      </div>
      ${sigHtml ? `<div style="padding:4px 0;">${sigHtml}</div>` : ""}
      <div class="record-actions">
        <button class="btn btn-primary btn-sm" data-sig-sign="${escapeHtml(sr.id)}" type="button">${sr.signatureBase64 ? "Reassinar na tela" : "Assinar na tela"}</button>
        ${safeExt ? `<a class="btn btn-outline btn-sm" href="${escapeHtml(safeExt)}" target="_blank" rel="noopener noreferrer">Abrir link</a>` : ""}
        <a class="btn btn-success btn-sm" href="${escapeHtml(buildWhatsAppLink(sr.signerPhone || "", waText))}" target="_blank" rel="noopener noreferrer">WhatsApp</a>
      </div>
    </article>`;
  }).join("");
}

function handleFilesSelected(fileList) {
  const incoming = Array.from(fileList || []);
  for (const file of incoming) {
    if (!ALLOWED_MIMES.includes(file.type)) {
      showToast(`Formato não suportado: ${file.name}. Use PDF, JPG ou PNG.`);
      continue;
    }
    if (file.size <= 0 || file.size > MAX_FILE_BYTES) {
      showToast(`Arquivo muito grande (máx. 6 MB): ${file.name}.`);
      continue;
    }
    const already = state.pendingFiles.some((f) => f.name === file.name && f.size === file.size);
    if (!already) state.pendingFiles.push(file);
  }
  renderFilesPreview();
}

async function handleSendDossier(e) {
  e.preventDefault();
  if (!state.user || !state.db) return;

  const clientName = ($("#send-client-name")?.value || "").trim().slice(0, 160);
  if (!clientName) {
    showToast("Informe o nome do cliente.");
    return;
  }

  const propId = $("#send-proposal-select")?.value || "";
  const formId = $("#send-form-select")?.value || "";
  const selectedProp = state.proposals.find((p) => p.id === propId) || null;
  const selectedForm = state.forms.find((f) => f.id === formId) || null;

  const files = [...state.pendingFiles];
  if (files.length > 30) {
    showToast("Envie no máximo 30 arquivos por dossiê.");
    return;
  }

  const btn = $("#btn-submit-dossier");
  if (btn) { btn.disabled = true; btn.textContent = "Enviando para a secretaria..."; }

  let createdSubRef = null;
  const createdChunkRefs = [];

  try {
    // Pre-read and validate chunk counts before creating Firestore docs
    const preparedFiles = [];
    for (const file of files) {
      const b64 = await readFileAsBase64(file);
      const chunks = splitBase64Chunks(b64, CHUNK_CHAR_SIZE);
      if (!chunks.length || chunks.length > 20) {
        throw new Error(`O arquivo "${file.name}" excede o limite de partes permitido.`);
      }
      preparedFiles.push({ file, chunks });
    }

    const enterprise = ($("#send-enterprise")?.value || "").trim().slice(0, 160);
    const unit = ($("#send-unit")?.value || "").trim().slice(0, 60);
    const clientDoc = ($("#send-client-doc")?.value || "").trim().slice(0, 32);
    const notes = ($("#send-notes")?.value || "").trim().slice(0, 2000);
    const title = `${clientName}${enterprise ? ` — ${enterprise}` : ""}`.slice(0, 200);

    const payload = {
      userId: state.user.uid,
      status: "ENVIADO",
      title,
      clientName,
      clientDocument: clientDoc,
      enterprise,
      unit,
      hasProposal: Boolean(selectedProp),
      hasForm: Boolean(selectedForm),
      attachmentCount: preparedFiles.length,
      brokerName: String(state.user.displayName || "").slice(0, 120),
      createdByEmail: String(state.user.email || "").toLowerCase().slice(0, 160),
      createdByName: String(state.user.displayName || "").slice(0, 120),
      notes,
      sentAt: serverTimestamp(),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    if (selectedProp) {
      payload.proposalId = String(selectedProp.id).slice(0, 128);
      payload.proposalNumber = String(selectedProp.proposalNumber || "").slice(0, 40);
      if (Number.isFinite(Number(selectedProp.totalValue)) && Number(selectedProp.totalValue) >= 0) {
        payload.totalValue = Number(selectedProp.totalValue);
      }
    }
    if (selectedForm) {
      payload.formId = String(selectedForm.id).slice(0, 128);
    }

    createdSubRef = await addDoc(teamCol("submissions"), payload);
    const attCol = collection(createdSubRef, "attachments");

    let uploadedFiles = 0;
    for (const item of preparedFiles) {
      uploadedFiles += 1;
      if (btn) btn.textContent = `Enviando anexo ${uploadedFiles}/${preparedFiles.length}...`;
      const cleanName = String(item.file.name || "documento").slice(0, 160);
      for (let i = 0; i < item.chunks.length; i++) {
        const chunkRef = await addDoc(attCol, {
          userId: state.user.uid,
          submissionId: createdSubRef.id,
          fileName: cleanName,
          mimeType: item.file.type,
          category: "DOC_ANEXO",
          originalSizeBytes: Math.min(MAX_FILE_BYTES, Math.max(1, Number(item.file.size))),
          chunkIndex: i,
          chunkCount: item.chunks.length,
          dataBase64: item.chunks[i],
          createdAt: serverTimestamp(),
        });
        createdChunkRefs.push(chunkRef);
      }
    }

    state.pendingFiles = [];
    renderFilesPreview();
    $("#send-dossier-form")?.reset();
    showToast("Dossiê enviado para a secretaria!");
  } catch (err) {
    // Rollback created chunks and parent submission to avoid partial orphans
    for (const ref of createdChunkRefs.reverse()) {
      try { await deleteDoc(ref); } catch { /* noop */ }
    }
    if (createdSubRef) {
      try { await deleteDoc(createdSubRef); } catch { /* noop */ }
    }
    showToast(`Falha ao enviar dossiê: ${err?.message || "verifique sua conexão"}`);
  } finally {
    if (btn) { btn.disabled = false; btn.textContent = "Enviar agora para a Secretaria"; }
  }
}

async function openSubmissionAttachmentsModal(subId) {
  const sub = state.submissions.find((s) => s.id === subId);
  if (!sub) return;
  const modalRoot = $("#modal-root");
  revokeActiveUrls();

  modalRoot.innerHTML = `<div class="modal" style="max-width:560px;">
    <div class="modal-header">
      <h3>${escapeHtml(sub.title || sub.clientName || "Dossiê")}</h3>
      <button type="button" class="btn btn-outline btn-sm" id="att-close">Fechar</button>
    </div>
    <div class="modal-body" id="att-body">
      <div class="empty-state">Carregando anexos...</div>
    </div>
    <div class="modal-footer">
      <button type="button" class="btn btn-outline" id="att-close-foot">Fechar</button>
    </div>
  </div>`;
  modalRoot.classList.remove("hidden");

  const close = () => {
    revokeActiveUrls();
    modalRoot.classList.add("hidden");
    modalRoot.innerHTML = "";
  };
  modalRoot.querySelector("#att-close")?.addEventListener("click", close);
  modalRoot.querySelector("#att-close-foot")?.addEventListener("click", close);

  try {
    const attCol = collection(teamDoc("submissions", sub.id), "attachments");
    const snap = await getDocsFromServer(query(attCol, where("userId", "==", state.user.uid)));
    const docs = snap.docs.map((d) => d.data());
    const files = reassembleAttachments(docs);
    files.forEach((f) => state.activeObjectUrls.push(f.url));

    const body = modalRoot.querySelector("#att-body");
    if (!body) return;
    if (!files.length) {
      body.innerHTML = `<div class="empty-state">Este envio não possui arquivos anexos.</div>`;
      return;
    }
    body.innerHTML = files.map((f) => `
      <div class="file-chip">
        <div style="min-width:0;">
          <strong>${escapeHtml(f.fileName)}</strong>
          <div style="font-size:11.5px;color:var(--text-subtle);">${escapeHtml(CATEGORY_LABELS[f.category] || f.category)} • ${escapeHtml(formatBytes(f.originalSizeBytes))}</div>
        </div>
        <a class="btn btn-accent btn-sm" href="${f.url}" download="${escapeHtml(f.fileName)}" target="_blank" rel="noopener noreferrer">Abrir</a>
      </div>
    `).join("");
  } catch (err) {
    const body = modalRoot.querySelector("#att-body");
    if (body) body.innerHTML = `<div class="empty-state">Não foi possível carregar os anexos: ${escapeHtml(err?.message || "erro")}</div>`;
  }
}

async function deleteRecord(colName, id, label) {
  if (!window.confirm(`Deseja realmente excluir ${label}?`)) return;
  try {
    await deleteDoc(teamDoc(colName, id));
    showToast("Registro excluído.");
  } catch (err) {
    showToast(`Erro ao excluir: ${err?.message || "tente novamente"}`);
  }
}

async function handleSignRequest(sigId) {
  const sr = state.signatureRequests.find((item) => item.id === sigId);
  if (!sr) return;
  openSignaturePadDialog(`Assinar: ${sr.documentTitle}`, $("#modal-root"), async (b64) => {
    try {
      await updateDoc(teamDoc("signatureRequests", sr.id), {
        signatureBase64: b64,
        signedDate: todayPtBr(),
        status: "ASSINADO",
        updatedAt: serverTimestamp(),
      });
      showToast("Assinatura salva com sucesso!");
    } catch (err) {
      showToast(`Erro ao salvar assinatura: ${err?.message || "tente novamente"}`);
    }
  });
}

function goToSendWithSeed({ proposalId = "", formId = "", clientName = "", clientDoc = "", enterprise = "", unit = "" }) {
  setView("send");
  if ($("#send-proposal-select")) $("#send-proposal-select").value = proposalId;
  if ($("#send-form-select")) $("#send-form-select").value = formId;
  if ($("#send-client-name")) $("#send-client-name").value = clientName;
  if ($("#send-client-doc")) $("#send-client-doc").value = clientDoc;
  if ($("#send-enterprise")) $("#send-enterprise").value = enterprise;
  if ($("#send-unit")) $("#send-unit").value = unit;
  showToast("Dados preenchidos — adicione os anexos e envie.");
}

async function saveOcrHistoryRecord(res, appliedTo = "WEB") {
  if (!state.user || !state.db || !res) return;
  try {
    const payload = {
      userId: state.user.uid,
      documentType: String(res.documentType || "OUTRO").trim().slice(0, 60) || "OUTRO",
      rawText: String(res.rawText || "").slice(0, 8000),
      appliedTo: String(appliedTo || "WEB").trim().slice(0, 40),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    };
    const extractedName = String(res.name || "").trim().slice(0, 160);
    const extractedDoc = String(res.documentNumber || "").trim().slice(0, 40);
    if (extractedName) payload.extractedName = extractedName;
    if (extractedDoc) payload.extractedDocument = extractedDoc;
    await addDoc(collection(state.db, "users", state.user.uid, "ocrHistory"), payload);
  } catch (err) {
    showToast(`OCR preenchido, mas falhou ao salvar no histórico: ${err?.message || "erro no Firestore"}`);
  }
}

const modals = createUserModals({
  state,
  $,
  modalRoot: $("#modal-root"),
  teamCol,
  teamDoc,
  addDoc,
  updateDoc,
  serverTimestamp,
  showToast,
  onOcrExtracted: (res, _file, appliedTo) => saveOcrHistoryRecord(res, appliedTo),
});

function bindEvents() {
  // Config & Auth
  $("#btn-save-config")?.addEventListener("click", async () => {
    const cfg = saveConfigFromInputs();
    if (!cfg) return;
    const ok = await initFirebase();
    if (ok) showToast("Configuração Firebase salva!");
  });

  $("#btn-google-login")?.addEventListener("click", async () => {
    showAuthError("");
    if (!state.auth) {
      const cfg = saveConfigFromInputs();
      if (!cfg) return;
      const ok = await initFirebase();
      if (!ok) return;
    }
    try {
      const provider = new GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      await signInWithPopup(state.auth, provider);
    } catch (err) {
      showAuthError(`Falha no login Google: ${err?.message || err?.code || "tente novamente"}`);
    }
  });

  const doLogout = async () => {
    if (!state.auth) return;
    try { await signOut(state.auth); } catch { /* noop */ }
  };
  $("#btn-logout")?.addEventListener("click", doLogout);
  $("#btn-logout-mobile")?.addEventListener("click", doLogout);
  $("#btn-gate-logout")?.addEventListener("click", doLogout);
  $("#btn-request-access")?.addEventListener("click", requestAccess);

  // Topbar & navigation
  $("#btn-sync")?.addEventListener("click", () => forceServerSync(true));
  $$(".nav-btn[data-view]").forEach((btn) => {
    btn.addEventListener("click", () => setView(btn.dataset.view));
  });
  document.addEventListener("click", (e) => {
    const gotoEl = e.target.closest("[data-goto]");
    if (gotoEl) {
      setView(gotoEl.dataset.goto);
      return;
    }
    const subtabEl = e.target.closest("[data-sectab]");
    if (subtabEl) {
      state.secTab = subtabEl.dataset.sectab;
      renderSecretary();
      return;
    }
    const rmFile = e.target.closest("[data-rm-file]");
    if (rmFile) {
      const idx = parseInt(rmFile.dataset.rmFile, 10);
      if (!Number.isNaN(idx)) state.pendingFiles.splice(idx, 1);
      renderFilesPreview();
      return;
    }
    const subView = e.target.closest("[data-sub-view]");
    if (subView) { openSubmissionAttachmentsModal(subView.dataset.subView); return; }
    const subDel = e.target.closest("[data-sub-del]");
    if (subDel) { deleteRecord("submissions", subDel.dataset.subDel, "este envio"); return; }

    const propEdit = e.target.closest("[data-prop-edit]");
    if (propEdit) {
      const p = state.proposals.find((item) => item.id === propEdit.dataset.propEdit);
      if (p) modals.openProposalModal(p);
      return;
    }
    const propPrint = e.target.closest("[data-prop-print]");
    if (propPrint) {
      const p = state.proposals.find((item) => item.id === propPrint.dataset.propPrint);
      if (p) modals.printProposal(p);
      return;
    }
    const propSend = e.target.closest("[data-prop-send]");
    if (propSend) {
      const p = state.proposals.find((item) => item.id === propSend.dataset.propSend);
      if (p) goToSendWithSeed({ proposalId: p.id, clientName: p.clientName, clientDoc: p.clientDocument || "", enterprise: p.enterprise || p.title || "", unit: p.unit || "" });
      return;
    }
    const propDel = e.target.closest("[data-prop-del]");
    if (propDel) { deleteRecord("proposals", propDel.dataset.propDel, "esta proposta"); return; }

    const formEdit = e.target.closest("[data-form-edit]");
    if (formEdit) {
      const f = state.forms.find((item) => item.id === formEdit.dataset.formEdit);
      if (f) modals.openFormModal(f);
      return;
    }
    const formPrint = e.target.closest("[data-form-print]");
    if (formPrint) {
      const f = state.forms.find((item) => item.id === formPrint.dataset.formPrint);
      if (f) modals.printForm(f);
      return;
    }
    const formSend = e.target.closest("[data-form-send]");
    if (formSend) {
      const f = state.forms.find((item) => item.id === formSend.dataset.formSend);
      if (f) goToSendWithSeed({ formId: f.id, clientName: f.fullNameOrCompany || "", clientDoc: f.cpfOrCnpj || "", enterprise: f.enterprise || f.creditAnalysis?.propertyAddress || "", unit: f.unit || f.creditAnalysis?.propertyComplement || "" });
      return;
    }
    const formDel = e.target.closest("[data-form-del]");
    if (formDel) { deleteRecord("registrationForms", formDel.dataset.formDel, "esta ficha"); return; }

    const cliEdit = e.target.closest("[data-cli-edit]");
    if (cliEdit) {
      const c = state.clients.find((item) => item.id === cliEdit.dataset.cliEdit);
      if (c) modals.openClientModal(c);
      return;
    }
    const cliProp = e.target.closest("[data-cli-prop]");
    if (cliProp) {
      const c = state.clients.find((item) => item.id === cliProp.dataset.cliProp);
      if (c) modals.openProposalModal(null, { clientId: c.id, clientName: c.name, clientDocument: c.documentNumber || "", proponent1: { phone: c.phone || "", email: c.email || "" } });
      return;
    }
    const cliForm = e.target.closest("[data-cli-form]");
    if (cliForm) {
      const c = state.clients.find((item) => item.id === cliForm.dataset.cliForm);
      if (c) modals.openFormModal(null, { clientId: c.id, fullNameOrCompany: c.name, cpfOrCnpj: c.documentNumber || "", rgOrIe: c.rgOrStateReg || "", phone: c.phone || "", email: c.email || "" });
      return;
    }
    const cliDel = e.target.closest("[data-cli-del]");
    if (cliDel) { deleteRecord("clients", cliDel.dataset.cliDel, "este cliente"); return; }

    const sigSign = e.target.closest("[data-sig-sign]");
    if (sigSign) { handleSignRequest(sigSign.dataset.sigSign); }
  });

  // Quick action & toolbar creation buttons
  $("#btn-hero-new-form")?.addEventListener("click", () => modals.openFormModal());
  $("#qa-new-client")?.addEventListener("click", () => modals.openClientModal());
  $("#qa-new-proposal")?.addEventListener("click", () => modals.openProposalModal());
  $("#qa-new-form")?.addEventListener("click", () => modals.openFormModal());
  $("#btn-new-client")?.addEventListener("click", () => modals.openClientModal());
  $("#btn-new-proposal")?.addEventListener("click", () => modals.openProposalModal());
  $("#btn-new-form")?.addEventListener("click", () => modals.openFormModal());

  // Search inputs
  $("#proposals-search")?.addEventListener("input", (e) => { state.proposalsSearch = e.target.value; renderProposals(); });
  $("#forms-search")?.addEventListener("input", (e) => { state.formsSearch = e.target.value; renderForms(); });
  $("#clients-search")?.addEventListener("input", (e) => { state.clientsSearch = e.target.value; renderClients(); });

  // Send dossier form helpers
  $("#send-client-doc")?.addEventListener("input", (e) => { e.target.value = maskCpfOrCnpj(e.target.value); });
  $("#send-file-input")?.addEventListener("change", (e) => {
    handleFilesSelected(e.target.files);
    e.target.value = "";
  });
  $("#send-proposal-select")?.addEventListener("change", (e) => {
    const p = state.proposals.find((item) => item.id === e.target.value);
    if (!p) return;
    if ($("#send-client-name") && !$("#send-client-name").value.trim()) $("#send-client-name").value = p.clientName || "";
    if ($("#send-client-doc") && !$("#send-client-doc").value.trim()) $("#send-client-doc").value = p.clientDocument || "";
    if ($("#send-enterprise") && !$("#send-enterprise").value.trim()) $("#send-enterprise").value = p.enterprise || p.title || "";
    if ($("#send-unit") && !$("#send-unit").value.trim()) $("#send-unit").value = p.unit || "";
  });
  $("#send-form-select")?.addEventListener("change", (e) => {
    const f = state.forms.find((item) => item.id === e.target.value);
    if (!f) return;
    if ($("#send-client-name") && !$("#send-client-name").value.trim()) $("#send-client-name").value = f.fullNameOrCompany || "";
    if ($("#send-client-doc") && !$("#send-client-doc").value.trim()) $("#send-client-doc").value = f.cpfOrCnpj || "";
    if ($("#send-enterprise") && !$("#send-enterprise").value.trim()) $("#send-enterprise").value = f.enterprise || f.creditAnalysis?.propertyAddress || "";
    if ($("#send-unit") && !$("#send-unit").value.trim()) $("#send-unit").value = f.unit || f.creditAnalysis?.propertyComplement || "";
  });
  $("#send-dossier-form")?.addEventListener("submit", handleSendDossier);
  $("#btn-send-ocr")?.addEventListener("click", () => {
    openOcrUploadModal($("#modal-root"), (res, file) => {
      if ($("#send-client-name") && res.name) $("#send-client-name").value = res.name;
      if ($("#send-client-doc") && res.documentNumber) $("#send-client-doc").value = res.documentNumber;
      if ($("#send-enterprise") && res.enterprise) $("#send-enterprise").value = res.enterprise;
      if ($("#send-unit") && res.unit) $("#send-unit").value = res.unit;
      if (file) {
        handleFilesSelected([file]);
        showToast("Documento escaneado anexado ao dossiê! Clique em Enviar para salvar.");
      }
      saveOcrHistoryRecord(res, "DOSSIER");
    }, showToast);
  });
}

captureInviteTokenFromUrl();
bindEvents();
initFirebase();
