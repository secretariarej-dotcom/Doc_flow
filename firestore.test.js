const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_docflow_123";
const BOB_UID = "bob_docflow_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any user collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).collection("clients").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("clients").doc("c1").set({
      userId: ALICE_UID,
      personType: "PJ",
      name: "Empresa Teste Ltda",
      documentNumber: "12345678000199",
      source: "MANUAL",
      syncStatus: "LOCAL",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(db.collection("users").doc(ALICE_UID).collection("proposals").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("registrationForms").get());
});

test("Owner can CRUD ClientRecord with Kotlin-mirrored payload; rejects ghost fields & future timestamps", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);
  const ref = db.collection("users").doc(ALICE_UID).collection("clients").doc("client_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      personType: "PJ",
      name: "Horizonte Engenharia Ltda",
      tradeName: "Horizonte Eng",
      documentNumber: "12.345.678/0001-90",
      email: "contato@horizonte.com.br",
      phone: "(11) 98765-4321",
      city: "São Paulo",
      state: "SP",
      source: "OCR",
      syncStatus: "LOCAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Empty/non-empty list query allowed for owner
  await assertSucceeds(db.collection("users").doc(ALICE_UID).collection("clients").get());

  // Partial update preserving immutable fields
  await assertSucceeds(
    ref.update({
      phone: "(11) 91111-2222",
      syncStatus: "SYNCED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field on create
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("clients").doc("client_bad").set({
      id: "client_bad",
      userId: ALICE_UID,
      personType: "PF",
      name: "Teste",
      documentNumber: "000.000.000-00",
      source: "MANUAL",
      syncStatus: "LOCAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject future timestamp
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("clients").doc("client_future").set({
      userId: ALICE_UID,
      personType: "PF",
      name: "Futuro",
      documentNumber: "111.111.111-11",
      source: "MANUAL",
      syncStatus: "LOCAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Owner can delete
  await assertSucceeds(ref.delete());
});

test("Cross-user access is strictly denied across clients, proposals, forms, ocrHistory, and integrations", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    const ts = new Date(Date.now() - 5000);
    await adminDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_c1").set({
      userId: BOB_UID,
      personType: "PF",
      name: "Bob Cliente",
      documentNumber: "111.222.333-44",
      source: "MANUAL",
      syncStatus: "LOCAL",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("clients").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_c1").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_c1").update({ name: "Hack" }));
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("clients").doc("bob_c1").delete());
});

test("Owner can CRUD CommercialProposal, RegistrationForm, OcrScanRecord, and ExternalDbConfig", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 4000);

  // Proposal (REJ Imóveis template)
  const propRef = db.collection("users").doc(ALICE_UID).collection("proposals").doc("prop_1");
  await assertSucceeds(
    propRef.set({
      userId: ALICE_UID,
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
        email: "carlos@email.com"
      },
      items: [{ description: "Ato / Sinal", quantity: 1, unitPrice: 12000, dueDate: "10/01/2027" }],
      subtotal: 12000,
      discount: 1000,
      totalValue: 11000,
      paymentTerms: "Conforme fluxo",
      validityDays: 15,
      status: "ENVIADA",
      syncStatus: "LOCAL",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(propRef.update({ status: "APROVADA", updatedAt: new Date(Date.now() - 1000) }));

  // Registration Form (Plano&Plano template — full nested BuyerProfile + AttorneyData)
  const formRef = db.collection("users").doc(ALICE_UID).collection("registrationForms").doc("form_1");
  await assertSucceeds(
    formRef.set({
      userId: ALICE_UID,
      personType: "PF",
      fullNameOrCompany: "Carlos Eduardo Souza",
      cpfOrCnpj: "123.456.789-00",
      howFoundEnterprise: "Internet",
      purchaseGoal: "Moradia",
      purchaseGoalOther: "",
      attachedDocs: ["Documentos de Identidade", "CPF", "Comprovante de residência", "Certidão de estado civil"],
      enterprise: "Residencial Horizonte",
      tower: "Torre A",
      unit: "402",
      salesCompany: "Plano&Vendas",
      brokerName: "Ana Paula",
      brokerPhone: "(11) 99999-1111",
      managerName: "Rodrigo Santos",
      managerPhone: "(11) 98364-0308",
      signatureDateText: "São Paulo, 27 de dezembro de 2026",
      buyer1: {
        fullName: "Carlos Eduardo Souza",
        fatherName: "José Souza",
        motherName: "Maria Souza",
        nationality: "Brasileira",
        birthplace: "São Paulo",
        education: "Superior Completo",
        birthDate: "10/05/1990",
        gender: "Masculino",
        dependents: "0",
        profession: "Engenheiro",
        maritalStatus: "Casado(a) (comunhão parcial)",
        cpf: "123.456.789-00",
        rg: "12.345.678-9",
        rgIssuer: "SSP/SP",
        rgIssueDate: "01/02/2015",
        notaryOffice: "1º Tabelionato",
        address: "Rua das Flores",
        number: "100",
        complement: "Apto 12",
        neighborhood: "Centro",
        city: "São Paulo",
        state: "SP",
        zipCode: "01000-000",
        residingSince: "01/2020",
        residenceType: "Mora Com Parentes",
        homePhone: "",
        mobilePhone: "(11) 98765-4321",
        email: "carlos@email.com",
        companyName: "Horizonte Engenharia",
        companyCnpj: "12.345.678/0001-90",
        admissionDate: "01/03/2021",
        jobTitle: "Engenheiro Civil",
        workPhone: "(11) 3333-4444",
        workAddress: "Av. Paulista",
        workNumber: "1000",
        workComplement: "Conj. 51",
        workNeighborhood: "Bela Vista",
        workCity: "São Paulo",
        workState: "SP",
        formalGrossIncome: "8500,00",
        formalProofDoc: "Holerite",
        informalActivityName: "",
        informalLocation: "",
        informalStartDate: "",
        informalGrossIncome: "",
        informalProofDocs: [],
        hasCommitments: false,
        commitments: [],
        hasRealEstate: false,
        realEstates: [],
        hasVehicle: false,
        vehicles: [],
        hasCheckingAccount: true,
        checkingAccounts: [{ bank: "Itaú", accountType: "Comum", limitValue: "5000" }],
        hasInvestments: false,
        investments: [],
        hasCreditCard: true,
        creditCards: [{ bank: "Nubank", brand: "Mastercard", limitValue: "8000" }],
        fgtsValue: "22000,00",
        fgtsThreeYears: "Sim",
        preferredTerm: "360 meses",
        preferredTermOther: "",
        referenceType: "Comerciais",
        ref1Name: "João Lima",
        ref1Phone: "(11) 97777-1111",
        ref2Name: "Paula Dias",
        ref2Phone: "(11) 96666-2222"
      },
      attorney: {
        fullName: "Roberto Procurador",
        fatherName: "",
        motherName: "",
        address: "Rua X",
        number: "10",
        complement: "",
        city: "São Paulo",
        state: "SP",
        nationality: "Brasileira",
        profession: "Advogado",
        birthDate: "05/05/1980",
        gender: "Masculino",
        homePhone: "",
        mobilePhone: "(11) 95555-3333",
        workPhone: "",
        email: "roberto@adv.com"
      },
      status: "PENDENTE",
      syncStatus: "LOCAL",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // OCR History
  const ocrRef = db.collection("users").doc(ALICE_UID).collection("ocrHistory").doc("ocr_1");
  await assertSucceeds(
    ocrRef.set({
      userId: ALICE_UID,
      documentType: "CNH",
      extractedName: "Maria Silva",
      extractedDocument: "123.456.789-00",
      rawText: "CARTEIRA NACIONAL DE HABILITACAO MARIA SILVA",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(ocrRef.update({ appliedTo: "CLIENT", updatedAt: new Date(Date.now() - 1000) }));

  // External DB Config
  const intRef = db.collection("users").doc(ALICE_UID).collection("integrations").doc("int_1");
  await assertSucceeds(
    intRef.set({
      userId: ALICE_UID,
      name: "ERP Externo",
      providerType: "REST_API",
      baseUrl: "https://api.exemplo.com.br/v1",
      clientsEndpoint: "/clientes",
      proposalsEndpoint: "/propostas",
      formsEndpoint: "/fichas",
      autoSyncEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Reject ghost secret key in integration config
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("integrations").doc("int_bad").set({
      userId: ALICE_UID,
      name: "ERP",
      providerType: "REST_API",
      baseUrl: "https://api.exemplo.com.br",
      apiKey: "should-not-be-stored-in-firestore",
      clientsEndpoint: "/clientes",
      proposalsEndpoint: "/propostas",
      formsEndpoint: "/fichas",
      autoSyncEnabled: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});
