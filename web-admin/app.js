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
  updateDoc,
  deleteDoc,
  getDocs,
  getDocsFromServer,
  onSnapshot,
  query,
  where,
  serverTimestamp,
  Timestamp,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import { createSecretaryModule } from "./secretary.js?v=20261227d";

const CONFIG_STORAGE_KEY = "docflow_web_admin_firebase_config_v1";
const TEAM_BASE = ["teams", "rej-imoveis"];
const ADMIN_EMAIL = "secretaria.rej@gmail.com";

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
  "Casado(a)",
  "União Estável",
  "Separado(a)",
  "Divorciado(a)",
  "Viúvo(a)",
];
const PROPERTY_REGIME_OPTIONS = ["Com. Parcial", "Com. Total", "Separação Total", "Outros"];
const RESIDENCE_OPTIONS = ["Própria", "Financiada", "Alugada", "Com os pais"];
const SECOND_PROPONENT_RELATIONS = ["Cônjuge", "União Estável", "Noivo(a)", "Outros"];
const AMORTIZATION_OPTIONS = ["Tabela Price", "SAC"];

const state = {
  app: null,
  auth: null,
  db: null,
  user: null,
  isAdmin: false,
  accessReady: false,
  unsubscribers: [],
  accessUnsubscribers: [],
  view: "dashboard",
  proposals: [],
  forms: [],
  clients: [],
  submissions: [],
  submissionsInitialized: false,
  invites: [],
  userInviteLinks: [],
  accessRequests: [],
  myInvite: null,
  myRequest: null,
  proposalSearch: "",
  proposalStatus: "TODAS",
  formSearch: "",
  formStatus: "TODAS",
  clientSearch: "",
  submissionSearch: "",
  submissionStatus: "TODOS",
  commissions: [],
  contracts: [],
  webopayRecords: [],
  signatureRequests: [],
  secretaryTab: "cadastro",
  secretarySearch: "",
  syncErrors: {},
  activeDatabaseId: DEFAULT_META.databaseId,
  activeProjectId: DEFAULT_META.projectId,
};

let secretaryModule = null;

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

function safeSigImg(base64) {
  const clean = String(base64 || "").trim();
  if (!clean || clean.length > 60000 || !/^[A-Za-z0-9+/=]+$/.test(clean)) return "";
  return `<img class="sig-preview-img" src="data:image/png;base64,${clean}" alt="Assinatura digital" />`;
}

function formatBrl(num) {
  const n = Number(num || 0);
  return n.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });
}

function parseNumber(val) {
  if (typeof val === "number") return Number.isFinite(val) ? val : 0;
  const raw = String(val || "").replace(/[^\d.,-]/g, "");
  const normalized = raw.includes(",") ? raw.replace(/\./g, "").replace(",", ".") : raw;
  const n = parseFloat(normalized);
  return Number.isFinite(n) ? n : 0;
}

function tsMillis(ts) {
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.seconds === "number") return ts.seconds * 1000;
  return 0;
}

function sortByUpdatedDesc(list) {
  return [...list].sort((a, b) => tsMillis(b.updatedAt) - tsMillis(a.updatedAt));
}

function todayPtBr() {
  const d = new Date();
  return `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}/${d.getFullYear()}`;
}

function addMonthsToDate(dateStr, months) {
  const parts = String(dateStr || "").split("/");
  const base = parts.length === 3
    ? new Date(Number(parts[2]), Number(parts[1]) - 1, Number(parts[0]))
    : new Date();
  if (Number.isNaN(base.getTime())) return todayPtBr();
  base.setMonth(base.getMonth() + months);
  return `${String(base.getDate()).padStart(2, "0")}/${String(base.getMonth() + 1).padStart(2, "0")}/${base.getFullYear()}`;
}

// --- Brazilian Masks & ViaCEP ---
function digitsOnly(v) {
  return String(v || "").replace(/\D/g, "");
}

