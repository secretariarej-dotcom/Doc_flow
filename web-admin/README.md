# DocFlow Admin — Painel Web

Painel web responsivo para administrar **Propostas Comerciais (REJ Imóveis)**, **Fichas Cadastrais (Plano&Plano)** e **Clientes** usando o **mesmo banco Firestore** do aplicativo Android DocFlow.

## Recursos
- Login seguro com Google (respeitando as mesmas regras de isolamento por usuário do `firestore.rules`).
- Sincronização em tempo real com o banco `ai-studio-android-docflow-ca6b3cea-fa73-42ce-b38c-4063fba480d1`.
- Dashboard com indicadores (volume em propostas, aprovadas, fichas pendentes e clientes).
- CRUD completo de Propostas (com fluxo de pagamento e vencimento), Fichas (Cabeçalho, 1º Comprador, 2º Comprador, Procurador e checklist de documentos) e Clientes.
- Alteração rápida de status diretamente na tabela.
- Geração/impressão em PDF nos modelos REJ Imóveis e Plano&Plano.
- Exportação de dados em CSV e backup JSON.

## Como usar localmente
1. No Console do Firebase (`gen-lang-client-0495927154`), adicione um **App Web** e copie `apiKey` e `appId`.
2. Em **Authentication → Sign-in method → Authorized domains**, garanta que `localhost` (ou o domínio onde publicar) esteja autorizado.
3. Sirva a pasta `web-admin`:
   ```bash
   cd web-admin
   python3 -m http.server 8080
   ```
4. Abra `http://localhost:8080`, preencha `apiKey` e `appId` em **Configuração Firebase Web**, salve e entre com sua conta Google.

## Publicar no Firebase Hosting (opcional)
Você pode publicar apenas a pasta `web-admin` criando um `firebase.json` dentro dela com `"hosting": { "public": "." }` e executando `firebase deploy --only hosting`.
