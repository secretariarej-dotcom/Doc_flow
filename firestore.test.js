const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const TEAM_PATH = "teams/rej-imoveis";

const ADMIN_UID = "admin_secretaria_uid";
const ADMIN_EMAIL = "secretaria.rej@gmail.com";

const BROKER1_UID = "broker_ana_uid";
const BROKER1_EMAIL = "ana.corretora@gmail.com";

const BROKER2_UID = "broker_lucas_uid";
const BROKER2_EMAIL = "lucas.corretor@gmail.com";

const OUTSIDER_UID = "outsider_uid";
const OUTSIDER_EMAIL = "estranho@gmail.com";

const INACTIVE_UID = "inactive_broker_uid";
const INACTIVE_EMAIL = "inativo@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function verifiedCtx(uid, email) {
  return testEnv.authenticatedContext(uid, { email, email_verified: true }).firestore();
}

function unverifiedCtx(uid, email) {
  return testEnv.authenticatedContext(uid, { email, email_verified: false }).firestore();
}

async function seedInvite(email, displayName, active = true, role = "BROKER") {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const ts = new Date(Date.now() - 5000);
    await ctx.firestore().doc(`${TEAM_PATH}/invites/${email.toLowerCase()}`).set({
      email: email.toLowerCase(),
      displayName,
      role,
      active,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

function makeClientPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 5000);
  return {
    userId,
    personType: "PF",
    name: "Carlos Eduardo Souza",
    tradeName: "",
    documentNumber: "123.456.789-00",
    email: "carlos@email.com",
    phone: "(11) 98765-4321",
    city: "São Paulo",
    state: "SP",
    zipCode: "01001-000",
    source: "OCR",
    syncStatus: "LOCAL",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeProposalPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 4000);
  return {
    userId,
    proposalNumber: "PROP-2026-001",
    proposalDate: "27/12/2026",
    clientName: "Carlos Eduardo Souza",
    title: "Residencial Horizonte — Unid. 402",
    enterprise: "Residencial Horizonte",
    unit: "402",
    towerBlock: "Torre A",
    broker1: "Ana Paula",
    manager1: "Rodrigo Santos",
    proponent1: {
      fullName: "Carlos Eduardo Souza",
      cpf: "123.456.789-00",
      rgIssuer: "12.345.678-9 SSP/SP",
      phone: "(11) 98765-4321",
      email: "carlos@email.com",
    },
    items: [{ description: "Ato / Sinal", quantity: 1, unitPrice: 12000, dueDate: "10/01/2027" }],
    subtotal: 12000,
    discount: 1000,
    totalValue: 11000,
    paymentTerms: "Conforme fluxo",
    validityDays: 15,
    status: "ENVIADA",
    syncStatus: "LOCAL",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function makeFormPayload(userId, overrides = {}) {
  const ts = new Date(Date.now() - 4000);
  return {
    userId,
    personType: "PF",
    fullNameOrCompany: "Carlos Eduardo Souza",
    cpfOrCnpj: "123.456.789-00",
    purchaseGoal: "Moradia",
    attachedDocs: ["Documentos de Identidade", "CPF"],
    enterprise: "Residencial Horizonte",
    tower: "Torre A",
    unit: "402",
    brokerName: "Ana Paula",
    managerName: "Rodrigo Santos",
    buyer1: { fullName: "Carlos Eduardo Souza", cpf: "123.456.789-00" },
    status: "PENDENTE",
    syncStatus: "LOCAL",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write team or user collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`${TEAM_PATH}/clients`).get());
  await assertFails(db.collection(`${TEAM_PATH}/proposals`).get());
  await assertFails(db.collection(`${TEAM_PATH}/registrationForms`).get());
  await assertFails(db.collection(`${TEAM_PATH}/invites`).get());
  await assertFails(db.collection(`${TEAM_PATH}/accessRequests`).get());
  await assertFails(db.collection("users").doc(BROKER1_UID).collection("ocrHistory").get());
});

test("Admin (verified secretaria.rej@gmail.com) manages invites, accessRequests, and all team records", async () => {
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const ts = new Date(Date.now() - 3000);

  // Admin creates, updates, lists, and reads invites
  const invRef = adminDb.doc(`${TEAM_PATH}/invites/${BROKER1_EMAIL}`);
  await assertSucceeds(invRef.set({
    email: BROKER1_EMAIL,
    displayName: "Ana Paula",
    role: "BROKER",
    active: true,
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/invites`).get());
  await assertSucceeds(invRef.update({ active: false, updatedAt: new Date(Date.now() - 1000) }));

  // Reject unverified admin spoof
  const fakeAdmin = unverifiedCtx("fake_admin", ADMIN_EMAIL);
  await assertFails(fakeAdmin.collection(`${TEAM_PATH}/invites`).get());
  await assertFails(fakeAdmin.collection(`${TEAM_PATH}/clients`).get());

  // Seed a broker record and verify admin can read, update (preserving userId/createdAt), and delete
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${TEAM_PATH}/clients/c_broker1`).set(makeClientPayload(BROKER1_UID));
    await ctx.firestore().doc(`${TEAM_PATH}/proposals/p_broker1`).set(makeProposalPayload(BROKER1_UID));
    await ctx.firestore().doc(`${TEAM_PATH}/registrationForms/f_broker1`).set(makeFormPayload(BROKER1_UID));
  });

  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/clients`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/clients/c_broker1`).update({
    notes: "Revisado pela secretaria",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/proposals`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/proposals/p_broker1`).update({
    status: "APROVADA",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/registrationForms`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/registrationForms/f_broker1`).delete());
});

test("Active invited broker accesses ONLY own records and cannot manage invites or read peers", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  await seedInvite(BROKER2_EMAIL, "Lucas", true);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${TEAM_PATH}/clients/c_lucas`).set(makeClientPayload(BROKER2_UID, { createdByEmail: BROKER2_EMAIL }));
    await ctx.firestore().doc(`${TEAM_PATH}/proposals/p_lucas`).set(makeProposalPayload(BROKER2_UID, { createdByEmail: BROKER2_EMAIL }));
  });

  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);

  // Can read own invite, cannot list all invites or write invites
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/invites/${BROKER1_EMAIL}`).get());
  await assertFails(anaDb.collection(`${TEAM_PATH}/invites`).get());
  await assertFails(anaDb.doc(`${TEAM_PATH}/invites/${OUTSIDER_EMAIL}`).set({
    email: OUTSIDER_EMAIL,
    displayName: "Hack",
    role: "BROKER",
    active: true,
    createdAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  }));

  // Cannot list all team clients without owner filter
  await assertFails(anaDb.collection(`${TEAM_PATH}/clients`).get());
  await assertFails(anaDb.collection(`${TEAM_PATH}/proposals`).get());

  // Can CRUD own client/proposal with owner filter
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/clients/c_ana`).set(makeClientPayload(BROKER1_UID)));
  await assertSucceeds(anaDb.collection(`${TEAM_PATH}/clients`).where("userId", "==", BROKER1_UID).get());
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/clients/c_ana`).update({
    phone: "(11) 91111-2222",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/clients/c_ana`).delete());

  // Cannot read/edit/delete another broker's record or spoof another userId
  await assertFails(anaDb.doc(`${TEAM_PATH}/clients/c_lucas`).get());
  await assertFails(anaDb.doc(`${TEAM_PATH}/clients/c_lucas`).update({ name: "Hijack" }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/proposals/p_lucas`).delete());
  await assertFails(anaDb.doc(`${TEAM_PATH}/clients/c_spoof`).set(makeClientPayload(BROKER2_UID)));
});

