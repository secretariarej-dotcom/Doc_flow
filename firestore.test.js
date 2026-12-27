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
