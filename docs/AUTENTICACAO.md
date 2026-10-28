# Login, usuários e integração com a plataforma RAD

## Visão geral

O aplicativo exige login antes de qualquer operação. A sessão vive no backend
Python: o renderer só reflete o estado e nunca recebe hashes, senhas ou tokens.
As permissões são conferidas no backend em cada método RPC
(`backend/src/osl_backend/service.py`: `PUBLIC_METHODS`, `ADMIN_METHODS`).

| Tipo de conta | Como entra | Onde a senha é conferida |
|---|---|---|
| Local | Usuário sem `@` (ex.: `admin`) | SQLite, PBKDF2-SHA256 com 310 000 iterações |
| Plataforma RAD | E-mail cadastrado em api.radinstruments.com.br | API RAD online; offline por até 7 dias após o último login online |

## Primeiro acesso

Em um banco novo existe a conta `admin` / `rad3001`. No primeiro login o
aplicativo obriga a troca da senha. Senhas locais têm de 8 a 128 caracteres,
com letras e números, e não podem repetir a atual nem o nome de usuário.

## Perfis

| Perfil | Pode |
|---|---|
| Operador | Leitura, autoteste, resultados (consulta e exportação), a própria conta |
| Administrador | Tudo acima, mais Configurações, Manutenção, cadastro de dosímetros e leitoras, usuários e integração RAD |

O perfil é sempre definido nesta estação, inclusive para contas RAD. O sistema
impede desativar ou rebaixar a própria conta e mantém pelo menos um
administrador ativo.

## Contas da plataforma RAD

1. A pessoa entra com o e-mail e a senha da plataforma. Se a conta usa
   autenticação em duas etapas, o aplicativo pede o código do autenticador.
2. Na primeira vez, a conta aparece em **Conta e acesso → Usuários** como
   **Aguardando liberação** e o login é recusado.
3. Um administrador desta estação clica em **Liberar** e, se quiser, a torna
   administradora.
4. A partir daí a conta entra normalmente. Sem internet, o mesmo login funciona
   por 7 dias depois da última validação online.

A senha de contas RAD é alterada no console da plataforma, não no aplicativo.

## Sincronização das leituras

- Quando um **administrador desta estação** entra com uma conta RAD, o
  aplicativo cria na plataforma um token pessoal de escrita (validade de 90
  dias, renovado automaticamente nos últimos 7) e vincula a estação a essa conta.
- O token fica no SQLite protegido pelo DPAPI do Windows (só a mesma conta do
  Windows consegue lê-lo).
- Cada leitura nova vira um registro em `POST /v1/records` da conta vinculada,
  com `data.type = "osl_reading"`, contagens, doses, fatores de cálculo e o
  operador.
- O envio roda em segundo plano: após cada leitura, a cada 5 minutos e pelo
  botão **Sincronizar agora**.
- Por padrão só vão leituras reais feitas depois do vínculo. Em
  **Conta e acesso → Integração RAD** o administrador pode incluir leituras
  anteriores e leituras do simulador.
- Uma leitura recusada 5 vezes sai da fila e conta como **Com erro**; o botão
  **Tentar enviar novamente** devolve essas leituras à fila.
- Para trocar a conta vinculada, use **Desvincular estação** e entre com a nova
  conta. Revogue também o token antigo ("OSLMeter …") no console da plataforma.

## Segurança

- **Bloqueio:** 5 senhas erradas seguidas bloqueiam a conta por 5 minutos,
  também no login offline.
- **Sessão:** expira após 30 minutos sem uso, exceto durante um ciclo de
  leitura. Não é possível sair da conta com um ciclo em andamento, e
  **Parar ciclo** funciona sempre, mesmo sem login.
- **Concorrência:** só um login acontece por vez. Uma saída da conta durante um
  login RAD lento invalida esse login.
- **Auditoria:** login, falhas, bloqueios, alterações de usuários, vínculo e
  leituras ficam em `audit_log`, com o usuário responsável.

## Arquivos

| Arquivo | Função |
|---|---|
| `backend/src/osl_backend/auth.py` | Sessão, login local/RAD/offline, MFA e sincronização |
| `backend/src/osl_backend/rad_api.py` | Cliente HTTP da API RAD |
| `backend/src/osl_backend/secret_store.py` | Proteção do token com DPAPI |
| `backend/src/osl_backend/database.py` | Contas, bloqueio, vínculo e fila de sincronização |
| `src/renderer/features/auth/` | Tela de login, MFA, troca de senha e bloqueio de áreas |
| `src/renderer/features/account/` | Conta e acesso: minha conta, integração RAD e usuários |
| `backend/tests/test_auth.py` | Testes com um servidor RAD falso local |

Para usar outro servidor RAD (homologação), defina `OSL_RAD_API_URL` ou altere
o servidor em **Integração RAD**. O endereço precisa ser HTTPS: o cookie de
sessão da plataforma é `Secure` e não trafega por HTTP. HTTP em `127.0.0.1` só
serve para o servidor falso dos testes automatizados.