test("Uninvited users and inactive brokers are blocked from team data and can only submit PENDING access requests", async () => {
  await seedInvite(INACTIVE_EMAIL, "Ex-corretor", false);
  const outsiderDb = verifiedCtx(OUTSIDER_UID, OUTSIDER_EMAIL);
  const inactiveDb = verifiedCtx(INACTIVE_UID, INACTIVE_EMAIL);
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const ts = new Date(Date.now() - 2000);

  // Blocked from team collections
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/clients`).where("userId", "==", OUTSIDER_UID).get());
  await assertFails(outsiderDb.doc(`${TEAM_PATH}/clients/c_out`).set(makeClientPayload(OUTSIDER_UID)));
  await assertFails(inactiveDb.doc(`${TEAM_PATH}/clients/c_inact`).set(makeClientPayload(INACTIVE_UID)));

  // Can create own PENDING accessRequest
  const reqRef = outsiderDb.doc(`${TEAM_PATH}/accessRequests/${OUTSIDER_UID}`);
  await assertSucceeds(reqRef.set({
    uid: OUTSIDER_UID,
    email: OUTSIDER_EMAIL,
    displayName: "Novo Corretor",
    status: "PENDING",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Cannot self-approve or create with APPROVED status
  await assertFails(reqRef.update({ status: "APPROVED", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(inactiveDb.doc(`${TEAM_PATH}/accessRequests/${INACTIVE_UID}`).set({
    uid: INACTIVE_UID,
    email: INACTIVE_EMAIL,
    displayName: "Inativo",
    status: "APPROVED",
    createdAt: ts,
    updatedAt: ts,
  }));

  // Admin can list and approve
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/accessRequests`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/accessRequests/${OUTSIDER_UID}`).update({
    status: "APPROVED",
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Signature Base64 fields enforce 60000-char limit on proposals and registrationForms", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const validSig = "A".repeat(12000);
  const hugeSig = "A".repeat(60001);

  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/proposals/p_sig_ok`).set(
    makeProposalPayload(BROKER1_UID, {
      signatureProponent1Base64: validSig,
      signatureBrokerBase64: validSig,
    })
  ));
  await assertFails(anaDb.doc(`${TEAM_PATH}/proposals/p_sig_big`).set(
    makeProposalPayload(BROKER1_UID, { signatureProponent1Base64: hugeSig })
  ));

  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/registrationForms/f_sig_ok`).set(
    makeFormPayload(BROKER1_UID, {
      signatureBuyer1Base64: validSig,
      signatureBuyer2Base64: validSig,
    })
  ));
  await assertFails(anaDb.doc(`${TEAM_PATH}/registrationForms/f_sig_big`).set(
    makeFormPayload(BROKER1_UID, { signatureBuyer1Base64: hugeSig })
  ));
});

test("R&J registrationForms accept creditAnalysis and expanded buyer1 fields", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const expandedBuyer1 = {
    fullName: "Carlos Eduardo Souza",
    cpf: "123.456.789-00",
    gender: "M",
    nationality: "Brasileira",
    birthplace: "São Paulo",
    birthDate: "10/05/1988",
    rg: "12.345.678-9",
    motherName: "Maria Souza",
    maritalStatus: "Casado(a)",
    propertyRegime: "Com. Parcial",
    dependents: "1",
    email: "carlos@email.com",
    secondaryEmail: "carlos.alt@email.com",
    homePhone: "(11) 3333-4444",
    mobilePhone: "(11) 98765-4321",
    recadoPhone: "(11) 99999-0000",
    education: "Superior Completo",
    facebook: "@carlos.souza",
    instagram: "@carlossouza",
    residenceType: "Própria",
    address: "Rua das Flores, 100",
    complement: "Apto 12",
    neighborhood: "Centro",
    city: "São Paulo",
    state: "SP",
    zipCode: "01001-000",
    residingSince: "5 anos",
    profession: "Analista",
    companyName: "Empresa Teste SA",
    isCompanyOwner: "Não",
    workAddress: "Av. Paulista, 1000",
    workCity: "São Paulo",
    workState: "SP",
    workZipCode: "01310-100",
    jobTitle: "Analista Pleno",
    serviceTime: "3 anos",
    workPhone: "(11) 3000-0000",
    formalGrossIncome: "8500,00",
    admissionDate: "01/03/2023",
    otherIncomeValue: "1500,00",
    otherIncomeSource: "Freelance",
    otherIncomeConfirmation: "Extrato bancário",
    relationshipToProponent1: "",
  };
  const creditAnalysis = {
    usedFgtsBefore: "Não",
    receivedFgtsSubsidy: "Não",
    ownsPropertyOrFraction: "Não",
    fraction1Percent: "",
    fraction1Address: "",
    fraction2Percent: "",
    fraction2Address: "",
    otherAssets: "Poupança",
    propertyAddress: "Rua Exemplo, 200",
    propertyComplement: "Torre A • Unid. 402",
    propertyNeighborhood: "Jardins",
    propertyCity: "São Paulo",
    propertyState: "SP",
    parkingSpaces: "1",
    saleValue: "350.000,00",
    downPayment: "70.000,00",
    willUseFgts: "Sim",
    fgtsAmount: "30.000,00",
    financingAmount: "250.000,00",
    termYears: "35",
    amortizationSystem: "SAC",
    signatureCity: "São Paulo",
    signatureDate: "27/12/2026",
    secondProponentRelation: "Cônjuge",
  };

  const formRef = anaDb.doc(`${TEAM_PATH}/registrationForms/f_rej_new`);
  await assertSucceeds(formRef.set(makeFormPayload(BROKER1_UID, { buyer1: expandedBuyer1, creditAnalysis })));
  await assertSucceeds(formRef.update({
    creditAnalysis: { ...creditAnalysis, amortizationSystem: "Tabela Price" },
    updatedAt: new Date(Date.now() - 500),
  }));
});

test("Private per-user ocrHistory and integrations remain strictly owner-only", async () => {
  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const lucasDb = verifiedCtx(BROKER2_UID, BROKER2_EMAIL);
  const ts = new Date(Date.now() - 4000);

  await assertSucceeds(anaDb.doc(`users/${BROKER1_UID}/ocrHistory/ocr_1`).set({
    userId: BROKER1_UID,
    documentType: "CNH",
    extractedName: "Maria Silva",
    extractedDocument: "123.456.789-00",
    rawText: "CARTEIRA NACIONAL DE HABILITACAO",
    createdAt: ts,
    updatedAt: ts,
  }));
  await assertFails(lucasDb.doc(`users/${BROKER1_UID}/ocrHistory/ocr_1`).get());

  await assertSucceeds(anaDb.doc(`users/${BROKER1_UID}/integrations/int_1`).set({
    userId: BROKER1_UID,
    name: "ERP Externo",
    providerType: "REST_API",
    baseUrl: "https://api.exemplo.com.br/v1",
    clientsEndpoint: "/clientes",
    proposalsEndpoint: "/propostas",
    formsEndpoint: "/fichas",
    autoSyncEnabled: true,
    createdAt: ts,
    updatedAt: ts,
  }));
  // Reject ghost apiKey secret field
  await assertFails(anaDb.doc(`users/${BROKER1_UID}/integrations/int_bad`).set({
    userId: BROKER1_UID,
    name: "ERP",
    providerType: "REST_API",
    baseUrl: "https://api.exemplo.com.br",
    apiKey: "secret-nope",
    clientsEndpoint: "/clientes",
    proposalsEndpoint: "/propostas",
    formsEndpoint: "/fichas",
    autoSyncEnabled: false,
    createdAt: ts,
    updatedAt: ts,
  }));
});

test("Automated dossier submissions & chunked attachments enforce RBAC and size limits", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  await seedInvite(BROKER2_EMAIL, "Lucas", true);

  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const lucasDb = verifiedCtx(BROKER2_UID, BROKER2_EMAIL);
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const outsiderDb = verifiedCtx(OUTSIDER_UID, OUTSIDER_EMAIL);
  const ts = new Date(Date.now() - 4000);

  const subRef = anaDb.doc(`${TEAM_PATH}/submissions/sub_ana_1`);
  const validSub = {
    userId: BROKER1_UID,
    status: "ENVIADO",
    title: "Proposta + Ficha + 1 anexo(s) — Carlos Eduardo Souza",
    clientName: "Carlos Eduardo Souza",
    clientDocument: "123.456.789-00",
    enterprise: "Residencial Horizonte",
    unit: "402",
    totalValue: 350000,
    proposalId: "p_1",
    proposalNumber: "PROP-2026-001",
    formId: "f_1",
    hasProposal: true,
    hasForm: true,
    attachmentCount: 3,
    brokerName: "Ana Paula",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    notes: "Documentação completa para análise.",
    createdAt: ts,
    updatedAt: ts,
    sentAt: ts,
  };

  // Uninvited user blocked
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/submissions`).get());
  await assertFails(outsiderDb.doc(`${TEAM_PATH}/submissions/sub_out`).set({ ...validSub, userId: OUTSIDER_UID }));

  // Broker cannot create submission with pre-approved status
  await assertFails(anaDb.doc(`${TEAM_PATH}/submissions/sub_bad_status`).set({ ...validSub, status: "APROVADO" }));

  // Broker creates own ENVIADO submission + valid PDF attachment chunk
  await assertSucceeds(subRef.set(validSub));
  const attRef = subRef.collection("attachments").doc("att_pdf_0");
  await assertSucceeds(attRef.set({
    userId: BROKER1_UID,
    submissionId: "sub_ana_1",
    fileName: "ficha_rej_carlos.pdf",
    mimeType: "application/pdf",
    category: "FICHA_PDF",
    originalSizeBytes: 120000,
    chunkIndex: 0,
    chunkCount: 1,
    dataBase64: "JVBERi0xLjQK" + "A".repeat(4000),
    createdAt: ts,
  }));

  // Reject oversized Base64 chunk (> 600,000 chars) and unsafe MIME type
  await assertFails(subRef.collection("attachments").doc("att_huge").set({
    userId: BROKER1_UID,
    submissionId: "sub_ana_1",
    fileName: "gigante.pdf",
    mimeType: "application/pdf",
    category: "DOC_ANEXO",
    originalSizeBytes: 500000,
    chunkIndex: 0,
    chunkCount: 1,
    dataBase64: "A".repeat(600001),
    createdAt: ts,
  }));
  await assertFails(subRef.collection("attachments").doc("att_html").set({
    userId: BROKER1_UID,
    submissionId: "sub_ana_1",
    fileName: "bad.html",
    mimeType: "text/html",
    category: "DOC_ANEXO",
    originalSizeBytes: 500,
    chunkIndex: 0,
    chunkCount: 1,
    dataBase64: "PHNjcmlwdD4=",
    createdAt: ts,
  }));

  // Broker cannot approve own submission
  await assertFails(subRef.update({ status: "APROVADO", updatedAt: new Date(Date.now() - 500) }));

  // Peer broker cannot read or delete Ana's submission or attachments
  await assertFails(lucasDb.doc(`${TEAM_PATH}/submissions/sub_ana_1`).get());
  await assertFails(lucasDb.doc(`${TEAM_PATH}/submissions/sub_ana_1/attachments/att_pdf_0`).get());
  await assertFails(lucasDb.doc(`${TEAM_PATH}/submissions/sub_ana_1`).delete());

  // Admin can list submissions, read attachments, update status to APROVADO, and delete
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/submissions`).get());
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/submissions/sub_ana_1/attachments`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/submissions/sub_ana_1`).update({
    status: "APROVADO",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/submissions/sub_ana_1/attachments/att_pdf_0`).delete());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/submissions/sub_ana_1`).delete());
});

test("Secretaria de Vendas collections enforce RBAC, enums, URLs, and signature size caps", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  await seedInvite(BROKER2_EMAIL, "Lucas", true);

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const lucasDb = verifiedCtx(BROKER2_UID, BROKER2_EMAIL);
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const ts = new Date(Date.now() - 4000);

  // Unauthenticated denied
  await assertFails(unauthDb.collection(`${TEAM_PATH}/commissions`).get());
  await assertFails(unauthDb.collection(`${TEAM_PATH}/contracts`).get());
  await assertFails(unauthDb.collection(`${TEAM_PATH}/webopayRecords`).get());
  await assertFails(unauthDb.collection(`${TEAM_PATH}/signatureRequests`).get());

  // 1. Commissions
  const commPayload = {
    userId: BROKER1_UID,
    proposalId: "p_1",
    proposalNumber: "PROP-2026-001",
    clientName: "Carlos Eduardo Souza",
    enterprise: "Residencial Horizonte",
    unit: "402",
    saleValue: 350000,
    commissionPercent: 5,
    commissionValue: 17500,
    brokerName: "Ana Paula",
    brokerShare: 8750,
    managerName: "Rodrigo Santos",
    managerShare: 2625,
    agencyShare: 6125,
    expectedPayDate: "15/02/2027",
    status: "PENDENTE",
    notes: "Primeira parcela após ato.",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/commissions/com_1`).set(commPayload));
  await assertFails(anaDb.doc(`${TEAM_PATH}/commissions/com_neg`).set({ ...commPayload, saleValue: -10 }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/commissions/com_bad_pct`).set({ ...commPayload, commissionPercent: 120 }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/commissions/com_bad_status`).set({ ...commPayload, status: "INVENTADO" }));
  await assertFails(lucasDb.doc(`${TEAM_PATH}/commissions/com_1`).get());
  await assertFails(anaDb.collection(`${TEAM_PATH}/commissions`).get());
  await assertSucceeds(anaDb.collection(`${TEAM_PATH}/commissions`).where("userId", "==", BROKER1_UID).get());
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/commissions`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/commissions/com_1`).update({ status: "PAGA", updatedAt: new Date(Date.now() - 500) }));

  // 2. Contracts
  const contractPayload = {
    userId: BROKER1_UID,
    proposalId: "p_1",
    proposalNumber: "PROP-2026-001",
    formId: "f_1",
    contractNumber: "CTR-2026-014",
    contractType: "CCV",
    clientName: "Carlos Eduardo Souza",
    clientDocument: "123.456.789-00",
    enterprise: "Residencial Horizonte",
    unit: "402",
    contractValue: 350000,
    brokerName: "Ana Paula",
    signedDate: "27/12/2026",
    registryDate: "",
    status: "MINUTA",
    notes: "Aguardando conferência jurídica.",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/contracts/ctr_1`).set(contractPayload));
  await assertFails(anaDb.doc(`${TEAM_PATH}/contracts/ctr_bad_type`).set({ ...contractPayload, contractType: "LOCACAO" }));
  await assertFails(lucasDb.doc(`${TEAM_PATH}/contracts/ctr_1`).update({ status: "ASSINADO" }));
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/contracts/ctr_1`).update({ status: "ASSINADO", updatedAt: new Date(Date.now() - 500) }));

  // 3. WeboPay
  const weboPayload = {
    userId: BROKER1_UID,
    proposalId: "p_1",
    proposalNumber: "PROP-2026-001",
    contractId: "ctr_1",
    referenceCode: "WP-2026-0088",
    chargeType: "SINAL",
    payerName: "Carlos Eduardo Souza",
    payerDocument: "123.456.789-00",
    payerEmail: "carlos@email.com",
    payerPhone: "(11) 98765-4321",
    amount: 12000,
    dueDate: "10/01/2027",
    paidDate: "",
    paymentLink: "https://webopay.com.br/pay/WP-2026-0088",
    status: "AGUARDANDO",
    notes: "Enviar link via WhatsApp.",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/webopayRecords/wp_1`).set(weboPayload));
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/webopayRecords/wp_nolink`).set({ ...weboPayload, paymentLink: "" }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/webopayRecords/wp_jslink`).set({ ...weboPayload, paymentLink: "javascript:alert(1)" }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/webopayRecords/wp_bad_charge`).set({ ...weboPayload, chargeType: "INVALIDO" }));
  await assertFails(lucasDb.doc(`${TEAM_PATH}/webopayRecords/wp_1`).get());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/webopayRecords/wp_1`).update({ status: "PAGO", paidDate: "09/01/2027", updatedAt: new Date(Date.now() - 500) }));

  // 4. Signature Requests
  const sigPayload = {
    userId: BROKER1_UID,
    documentType: "CONTRATO",
    documentId: "ctr_1",
    documentTitle: "CCV — Residencial Horizonte Unid. 402",
    signerName: "Carlos Eduardo Souza",
    signerDocument: "123.456.789-00",
    signerEmail: "carlos@email.com",
    signerPhone: "(11) 98765-4321",
    channel: "APP_TELA",
    externalUrl: "",
    signatureBase64: "A".repeat(8000),
    sentDate: "27/12/2026",
    signedDate: "27/12/2026",
    status: "ASSINADO",
    notes: "Assinado presencialmente no plantão.",
    createdByEmail: BROKER1_EMAIL,
    createdByName: "Ana Paula",
    createdAt: ts,
    updatedAt: ts,
  };
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/signatureRequests/sig_1`).set(sigPayload));
  await assertFails(anaDb.doc(`${TEAM_PATH}/signatureRequests/sig_huge`).set({ ...sigPayload, signatureBase64: "A".repeat(60001) }));
  await assertFails(anaDb.doc(`${TEAM_PATH}/signatureRequests/sig_bad_url`).set({ ...sigPayload, externalUrl: "ftp://evil.example/doc" }));
  await assertFails(lucasDb.doc(`${TEAM_PATH}/signatureRequests/sig_1`).delete());
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/signatureRequests/sig_1`).delete());
});

test("User invite links strictly grant BROKER (user-only) access via atomic batch redemption", async () => {
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const outsiderDb = verifiedCtx(OUTSIDER_UID, OUTSIDER_EMAIL);
  const broker2Db = verifiedCtx(BROKER2_UID, BROKER2_EMAIL);
  const inactiveDb = verifiedCtx(INACTIVE_UID, INACTIVE_EMAIL);
  const { createRequire } = require("node:module");
  const fbRequire = createRequire(require.resolve("@firebase/rules-unit-testing"));
  const firebaseCompat = fbRequire("firebase/compat/app").default;
  fbRequire("firebase/compat/firestore");
  const serverTimestamp = () => firebaseCompat.firestore.FieldValue.serverTimestamp();
  const past = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 7 * 24 * 60 * 60 * 1000);

  const token = "AbCdEfGhIjKlMnOpQrStUvWxYz012345";
  const tokenRestricted = "ReStRiCtEdToKeN0123456789abcdef";
  const tokenExpired = "ExPiReDtOkEn0123456789abcdefghij";
  const tokenAdminAttempt = "AdMiNaTtEmPt0123456789abcdefghij";

  // Non-admin cannot create or list links
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/userInviteLinks`).get());
  await assertFails(outsiderDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`).set({
    label: "Fake",
    expectedEmail: "",
    role: "BROKER",
    active: true,
    maxUses: 1,
    usedCount: 0,
    expiresAt: future,
    createdByEmail: OUTSIDER_EMAIL,
    createdAt: past,
    updatedAt: past,
  }));

  // Admin CANNOT create an ADMIN link via userInviteLinks
  await assertFails(adminDb.doc(`${TEAM_PATH}/userInviteLinks/${tokenAdminAttempt}`).set({
    label: "Escalada",
    expectedEmail: "",
    role: "ADMIN",
    active: true,
    maxUses: 1,
    usedCount: 0,
    expiresAt: future,
    createdByEmail: ADMIN_EMAIL,
    createdAt: past,
    updatedAt: past,
  }));

  // Admin creates valid single-use user-only link
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`).set({
    label: "Convite Novo Usuário",
    expectedEmail: "",
    role: "BROKER",
    active: true,
    maxUses: 1,
    usedCount: 0,
    expiresAt: future,
    createdByEmail: ADMIN_EMAIL,
    createdAt: past,
    updatedAt: past,
  }));
  await assertSucceeds(adminDb.collection(`${TEAM_PATH}/userInviteLinks`).get());

  // Cannot escalate role to ADMIN when redeeming
  {
    const badBatch = outsiderDb.batch();
    badBatch.set(outsiderDb.doc(`${TEAM_PATH}/invites/${OUTSIDER_EMAIL}`), {
      email: OUTSIDER_EMAIL,
      displayName: "Outsider",
      role: "ADMIN",
      active: true,
      inviteToken: token,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    badBatch.update(outsiderDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`), {
      usedCount: 1,
      lastUsedByEmail: OUTSIDER_EMAIL,
      lastUsedByUid: OUTSIDER_UID,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertFails(badBatch.commit());
  }

  // Valid atomic redemption creates BROKER invite and increments usedCount
  {
    const okBatch = outsiderDb.batch();
    okBatch.set(outsiderDb.doc(`${TEAM_PATH}/invites/${OUTSIDER_EMAIL}`), {
      email: OUTSIDER_EMAIL,
      displayName: "Novo Usuário",
      role: "BROKER",
      active: true,
      inviteToken: token,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    okBatch.update(outsiderDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`), {
      usedCount: 1,
      lastUsedByEmail: OUTSIDER_EMAIL,
      lastUsedByUid: OUTSIDER_UID,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertSucceeds(okBatch.commit());
  }

  // Redeemed user now has user-only access (can CRUD own client, cannot read invites list or other users)
  await assertSucceeds(outsiderDb.doc(`${TEAM_PATH}/clients/c_via_link`).set(makeClientPayload(OUTSIDER_UID, { createdByEmail: OUTSIDER_EMAIL })));
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/invites`).get());
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/userInviteLinks`).get());
  await assertFails(outsiderDb.collection(`${TEAM_PATH}/clients`).get());

  // Single-use link is now exhausted — broker2 cannot reuse it
  {
    const reuseBatch = broker2Db.batch();
    reuseBatch.set(broker2Db.doc(`${TEAM_PATH}/invites/${BROKER2_EMAIL}`), {
      email: BROKER2_EMAIL,
      displayName: "Lucas",
      role: "BROKER",
      active: true,
      inviteToken: token,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    reuseBatch.update(broker2Db.doc(`${TEAM_PATH}/userInviteLinks/${token}`), {
      usedCount: 2,
      lastUsedByEmail: BROKER2_EMAIL,
      lastUsedByUid: BROKER2_UID,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertFails(reuseBatch.commit());
  }

  // Email-restricted link blocks wrong email & inactive user cannot reactivate self
  await seedInvite(INACTIVE_EMAIL, "Inativo", false);
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/userInviteLinks/${tokenRestricted}`).set({
    label: "Só Lucas",
    expectedEmail: BROKER2_EMAIL,
    role: "BROKER",
    active: true,
    maxUses: 2,
    usedCount: 0,
    expiresAt: future,
    createdByEmail: ADMIN_EMAIL,
    createdAt: past,
    updatedAt: past,
  }));
  {
    const reactivateBatch = inactiveDb.batch();
    reactivateBatch.set(inactiveDb.doc(`${TEAM_PATH}/invites/${INACTIVE_EMAIL}`), {
      email: INACTIVE_EMAIL,
      displayName: "Inativo",
      role: "BROKER",
      active: true,
      inviteToken: tokenRestricted,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    reactivateBatch.update(inactiveDb.doc(`${TEAM_PATH}/userInviteLinks/${tokenRestricted}`), {
      usedCount: 1,
      lastUsedByEmail: INACTIVE_EMAIL,
      lastUsedByUid: INACTIVE_UID,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertFails(reactivateBatch.commit());
  }
  {
    const rightEmailBatch = broker2Db.batch();
    rightEmailBatch.set(broker2Db.doc(`${TEAM_PATH}/invites/${BROKER2_EMAIL}`), {
      email: BROKER2_EMAIL,
      displayName: "Lucas",
      role: "BROKER",
      active: true,
      inviteToken: tokenRestricted,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    rightEmailBatch.update(broker2Db.doc(`${TEAM_PATH}/userInviteLinks/${tokenRestricted}`), {
      usedCount: 1,
      lastUsedByEmail: BROKER2_EMAIL,
      lastUsedByUid: BROKER2_UID,
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertSucceeds(rightEmailBatch.commit());
  }

  // Expired link is rejected
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`${TEAM_PATH}/userInviteLinks/${tokenExpired}`).set({
      label: "Expirado",
      expectedEmail: "",
      role: "BROKER",
      active: true,
      maxUses: 1,
      usedCount: 0,
      expiresAt: new Date(Date.now() - 1000),
      createdByEmail: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    });
  });
  const uninvDb = verifiedCtx("brand_new_uid", "novo2@gmail.com");
  {
    const expBatch = uninvDb.batch();
    expBatch.set(uninvDb.doc(`${TEAM_PATH}/invites/novo2@gmail.com`), {
      email: "novo2@gmail.com",
      displayName: "Novo 2",
      role: "BROKER",
      active: true,
      inviteToken: tokenExpired,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    expBatch.update(uninvDb.doc(`${TEAM_PATH}/userInviteLinks/${tokenExpired}`), {
      usedCount: 1,
      lastUsedByEmail: "novo2@gmail.com",
      lastUsedByUid: "brand_new_uid",
      lastUsedAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });
    await assertFails(expBatch.commit());
  }

  // Admin can toggle/delete userInviteLinks & update redeemed invite
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`).update({
    active: false,
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/invites/${OUTSIDER_EMAIL}`).update({
    active: false,
    updatedAt: serverTimestamp(),
  }));
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/userInviteLinks/${token}`).delete());
});

test("Full web-admin and user-portal registrationForms payloads pass under 1000-expression limit", async () => {
  await seedInvite(BROKER1_EMAIL, "Ana Paula", true);
  const adminDb = verifiedCtx(ADMIN_UID, ADMIN_EMAIL);
  const anaDb = verifiedCtx(BROKER1_UID, BROKER1_EMAIL);
  const { createRequire } = require("node:module");
  const fbRequire = createRequire(require.resolve("@firebase/rules-unit-testing"));
  const firebaseCompat = fbRequire("firebase/compat/app").default;
  fbRequire("firebase/compat/firestore");
  const ts = firebaseCompat.firestore.FieldValue.serverTimestamp();

  const fullForm = (ownerUid) => ({
    userId: ownerUid,
    personType: "PF",
    clientId: "cli_1",
    fullNameOrCompany: "Maria Silva",
    cpfOrCnpj: "123.456.789-00",
    rgOrIe: "12.345.678-9",
    birthOrFoundingDate: "10/05/1990",
    nationalityOrSegment: "Brasileira",
    maritalStatusOrTaxRegime: "Solteiro(a)",
    professionOrLegalNature: "Engenheira",
    email: "maria@email.com",
    phone: "(11) 99999-9999",
    secondaryPhone: "(11) 3333-4444",
    fullAddress: "Rua A, 10, Centro",
    zipCode: "01001-000",
    cityState: "São Paulo/SP",
    monthlyIncomeOrRevenue: "9500,00",
    creditLimitRequested: "250000,00",
    bankName: "Banco X",
    bankAgency: "0001",
    bankAccount: "12345-6",
    pixKey: "maria@email.com",
    commercialRef1: "Ref 1",
    commercialRef2: "Ref 2",
    observations: "Obs teste",
    howFoundEnterprise: "Internet",
    purchaseGoal: "Moradia",
    purchaseGoalOther: "",
    attachedDocs: ["CPF", "Documentos de Identidade"],
    enterprise: "Residencial Sol",
    tower: "Torre A",
    unit: "402",
    salesCompany: "R&J Imóveis",
    brokerName: "Ana Paula",
    brokerPhone: "(11) 98888-7777",
    managerName: "Carlos",
    managerPhone: "(11) 97777-6666",
    buyer1: { fullName: "Maria Silva", cpf: "123.456.789-00", nationality: "Brasileira", dependents: "0" },
    buyer2: { fullName: "João Silva", cpf: "111.222.333-44" },
    attorney: { fullName: "" },
    creditAnalysis: { propertyAddress: "Residencial Sol", saleValue: "350.000,00", amortizationSystem: "SAC" },
    signatureDateText: "São Paulo, 29/12/2026",
    signatureBuyer1Base64: "iVBORw0KGgo=",
    signatureBuyer2Base64: "",
    status: "PENDENTE",
    externalId: "ext_1",
    syncStatus: "SYNCED",
    createdByEmail: ADMIN_EMAIL,
    createdByName: "Secretaria",
    createdAt: ts,
    updatedAt: ts,
  });

  // Admin create & update with all 51 keys present
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/registrationForms/full_admin_form`).set(fullForm(ADMIN_UID)));
  const updAdmin = fullForm(ADMIN_UID);
  delete updAdmin.userId;
  delete updAdmin.createdAt;
  await assertSucceeds(adminDb.doc(`${TEAM_PATH}/registrationForms/full_admin_form`).update({ ...updAdmin, observations: "Atualizada", updatedAt: ts }));

  // Broker create & update with all 51 keys present
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/registrationForms/full_broker_form`).set(fullForm(BROKER1_UID)));
  const updBroker = fullForm(BROKER1_UID);
  delete updBroker.userId;
  delete updBroker.createdAt;
  await assertSucceeds(anaDb.doc(`${TEAM_PATH}/registrationForms/full_broker_form`).update({ ...updBroker, observations: "Ok", updatedAt: ts }));

  // Reject disallowed field
  await assertFails(adminDb.doc(`${TEAM_PATH}/registrationForms/full_bad_field`).set({ ...fullForm(ADMIN_UID), hacked: true }));

  // Reject oversized signature
  await assertFails(adminDb.doc(`${TEAM_PATH}/registrationForms/full_bad_sig`).set({ ...fullForm(ADMIN_UID), signatureBuyer1Base64: "a".repeat(60001) }));
});