function maskCpfOrCnpj(v) {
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

function maskCep(v) {
  const d = digitsOnly(v).slice(0, 8);
  return d.length > 5 ? `${d.slice(0, 5)}-${d.slice(5)}` : d;
}

function maskPhone(v) {
  const d = digitsOnly(v).slice(0, 11);
  if (d.length <= 2) return d ? `(${d}` : "";
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
}

function maskDate(v) {
  const d = digitsOnly(v).slice(0, 8);
  if (d.length <= 2) return d;
  if (d.length <= 4) return `${d.slice(0, 2)}/${d.slice(2)}`;
  return `${d.slice(0, 2)}/${d.slice(2, 4)}/${d.slice(4)}`;
}

async function lookupViaCep(rawCep) {
  const digits = digitsOnly(rawCep);
  if (digits.length !== 8) {
    showToast("Informe um CEP válido com 8 dígitos.");
    return null;
  }
  try {
    const res = await fetch(`https://viacep.com.br/ws/${digits}/json/`);
    if (!res.ok) throw new Error("Falha na consulta ViaCEP");
    const data = await res.json();
    if (data.erro) {
      showToast("CEP não encontrado.");
      return null;
    }
    return {
      street: data.logradouro || "",
      neighborhood: data.bairro || "",
      city: data.localidade || "",
      state: data.uf || "",
      zipCode: maskCep(digits),
    };
  } catch (err) {
    showToast(`Erro ao buscar CEP: ${err.message || err}`);
    return null;
  }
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

function sanitizeDatabaseId(raw) {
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

function loadConfig() {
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

function teamCol(name) {
  return collection(state.db, ...TEAM_BASE, name);
}

function teamDoc(name, id) {
  return doc(state.db, ...TEAM_BASE, name, id);
}

function unsubscribeData() {
  state.unsubscribers.forEach((fn) => fn());
  state.unsubscribers = [];
  state.proposals = [];
  state.forms = [];
  state.clients = [];
  state.submissions = [];
  state.submissionsInitialized = false;
  state.commissions = [];
  state.contracts = [];
  state.webopayRecords = [];
  state.signatureRequests = [];
  state.invites = [];
  state.userInviteLinks = [];
  state.accessRequests = [];
  state.syncErrors = {};
  renderSyncErrorBanner();
  setSyncStatusBanner("");
}

function renderSyncErrorBanner() {
  const el = $("#sync-error-banner");
  if (!el) return;
  const entries = Object.entries(state.syncErrors || {});
  if (!entries.length) {
    el.classList.add("hidden");
    el.textContent = "";
    return;
  }
  const summary = entries.map(([label, msg]) => `${label}: ${msg}`).join(" • ");
  el.textContent = `Falha na sincronização em tempo real — ${summary}. Verifique o login Google (${ADMIN_EMAIL}) e o Database ID configurado (${state.activeDatabaseId}).`;
  el.classList.remove("hidden");
}

function setSyncStatusBanner(msg, isWarning = false) {
  const el = $("#sync-status-banner");
  if (!el) return;
  if (!msg) {
    el.classList.add("hidden");
    el.textContent = "";
    return;
  }
  el.textContent = msg;
  el.style.background = isWarning ? "#fef3c7" : "#eff6ff";
  el.style.borderColor = isWarning ? "#f59e0b" : "#bfdbfe";
  el.style.color = isWarning ? "#92400e" : "#1e3a8a";
  el.classList.remove("hidden");
}

async function forceServerSync(showFeedback = false) {
  if (!state.db || !state.user) return;
  const uid = state.user.uid;
  const email = state.user.email || "";
  const makeQuery = (colName) =>
    state.isAdmin ? teamCol(colName) : query(teamCol(colName), where("userId", "==", uid));
  const withTimeout = (promise, ms = 10000) =>
    Promise.race([
      promise,
      new Promise((_, reject) => setTimeout(() => reject(Object.assign(new Error("Tempo limite excedido ao consultar o servidor Firestore (possível bloqueio de rede/extensão ou App Check)."), { code: "timeout" })), ms)),
    ]);

  setSyncStatusBanner(`Verificando conexão com ${state.activeProjectId} / ${state.activeDatabaseId} como ${email}...`);

  const targets = [
    ["envios", "submissions"],
    ["propostas", "proposals"],
    ["fichas", "registrationForms"],
    ["clientes", "clients"],
    ["comissões", "commissions"],
    ["contratos", "contracts"],
    ["webopay", "webopayRecords"],
    ["assinaturas", "signatureRequests"],
  ];

  const results = await Promise.allSettled(
    targets.map(([, colName]) => withTimeout(getDocsFromServer(makeQuery(colName))))
  );

  let hasAnyError = false;
  results.forEach((res, idx) => {
    const [label, colName] = targets[idx];
    if (res.status === "fulfilled") {
      delete state.syncErrors[label];
      const docs = res.value.docs.map((d) => ({ id: d.id, ...d.data() }));
      if (colName === "submissions") {
        state.submissions = [...docs].sort(
          (a, b) => tsMillis(b.sentAt || b.updatedAt || b.createdAt) - tsMillis(a.sentAt || a.updatedAt || a.createdAt)
        );
        state.submissionsInitialized = true;
      } else if (colName === "proposals") {
        state.proposals = sortByUpdatedDesc(docs);
      } else if (colName === "registrationForms") {
        state.forms = sortByUpdatedDesc(docs);
      } else if (colName === "clients") {
        state.clients = sortByUpdatedDesc(docs);
      } else if (colName === "commissions") {
        state.commissions = sortByUpdatedDesc(docs);
      } else if (colName === "contracts") {
        state.contracts = sortByUpdatedDesc(docs);
      } else if (colName === "webopayRecords") {
        state.webopayRecords = sortByUpdatedDesc(docs);
      } else if (colName === "signatureRequests") {
        state.signatureRequests = sortByUpdatedDesc(docs);
      }
    } else {
      hasAnyError = true;
      const err = res.reason || {};
      const code = err.code ? `[${err.code}] ` : "";
      state.syncErrors[label] = `${code}${err.message || "erro ao ler servidor"}`;
    }
  });

  renderSyncErrorBanner();
  renderAll();

  const total = state.submissions.length + state.proposals.length + state.forms.length + state.clients.length;
  if (hasAnyError) {
    setSyncStatusBanner(
      `Falha ao consultar o servidor (${state.activeProjectId} / ${state.activeDatabaseId}) como ${email}. Veja os detalhes no alerta vermelho acima.`,
      true
    );
    if (showFeedback) showToast("Falha na sincronização com o servidor.");
  } else if (!state.isAdmin && total === 0) {
    setSyncStatusBanner(
      `Conectado como ${email} (perfil corretor — mostra apenas os próprios envios). Para ver toda a equipe, entre com ${ADMIN_EMAIL}.`,
      true
    );
    if (showFeedback) showToast("Sincronizado: nenhum registro deste usuário.");
  } else {
    setSyncStatusBanner(
      `Servidor conectado (${state.activeProjectId} / ${state.activeDatabaseId}) • ${email} • ${state.submissions.length} envio(s), ${state.proposals.length} proposta(s), ${state.forms.length} ficha(s), ${state.clients.length} cliente(s).`,
      false
    );
    if (showFeedback) showToast(`Sincronizado! ${state.submissions.length} envio(s) encontrado(s).`);
  }
}

function unsubscribeAll() {
  unsubscribeData();
  state.accessUnsubscribers.forEach((fn) => fn());
  state.accessUnsubscribers = [];
  state.myInvite = null;
  state.myRequest = null;
}

function hideAllShells() {
  $("#auth-screen").classList.add("hidden");
  $("#access-gate-screen").classList.add("hidden");
  $("#app-shell").classList.add("hidden");
  $("#mobile-nav").classList.add("hidden");
}

function renderAccessGate(reason, status = "") {
  unsubscribeData();
  hideAllShells();
  $("#access-gate-screen").classList.remove("hidden");
  $("#gate-user-email").textContent = state.user?.email || "";
  const badge = $("#gate-status-badge");
  const reqBtn = $("#btn-request-access");

  if (reason === "UNVERIFIED") {
    $("#gate-title").textContent = "E-mail não verificado";
    $("#gate-message").textContent = "A conta Google precisa ter o e-mail verificado para acessar o painel da equipe.";
    badge.classList.add("hidden");
    reqBtn.classList.add("hidden");
  } else if (reason === "INACTIVE") {
    $("#gate-title").textContent = "Acesso desativado";
    $("#gate-message").textContent = "Seu acesso à equipe R&J Imóveis foi pausado pela secretaria. Entre em contato com a administração.";
    badge.innerHTML = `<span class="pill pill-recusada">Inativo</span>`;
    badge.classList.remove("hidden");
    reqBtn.classList.add("hidden");
  } else if (status === "PENDING") {
    $("#gate-title").textContent = "Solicitação enviada";
    $("#gate-message").textContent = "Sua solicitação está aguardando aprovação da secretaria (secretaria.rej@gmail.com). Assim que aprovada, este painel abrirá automaticamente.";
    badge.innerHTML = `<span class="pill pill-pendente">Aguardando aprovação</span>`;
    badge.classList.remove("hidden");
    reqBtn.classList.add("hidden");
  } else if (status === "REJECTED") {
    $("#gate-title").textContent = "Solicitação recusada";
    $("#gate-message").textContent = "A secretaria recusou sua solicitação anterior. Caso necessário, fale diretamente com a administração.";
    badge.innerHTML = `<span class="pill pill-recusada">Recusada</span>`;
    badge.classList.remove("hidden");
    reqBtn.classList.remove("hidden");
    reqBtn.textContent = "Reenviar solicitação";
  } else {
    $("#gate-title").textContent = "Acesso restrito à equipe";
    $("#gate-message").textContent = "Sua conta ainda não está na lista de corretores autorizados da R&J Imóveis. Solicite acesso à secretaria abaixo.";
    badge.classList.add("hidden");
    reqBtn.classList.remove("hidden");
    reqBtn.textContent = "Solicitar acesso à secretaria";
  }
}

function enterAuthorizedWorkspace() {
  hideAllShells();
  $("#app-shell").classList.remove("hidden");
  $("#mobile-nav").classList.remove("hidden");
  $("#user-name").textContent = state.user?.displayName || "Usuário";
  $("#user-email").textContent = state.user?.email || "";
  $("#sidebar-role-label").textContent = state.isAdmin ? "Secretaria Admin" : "Corretor(a) R&J";
  $("#nav-team-btn").classList.toggle("hidden", !state.isAdmin);
  $("#mobile-nav-team-btn").classList.toggle("hidden", !state.isAdmin);
  $("#btn-sidebar-user-link")?.classList.toggle("hidden", !state.isAdmin);
  if (!state.isAdmin && state.view === "team") switchView("dashboard");
  subscribeTeamData();
}

function evaluateUserAccess(user) {
  unsubscribeAll();
  state.user = user;
  if (!user) {
    hideAllShells();
    $("#auth-screen").classList.remove("hidden");
    return;
  }

  const emailLower = String(user.email || "").trim().toLowerCase();
  if (!user.emailVerified || !emailLower) {
    state.isAdmin = false;
    renderAccessGate("UNVERIFIED");
    return;
  }

  state.isAdmin = emailLower === ADMIN_EMAIL;
  if (state.isAdmin) {
    enterAuthorizedWorkspace();
    return;
  }

  let inviteChecked = false;
  let requestChecked = false;

  const updateGate = () => {
    if (!inviteChecked) return;
    if (state.myInvite && state.myInvite.active === true) {
      enterAuthorizedWorkspace();
    } else if (state.myInvite && state.myInvite.active === false) {
      renderAccessGate("INACTIVE");
    } else if (requestChecked) {
      renderAccessGate("NOT_INVITED", state.myRequest?.status || "");
    }
  };

  state.accessUnsubscribers.push(
    onSnapshot(
      teamDoc("invites", emailLower),
      (snap) => {
        state.myInvite = snap.exists() ? { id: snap.id, ...snap.data() } : null;
        inviteChecked = true;
        updateGate();
      },
      (err) => {
        console.error("invite check", err);
        inviteChecked = true;
        renderAccessGate("NOT_INVITED", state.myRequest?.status || "");
      }
    ),
    onSnapshot(
      teamDoc("accessRequests", user.uid),
      (snap) => {
        state.myRequest = snap.exists() ? { id: snap.id, ...snap.data() } : null;
        requestChecked = true;
        updateGate();
      },
      () => {
        requestChecked = true;
        updateGate();
      }
    )
  );
}

function subscribeTeamData() {
  unsubscribeData();
  const uid = state.user.uid;
  const scopedQuery = (colName) =>
    state.isAdmin ? teamCol(colName) : query(teamCol(colName), where("userId", "==", uid));

  const onErr = (label) => (err) => {
    console.error(label, err);
    const msg = err?.code === "permission-denied"
      ? "sem permissão (verifique se esta conta está autorizada)"
      : (err?.message || "verifique permissões");
    state.syncErrors[label] = msg;
    renderSyncErrorBanner();
    showToast(`Erro ao sincronizar ${label}: ${msg}`);
  };

  const clearErr = (label) => {
    if (state.syncErrors[label]) {
      delete state.syncErrors[label];
      renderSyncErrorBanner();
    }
  };

  state.unsubscribers.push(
    onSnapshot(scopedQuery("proposals"), (snap) => {
      clearErr("propostas");
      state.proposals = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("propostas")),
    onSnapshot(scopedQuery("registrationForms"), (snap) => {
      clearErr("fichas");
      state.forms = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("fichas")),
    onSnapshot(scopedQuery("clients"), (snap) => {
      clearErr("clientes");
      state.clients = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("clientes")),
    onSnapshot(scopedQuery("submissions"), (snap) => {
      clearErr("envios");
      if (state.submissionsInitialized) {
        snap.docChanges().forEach((change) => {
          if (change.type === "added") {
            const sub = change.doc.data() || {};
            if (sub.status === "ENVIADO") {
              showToast(`Novo envio recebido: ${sub.clientName || sub.title || "Dossiê"}`);
            }
          }
        });
      }
      state.submissionsInitialized = true;
      state.submissions = [...snap.docs.map((d) => ({ id: d.id, ...d.data() }))].sort(
        (a, b) => tsMillis(b.sentAt || b.updatedAt || b.createdAt) - tsMillis(a.sentAt || a.updatedAt || a.createdAt)
      );
      renderAll();
    }, onErr("envios")),
    onSnapshot(scopedQuery("commissions"), (snap) => {
      clearErr("comissões");
      state.commissions = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("comissões")),
    onSnapshot(scopedQuery("contracts"), (snap) => {
      clearErr("contratos");
      state.contracts = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("contratos")),
    onSnapshot(scopedQuery("webopayRecords"), (snap) => {
      clearErr("webopay");
      state.webopayRecords = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("webopay")),
    onSnapshot(scopedQuery("signatureRequests"), (snap) => {
      clearErr("assinaturas");
      state.signatureRequests = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
      renderAll();
    }, onErr("assinaturas"))
  );

  if (state.isAdmin) {
    state.unsubscribers.push(
      onSnapshot(teamCol("invites"), (snap) => {
        state.invites = snap.docs
          .map((d) => ({ id: d.id, ...d.data() }))
          .sort((a, b) => String(a.displayName || a.email).localeCompare(String(b.displayName || b.email)));
        renderAll();
      }, onErr("convites")),
      onSnapshot(teamCol("accessRequests"), (snap) => {
        state.accessRequests = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        renderAll();
      }, onErr("solicitações")),
      onSnapshot(teamCol("userInviteLinks"), (snap) => {
        state.userInviteLinks = sortByUpdatedDesc(snap.docs.map((d) => ({ id: d.id, ...d.data() })));
        renderAll();
      }, onErr("links"))
    );
  }

  // Trigger an explicit server read (bypassing cache) to expose silent connection/AppCheck/network errors
  forceServerSync(false);
}

async function initFirebaseFromConfig(cfg) {
  if (!cfg.apiKey || !cfg.appId || !cfg.projectId || !cfg.databaseId) {
    $("#firebase-config-panel").open = true;
    showAuthError("Informe a API Key e o App ID do App Web no Console Firebase para conectar.");
    return false;
  }
  try {
    unsubscribeAll();
    for (const existing of getApps()) await deleteApp(existing);
    const app = initializeApp({
      apiKey: cfg.apiKey,
      authDomain: cfg.authDomain,
      projectId: cfg.projectId,
      appId: cfg.appId,
    });
    state.app = app;
    state.auth = getAuth(app);
    state.db = initializeFirestore(app, { experimentalAutoDetectLongPolling: true }, cfg.databaseId);
    state.activeProjectId = cfg.projectId;
    state.activeDatabaseId = cfg.databaseId;
    showAuthError("");
    onAuthStateChanged(state.auth, evaluateUserAccess);
    return true;
  } catch (err) {
    showAuthError(`Falha ao inicializar Firebase: ${err.message || err}`);
    return false;
  }
}

function statusPill(status) {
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
    ACTIVE: "Ativo",
    INACTIVE: "Inativo",
  };
  return `<span class="pill pill-${s.toLowerCase()}">${escapeHtml(labels[s] || s)}</span>`;
}

function switchView(view) {
  if (view === "team" && !state.isAdmin) return;
  state.view = view;
  const titles = {
    dashboard: ["Visão Geral", state.isAdmin ? "Consolidado de toda a equipe R&J Imóveis" : "Seus registros sincronizados em tempo real"],
    submissions: ["Caixa de Envios", "Dossiês com Proposta, Ficha Cadastral e documentos anexos enviados pelo app"],
    secretary: ["Secretaria de Vendas", "Cadastro • Proposta • Comissão • Contratos • WeboPay • Assinaturas"],
    proposals: ["Propostas Comerciais (R&J Imóveis)", "Gerencie, converta em ficha, envie no WhatsApp e imprima em PDF"],
    forms: ["Fichas Cadastrais (R&J Imóveis)", "Aquisição de imóvel por financiamento imobiliário — 2 páginas A4"],
    clients: ["Cadastro de Clientes", "Base unificada de clientes PF e PJ"],
    team: ["Painel da Equipe", "Convites, solicitações de acesso e produção por corretor"],
  };
  const [t, sub] = titles[view] || titles.dashboard;
  $("#page-title").textContent = t;
  $("#page-subtitle").textContent = sub;

  ["dashboard", "submissions", "secretary", "proposals", "forms", "clients", "team"].forEach((v) => {
    $(`#view-${v}`)?.classList.toggle("hidden", v !== view);
  });
  $$(".nav-btn").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.view === view);
  });
}

function renderAll() {
  const pendingReqCount = state.accessRequests.filter((r) => r.status === "PENDING").length;
  const newSubmissionsCount = state.submissions.filter((s) => s.status === "ENVIADO").length;
  const activeSubmissionsCount = state.submissions.filter((s) => s.status === "ENVIADO" || s.status === "EM_ANALISE").length;

  $("#nav-count-proposals").textContent = state.proposals.length;
  $("#nav-count-forms").textContent = state.forms.length;
  $("#nav-count-clients").textContent = state.clients.length;
  $("#nav-count-requests").textContent = pendingReqCount;
  const subBadge = $("#nav-count-submissions");
  if (subBadge) {
    subBadge.textContent = newSubmissionsCount > 0 ? newSubmissionsCount : state.submissions.length;
    subBadge.classList.toggle("has-items", newSubmissionsCount > 0);
  }

  const approvedCount = state.proposals.filter((p) => p.status === "APROVADA").length;
  const totalVol = state.proposals.reduce((acc, p) => acc + Number(p.totalValue || 0), 0);
  const pendingForms = state.forms.filter((f) => f.status === "PENDENTE" || f.status === "EM_ANALISE").length;

  $("#kpi-proposals-count").textContent = state.proposals.length;
  $("#kpi-proposals-approved").textContent = `${approvedCount} aprovada(s)`;
  $("#kpi-proposals-value").textContent = formatBrl(totalVol);
  $("#kpi-forms-count").textContent = state.forms.length;
  $("#kpi-forms-pending").textContent = `${pendingForms} pendente(s) / em análise`;
  $("#kpi-clients-count").textContent = state.clients.length;
  if ($("#kpi-submissions-count")) $("#kpi-submissions-count").textContent = state.submissions.length;
  if ($("#kpi-submissions-pending")) $("#kpi-submissions-pending").textContent = `${activeSubmissionsCount} aguardando / em análise`;

  const syncInfo = $("#submissions-sync-info");
  if (syncInfo) {
    const scopeLabel = state.isAdmin ? "visão completa da equipe (Admin)" : "apenas seus envios";
    const errText = state.syncErrors.envios ? ` • Erro: ${state.syncErrors.envios}` : " • Conectado em tempo real";
    syncInfo.textContent = `Banco: ${state.activeProjectId} / ${state.activeDatabaseId} • Perfil: ${scopeLabel} • Carregados: ${state.submissions.length} envio(s), ${state.proposals.length} proposta(s), ${state.forms.length} ficha(s), ${state.clients.length} cliente(s)${errText}`;
  }

  renderDashboardTables();
  renderSubmissionsTable();
  secretaryModule?.render();
  renderProposalsTable();
  renderFormsTable();
  renderClientsTable();
  if (state.isAdmin) renderTeamView();
}

function formatTsPtBr(ts) {
  const ms = tsMillis(ts);
  if (!ms) return "—";
  return new Date(ms).toLocaleString("pt-BR", {
    day: "2-digit",
    month: "2-digit",
    year: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
  });
}

function categoryLabel(cat) {
  const map = {
    PROPOSTA_PDF: "Proposta PDF",
    FICHA_PDF: "Ficha Cadastral PDF",
    RG_CNH: "RG / CNH",
    CPF: "CPF",
    COMPROVANTE_RESIDENCIA: "Comp. Residência",
    COMPROVANTE_RENDA: "Comp. Renda",
    DOC_ANEXO: "Doc. Anexo",
  };
  return map[cat] || "Outro";
}

function formatBytes(bytes) {
  const n = Number(bytes || 0);
  if (n <= 0) return "";
  if (n < 1024) return `${n} B`;
  if (n < 1024 * 1024) return `${Math.round(n / 1024)} KB`;
  return `${(n / (1024 * 1024)).toFixed(1).replace(".", ",")} MB`;
}

function renderSubmissionsTable() {
  const wrap = $("#submissions-table-wrap");
  if (!wrap) return;
  const q = state.submissionSearch.trim().toLowerCase();
  const rows = state.submissions.filter((s) => {
    const matchStatus = state.submissionStatus === "TODOS" || s.status === state.submissionStatus;
    const matchText = !q ||
      String(s.clientName || "").toLowerCase().includes(q) ||
      String(s.clientDocument || "").toLowerCase().includes(q) ||
      String(s.enterprise || "").toLowerCase().includes(q) ||
      String(s.proposalNumber || "").toLowerCase().includes(q) ||
      String(s.brokerName || "").toLowerCase().includes(q) ||
      String(s.createdByName || "").toLowerCase().includes(q) ||
      String(s.title || "").toLowerCase().includes(q);
    return matchStatus && matchText;
  });

  if (!rows.length) {
    wrap.innerHTML = `<div class="empty-state">Nenhum envio encontrado ainda. No app DocFlow, toque no botão <strong>Enviar</strong> para enviar Proposta, Ficha Cadastral e anexos automaticamente para cá.</div>`;
    return;
  }

  wrap.innerHTML = `<table>
    <thead>
      <tr>
        <th>Data</th>
        <th>Cliente / Imóvel</th>
        <th>Pacote</th>
        <th>Valor</th>
        <th>Status</th>
        <th>Ações</th>
      </tr>
    </thead>
    <tbody>
      ${rows.map((s) => {
        const subLine = [s.enterprise, s.unit ? `Unid. ${s.unit}` : ""].filter(Boolean).join(" • ");
        const statusCell = state.isAdmin
          ? `<select class="inline-status" data-kind="submission" data-id="${escapeHtml(s.id)}">
              ${["ENVIADO", "EM_ANALISE", "APROVADO", "AJUSTES"].map((st) =>
                `<option value="${st}" ${s.status === st ? "selected" : ""}>${{ ENVIADO: "Enviado", EM_ANALISE: "Em análise", APROVADO: "Aprovado", AJUSTES: "Ajustes" }[st]}</option>`
              ).join("")}
            </select>`
          : statusPill(s.status);
        return `<tr>
          <td class="mono" style="white-space:nowrap;font-size:12px;">${escapeHtml(formatTsPtBr(s.sentAt || s.updatedAt || s.createdAt))}</td>
          <td>
            <strong>${escapeHtml(s.clientName || s.title || "—")}</strong>
            ${subLine ? `<div style="font-size:12px;color:#64748b;">${escapeHtml(subLine)}</div>` : ""}
            ${attributionBadge(s)}
          </td>
          <td>
            <div class="pkg-badges">
              ${s.hasProposal ? `<span class="pkg-tag pkg-tag-pdf">Proposta</span>` : ""}
              ${s.hasForm ? `<span class="pkg-tag pkg-tag-pdf">Ficha</span>` : ""}
              <span class="pkg-tag">${Number(s.attachmentCount || 0)} arquivo(s)</span>
            </div>
          </td>
          <td class="mono" style="white-space:nowrap;">${Number(s.totalValue || 0) > 0 ? escapeHtml(formatBrl(s.totalValue)) : "—"}</td>
          <td>${statusCell}</td>
          <td>
            <div class="row-actions">
              <button class="btn btn-primary btn-sm" data-action="open-submission" data-id="${escapeHtml(s.id)}" type="button">Abrir / Baixar</button>
              <button class="btn btn-danger btn-sm" data-action="delete-submission" data-id="${escapeHtml(s.id)}" type="button">Excluir</button>
            </div>
          </td>
        </tr>`;
      }).join("")}
    </tbody>
  </table>`;
}

function reassembleAttachments(docs) {
  const groups = new Map();
  for (const raw of docs) {
    const safeMime = ["application/pdf", "image/jpeg", "image/png"].includes(raw.mimeType)
      ? raw.mimeType
      : "application/pdf";
    const key = `${raw.fileName}|${raw.category}|${raw.originalSizeBytes}|${raw.chunkCount}`;
    if (!groups.has(key)) {
      groups.set(key, {
        fileName: String(raw.fileName || "documento"),
        mimeType: safeMime,
        category: String(raw.category || "DOC_ANEXO"),
        originalSizeBytes: Number(raw.originalSizeBytes || 0),
        chunkCount: Number(raw.chunkCount || 1),
        chunks: [],
      });
    }
    groups.get(key).chunks.push({
      index: Number(raw.chunkIndex || 0),
      b64: String(raw.dataBase64 || ""),
    });
  }

  const files = [];
  for (const group of groups.values()) {
    group.chunks.sort((a, b) => a.index - b.index);
    const byteArrays = [];
    let valid = true;
    for (const ch of group.chunks) {
      if (!ch.b64 || !/^[A-Za-z0-9+/=]+$/.test(ch.b64)) {
        valid = false;
        break;
      }
      const binary = atob(ch.b64);
      const bytes = new Uint8Array(binary.length);
      for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
      byteArrays.push(bytes);
    }
    if (!valid || !byteArrays.length) continue;
    const blob = new Blob(byteArrays, { type: group.mimeType });
    const url = URL.createObjectURL(blob);
    files.push({
      fileName: group.fileName,
      mimeType: group.mimeType,
      category: group.category,
      originalSizeBytes: group.originalSizeBytes || blob.size,
      blob,
      url,
    });
  }
  return files;
}

async function openSubmissionModal(sub) {
  if (!sub) return;
  const activeUrls = [];
  const cleanupUrls = () => {
    while (activeUrls.length) URL.revokeObjectURL(activeUrls.pop());
  };

  const prop = sub.proposalId ? state.proposals.find((p) => p.id === sub.proposalId) : null;
  const form = sub.formId ? state.forms.find((f) => f.id === sub.formId) : null;

  openModal(`
    <div class="modal-header">
      <div>
        <h3>${escapeHtml(sub.title || "Dossiê Enviado")}</h3>
        <div style="font-size:12px;color:#64748b;margin-top:2px;">
          Enviado em ${escapeHtml(formatTsPtBr(sub.sentAt || sub.createdAt))}
          ${sub.brokerName ? ` • Corretor: ${escapeHtml(sub.brokerName)}` : ""}
        </div>
      </div>
      <button class="btn btn-outline btn-sm" id="modal-close-sub" type="button">Fechar</button>
    </div>
    <div class="modal-body">
      <div class="total-banner">
        <div>
          <strong style="font-size:15px;">${escapeHtml(sub.clientName || "—")}</strong>
          <div style="font-size:12.5px;color:#475569;">
            ${[sub.clientDocument, sub.enterprise, sub.unit ? `Unid. ${sub.unit}` : ""].filter(Boolean).map(escapeHtml).join(" • ") || "Sem detalhes extras"}
          </div>
        </div>
        <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
          ${statusPill(sub.status)}
          ${Number(sub.totalValue || 0) > 0 ? `<strong class="mono" style="font-size:15px;">${escapeHtml(formatBrl(sub.totalValue))}</strong>` : ""}
        </div>
      </div>

      ${sub.notes ? `<div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:12px;font-size:13px;"><strong>Observações do envio:</strong><br/>${escapeHtml(sub.notes)}</div>` : ""}

      ${(prop || form) ? `
      <div style="display:flex;gap:8px;flex-wrap:wrap;">
        ${prop ? `<button class="btn btn-outline btn-sm" id="sub-open-proposal" type="button">Abrir Proposta (${escapeHtml(prop.proposalNumber || "ver")})</button>` : ""}
        ${prop ? `<button class="btn btn-outline btn-sm" id="sub-print-proposal" type="button">Imprimir Proposta PDF</button>` : ""}
        ${form ? `<button class="btn btn-outline btn-sm" id="sub-open-form" type="button">Abrir Ficha Cadastral</button>` : ""}
        ${form ? `<button class="btn btn-outline btn-sm" id="sub-print-form" type="button">Imprimir Ficha PDF</button>` : ""}
      </div>` : ""}

      <div class="section-title" style="display:flex;justify-content:space-between;align-items:center;">
        <span>Arquivos e Documentos Anexos</span>
        <button class="btn btn-accent btn-sm hidden" id="sub-download-all" type="button">Baixar todos</button>
      </div>
      <div id="sub-attachments-area" style="color:#64748b;font-size:13px;">Carregando anexos...</div>
    </div>
    <div class="modal-footer">
      <button class="btn btn-outline" id="modal-close-sub-2" type="button">Fechar</button>
    </div>
  `);

  const finishClose = () => { cleanupUrls(); closeModal(); };
  $("#modal-close-sub")?.addEventListener("click", finishClose);
  $("#modal-close-sub-2")?.addEventListener("click", finishClose);
  $("#sub-open-proposal")?.addEventListener("click", () => { finishClose(); openProposalModal(prop); });
  $("#sub-print-proposal")?.addEventListener("click", () => printProposal(prop));
  $("#sub-open-form")?.addEventListener("click", () => { finishClose(); openFormModal(form); });
  $("#sub-print-form")?.addEventListener("click", () => printForm(form));

  try {
    const attCol = collection(state.db, ...TEAM_BASE, "submissions", sub.id, "attachments");
    const snap = await getDocs(attCol);
    const area = $("#sub-attachments-area");
    if (!area) return;

    if (snap.empty) {
      area.innerHTML = `<div class="empty-state" style="padding:18px;">Nenhum arquivo binário anexado neste envio.</div>`;
      return;
    }

    const files = reassembleAttachments(snap.docs.map((d) => d.data()));
    files.forEach((f) => activeUrls.push(f.url));

    if (!files.length) {
      area.innerHTML = `<div class="empty-state" style="padding:18px;">Não foi possível reconstruir os anexos.</div>`;
      return;
    }

    const dlAllBtn = $("#sub-download-all");
    if (dlAllBtn && files.length > 1) {
      dlAllBtn.classList.remove("hidden");
      dlAllBtn.addEventListener("click", () => {
        files.forEach((f, idx) => {
          setTimeout(() => {
            const a = document.createElement("a");
            a.href = f.url;
            a.download = f.fileName;
            document.body.appendChild(a);
            a.click();
            a.remove();
          }, idx * 280);
        });
        showToast(`Baixando ${files.length} arquivo(s)...`);
      });
    }

    area.innerHTML = `<div class="att-grid">
      ${files.map((f, idx) => `
        <div class="att-card">
          ${f.mimeType.startsWith("image/")
            ? `<img class="att-thumb" src="${f.url}" alt="${escapeHtml(f.fileName)}" />`
            : `<div class="att-pdf-icon">PDF</div>`
          }
          <div class="att-name">${escapeHtml(f.fileName)}</div>
          <div class="att-meta">${escapeHtml(categoryLabel(f.category))}${formatBytes(f.originalSizeBytes) ? ` • ${escapeHtml(formatBytes(f.originalSizeBytes))}` : ""}</div>
          <div class="att-actions">
            <a class="btn btn-outline btn-sm" href="${f.url}" target="_blank" rel="noopener noreferrer" style="flex:1;">Abrir</a>
            <button class="btn btn-primary btn-sm" data-dl-idx="${idx}" type="button" style="flex:1;">Baixar</button>
          </div>
        </div>
      `).join("")}
    </div>`;

    area.querySelectorAll("[data-dl-idx]").forEach((btn) => {
      btn.addEventListener("click", () => {
        const file = files[Number(btn.dataset.dlIdx)];
        if (!file) return;
        const a = document.createElement("a");
        a.href = file.url;
        a.download = file.fileName;
        document.body.appendChild(a);
        a.click();
        a.remove();
      });
    });
  } catch (err) {
    const area = $("#sub-attachments-area");
    if (area) area.innerHTML = `<div class="auth-error">Erro ao carregar anexos: ${escapeHtml(err.message || err)}</div>`;
  }
}

function attributionBadge(rec) {
  if (!state.isAdmin) return "";
  const label = rec.createdByName || rec.createdByEmail;
  return label ? `<div class="broker-tag">${escapeHtml(label)}</div>` : "";
}

function renderDashboardTables() {
  const dashSubWrap = $("#dash-submissions-table");
  if (dashSubWrap) {
    const subRows = state.submissions.slice(0, 5);
    dashSubWrap.innerHTML = subRows.length
      ? `<table><thead><tr><th>Data</th><th>Cliente / Dossiê</th><th>Arquivos</th><th>Status</th><th>Ação</th></tr></thead><tbody>${subRows
          .map(
            (s) => `<tr>
              <td class="mono" style="white-space:nowrap;font-size:12px;">${escapeHtml(formatTsPtBr(s.sentAt || s.updatedAt || s.createdAt))}</td>
              <td><strong>${escapeHtml(s.clientName || s.title || "—")}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([s.enterprise, s.unit ? `Unid. ${s.unit}` : ""].filter(Boolean).join(" • ") || s.title || "")}</div>${attributionBadge(s)}</td>
              <td><span class="pkg-tag">${Number(s.attachmentCount || 0)} arquivo(s)</span></td>
              <td>${statusPill(s.status)}</td>
              <td><button class="btn btn-primary btn-sm" data-action="open-submission" data-id="${escapeHtml(s.id)}" type="button">Abrir / Baixar</button></td>
            </tr>`
          )
          .join("")}</tbody></table>`
      : `<div class="empty-state">Nenhum envio recebido ainda neste banco (<code>${escapeHtml(state.activeDatabaseId)}</code>). No app DocFlow, toque em <strong>Enviar</strong> para transmitir Proposta, Ficha Cadastral e anexos.</div>`;
  }

  const propRows = state.proposals.slice(0, 5);
  $("#dash-proposals-table").innerHTML = propRows.length
    ? `<table><thead><tr><th>Nº</th><th>Cliente / Imóvel</th><th>Total</th><th>Status</th></tr></thead><tbody>${propRows
        .map(
          (p) => `<tr>
            <td class="mono">${escapeHtml(p.proposalNumber)}</td>
            <td><strong>${escapeHtml(p.clientName)}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([p.enterprise, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • ") || p.title)}</div>${attributionBadge(p)}</td>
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
            <td><strong>${escapeHtml(f.fullNameOrCompany)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(f.cpfOrCnpj)}</div>${attributionBadge(f)}</td>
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
    const matchQ = !q || [p.proposalNumber, p.clientName, p.title, p.enterprise, p.unit, p.broker1, p.createdByEmail, p.createdByName].join(" ").toLowerCase().includes(q);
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
        ${list.map((p) => `<tr>
          <td><div class="mono" style="font-weight:600">${escapeHtml(p.proposalNumber)}</div><div style="font-size:11.5px;color:#64748b">${escapeHtml(p.proposalDate || "")}</div></td>
          <td><strong>${escapeHtml(p.enterprise || p.title)}</strong><div style="font-size:12px;color:#64748b">${escapeHtml([p.towerBlock, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • "))}</div></td>
          <td><strong>${escapeHtml(p.proponent1?.fullName || p.clientName)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(p.proponent1?.cpf || p.clientDocument || "")}</div></td>
          <td>${escapeHtml(p.broker1 || "—")}${attributionBadge(p)}</td>
          <td class="mono" style="font-weight:600;color:#059669">${escapeHtml(formatBrl(p.totalValue))}</td>
          <td>
            <select class="inline-status" data-kind="proposal" data-id="${escapeHtml(p.id)}" aria-label="Alterar status da proposta">
              ${["RASCUNHO", "ENVIADA", "APROVADA", "RECUSADA"].map((s) => `<option value="${s}" ${p.status === s ? "selected" : ""}>${s}</option>`).join("")}
            </select>
          </td>
          <td>
            <div class="row-actions">
              <button class="btn btn-outline btn-sm" data-action="edit-proposal" data-id="${escapeHtml(p.id)}" type="button">Editar</button>
              <button class="btn btn-outline btn-sm" data-action="proposal-to-form" data-id="${escapeHtml(p.id)}" type="button" title="Gerar Ficha R&J Imóveis">Ficha</button>
              <button class="btn btn-whatsapp btn-sm" data-action="wa-proposal" data-id="${escapeHtml(p.id)}" type="button">WhatsApp</button>
              <button class="btn btn-outline btn-sm" data-action="print-proposal" data-id="${escapeHtml(p.id)}" type="button">PDF</button>
              <button class="btn btn-danger btn-sm" data-action="delete-proposal" data-id="${escapeHtml(p.id)}" type="button">Excluir</button>
            </div>
          </td>
        </tr>`).join("")}
      </tbody>
    </table>`;
}

function renderFormsTable() {
  const q = state.formSearch.trim().toLowerCase();
  const list = state.forms.filter((f) => {
    const ca = f.creditAnalysis || {};
    const matchStatus = state.formStatus === "TODAS" || f.status === state.formStatus;
    const matchQ = !q || [f.fullNameOrCompany, f.cpfOrCnpj, ca.propertyAddress, ca.propertyCity, f.enterprise, f.tower, f.unit, f.brokerName, f.createdByEmail, f.createdByName].join(" ").toLowerCase().includes(q);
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
          <th>1º Proponente</th>
          <th>2º Proponente</th>
          <th>Imóvel Pretendido</th>
          <th>Valor de Venda</th>
          <th>Financiamento</th>
          <th>Status</th>
          <th>Ações</th>
        </tr>
      </thead>
      <tbody>
        ${list.map((f) => {
          const ca = f.creditAnalysis || {};
          const propTitle = ca.propertyAddress || f.enterprise || "—";
          const propSub = ca.propertyComplement || [f.tower, f.unit ? `Unid. ${f.unit}` : ""].filter(Boolean).join(" • ") || [ca.propertyCity, ca.propertyState].filter(Boolean).join("/");
          const saleVal = ca.saleValue ? `R$ ${ca.saleValue}` : "—";
          const finVal = ca.financingAmount ? `R$ ${ca.financingAmount}` : "—";
          return `<tr>
          <td><strong>${escapeHtml(f.fullNameOrCompany)}</strong><div class="mono" style="font-size:11.5px;color:#64748b">${escapeHtml(f.cpfOrCnpj)}</div>${attributionBadge(f)}</td>
          <td>${escapeHtml(f.buyer2?.fullName || "—")}${ca.secondProponentRelation ? `<div style="font-size:11px;color:#64748b">${escapeHtml(ca.secondProponentRelation)}</div>` : ""}</td>
          <td><strong>${escapeHtml(propTitle)}</strong><div style="font-size:12px;color:#64748b">${escapeHtml(propSub)}</div></td>
          <td class="mono" style="font-weight:600;color:#0f2942">${escapeHtml(saleVal)}</td>
          <td class="mono" style="color:#059669">${escapeHtml(finVal)}${ca.amortizationSystem ? `<div style="font-size:11px;color:#64748b">${escapeHtml(ca.amortizationSystem)}</div>` : ""}</td>
          <td>
            <select class="inline-status" data-kind="form" data-id="${escapeHtml(f.id)}" aria-label="Alterar status da ficha">
              ${["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"].map((s) => `<option value="${s}" ${f.status === s ? "selected" : ""}>${s}</option>`).join("")}
            </select>
          </td>
          <td>
            <div class="row-actions">
              <button class="btn btn-outline btn-sm" data-action="edit-form" data-id="${escapeHtml(f.id)}" type="button">Editar</button>
              <button class="btn btn-outline btn-sm" data-action="form-to-proposal" data-id="${escapeHtml(f.id)}" type="button" title="Gerar Proposta R&J">Proposta</button>
              <button class="btn btn-whatsapp btn-sm" data-action="wa-form" data-id="${escapeHtml(f.id)}" type="button">WhatsApp</button>
              <button class="btn btn-outline btn-sm" data-action="print-form" data-id="${escapeHtml(f.id)}" type="button">PDF</button>
              <button class="btn btn-danger btn-sm" data-action="delete-form" data-id="${escapeHtml(f.id)}" type="button">Excluir</button>
            </div>
          </td>
        </tr>`;
        }).join("")}
      </tbody>
    </table>`;
}

function renderClientsTable() {
  const q = state.clientSearch.trim().toLowerCase();
  const list = state.clients.filter((c) => !q || [c.name, c.documentNumber, c.email, c.phone, c.city, c.createdByEmail].join(" ").toLowerCase().includes(q));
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
        ${list.map((c) => `<tr>
          <td><span class="pill pill-neutral">${escapeHtml(c.personType)}</span></td>
          <td><strong>${escapeHtml(c.name)}</strong>${attributionBadge(c)}</td>
          <td class="mono">${escapeHtml(c.documentNumber || "—")}</td>
          <td>${escapeHtml(c.phone || "")}<div style="font-size:12px;color:#64748b">${escapeHtml(c.email || "")}</div></td>
          <td>${escapeHtml([c.city, c.state].filter(Boolean).join("/") || "—")}</td>
          <td>
            <div class="row-actions">
              <button class="btn btn-outline btn-sm" data-action="edit-client" data-id="${escapeHtml(c.id)}" type="button">Editar</button>
              <button class="btn btn-danger btn-sm" data-action="delete-client" data-id="${escapeHtml(c.id)}" type="button">Excluir</button>
            </div>
          </td>
        </tr>`).join("")}
      </tbody>
    </table>`;
}

function renderTeamView() {
  const pending = state.accessRequests.filter((r) => r.status === "PENDING");
  $("#kpi-team-active").textContent = state.invites.filter((i) => i.active).length;
  $("#kpi-team-pending").textContent = pending.length;
  $("#kpi-team-proposals").textContent = state.proposals.length;

  const reqPanel = $("#team-requests-panel");
  reqPanel.classList.toggle("hidden", pending.length === 0);
  if (pending.length) {
    $("#team-requests-wrap").innerHTML = `<table>
      <thead><tr><th>Corretor</th><th>E-mail Google</th><th>Ações</th></tr></thead>
      <tbody>${pending.map((r) => `<tr>
        <td><strong>${escapeHtml(r.displayName || "Corretor(a)")}</strong></td>
        <td class="mono">${escapeHtml(r.email)}</td>
        <td>
          <div class="row-actions">
            <button class="btn btn-accent btn-sm" data-action="approve-req" data-id="${escapeHtml(r.uid || r.id)}" type="button">Aprovar</button>
            <button class="btn btn-danger btn-sm" data-action="reject-req" data-id="${escapeHtml(r.uid || r.id)}" type="button">Recusar</button>
          </div>
        </td>
      </tr>`).join("")}</tbody></table>`;
  }

  // Broker production summary
  const keys = Array.from(new Set([
    ...state.proposals.map((p) => String(p.createdByEmail || p.broker1 || "").trim().toLowerCase()),
    ...state.forms.map((f) => String(f.createdByEmail || f.brokerName || "").trim().toLowerCase()),
    ...state.clients.map((c) => String(c.createdByEmail || "").trim().toLowerCase()),
  ].filter(Boolean)));

  const stats = keys.map((key) => {
    const pList = state.proposals.filter((p) => String(p.createdByEmail || p.broker1 || "").trim().toLowerCase() === key);
    const fCount = state.forms.filter((f) => String(f.createdByEmail || f.brokerName || "").trim().toLowerCase() === key).length;
    const cCount = state.clients.filter((c) => String(c.createdByEmail || "").trim().toLowerCase() === key).length;
    const name = pList[0]?.createdByName || state.forms.find((f) => String(f.createdByEmail || "").trim().toLowerCase() === key)?.createdByName || key;
    return { name, props: pList.length, forms: fCount, clients: cCount, total: pList.reduce((acc, p) => acc + Number(p.totalValue || 0), 0) };
  }).sort((a, b) => b.total - a.total);

  $("#team-production-wrap").innerHTML = stats.length
    ? `<table><thead><tr><th>Corretor</th><th>Registros</th><th>Volume</th></tr></thead><tbody>${stats.map((s) => `<tr>
        <td><strong>${escapeHtml(s.name)}</strong></td>
        <td>${s.props} prop. • ${s.forms} fichas • ${s.clients} cli.</td>
        <td class="mono" style="color:#059669;font-weight:600">${escapeHtml(formatBrl(s.total))}</td>
      </tr>`).join("")}</tbody></table>`
    : `<div class="empty-state">Nenhuma produção registrada ainda.</div>`;

  $("#team-invites-wrap").innerHTML = state.invites.length
    ? `<table><thead><tr><th>Nome</th><th>E-mail</th><th>Perfil</th><th>Status</th><th>Ações</th></tr></thead><tbody>${state.invites.map((inv) => `<tr>
        <td><strong>${escapeHtml(inv.displayName || inv.email)}</strong></td>
        <td class="mono">${escapeHtml(inv.email)}</td>
        <td>${inv.role === "ADMIN" ? "Admin" : "Usuário"}</td>
        <td>${statusPill(inv.active ? "ACTIVE" : "INACTIVE")}</td>
        <td>
          <div class="row-actions">
            ${inv.active && inv.role !== "ADMIN" ? `<button class="btn btn-outline btn-sm" data-action="copy-portal-link" data-id="${escapeHtml(inv.email || inv.id)}" type="button">Link</button>` : ""}
            <button class="btn btn-outline btn-sm" data-action="toggle-invite" data-id="${escapeHtml(inv.email || inv.id)}" type="button">${inv.active ? "Desativar" : "Ativar"}</button>
            <button class="btn btn-danger btn-sm" data-action="delete-invite" data-id="${escapeHtml(inv.email || inv.id)}" type="button">Remover</button>
          </div>
        </td>
      </tr>`).join("")}</tbody></table>`
    : `<div class="empty-state">Nenhum corretor convidado ainda. Use o formulário acima para liberar acessos.</div>`;

  const linksWrap = $("#team-user-links-wrap");
  if (linksWrap) {
    const nowMs = Date.now();
    const fmtDate = (ts) => {
      if (!ts) return "—";
      const ms = typeof ts.toMillis === "function" ? ts.toMillis() : (ts.seconds ? ts.seconds * 1000 : 0);
      return ms ? new Date(ms).toLocaleDateString("pt-BR") : "—";
    };
    const linkStatusLabel = (lnk) => {
      const expMs = lnk.expiresAt && typeof lnk.expiresAt.toMillis === "function"
        ? lnk.expiresAt.toMillis()
        : (lnk.expiresAt?.seconds ? lnk.expiresAt.seconds * 1000 : 0);
      if (!lnk.active) return statusPill("INACTIVE");
      if (expMs && expMs <= nowMs) return `<span class="pill pill-recusada">Expirado</span>`;
      if (Number(lnk.usedCount || 0) >= Number(lnk.maxUses || 1)) return `<span class="pill pill-pendente">Esgotado</span>`;
      return statusPill("ACTIVE");
    };
    linksWrap.innerHTML = state.userInviteLinks.length
      ? `<table><thead><tr><th>Identificação</th><th>Usos</th><th>Validade</th><th>Status</th><th>Último uso</th><th>Ações</th></tr></thead><tbody>${state.userInviteLinks.map((lnk) => `<tr>
          <td>
            <strong>${escapeHtml(lnk.label || "Link de Usuário")}</strong>
            <div style="font-size:11.5px;color:#64748b;">${lnk.expectedEmail ? `Restrito: ${escapeHtml(lnk.expectedEmail)}` : "Qualquer conta Google verificada"} • Somente Usuário</div>
          </td>
          <td class="mono">${Number(lnk.usedCount || 0)}/${Number(lnk.maxUses || 1)}</td>
          <td>${escapeHtml(fmtDate(lnk.expiresAt))}</td>
          <td>${linkStatusLabel(lnk)}</td>
          <td class="mono" style="font-size:11.5px;">${escapeHtml(lnk.lastUsedByEmail || "—")}</td>
          <td>
            <div class="row-actions">
              <button class="btn btn-outline btn-sm" data-action="copy-user-link" data-id="${escapeHtml(lnk.id)}" type="button">Copiar</button>
              <button class="btn btn-whatsapp btn-sm" data-action="wa-user-link" data-id="${escapeHtml(lnk.id)}" type="button">WhatsApp</button>
              <button class="btn btn-outline btn-sm" data-action="toggle-user-link" data-id="${escapeHtml(lnk.id)}" type="button">${lnk.active ? "Desativar" : "Ativar"}</button>
              <button class="btn btn-danger btn-sm" data-action="delete-user-link" data-id="${escapeHtml(lnk.id)}" type="button">Excluir</button>
            </div>
          </td>
        </tr>`).join("")}</tbody></table>`
      : `<div class="empty-state">Nenhum link gerado ainda. Use o formulário "Gerar Link de Usuário" acima.</div>`;
  }
}

function generateInviteToken() {
  const bytes = new Uint8Array(24);
  crypto.getRandomValues(bytes);
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function buildUserInviteUrl(token = "") {
  const u = new URL("./usuario/", window.location.href);
  if (token) u.searchParams.set("convite", token);
  return u.toString();
}

function buildUserLinkWhatsAppUrl(url, label) {
  const msg = `Olá! Segue seu link de acesso ao DocFlow (permissão exclusiva de usuário)${label ? ` — ${label}` : ""}: ${url}`;
  return `https://wa.me/?text=${encodeURIComponent(msg)}`;
}

async function copyText(text, okMsg = "Link copiado!") {
  try {
    await navigator.clipboard.writeText(text);
    showToast(okMsg);
  } catch {
    const inp = $("#generated-user-link-url");
    if (inp) {
      inp.value = text;
      inp.select();
    }
    showToast("Copie o link exibido na tela.");
  }
}

// --- Modal & Form Helpers ---
function openModal(html) {
  const root = $("#modal-root");
  root.innerHTML = `<div class="modal">${html}</div>`;
  root.classList.remove("hidden");
  root.querySelectorAll("[data-close-modal]").forEach((el) => el.addEventListener("click", closeModal));
  bindMasks(root);
}

function closeModal() {
  const root = $("#modal-root");
  root.classList.add("hidden");
  root.innerHTML = "";
}

function bindMasks(container) {
  container.querySelectorAll("[data-mask]").forEach((inp) => {
    inp.addEventListener("input", () => {
      const m = inp.dataset.mask;
      if (m === "cpf") inp.value = maskCpfOrCnpj(inp.value);
      if (m === "cep") inp.value = maskCep(inp.value);
      if (m === "phone") inp.value = maskPhone(inp.value);
      if (m === "date") inp.value = maskDate(inp.value);
    });
  });
}

function fieldInput(label, name, value = "", type = "text", extra = "", mask = "") {
  const maskAttr = mask ? `data-mask="${mask}"` : "";
  return `<label class="field">${escapeHtml(label)}<input type="${type}" name="${name}" value="${escapeHtml(value)}" ${maskAttr} ${extra} /></label>`;
}

function cepField(label, name, value = "", btnId) {
  return `<label class="field">${escapeHtml(label)}
    <div class="inline-action-row">
      <input type="text" name="${name}" value="${escapeHtml(value)}" data-mask="cep" placeholder="00000-000" />
      <button type="button" class="btn btn-outline btn-sm" id="${btnId}">Buscar</button>
    </div>
  </label>`;
}

function creatorAttribution() {
  return {
    createdByEmail: String(state.user?.email || "").trim().toLowerCase().slice(0, 160),
    createdByName: String(state.user?.displayName || "").trim().slice(0, 120),
  };
}

// --- Proposal Modal ---
function openProposalModal(existing = null, seed = null) {
  const isEdit = Boolean(existing && existing.id);
  const p = existing || seed || {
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
    container.innerHTML = items.map((it, idx) => `<div class="item-row" data-idx="${idx}">
      <label class="field">Qtd<input type="number" step="0.01" min="0.01" data-item-field="quantity" value="${escapeHtml(it.quantity)}" /></label>
      <label class="field">Descrição da parcela<input type="text" data-item-field="description" value="${escapeHtml(it.description)}" /></label>
      <label class="field">Valor unit. (R$)<input type="number" step="0.01" min="0" data-item-field="unitPrice" value="${escapeHtml(it.unitPrice)}" /></label>
      <label class="field">Vencimento<input type="text" placeholder="dd/mm/aaaa" data-mask="date" data-item-field="dueDate" value="${escapeHtml(it.dueDate || "")}" /></label>
      <button type="button" class="btn btn-danger btn-sm" data-remove-item="${idx}" title="Remover parcela">×</button>
    </div>`).join("");
    bindMasks(container);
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
    $("#prop-subtotal-display").textContent = formatBrl(sub);
    $("#prop-total-display").textContent = formatBrl(Math.max(sub - disc, 0));
  };

  const p1 = p.proponent1 || {};
  const p2 = p.proponent2 || {};

  openModal(`
    <div class="modal-header">
      <div>
        <h3>${isEdit ? "Editar Proposta Comercial (R&J)" : "Nova Proposta Comercial (R&J)"}</h3>
        <div class="topbar-sub mono">${escapeHtml(p.proposalNumber)}</div>
      </div>
      <button class="btn btn-outline btn-sm" data-close-modal type="button">Fechar</button>
    </div>
    <form id="proposal-form" class="modal-body">
      <div class="form-grid">
        ${fieldInput("Número", "proposalNumber", p.proposalNumber, "text", "required")}
        ${fieldInput("Data da proposta", "proposalDate", p.proposalDate || todayPtBr(), "text", "", "date")}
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
        ${fieldInput("CPF", "p1_cpf", p1.cpf || p.clientDocument || "", "text", "", "cpf")}
        ${fieldInput("RG / Órgão", "p1_rgIssuer", p1.rgIssuer || "")}
        ${fieldInput("Telefone", "p1_phone", p1.phone || "", "text", "", "phone")}
        ${fieldInput("E-mail", "p1_email", p1.email || "", "email")}
        ${fieldInput("Data nasc.", "p1_birthDate", p1.birthDate || "", "text", "", "date")}
        ${fieldInput("Estado civil", "p1_maritalStatus", p1.maritalStatus || "")}
        ${fieldInput("Profissão", "p1_profession", p1.profession || "")}
        ${cepField("CEP (auto ViaCEP)", "p1_zipCode", p1.zipCode || "", "btn-cep-p1")}
        ${fieldInput("Endereço", "p1_address", p1.address || "")}
        ${fieldInput("Nº / Compl.", "p1_numberComplement", p1.numberComplement || "")}
        ${fieldInput("Bairro", "p1_neighborhood", p1.neighborhood || "")}
        ${fieldInput("Cidade / UF", "p1_cityState", p1.cityState || "")}
      </div>

      <div class="section-title">02 — Titular 02 / Cônjuge (opcional)</div>
      <div class="form-grid">
        ${fieldInput("Nome completo", "p2_fullName", p2.fullName || "")}
        ${fieldInput("CPF", "p2_cpf", p2.cpf || "", "text", "", "cpf")}
        ${fieldInput("RG / Órgão", "p2_rgIssuer", p2.rgIssuer || "")}
        ${fieldInput("Telefone", "p2_phone", p2.phone || "", "text", "", "phone")}
        ${fieldInput("E-mail", "p2_email", p2.email || "", "email")}
        ${fieldInput("Data nasc.", "p2_birthDate", p2.birthDate || "", "text", "", "date")}
        ${fieldInput("Estado civil", "p2_maritalStatus", p2.maritalStatus || "")}
        ${fieldInput("Profissão", "p2_profession", p2.profession || "")}
      </div>

      <div class="section-title" style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;">
        <span>03 — Fluxo de Pagamento Detalhado</span>
        <div style="display:flex;gap:6px;">
          <button id="btn-toggle-flow-gen" class="btn btn-accent btn-sm" type="button">Gerar fluxo automático</button>
          <button id="btn-add-item" class="btn btn-outline btn-sm" type="button">+ Parcela</button>
        </div>
      </div>

      <div id="flow-generator-panel" class="flow-generator-card hidden">
        <div class="form-grid">
          <label class="field">Ato / Sinal (R$)<input id="fg-ato" type="text" placeholder="5000,00" /></label>
          <label class="field">Qtd Mensais<input id="fg-mqty" type="number" min="0" max="120" value="36" /></label>
          <label class="field">Valor Mensal (R$)<input id="fg-mval" type="text" placeholder="1200,00" /></label>
          <label class="field">Qtd Intermediárias<input id="fg-iqty" type="number" min="0" max="24" value="0" /></label>
          <label class="field">Valor Interm. (R$)<input id="fg-ival" type="text" placeholder="4000,00" /></label>
          <label class="field">Chaves (R$)<input id="fg-keys" type="text" placeholder="0,00" /></label>
          <label class="field">Financiamento (R$)<input id="fg-fin" type="text" placeholder="200000,00" /></label>
          <label class="field">FGTS (R$)<input id="fg-fgts" type="text" placeholder="25000,00" /></label>
        </div>
        <button id="btn-apply-flow-gen" class="btn btn-primary btn-sm" type="button" style="justify-self:start;">Aplicar parcelas no fluxo</button>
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
  $("#btn-toggle-flow-gen").addEventListener("click", () => {
    $("#flow-generator-panel").classList.toggle("hidden");
  });
  $("#btn-apply-flow-gen").addEventListener("click", () => {
    const baseDate = $("[name='proposalDate']").value || todayPtBr();
    const out = [];
    const terms = [];
    const ato = parseNumber($("#fg-ato").value);
    const mQty = parseInt($("#fg-mqty").value, 10) || 0;
    const mVal = parseNumber($("#fg-mval").value);
    const iQty = parseInt($("#fg-iqty").value, 10) || 0;
    const iVal = parseNumber($("#fg-ival").value);
    const keys = parseNumber($("#fg-keys").value);
    const fin = parseNumber($("#fg-fin").value);
    const fgts = parseNumber($("#fg-fgts").value);

    if (ato > 0) { out.push({ description: "Ato / Sinal", quantity: 1, unitPrice: ato, dueDate: baseDate }); terms.push(`Ato ${formatBrl(ato)}`); }
    if (mQty > 0 && mVal > 0) { out.push({ description: `Mensais (${mQty}x)`, quantity: mQty, unitPrice: mVal, dueDate: addMonthsToDate(baseDate, 1) }); terms.push(`${mQty}x mensais`); }
    if (iQty > 0 && iVal > 0) { out.push({ description: `Intermediárias (${iQty}x)`, quantity: iQty, unitPrice: iVal, dueDate: addMonthsToDate(baseDate, 6) }); terms.push(`${iQty}x interm.`); }
    if (keys > 0) { out.push({ description: "Parcela Única Chaves", quantity: 1, unitPrice: keys, dueDate: addMonthsToDate(baseDate, Math.max(mQty, 12)) }); terms.push("Chaves"); }
    if (fin > 0) { out.push({ description: "Financiamento Bancário", quantity: 1, unitPrice: fin, dueDate: "Na entrega" }); terms.push("Financiamento"); }
    if (fgts > 0) { out.push({ description: "FGTS", quantity: 1, unitPrice: fgts, dueDate: "Na entrega" }); terms.push("FGTS"); }

    if (!out.length) return showToast("Informe ao menos um valor para gerar o fluxo.");
    items = out;
    $("[name='paymentTerms']").value = terms.join(" + ");
    renderItems();
    updateTotals();
    $("#flow-generator-panel").classList.add("hidden");
    showToast("Fluxo gerado com sucesso!");
  });

  $("#btn-cep-p1").addEventListener("click", async () => {
    const addr = await lookupViaCep($("[name='p1_zipCode']").value);
    if (!addr) return;
    $("[name='p1_zipCode']").value = addr.zipCode;
    $("[name='p1_address']").value = addr.street;
    $("[name='p1_neighborhood']").value = addr.neighborhood;
    $("[name='p1_cityState']").value = `${addr.city}/${addr.state}`;
    showToast("Endereço preenchido via CEP!");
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
    const prop2 = {
      fullName: String(fd.get("p2_fullName") || "").trim().slice(0, 160),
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
    const resolvedTitle = String(fd.get("title") || "").trim() || [ent, unit ? `Unid. ${unit}` : ""].filter(Boolean).join(" — ") || `Proposta — ${prop1.fullName}`;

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
      const colRef = teamCol("proposals");
      if (isEdit) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Proposta atualizada com sucesso!");
      } else {
        await addDoc(colRef, { ...payload, ...creatorAttribution(), userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Proposta criada com sucesso!");
      }
      closeModal();
    } catch (err) {
      showToast(`Erro ao salvar proposta: ${err.message}`);
    }
  });
}

// --- Registration Form Modal (R&J Imóveis — 2 páginas A4) ---
function formatBrlPlain(num) {
  return Number(num || 0).toLocaleString("pt-BR", { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

function rejProponentFieldsHtml(prefix, b = {}, requiredName = false) {
  return `
    <div class="section-title">Dados Pessoais &amp; Contato</div>
    <div class="form-grid">
      ${fieldInput(requiredName ? "Nome completo *" : "Nome completo", `${prefix}_fullName`, b.fullName || "", "text", requiredName ? "required" : "")}
      ${fieldInput("CPF", `${prefix}_cpf`, b.cpf || "", "text", "", "cpf")}
      <label class="field">Sexo
        <select name="${prefix}_gender">
          <option value="">Selecionar</option>
          <option value="M" ${b.gender === "M" || b.gender === "Masculino" ? "selected" : ""}>M — Masculino</option>
          <option value="F" ${b.gender === "F" || b.gender === "Feminino" ? "selected" : ""}>F — Feminino</option>
        </select>
      </label>
      ${fieldInput("Nacionalidade", `${prefix}_nationality`, b.nationality || "Brasileira")}
      ${fieldInput("Natural de", `${prefix}_birthplace`, b.birthplace || "")}
      ${fieldInput("Nascimento", `${prefix}_birthDate`, b.birthDate || "", "text", "", "date")}
      ${fieldInput("RG", `${prefix}_rg`, b.rg || "")}
      ${fieldInput("Nome da mãe", `${prefix}_motherName`, b.motherName || "")}
      <label class="field">Estado civil
        <select name="${prefix}_maritalStatus">
          <option value="">Selecionar</option>
          ${MARITAL_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.maritalStatus === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
      <label class="field">Regime de bens
        <select name="${prefix}_propertyRegime">
          <option value="">Selecionar</option>
          ${PROPERTY_REGIME_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.propertyRegime === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
      ${fieldInput("Nº filhos", `${prefix}_dependents`, b.dependents || "0")}
      ${fieldInput("E-mail (principal)", `${prefix}_email`, b.email || "", "email")}
      ${fieldInput("Telefone residencial", `${prefix}_homePhone`, b.homePhone || "", "text", "", "phone")}
      ${fieldInput("Celular", `${prefix}_mobilePhone`, b.mobilePhone || "", "text", "", "phone")}
      ${fieldInput("Telefone para recado", `${prefix}_recadoPhone`, b.recadoPhone || "", "text", "", "phone")}
      ${fieldInput("Grau de escolaridade", `${prefix}_education`, b.education || "")}
      ${fieldInput("Facebook", `${prefix}_facebook`, b.facebook || "")}
      ${fieldInput("Instagram", `${prefix}_instagram`, b.instagram || "")}
      <label class="field">Residência
        <select name="${prefix}_residenceType">
          <option value="">Selecionar</option>
          ${RESIDENCE_OPTIONS.map((o) => `<option value="${escapeHtml(o)}" ${b.residenceType === o ? "selected" : ""}>${escapeHtml(o)}</option>`).join("")}
        </select>
      </label>
      ${fieldInput("E-mail (secundário)", `${prefix}_secondaryEmail`, b.secondaryEmail || "", "email")}
    </div>

    <div class="section-title">Endereço Residencial</div>
    <div class="form-grid">
      ${cepField("CEP (auto ViaCEP)", `${prefix}_zipCode`, b.zipCode || "", `btn-cep-${prefix}`)}
      ${fieldInput("Endereço residencial", `${prefix}_address`, b.address || "")}
      ${fieldInput("Complemento", `${prefix}_complement`, b.complement || "")}
      ${fieldInput("Bairro", `${prefix}_neighborhood`, b.neighborhood || "")}
      ${fieldInput("Município", `${prefix}_city`, b.city || "")}
      ${fieldInput("UF", `${prefix}_state`, b.state || "")}
      ${fieldInput("Tempo de residência", `${prefix}_residingSince`, b.residingSince || "")}
    </div>

    <div class="section-title">Dados Profissionais e Renda</div>
    <div class="form-grid">
      ${fieldInput("Profissão", `${prefix}_profession`, b.profession || "")}
      ${fieldInput("Empresa onde trabalha", `${prefix}_companyName`, b.companyName || "")}
      <label class="field">É proprietário da mesma?
        <select name="${prefix}_isCompanyOwner">
          <option value="">Selecionar</option>
          <option value="Sim" ${b.isCompanyOwner === "Sim" ? "selected" : ""}>Sim</option>
          <option value="Não" ${b.isCompanyOwner === "Não" ? "selected" : ""}>Não</option>
        </select>
      </label>
      ${cepField("CEP comercial (ViaCEP)", `${prefix}_workZipCode`, b.workZipCode || "", `btn-wcep-${prefix}`)}
      ${fieldInput("Endereço comercial", `${prefix}_workAddress`, b.workAddress || "")}
      ${fieldInput("Município comercial", `${prefix}_workCity`, b.workCity || "")}
      ${fieldInput("UF comercial", `${prefix}_workState`, b.workState || "")}
      ${fieldInput("Cargo atual", `${prefix}_jobTitle`, b.jobTitle || "")}
      ${fieldInput("Tempo de serviço", `${prefix}_serviceTime`, b.serviceTime || "")}
      ${fieldInput("Telefone comercial", `${prefix}_workPhone`, b.workPhone || "", "text", "", "phone")}
      ${fieldInput("Salário (R$)", `${prefix}_formalGrossIncome`, b.formalGrossIncome || "")}
      ${fieldInput("Data admissão", `${prefix}_admissionDate`, b.admissionDate || "", "text", "", "date")}
      ${fieldInput("Outras rendas (R$)", `${prefix}_otherIncomeValue`, b.otherIncomeValue || "")}
      ${fieldInput("Origem das outras rendas", `${prefix}_otherIncomeSource`, b.otherIncomeSource || "")}
      ${fieldInput("Confirmação outras rendas", `${prefix}_otherIncomeConfirmation`, b.otherIncomeConfirmation || "")}
    </div>
  `;
}

function readBuyerFromForm(fd, prefix, fallback = {}) {
  const g = (k) => String(fd.get(`${prefix}_${k}`) || "").trim();
  return {
    ...fallback,
    fullName: g("fullName").slice(0, 160),
    cpf: g("cpf").slice(0, 32),
    gender: g("gender").slice(0, 20),
    nationality: (g("nationality") || "Brasileira").slice(0, 60),
    birthplace: g("birthplace").slice(0, 80),
    birthDate: g("birthDate").slice(0, 30),
    rg: g("rg").slice(0, 40),
    motherName: g("motherName").slice(0, 140),
    maritalStatus: g("maritalStatus").slice(0, 60),
    propertyRegime: g("propertyRegime").slice(0, 40),
    dependents: (g("dependents") || "0").slice(0, 10),
    email: g("email").slice(0, 160),
    homePhone: g("homePhone").slice(0, 30),
    mobilePhone: g("mobilePhone").slice(0, 30),
    recadoPhone: g("recadoPhone").slice(0, 30),
    education: g("education").slice(0, 80),
    facebook: g("facebook").slice(0, 100),
    instagram: g("instagram").slice(0, 100),
    residenceType: g("residenceType").slice(0, 40),
    secondaryEmail: g("secondaryEmail").slice(0, 160),
    zipCode: g("zipCode").slice(0, 20),
    address: g("address").slice(0, 200),
    complement: g("complement").slice(0, 80),
    neighborhood: g("neighborhood").slice(0, 100),
    city: g("city").slice(0, 80),
    state: g("state").toUpperCase().slice(0, 20),
    residingSince: g("residingSince").slice(0, 30),
    profession: g("profession").slice(0, 100),
    companyName: g("companyName").slice(0, 140),
    isCompanyOwner: g("isCompanyOwner").slice(0, 10),
    workZipCode: g("workZipCode").slice(0, 20),
    workAddress: g("workAddress").slice(0, 200),
    workCity: g("workCity").slice(0, 80),
    workState: g("workState").toUpperCase().slice(0, 20),
    jobTitle: g("jobTitle").slice(0, 80),
    serviceTime: g("serviceTime").slice(0, 40),
    workPhone: g("workPhone").slice(0, 30),
    formalGrossIncome: g("formalGrossIncome").slice(0, 40),
    admissionDate: g("admissionDate").slice(0, 30),
    otherIncomeValue: g("otherIncomeValue").slice(0, 40),
    otherIncomeSource: g("otherIncomeSource").slice(0, 120),
    otherIncomeConfirmation: g("otherIncomeConfirmation").slice(0, 160),
  };
}

function openFormModal(existing = null, seed = null) {
  const isEdit = Boolean(existing && existing.id);
  const f = existing || seed || {
    personType: "PF",
    status: "PENDENTE",
    buyer1: { nationality: "Brasileira", dependents: "0" },
    buyer2: {},
    creditAnalysis: { signatureCity: "São Paulo", signatureDate: todayPtBr() },
  };
  const ca = f.creditAnalysis || {};

  openModal(`
    <div class="modal-header">
      <div>
        <h3>${isEdit ? "Editar Ficha Cadastral (R&J Imóveis)" : "Nova Ficha Cadastral (R&J Imóveis)"}</h3>
        <div class="topbar-sub">Aquisição de imóvel por financiamento imobiliário • 2 páginas A4</div>
      </div>
      <button class="btn btn-outline btn-sm" data-close-modal type="button">Fechar</button>
    </div>
    <div class="tabs">
      <button class="tab-btn active" data-ftab="0" type="button">01 Proponente</button>
      <button class="tab-btn" data-ftab="1" type="button">02 Cônjuge / 2º</button>
      <button class="tab-btn" data-ftab="2" type="button">03/04 Crédito &amp; Valores</button>
      <button class="tab-btn" data-ftab="3" type="button">05/06 Assinar &amp; Obs</button>
    </div>
    <form id="reg-form" class="modal-body" novalidate>
      <div id="reg-form-error" class="status-banner error hidden" role="alert"></div>
      <div data-fpanel="0" style="display:grid;gap:14px;">
        <div class="form-grid">
          <label class="field">Status da análise
            <select name="status">
              ${["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"].map((s) => `<option value="${s}" ${f.status === s ? "selected" : ""}>${s}</option>`).join("")}
            </select>
          </label>
          ${fieldInput("Corretor(a)", "brokerName", f.brokerName || "")}
          ${fieldInput("Tel. corretor", "brokerPhone", f.brokerPhone || "", "text", "", "phone")}
        </div>
        ${rejProponentFieldsHtml("b1", f.buyer1 || { fullName: f.fullNameOrCompany, cpf: f.cpfOrCnpj }, true)}
      </div>

      <div data-fpanel="1" class="hidden" style="display:grid;gap:14px;">
        <div class="form-grid">
          <label class="field">Vínculo com o 1º Proponente
            <select name="ca_secondProponentRelation">
              <option value="">Opcional — selecionar</option>
              ${SECOND_PROPONENT_RELATIONS.map((rel) => `<option value="${escapeHtml(rel)}" ${ca.secondProponentRelation === rel ? "selected" : ""}>${escapeHtml(rel)}</option>`).join("")}
            </select>
          </label>
        </div>
        ${rejProponentFieldsHtml("b2", f.buyer2 || {}, false)}
      </div>

      <div data-fpanel="2" class="hidden" style="display:grid;gap:14px;">
        <div class="section-title">03 — Dados para Análise de Crédito</div>
        <div class="form-grid">
          <label class="field">Já utilizou recursos do FGTS?
            <select name="ca_usedFgtsBefore">
              <option value="">Selecionar</option>
              <option value="Sim" ${ca.usedFgtsBefore === "Sim" ? "selected" : ""}>Sim</option>
              <option value="Não" ${ca.usedFgtsBefore === "Não" ? "selected" : ""}>Não</option>
            </select>
          </label>
          <label class="field">Já recebeu subsídio do FGTS?
            <select name="ca_receivedFgtsSubsidy">
              <option value="">Selecionar</option>
              <option value="Sim" ${ca.receivedFgtsSubsidy === "Sim" ? "selected" : ""}>Sim</option>
              <option value="Não" ${ca.receivedFgtsSubsidy === "Não" ? "selected" : ""}>Não</option>
            </select>
          </label>
          <label class="field">É proprietário de imóvel ou fração?
            <select name="ca_ownsPropertyOrFraction">
              <option value="">Selecionar</option>
              <option value="Sim" ${ca.ownsPropertyOrFraction === "Sim" ? "selected" : ""}>Sim</option>
              <option value="Não" ${ca.ownsPropertyOrFraction === "Não" ? "selected" : ""}>Não</option>
            </select>
          </label>
        </div>
        <div id="fraction-fields" class="form-grid ${ca.ownsPropertyOrFraction === "Sim" ? "" : "hidden"}">
          ${fieldInput("Fração 1 (%)", "ca_fraction1Percent", ca.fraction1Percent || "")}
          ${fieldInput("Endereço fração 1", "ca_fraction1Address", ca.fraction1Address || "")}
          ${fieldInput("Fração 2 (%)", "ca_fraction2Percent", ca.fraction2Percent || "")}
          ${fieldInput("Endereço fração 2", "ca_fraction2Address", ca.fraction2Address || "")}
        </div>
        <label class="field">Outros bens (aplicações financeiras / investimentos / ações / empresas)
          <textarea name="ca_otherAssets">${escapeHtml(ca.otherAssets || "")}</textarea>
        </label>

        <div class="section-title">Imóvel Pretendido</div>
        <div class="form-grid">
          ${fieldInput("Endereço do imóvel", "ca_propertyAddress", ca.propertyAddress || f.enterprise || "")}
          ${fieldInput("Complemento", "ca_propertyComplement", ca.propertyComplement || "")}
          ${fieldInput("Bairro", "ca_propertyNeighborhood", ca.propertyNeighborhood || "")}
          ${fieldInput("Município", "ca_propertyCity", ca.propertyCity || "")}
          ${fieldInput("UF", "ca_propertyState", ca.propertyState || "")}
          ${fieldInput("Nº de vagas de garagem", "ca_parkingSpaces", ca.parkingSpaces || "")}
        </div>

        <div class="section-title">04 — Valores da Operação</div>
        <div class="form-grid">
          <label class="field">1 - Valor de venda (2+4+5) (R$)
            <input type="text" id="ca-sale-value" name="ca_saleValue" value="${escapeHtml(ca.saleValue || "")}" style="background:#eaf2fa;border-color:#115b97;font-weight:700;" />
          </label>
          ${fieldInput("2 - Entrada (rec. próprios) (R$)", "ca_downPayment", ca.downPayment || "")}
          <label class="field">3 - Utilizará FGTS?
            <select name="ca_willUseFgts">
              <option value="">Selecionar</option>
              <option value="Sim" ${ca.willUseFgts === "Sim" ? "selected" : ""}>Sim</option>
              <option value="Não" ${ca.willUseFgts === "Não" ? "selected" : ""}>Não</option>
            </select>
          </label>
          ${fieldInput("4 - Valor do FGTS a utilizar (R$)", "ca_fgtsAmount", ca.fgtsAmount || "")}
          ${fieldInput("5 - Valor do financiamento (R$)", "ca_financingAmount", ca.financingAmount || "")}
          ${fieldInput("Prazo (anos)", "ca_termYears", ca.termYears || "")}
          <label class="field">Amortização
            <select name="ca_amortizationSystem">
              <option value="">Selecionar</option>
              ${AMORTIZATION_OPTIONS.map((a) => `<option value="${escapeHtml(a)}" ${ca.amortizationSystem === a ? "selected" : ""}>${escapeHtml(a)}</option>`).join("")}
            </select>
          </label>
        </div>
      </div>

      <div data-fpanel="3" class="hidden" style="display:grid;gap:14px;">
        <div class="section-title">05 — Declaração, Autorização e Assinaturas</div>
        <div style="background:#f8fafc;border:1px solid #cbd5e1;border-left:4px solid #0f2942;border-radius:8px;padding:12px 14px;font-size:12.5px;color:#334155;display:grid;gap:6px;">
          <p style="margin:0;">O(s) Proponente(s) declara(m) que as informações aqui prestadas são corretas e verdadeiras, ficando as partes envolvidas na aquisição (Incorporadora, Empresa de Vendas, Empresas especializadas em processamento imobiliário e Corretores) isentas de quaisquer responsabilidades sobre as mesmas.</p>
          <p style="margin:0;">O(s) Proponente(s) autoriza(m) que as empresas envolvidas busquem informações cadastrais nos Órgãos de Proteção de Crédito: Segan / Serasa ou outros.</p>
          <p style="margin:0;">Os documentos solicitados para análise são exigências das instituições financeiras, sendo tratados com confidencialidade.</p>
        </div>
        <div class="form-grid">
          ${fieldInput("Local", "ca_signatureCity", ca.signatureCity || "")}
          ${fieldInput("Data", "ca_signatureDate", ca.signatureDate || todayPtBr(), "text", "", "date")}
        </div>
        ${(f.signatureBuyer1Base64 || f.signatureBuyer2Base64) ? `
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px;text-align:center;padding:8px 0;">
            <div>${safeSigImg(f.signatureBuyer1Base64)}<div style="font-size:11px;color:#475569;border-top:1px solid #cbd5e1;padding-top:4px;">Primeiro Proponente</div></div>
            <div>${safeSigImg(f.signatureBuyer2Base64)}<div style="font-size:11px;color:#475569;border-top:1px solid #cbd5e1;padding-top:4px;">Segundo Proponente</div></div>
          </div>` : `<div style="font-size:12px;color:#64748b;">As assinaturas digitais podem ser coletadas diretamente no aplicativo DocFlow e aparecem automaticamente no PDF.</div>`}

        <div class="section-title">06 — Observações</div>
        <label class="field">Observações / parecer
          <textarea name="observations" style="min-height:110px;">${escapeHtml(f.observations || "")}</textarea>
        </label>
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

  // Conditional fraction rows
  $("[name='ca_ownsPropertyOrFraction']")?.addEventListener("change", (e) => {
    $("#fraction-fields").classList.toggle("hidden", e.target.value !== "Sim");
  });

  // Auto-calculate 1 - Valor de venda (2+4+5)
  const recalcSale = () => {
    const down = parseNumber($("[name='ca_downPayment']").value);
    const useFgts = $("[name='ca_willUseFgts']").value === "Sim";
    const fgts = useFgts ? parseNumber($("[name='ca_fgtsAmount']").value) : 0;
    const fin = parseNumber($("[name='ca_financingAmount']").value);
    const sum = down + fgts + fin;
    if (sum > 0) $("#ca-sale-value").value = formatBrlPlain(sum);
  };
  ["ca_downPayment", "ca_fgtsAmount", "ca_financingAmount", "ca_willUseFgts"].forEach((name) => {
    $(`[name='${name}']`)?.addEventListener("input", recalcSale);
    $(`[name='${name}']`)?.addEventListener("change", recalcSale);
  });

  // ViaCEP for both home and work CEPs
  ["b1", "b2"].forEach((prefix) => {
    $(`#btn-cep-${prefix}`)?.addEventListener("click", async () => {
      const addr = await lookupViaCep($(`[name='${prefix}_zipCode']`).value);
      if (!addr) return;
      $(`[name='${prefix}_zipCode']`).value = addr.zipCode;
      $(`[name='${prefix}_address']`).value = addr.street;
      $(`[name='${prefix}_neighborhood']`).value = addr.neighborhood;
      $(`[name='${prefix}_city']`).value = addr.city;
      $(`[name='${prefix}_state']`).value = addr.state;
      showToast("Endereço residencial preenchido via CEP!");
    });
    $(`#btn-wcep-${prefix}`)?.addEventListener("click", async () => {
      const addr = await lookupViaCep($(`[name='${prefix}_workZipCode']`).value);
      if (!addr) return;
      $(`[name='${prefix}_workZipCode']`).value = addr.zipCode;
      $(`[name='${prefix}_workAddress']`).value = addr.street;
      $(`[name='${prefix}_workCity']`).value = addr.city;
      $(`[name='${prefix}_workState']`).value = addr.state;
      showToast("Endereço comercial preenchido via CEP!");
    });
  });

  const cleanFirestoreMap = (obj) => {
    const out = {};
    Object.entries(obj || {}).forEach(([k, v]) => {
      if (v === undefined) return;
      if (typeof v === "number" && !Number.isFinite(v)) return;
      if (Array.isArray(v)) {
        out[k] = v.map((item) => (item && typeof item === "object" ? cleanFirestoreMap(item) : item)).filter((item) => item !== undefined);
      } else if (v && typeof v === "object") {
        out[k] = cleanFirestoreMap(v);
      } else {
        out[k] = v;
      }
    });
    return out;
  };

  const setFormError = (msg) => {
    const el = $("#reg-form-error");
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

  $("#reg-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    setFormError("");
    const fd = new FormData(e.target);
    const buyer1 = cleanFirestoreMap(readBuyerFromForm(fd, "b1", f.buyer1 || {}));
    const buyer2 = cleanFirestoreMap(readBuyerFromForm(fd, "b2", f.buyer2 || {}));
    if (!buyer1.fullName) {
      const msg = "Informe o nome completo do 1º Proponente na aba 01.";
      $$("[data-ftab]")[0]?.click();
      setFormError(msg);
      showToast(msg);
      $("[name='b1_fullName']")?.focus();
      return;
    }

    const gca = (k, max = 200) => String(fd.get(`ca_${k}`) || "").trim().slice(0, max);
    const creditAnalysis = cleanFirestoreMap({
      usedFgtsBefore: gca("usedFgtsBefore", 10),
      receivedFgtsSubsidy: gca("receivedFgtsSubsidy", 10),
      ownsPropertyOrFraction: gca("ownsPropertyOrFraction", 10),
      fraction1Percent: gca("fraction1Percent", 20),
      fraction1Address: gca("fraction1Address", 200),
      fraction2Percent: gca("fraction2Percent", 20),
      fraction2Address: gca("fraction2Address", 200),
      otherAssets: gca("otherAssets", 500),
      propertyAddress: gca("propertyAddress", 200),
      propertyComplement: gca("propertyComplement", 100),
      propertyNeighborhood: gca("propertyNeighborhood", 100),
      propertyCity: gca("propertyCity", 100),
      propertyState: gca("propertyState", 20).toUpperCase(),
      parkingSpaces: gca("parkingSpaces", 20),
      saleValue: gca("saleValue", 40),
      downPayment: gca("downPayment", 40),
      willUseFgts: gca("willUseFgts", 10),
      fgtsAmount: gca("fgtsAmount", 40),
      financingAmount: gca("financingAmount", 40),
      termYears: gca("termYears", 20),
      amortizationSystem: gca("amortizationSystem", 30),
      signatureCity: gca("signatureCity", 100),
      signatureDate: gca("signatureDate", 30),
      secondProponentRelation: gca("secondProponentRelation", 40),
    });

    const VALID_FORM_STATUSES = ["PENDENTE", "EM_ANALISE", "APROVADA", "AJUSTES"];
    const rawStatus = String(fd.get("status") || "PENDENTE");
    const safeStatus = VALID_FORM_STATUSES.includes(rawStatus) ? rawStatus : "PENDENTE";
    const sigCityDate = [creditAnalysis.signatureCity, creditAnalysis.signatureDate].filter(Boolean).join(", ");
    const payload = {
      personType: f.personType === "PJ" ? "PJ" : "PF",
      fullNameOrCompany: String(buyer1.fullName || "").trim().slice(0, 160),
      cpfOrCnpj: String(buyer1.cpf || "").trim().slice(0, 32),
      rgOrIe: String(buyer1.rg || "").trim().slice(0, 60),
      birthOrFoundingDate: String(buyer1.birthDate || "").trim().slice(0, 30),
      nationalityOrSegment: String(buyer1.nationality || "").trim().slice(0, 100),
      maritalStatusOrTaxRegime: String(buyer1.maritalStatus || "").trim().slice(0, 80),
      professionOrLegalNature: String(buyer1.profession || "").trim().slice(0, 120),
      email: String(buyer1.email || "").trim().slice(0, 160),
      phone: String(buyer1.mobilePhone || buyer1.homePhone || "").trim().slice(0, 40),
      secondaryPhone: String(buyer1.homePhone || buyer1.recadoPhone || "").trim().slice(0, 40),
      fullAddress: [buyer1.address, buyer1.complement, buyer1.neighborhood].filter(Boolean).join(", ").slice(0, 300),
      zipCode: String(buyer1.zipCode || "").trim().slice(0, 20),
      cityState: [buyer1.city, buyer1.state].filter(Boolean).join("/").slice(0, 120),
      monthlyIncomeOrRevenue: String(buyer1.formalGrossIncome || buyer1.otherIncomeValue || "").trim().slice(0, 60),
      observations: String(fd.get("observations") || "").trim().slice(0, 2000),
      enterprise: String(creditAnalysis.propertyAddress || f.enterprise || "").trim().slice(0, 160),
      tower: String(f.tower || "").trim().slice(0, 60),
      unit: String(f.unit || "").trim().slice(0, 60),
      brokerName: String(fd.get("brokerName") || "").trim().slice(0, 120),
      brokerPhone: String(fd.get("brokerPhone") || "").trim().slice(0, 40),
      signatureDateText: sigCityDate.slice(0, 80),
      buyer1,
      buyer2,
      creditAnalysis,
      status: safeStatus,
      syncStatus: "SYNCED",
      updatedAt: serverTimestamp(),
    };

    const submitBtn = document.querySelector("button[form='reg-form'][type='submit']");
    const prevLabel = submitBtn?.textContent || "Salvar ficha";
    if (submitBtn) {
      submitBtn.disabled = true;
      submitBtn.textContent = "Salvando...";
    }

    try {
      const colRef = teamCol("registrationForms");
      if (isEdit) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Ficha atualizada com sucesso!");
      } else {
        await addDoc(colRef, { ...payload, ...creatorAttribution(), userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Ficha criada com sucesso!");
      }
      closeModal();
    } catch (err) {
      const msg = `Erro ao salvar ficha: ${err?.message || "verifique os campos e sua permissão"}`;
      setFormError(msg);
      showToast(msg);
    } finally {
      if (submitBtn) {
        submitBtn.disabled = false;
        submitBtn.textContent = prevLabel;
      }
    }
  });
}

// --- Client Modal ---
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
        ${fieldInput("CPF / CNPJ", "documentNumber", c.documentNumber || "", "text", "", "cpf")}
        ${fieldInput("RG / IE", "rgOrStateReg", c.rgOrStateReg || "")}
        ${fieldInput("Telefone", "phone", c.phone || "", "text", "", "phone")}
        ${fieldInput("E-mail", "email", c.email || "", "email")}
        ${cepField("CEP (auto ViaCEP)", "zipCode", c.zipCode || "", "btn-cep-client")}
        ${fieldInput("Rua", "street", c.street || "")}
        ${fieldInput("Nº", "number", c.number || "")}
        ${fieldInput("Complemento", "complement", c.complement || "")}
        ${fieldInput("Bairro", "neighborhood", c.neighborhood || "")}
        ${fieldInput("Cidade", "city", c.city || "")}
        ${fieldInput("UF", "state", c.state || "")}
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

  $("#btn-cep-client").addEventListener("click", async () => {
    const addr = await lookupViaCep($("[name='zipCode']").value);
    if (!addr) return;
    $("[name='zipCode']").value = addr.zipCode;
    $("[name='street']").value = addr.street;
    $("[name='neighborhood']").value = addr.neighborhood;
    $("[name='city']").value = addr.city;
    $("[name='state']").value = addr.state;
    showToast("Endereço preenchido via CEP!");
  });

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
      const colRef = teamCol("clients");
      if (existing) {
        await updateDoc(doc(colRef, existing.id), payload);
        showToast("Cliente atualizado!");
      } else {
        await addDoc(colRef, { ...payload, ...creatorAttribution(), userId: state.user.uid, createdAt: serverTimestamp() });
        showToast("Cliente cadastrado!");
      }
      closeModal();
    } catch (err) {
      showToast(`Erro ao salvar cliente: ${err.message}`);
    }
  });
}

// --- Conversions & WhatsApp ---
function proposalToFormSeed(p) {
  const p1 = p.proponent1 || {};
  const p2 = p.proponent2 || {};
  const cityState = String(p1.cityState || "").split("/");
  return {
    personType: "PF",
    status: "PENDENTE",
    purchaseGoal: "Moradia",
    attachedDocs: [],
    enterprise: p.enterprise || "",
    tower: p.towerBlock || "",
    unit: p.unit || "",
    brokerName: p.broker1 || "",
    managerName: p.manager1 || "",
    observations: p.notes || "",
    buyer1: {
      fullName: p1.fullName || p.clientName || "",
      cpf: p1.cpf || p.clientDocument || "",
      rg: p1.rgIssuer || "",
      mobilePhone: p1.phone || "",
      email: p1.email || "",
      birthDate: p1.birthDate || "",
      maritalStatus: p1.maritalStatus || "",
      profession: p1.profession || "",
      address: p1.address || "",
      complement: p1.numberComplement || "",
      neighborhood: p1.neighborhood || "",
      city: (cityState[0] || "").trim(),
      state: (cityState[1] || "").trim(),
      zipCode: p1.zipCode || "",
      nationality: "Brasileira",
      dependents: "0",
    },
    buyer2: p2.fullName ? {
      fullName: p2.fullName || "",
      cpf: p2.cpf || "",
      rg: p2.rgIssuer || "",
      mobilePhone: p2.phone || "",
      email: p2.email || "",
      birthDate: p2.birthDate || "",
      maritalStatus: p2.maritalStatus || "",
      profession: p2.profession || "",
    } : {},
    creditAnalysis: {
      propertyAddress: p.enterprise || "",
      propertyComplement: [p.towerBlock, p.unit ? `Unid. ${p.unit}` : ""].filter(Boolean).join(" • "),
      saleValue: Number(p.totalValue || 0) > 0 ? formatBrlPlain(p.totalValue) : "",
      signatureDate: p.proposalDate || todayPtBr(),
    },
  };
}

function formToProposalSeed(f) {
  const b1 = f.buyer1 || {};
  const b2 = f.buyer2 || {};
  const ca = f.creditAnalysis || {};
  return {
    proposalNumber: `PROP-2026-${String(state.proposals.length + 1).padStart(3, "0")}`,
    proposalDate: todayPtBr(),
    status: "RASCUNHO",
    validityDays: 15,
    discount: 0,
    enterprise: ca.propertyAddress || f.enterprise || "",
    towerBlock: f.tower || "",
    unit: f.unit || "",
    title: [ca.propertyAddress || f.enterprise, f.unit ? `Unid. ${f.unit}` : ""].filter(Boolean).join(" — ") || `Proposta — ${f.fullNameOrCompany}`,
    broker1: f.brokerName || "",
    manager1: f.managerName || "",
    notes: f.observations || "",
    proponent1: {
      fullName: b1.fullName || f.fullNameOrCompany || "",
      cpf: b1.cpf || f.cpfOrCnpj || "",
      rgIssuer: [b1.rg, b1.rgIssuer].filter(Boolean).join(" "),
      phone: b1.mobilePhone || f.phone || "",
      email: b1.email || f.email || "",
      birthDate: b1.birthDate || "",
      maritalStatus: b1.maritalStatus || "",
      profession: b1.profession || "",
      address: b1.address || "",
      numberComplement: [b1.number, b1.complement].filter(Boolean).join(" "),
      neighborhood: b1.neighborhood || "",
      cityState: [b1.city, b1.state].filter(Boolean).join("/"),
      zipCode: b1.zipCode || "",
    },
    proponent2: b2.fullName ? {
      fullName: b2.fullName || "",
      cpf: b2.cpf || "",
      rgIssuer: [b2.rg, b2.rgIssuer].filter(Boolean).join(" "),
      phone: b2.mobilePhone || "",
      email: b2.email || "",
      birthDate: b2.birthDate || "",
      maritalStatus: b2.maritalStatus || "",
      profession: b2.profession || "",
    } : {},
    items: [{ description: "Ato / Sinal", quantity: 1, unitPrice: 0, dueDate: todayPtBr() }],
  };
}

function shareWhatsAppProposal(p) {
  const lines = [
    `*PROPOSTA COMERCIAL — R&J IMÓVEIS*`,
    `Nº: ${p.proposalNumber} (${p.status})`,
    p.enterprise ? `Empreendimento: ${p.enterprise}${p.unit ? ` • Unid. ${p.unit}` : ""}` : "",
    `Proponente: ${p.proponent1?.fullName || p.clientName}`,
    `Valor Total: *${formatBrl(p.totalValue)}*`,
    p.paymentTerms ? `Condições: ${p.paymentTerms}` : "",
    p.broker1 ? `Corretor(a): ${p.broker1}` : "",
  ].filter(Boolean).join("\n");
  window.open(`https://wa.me/?text=${encodeURIComponent(lines)}`, "_blank", "noopener,noreferrer");
}

function shareWhatsAppForm(f) {
  const ca = f.creditAnalysis || {};
  const property = [ca.propertyAddress || f.enterprise, ca.propertyComplement || (f.unit ? `Unid. ${f.unit}` : "")].filter(Boolean).join(" • ");
  const lines = [
    `*FICHA CADASTRAL — R&J IMÓVEIS*`,
    `Financiamento Imobiliário • Status: ${f.status}`,
    property ? `Imóvel: ${property}` : "",
    `1º Proponente: ${f.fullNameOrCompany}`,
    f.cpfOrCnpj ? `CPF: ${f.cpfOrCnpj}` : "",
    f.buyer2?.fullName ? `2º Proponente${ca.secondProponentRelation ? ` (${ca.secondProponentRelation})` : ""}: ${f.buyer2.fullName}` : "",
    ca.saleValue ? `Valor de venda: *R$ ${ca.saleValue}*` : "",
    ca.downPayment ? `Entrada (rec. próprios): R$ ${ca.downPayment}` : "",
    ca.willUseFgts === "Sim" && ca.fgtsAmount ? `FGTS: R$ ${ca.fgtsAmount}` : "",
    ca.financingAmount ? `Financiamento: R$ ${ca.financingAmount}` : "",
    ca.termYears || ca.amortizationSystem ? [ca.termYears ? `Prazo: ${ca.termYears} anos` : "", ca.amortizationSystem || ""].filter(Boolean).join(" • ") : "",
    f.brokerName ? `Corretor(a): ${f.brokerName}` : "",
  ].filter(Boolean).join("\n");
  window.open(`https://wa.me/?text=${encodeURIComponent(lines)}`, "_blank", "noopener,noreferrer");
}

// --- Print / PDF ---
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
  const rows = (p.items || []).map((it) => `<tr>
    <td>${escapeHtml(it.quantity)}</td>
    <td>${escapeHtml(it.description)}</td>
    <td>${escapeHtml(formatBrl(it.unitPrice))}</td>
    <td>${escapeHtml(it.dueDate || "")}</td>
    <td><strong>${escapeHtml(formatBrl(Number(it.quantity || 0) * Number(it.unitPrice || 0)))}</strong></td>
  </tr>`).join("");

  $("#print-area").innerHTML = `
    <div class="pdf-page">
      <div class="pdf-header-rej">
        <div style="display:flex;align-items:center;gap:12px;">
          <img src="./assets/logo_rej_imoveis.png" alt="R&J Imóveis" style="height:46px;width:46px;object-fit:contain;" />
          <div>
            <div style="font-size:14px;font-weight:800;color:#0f2942;">PROPOSTA COMERCIAL — FICHA CADASTRAL E FLUXO DE VENDA</div>
            <div style="font-size:8.5px;color:#475569;">${escapeHtml(p.proposalNumber)} • Status: ${escapeHtml(p.status)}</div>
          </div>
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
        <div>${safeSigImg(p.signatureProponent1Base64)}<span>Assinatura do Proponente 01</span></div>
        <div>${safeSigImg(p.signatureProponent2Base64)}<span>Assinatura do Proponente 02</span></div>
        <div>${safeSigImg(p.signatureBrokerBase64)}<span>Corretor(a) Responsável</span></div>
      </div>
    </div>`;
  window.print();
}

function rejBox(label, val, highlight = false) {
  return `<div class="rej-box${highlight ? " highlight" : ""}"><span>${escapeHtml(label)}</span><strong>${escapeHtml(val || "")}</strong></div>`;
}

function rejCheck(label, checked) {
  return `<span class="rej-chk-item"><span class="rej-chk-sq${checked ? " on" : ""}">${checked ? "✓" : ""}</span>${escapeHtml(label)}</span>`;
}

function rejCheckBox(label, options, selected) {
  const norm = String(selected || "").trim().toLowerCase();
  const isMatch = (opt) => {
    const o = opt.toLowerCase();
    if (!norm) return false;
    if (norm === o) return true;
    if (o === "m" && norm === "masculino") return true;
    if (o === "f" && norm === "feminino") return true;
    if (o === "própria" && norm.includes("quitada")) return true;
    if (o === "com os pais" && norm.includes("parentes")) return true;
    return norm.includes(o);
  };
  return `<div class="rej-box"><span>${escapeHtml(label)}</span><div class="rej-chk-row">${options.map((opt) => rejCheck(opt, isMatch(opt))).join("")}</div></div>`;
}

function rejSecBar(num, title, inlineHtml = "") {
  return `<div class="rej-sec-bar"><span class="rej-sec-num">${escapeHtml(num)}</span><span class="rej-sec-label">${escapeHtml(title)}</span>${inlineHtml}</div>`;
}

function rejProponentBlock(b = {}) {
  return `
    <div class="rej-grid" style="grid-template-columns:3fr 1fr;">
      ${rejBox("Nome Completo", b.fullName)}${rejBox("CPF", b.cpf)}
    </div>
    <div class="rej-grid" style="grid-template-columns:0.85fr 1fr 1.1fr 0.85fr 1fr;">
      ${rejCheckBox("Sexo", ["M", "F"], b.gender)}${rejBox("Nacionalidade", b.nationality)}${rejBox("Natural de", b.birthplace)}${rejBox("Nascimento", b.birthDate)}${rejBox("RG", b.rg)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1fr;">
      ${rejBox("Nome da Mãe", b.motherName)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1fr 2fr 0.55fr 1.45fr;">
      ${rejBox("Estado Civil", b.maritalStatus)}${rejCheckBox("Regime de Bens", ["Com. Parcial", "Com. Total", "Separação Total", "Outros"], b.propertyRegime)}${rejBox("Nº Filhos", b.dependents)}${rejBox("E-mail (Principal)", b.email)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1fr 1fr 1fr;">
      ${rejBox("Telefone Residencial", b.homePhone)}${rejBox("Celular", b.mobilePhone)}${rejBox("Telefone para Recado", b.recadoPhone)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1.1fr 1fr 1fr;">
      ${rejBox("Grau de Escolaridade", b.education)}${rejBox("Facebook", b.facebook)}${rejBox("Instagram", b.instagram)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1.5fr 1fr;">
      ${rejCheckBox("Residência", ["Própria", "Financiada", "Alugada", "Com os pais"], b.residenceType)}${rejBox("E-mail (Secundário)", b.secondaryEmail)}
    </div>
    <div class="rej-grid" style="grid-template-columns:2fr 1fr;">
      ${rejBox("Endereço Residencial", b.address)}${rejBox("Complemento", b.complement)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1.1fr 1.1fr 0.4fr 0.8fr 0.9fr;">
      ${rejBox("Bairro", b.neighborhood)}${rejBox("Município", b.city)}${rejBox("UF", b.state)}${rejBox("CEP", b.zipCode)}${rejBox("Tempo de Residência", b.residingSince)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1.1fr 1.5fr 0.95fr;">
      ${rejBox("Profissão", b.profession)}${rejBox("Empresa onde Trabalha", b.companyName)}${rejCheckBox("É Proprietário da Mesma?", ["SIM", "NÃO"], b.isCompanyOwner)}
    </div>
    <div class="rej-grid" style="grid-template-columns:2fr 1.1fr 0.4fr 0.8fr;">
      ${rejBox("Endereço Comercial", b.workAddress)}${rejBox("Município", b.workCity)}${rejBox("UF", b.workState)}${rejBox("CEP", b.workZipCode)}
    </div>
    <div class="rej-grid" style="grid-template-columns:1.1fr 0.85fr 0.95fr 0.85fr 0.85fr;">
      ${rejBox("Cargo Atual", b.jobTitle)}${rejBox("Tempo de Serviço", b.serviceTime)}${rejBox("Telefone Comercial", b.workPhone)}${rejBox("Salário (R$)", b.formalGrossIncome)}${rejBox("Data Admissão", b.admissionDate)}
    </div>
    <div class="rej-grid" style="grid-template-columns:0.8fr 1.1fr 1.4fr;">
      ${rejBox("Outras Rendas (R$)", b.otherIncomeValue)}${rejBox("Origem das Outras Rendas", b.otherIncomeSource)}${rejBox("Dados para Confirmação Outras Rendas", b.otherIncomeConfirmation)}
    </div>`;
}

function rejHeader(title, pageLabel) {
  return `
    <div class="rej-ficha-header">
      <div class="rej-ficha-title-wrap">
        <img src="./assets/logo_rej_imoveis.png" alt="R&J Imóveis" style="height:36px;width:36px;object-fit:contain;" />
        <div class="rej-ficha-vbar"></div>
        <div>
          <div class="rej-ficha-title">${escapeHtml(title)}</div>
          <div class="rej-ficha-sub">FORMULÁRIO INTERATIVO • PREENCHIMENTO DIGITAL OU MANUAL</div>
        </div>
      </div>
      <div class="rej-ficha-pagenum">${escapeHtml(pageLabel)}</div>
    </div>`;
}

function printForm(f) {
  const b1 = f.buyer1 && f.buyer1.fullName ? f.buyer1 : { fullName: f.fullNameOrCompany, cpf: f.cpfOrCnpj, ...(f.buyer1 || {}) };
  const b2 = f.buyer2 || {};
  const ca = f.creditAnalysis || {};
  const rel = String(ca.secondProponentRelation || "").trim().toLowerCase();
  const relInline = `<div class="rej-sec-inline">${SECOND_PROPONENT_RELATIONS.map((r) => rejCheck(r, rel === r.toLowerCase())).join("")}</div>`;
  const yn = (val) => {
    const n = String(val || "").trim().toLowerCase();
    return `<div style="display:flex;gap:14px;">${rejCheck("Sim", n === "sim")}${rejCheck("Não", n === "não" || n === "nao")}</div>`;
  };

  $("#print-area").innerHTML = `
    <div class="pdf-page rej-ficha-page">
      ${rejHeader("FICHA CADASTRAL — AQUISIÇÃO DE IMÓVEL POR FINANCIAMENTO IMOBILIÁRIO", "PÁGINA 1 DE 2")}
      ${rejSecBar("01", "DADOS DO PRIMEIRO PROPONENTE")}
      ${rejProponentBlock(b1)}
      <div style="height:5px;"></div>
      ${rejSecBar("02", "DADOS DO SEGUNDO PROPONENTE", relInline)}
      ${rejProponentBlock(b2)}
    </div>
    <div class="pdf-page rej-ficha-page">
      ${rejHeader("FICHA CADASTRAL — ANÁLISE DE CRÉDITO E VALORES DA OPERAÇÃO", "PÁGINA 2 DE 2")}
      ${rejSecBar("03", "DADOS PARA ANÁLISE DE CRÉDITO")}
      <div class="rej-yn-row"><span>Já utilizou recursos do FGTS para aquisição de imóvel?</span>${yn(ca.usedFgtsBefore)}</div>
      <div class="rej-yn-row"><span>Já foi beneficiado com subsídio do FGTS para aquisição de imóvel?</span>${yn(ca.receivedFgtsSubsidy)}</div>
      <div class="rej-yn-row"><span>É proprietário de imóvel ou fração?</span>${yn(ca.ownsPropertyOrFraction)}</div>
      <div style="font-size:6.5px;font-weight:700;color:#475569;text-transform:uppercase;margin:5px 0 2px;">SE SIM, QUAL O ENDEREÇO E FRAÇÃO?</div>
      <div class="rej-grid" style="grid-template-columns:0.35fr 1.65fr;">
        ${rejBox("Fração (%)", ca.fraction1Percent)}${rejBox("Endereço", ca.fraction1Address)}
      </div>
      <div class="rej-grid" style="grid-template-columns:0.35fr 1.65fr;">
        ${rejBox("Fração (%)", ca.fraction2Percent)}${rejBox("Endereço", ca.fraction2Address)}
      </div>
      <div class="rej-grid" style="grid-template-columns:1fr;">
        <div class="rej-box" style="min-height:42px;"><span>Outros Bens (Aplicações Financeiras / Investimentos / Ações / Empresas em que Participa)</span><strong>${escapeHtml(ca.otherAssets || "")}</strong></div>
      </div>
      <div class="rej-grid" style="grid-template-columns:2fr 1fr;">
        ${rejBox("Endereço do Imóvel", ca.propertyAddress || f.enterprise)}${rejBox("Complemento", ca.propertyComplement)}
      </div>
      <div class="rej-grid" style="grid-template-columns:1.1fr 1.2fr 0.4fr 0.9fr;">
        ${rejBox("Bairro", ca.propertyNeighborhood)}${rejBox("Município", ca.propertyCity)}${rejBox("UF", ca.propertyState)}${rejBox("Nº de Vagas de Garagem", ca.parkingSpaces)}
      </div>

      ${rejSecBar("04", "VALORES DA OPERAÇÃO")}
      <div class="rej-grid" style="grid-template-columns:1.1fr 1fr 0.85fr 1fr;">
        ${rejBox("1 - Valor de Venda (2+4+5) (R$)", ca.saleValue, true)}${rejBox("2 - Entrada (Rec. Próprios) (R$)", ca.downPayment)}${rejCheckBox("3 - Utilizará FGTS?", ["Sim", "Não"], ca.willUseFgts)}${rejBox("4 - Valor do FGTS a Utilizar (R$)", ca.fgtsAmount)}
      </div>
      <div class="rej-grid" style="grid-template-columns:1.2fr 0.8fr 1.2fr;">
        ${rejBox("5 - Valor do Financiamento (R$)", ca.financingAmount)}${rejBox("Prazo (Anos)", ca.termYears)}${rejCheckBox("Amortização", ["Tabela Price", "SAC"], ca.amortizationSystem)}
      </div>

      ${rejSecBar("05", "DECLARAÇÃO, AUTORIZAÇÃO E ASSINATURAS")}
      <div class="rej-decl-box">
        <p>O(s) Proponente(s) declara(m) que as informações aqui prestadas são corretas e verdadeiras, ficando as partes envolvidas na aquisição (Incorporadora, Empresa de Vendas, Empresas especializadas em processamento imobiliário e Corretores) isentas de quaisquer responsabilidades sobre as mesmas.</p>
        <p>O(s) Proponente(s) autoriza(m) que as empresas envolvidas busquem informações cadastrais nos Órgãos de Proteção de Crédito: Segan / Serasa ou outros.</p>
        <p>Os documentos solicitados para análise são exigências das instituições financeiras, sendo tratados com confidencialidade.</p>
      </div>
      <div class="rej-grid" style="grid-template-columns:2fr 1fr;">
        ${rejBox("Local", ca.signatureCity)}${rejBox("Data", ca.signatureDate)}
      </div>
      <div class="rej-sigs-2">
        <div>${safeSigImg(f.signatureBuyer1Base64)}PRIMEIRO PROPONENTE</div>
        <div>${safeSigImg(f.signatureBuyer2Base64)}SEGUNDO PROPONENTE</div>
      </div>

      ${rejSecBar("06", "OBSERVAÇÕES")}
      <div class="rej-obs-box">${escapeHtml(f.observations || "")}</div>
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
  if (state.view === "secretary" && secretaryModule?.exportCsv()) {
    showToast("CSV da Secretaria de Vendas exportado!");
    return;
  }
  if (state.view === "forms") {
    const header = ["1o Proponente", "CPF", "2o Proponente", "Imovel", "Valor de Venda", "Entrada", "FGTS", "Financiamento", "Amortizacao", "Corretor", "Status"];
    const rows = state.forms.map((f) => {
      const ca = f.creditAnalysis || {};
      return [f.fullNameOrCompany, f.cpfOrCnpj, f.buyer2?.fullName || "", ca.propertyAddress || f.enterprise || "", ca.saleValue || "", ca.downPayment || "", ca.fgtsAmount || "", ca.financingAmount || "", ca.amortizationSystem || "", f.brokerName || f.createdByName, f.status];
    });
    downloadFile("fichas_cadastrais_rej.csv", [header, ...rows].map((r) => r.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
  } else {
    const header = ["Numero", "Data", "Empreendimento", "Unidade", "Cliente", "CPF", "Total", "Corretor", "Status"];
    const rows = state.proposals.map((p) => [p.proposalNumber, p.proposalDate, p.enterprise, p.unit, p.clientName, p.clientDocument, p.totalValue, p.broker1 || p.createdByName, p.status]);
    downloadFile("propostas_comerciais.csv", [header, ...rows].map((r) => r.map(csvCell).join(";")).join("\n"), "text/csv;charset=utf-8");
  }
  showToast("CSV exportado com sucesso!");
}

function exportJson() {
  const data = {
    exportedAt: new Date().toISOString(),
    proposals: state.proposals,
    registrationForms: state.forms,
    clients: state.clients,
    commissions: state.commissions,
    contracts: state.contracts,
    webopayRecords: state.webopayRecords,
    signatureRequests: state.signatureRequests,
  };
  downloadFile("docflow_backup.json", JSON.stringify(data, null, 2), "application/json;charset=utf-8");
  showToast("Backup JSON exportado!");
}

function bindEvents() {
  $("#btn-save-config").addEventListener("click", async () => {
    const rawDbId = $("#cfg-database-id").value.trim();
    const fixedDbId = sanitizeDatabaseId(rawDbId);
    const cfg = {
      apiKey: $("#cfg-api-key").value.trim(),
      appId: $("#cfg-app-id").value.trim(),
      authDomain: $("#cfg-auth-domain").value.trim() || DEFAULT_META.authDomain,
      projectId: $("#cfg-project-id").value.trim() || DEFAULT_META.projectId,
      databaseId: fixedDbId,
    };
    $("#cfg-database-id").value = fixedDbId;
    localStorage.setItem(CONFIG_STORAGE_KEY, JSON.stringify(cfg));
    const ok = await initFirebaseFromConfig(cfg);
    if (ok) {
      showToast(rawDbId && rawDbId !== fixedDbId
        ? "Database ID corrigido automaticamente para o banco do DocFlow!"
        : "Configuração Firebase salva!");
    }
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

  $("#btn-request-access").addEventListener("click", async () => {
    if (!state.user) return;
    try {
      await setDoc(teamDoc("accessRequests", state.user.uid), {
        uid: state.user.uid,
        email: String(state.user.email || "").toLowerCase(),
        displayName: String(state.user.displayName || "").slice(0, 120),
        status: "PENDING",
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      showToast("Solicitação enviada para a secretaria!");
    } catch (err) {
      showToast(`Erro ao enviar solicitação: ${err.message}`);
    }
  });

  $("#btn-logout").addEventListener("click", () => state.auth && signOut(state.auth));
  $("#btn-gate-logout").addEventListener("click", () => state.auth && signOut(state.auth));
  $("#btn-force-sync")?.addEventListener("click", () => forceServerSync(true));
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
  $("#submission-search")?.addEventListener("input", (e) => { state.submissionSearch = e.target.value; renderSubmissionsTable(); });
  $("#submission-status-filter")?.addEventListener("change", (e) => { state.submissionStatus = e.target.value; renderSubmissionsTable(); });
  $("#secretary-search")?.addEventListener("input", (e) => { state.secretarySearch = e.target.value; secretaryModule?.render(); });
  $$(".subtab-btn").forEach((btn) => {
    btn.addEventListener("click", () => {
      state.secretaryTab = btn.dataset.sectab || "cadastro";
      secretaryModule?.render();
    });
  });
  $("#btn-secretary-new")?.addEventListener("click", () => {
    if (state.secretaryTab === "cadastro") openFormModal();
    else if (state.secretaryTab === "proposta") openProposalModal();
    else if (state.secretaryTab === "comissao") secretaryModule?.openCommissionModal();
    else if (state.secretaryTab === "contratos") secretaryModule?.openContractModal();
    else if (state.secretaryTab === "webopay") secretaryModule?.openWeboPayModal();
    else if (state.secretaryTab === "assinaturas") secretaryModule?.openSignatureModal();
  });

  $("#btn-sidebar-user-link")?.addEventListener("click", () => {
    if (!state.isAdmin) return;
    switchView("team");
    setTimeout(() => $("#ulink-label")?.focus(), 80);
  });

  $("#user-link-form")?.addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!state.isAdmin) return showToast("Apenas o Admin pode gerar links de usuário.");
    const label = ($("#ulink-label")?.value || "").trim().slice(0, 120);
    const expectedEmail = ($("#ulink-email")?.value || "").trim().toLowerCase().slice(0, 160);
    const maxUses = Math.min(100, Math.max(1, parseInt($("#ulink-max-uses")?.value, 10) || 1));
    const days = Math.min(365, Math.max(1, parseInt($("#ulink-days")?.value, 10) || 7));
    if (!label) return showToast("Informe uma identificação para o link.");
    if (expectedEmail && !/^[a-z0-9._%+-]+@[a-z0-9.-]+\.[a-z]{2,}$/.test(expectedEmail)) {
      return showToast("E-mail de restrição inválido.");
    }
    try {
      const token = generateInviteToken();
      const expiresAt = Timestamp.fromDate(new Date(Date.now() + days * 24 * 60 * 60 * 1000));
      await setDoc(teamDoc("userInviteLinks", token), {
        label,
        expectedEmail,
        role: "BROKER",
        active: true,
        maxUses,
        usedCount: 0,
        expiresAt,
        createdByEmail: String(state.user?.email || "").toLowerCase().slice(0, 160),
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      const url = buildUserInviteUrl(token);
      if ($("#generated-user-link-url")) $("#generated-user-link-url").value = url;
      if ($("#link-wa-user-invite")) $("#link-wa-user-invite").href = buildUserLinkWhatsAppUrl(url, label);
      $("#generated-user-link-box")?.classList.remove("hidden");
      if ($("#ulink-label")) $("#ulink-label").value = "";
      if ($("#ulink-email")) $("#ulink-email").value = "";
      showToast("Link de usuário gerado com sucesso!");
    } catch (err) {
      showToast(`Erro ao gerar link: ${err.message || "tente novamente"}`);
    }
  });

  $("#btn-copy-user-link")?.addEventListener("click", () => {
    const url = ($("#generated-user-link-url")?.value || "").trim();
    if (url) copyText(url, "Link de usuário copiado!");
  });

  $("#invite-form").addEventListener("submit", async (e) => {
    e.preventDefault();
    const name = $("#invite-name").value.trim().slice(0, 120);
    const email = $("#invite-email").value.trim().toLowerCase().slice(0, 160);
    const role = $("#invite-role").value === "ADMIN" ? "ADMIN" : "BROKER";
    if (!name || !email.includes("@")) return showToast("Informe nome e e-mail válido.");
    try {
      const existing = state.invites.find((i) => i.email === email || i.id === email);
      if (existing) {
        await updateDoc(teamDoc("invites", email), { displayName: name, role, active: true, updatedAt: serverTimestamp() });
      } else {
        await setDoc(teamDoc("invites", email), { email, displayName: name, role, active: true, createdAt: serverTimestamp(), updatedAt: serverTimestamp() });
      }
      $("#invite-name").value = "";
      $("#invite-email").value = "";
      showToast("Corretor(a) liberado(a) na equipe!");
    } catch (err) {
      showToast(`Erro ao salvar convite: ${err.message}`);
    }
  });

  document.body.addEventListener("change", async (e) => {
    if (!e.target.classList.contains("inline-status")) return;
    const { kind, id } = e.target.dataset;
    const colMap = {
      proposal: "proposals",
      submission: "submissions",
      form: "registrationForms",
      commission: "commissions",
      contract: "contracts",
      webopay: "webopayRecords",
      signature: "signatureRequests",
    };
    const colName = colMap[kind] || "registrationForms";
    try {
      await updateDoc(teamDoc(colName, id), { status: e.target.value, updatedAt: serverTimestamp() });
      showToast("Status atualizado!");
    } catch (err) {
      showToast(`Erro ao atualizar status: ${err.message}`);
    }
  });

  document.body.addEventListener("click", async (e) => {
    const btn = e.target.closest("[data-action]");
    if (!btn) return;
    const { action, id } = btn.dataset;

    try {
      if (secretaryModule && (await secretaryModule.handleAction(action, id))) return;
      if (action === "edit-proposal") openProposalModal(state.proposals.find((p) => p.id === id));
      if (action === "proposal-to-form") {
        const prop = state.proposals.find((p) => p.id === id);
        if (prop) openFormModal(null, proposalToFormSeed(prop));
      }
      if (action === "wa-proposal") {
        const prop = state.proposals.find((p) => p.id === id);
        if (prop) shareWhatsAppProposal(prop);
      }
      if (action === "print-proposal") {
        const prop = state.proposals.find((p) => p.id === id);
        if (prop) printProposal(prop);
      }
      if (action === "delete-proposal" && confirm("Excluir esta proposta comercial?")) {
        await deleteDoc(teamDoc("proposals", id));
        showToast("Proposta excluída.");
      }

      if (action === "edit-form") openFormModal(state.forms.find((f) => f.id === id));
      if (action === "form-to-proposal") {
        const form = state.forms.find((f) => f.id === id);
        if (form) openProposalModal(null, formToProposalSeed(form));
      }
      if (action === "wa-form") {
        const form = state.forms.find((f) => f.id === id);
        if (form) shareWhatsAppForm(form);
      }
      if (action === "print-form") {
        const form = state.forms.find((f) => f.id === id);
        if (form) printForm(form);
      }
      if (action === "delete-form" && confirm("Excluir esta ficha cadastral?")) {
        await deleteDoc(teamDoc("registrationForms", id));
        showToast("Ficha excluída.");
      }

      if (action === "open-submission") {
        const sub = state.submissions.find((s) => s.id === id);
        if (sub) await openSubmissionModal(sub);
      }
      if (action === "delete-submission" && confirm("Excluir este envio e todos os arquivos anexos?")) {
        const attCol = collection(state.db, ...TEAM_BASE, "submissions", id, "attachments");
        const attSnap = await getDocs(attCol);
        for (const d of attSnap.docs) await deleteDoc(d.ref);
        await deleteDoc(teamDoc("submissions", id));
        showToast("Envio excluído.");
      }

      if (action === "edit-client") openClientModal(state.clients.find((c) => c.id === id));
      if (action === "delete-client" && confirm("Excluir este cliente?")) {
        await deleteDoc(teamDoc("clients", id));
        showToast("Cliente excluído.");
      }

      if (action === "approve-req") {
        const req = state.accessRequests.find((r) => (r.uid || r.id) === id);
        if (!req) return;
        const emailLower = String(req.email || "").toLowerCase();
        await setDoc(teamDoc("invites", emailLower), {
          email: emailLower,
          displayName: String(req.displayName || emailLower).slice(0, 120),
          role: "BROKER",
          active: true,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
        await updateDoc(teamDoc("accessRequests", req.uid || req.id), { status: "APPROVED", updatedAt: serverTimestamp() });
        showToast("Acesso aprovado!");
      }
      if (action === "reject-req") {
        await updateDoc(teamDoc("accessRequests", id), { status: "REJECTED", updatedAt: serverTimestamp() });
        showToast("Solicitação recusada.");
      }
      if (action === "toggle-invite") {
        const inv = state.invites.find((i) => (i.email || i.id) === id);
        if (!inv) return;
        await updateDoc(teamDoc("invites", inv.email || inv.id), { active: !inv.active, updatedAt: serverTimestamp() });
        showToast(inv.active ? "Acesso desativado." : "Acesso reativado.");
      }
      if (action === "delete-invite" && confirm("Remover este corretor da equipe?")) {
        await deleteDoc(teamDoc("invites", id));
        showToast("Convite removido.");
      }
      if (action === "copy-portal-link") {
        await copyText(buildUserInviteUrl(""), "Link da Área do Usuário copiado!");
      }
      if (action === "copy-user-link") {
        await copyText(buildUserInviteUrl(id), "Link de usuário copiado!");
      }
      if (action === "wa-user-link") {
        const lnk = state.userInviteLinks.find((item) => item.id === id);
        const url = buildUserInviteUrl(id);
        window.open(buildUserLinkWhatsAppUrl(url, lnk?.label || ""), "_blank", "noopener,noreferrer");
      }
      if (action === "toggle-user-link") {
        const lnk = state.userInviteLinks.find((item) => item.id === id);
        if (!lnk) return;
        await updateDoc(teamDoc("userInviteLinks", id), { active: !lnk.active, updatedAt: serverTimestamp() });
        showToast(lnk.active ? "Link desativado." : "Link reativado.");
      }
      if (action === "delete-user-link" && confirm("Excluir este link de usuário?")) {
        await deleteDoc(teamDoc("userInviteLinks", id));
        showToast("Link excluído.");
      }
    } catch (err) {
      showToast(`Erro na operação: ${err.message || "verifique suas permissões"}`);
    }
  });
}

(function boot() {
  secretaryModule = createSecretaryModule({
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
  });
  bindEvents();
  const cfg = loadConfig();
  fillConfigInputs(cfg);
  if (cfg.apiKey && cfg.appId) initFirebaseFromConfig(cfg);
})();
