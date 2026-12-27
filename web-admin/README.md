# DocFlow Admin — Painel Web (Modo Equipe)

Painel web responsivo para administrar **Propostas Comerciais (R&J Imóveis)**, **Fichas Cadastrais de Financiamento (R&J Imóveis — 2 páginas A4)**, **Clientes** e a **Equipe de Corretores**, conectado ao mesmo banco Firestore do aplicativo Android DocFlow (`teams/rej-imoveis`).

## Recursos
- **Modo equipe compartilhada**: `secretaria.rej@gmail.com` atua como Admin (gerencia convites, aprova solicitações e vê todos os registros). Corretores convidados acessam apenas os próprios clientes, propostas e fichas.
- **Tela de acesso restrito**: usuários ainda não liberados podem solicitar acesso direto pela tela inicial.
- **PDFs com logomarca oficial e assinaturas digitais**: renderiza a Proposta Comercial (1 página) e a nova Ficha Cadastral de Financiamento Imobiliário R&J Imóveis (2 páginas com seções 01 a 06, checkboxes, declaração e assinaturas capturadas no app).
- **Gerador rápido de fluxo**, **conversão em 1 toque** (Proposta ↔ Ficha), **cálculo automático do Valor de Venda (2+4+5)**, **máscaras brasileiras**, **busca automática de CEP (ViaCEP)** e **envio formatado para WhatsApp**.
- **Exportação CSV e backup JSON**.

## Como publicar no Firebase Hosting (link fixo)
A raiz do projeto já está configurada com `firebase.json` (servindo a pasta `web-admin` com cabeçalhos de segurança) e `.firebaserc` apontando para o projeto `gen-lang-client-0495927154`.

1. No terminal na raiz do projeto, faça login e publique:
   ```bash
   firebase login
   firebase deploy --only hosting
   ```
2. O endereço fixo gerado será:
   - `https://gen-lang-client-0495927154.web.app` (ou `.firebaseapp.com`)
3. No **Console do Firebase** (`gen-lang-client-0495927154`):
   - Em **Project Settings → Your apps**, adicione um **App Web** e copie `apiKey` e `appId`.
   - Em **Authentication → Settings → Authorized domains**, confirme que `gen-lang-client-0495927154.web.app` e `gen-lang-client-0495927154.firebaseapp.com` estão autorizados.
4. No primeiro acesso no navegador, informe `apiKey` e `appId` em **Configuração Firebase Web** e entre com Google.

## Como testar localmente
```bash
python3 -m http.server 8080 --directory web-admin
```
Acesse `http://localhost:8080`.
