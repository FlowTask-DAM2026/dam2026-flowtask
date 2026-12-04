# ADR-0007: Autenticação com email e password ou Google, e tokens JWT do backend

- **Estado:** Aceite
- **Data:** 2026-12-04
- **Decisores:** Equipa FlowTask

## Contexto

As regras de DAM exigem autenticação quando se justifique e controlo de acesso dos utilizadores aos recursos. Na FlowTask, cada utilizador tem os seus boards, tarefas e eventos, por isso a autenticação é necessária. O relatório final tem de indicar as credenciais dos utilizadores de teste. Firebase Authentication não é permitido.

## Opções consideradas

1. Email e password, com JWT emitido pelo backend.
2. Apenas "Entrar com Google".
3. As duas, com o backend a emitir sempre o seu próprio JWT.

## Decisão

Suportamos **email e password** e **"Entrar com Google"**, e em ambos os casos o **backend emite o seu próprio JWT**.

- **Email e password:** registo e login no backend; passwords guardadas com BCrypt (Spring Security).
- **Google:** a app usa o Credential Manager do Android (`GetGoogleIdOption` / `GetSignInWithGoogleOption`) para obter um ID token da Google; envia-o para `POST /api/auth/google`; o backend valida o token com as chaves públicas da Google, cria ou associa o utilizador pelo email e devolve o JWT da FlowTask.
- **Tokens:** access token JWT de curta duração e refresh token guardado na base de dados, que pode ser revogado no logout.
- **Na app:** os tokens ficam guardados com DataStore e encriptação pelo Android Keystore; um interceptor do cliente HTTP junta o token a cada pedido e renova-o quando expira.
- **Controlo de acesso:** cada pedido ao backend só vê e altera recursos do utilizador autenticado; o acesso a recursos de outros devolve 403 ou 404.

## Consequências

- Positivas: cumpre as regras sem Firebase; login com Google é mais rápido para o utilizador; o backend controla sempre quem acede a quê, com um único tipo de token.
- Negativas / riscos: duas formas de login significam mais ecrãs e mais casos a testar; o login Google exige criar um projeto no Google Cloud Console e registar a impressão digital SHA-1 da chave de debug e da chave de assinatura da Google Play.
- Impacto no plano de implementação: ecrãs de login e registo com validação dos campos; endpoints de autenticação; utilizadores de teste criados no seed para o relatório; configuração OAuth na Google Cloud Console.
