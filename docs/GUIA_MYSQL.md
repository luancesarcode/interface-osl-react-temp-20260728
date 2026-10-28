# Guia de MySQL para o OSLMeter3001A

## 1. Situação atual

Hoje o projeto usa SQLite no backend Python:

```text
React/Electron → backend Python → SQLite
```

O arquivo ativo fica no diretório `userData` do Electron, em
`runtime/database/oslmeter.sqlite3`. A implementação está em
`backend/src/osl_backend/database.py`.

MySQL **ainda não é um substituto imediato**: a classe atual usa recursos
específicos do SQLite, como `PRAGMA`, parâmetros `?`, `INSERT OR IGNORE`,
`executescript` e conexão em arquivo. Para usar MySQL em produção, crie um
adaptador de banco e migrações próprias antes de mudar o banco ativo.

## 2. Arquitetura recomendada

Mantenha o acesso ao banco somente no backend Python:

```text
React/Electron → IPC local → backend Python → MySQL local ou MySQL na nuvem
```

O renderer nunca deve receber usuário, senha ou certificado do banco. O backend
deve ler os segredos do ambiente e expor ao Electron apenas os métodos de
negócio já existentes.

Uma migração profissional deve:

1. definir uma interface de repositório usada pelo serviço;
2. manter `SQLiteDatabase` para bancada e uso offline;
3. criar `MySQLDatabase` com o mesmo comportamento público;
4. criar migrações versionadas para tabelas e índices;
5. trocar `?` por `%s`, `INSERT OR IGNORE` por `INSERT IGNORE` ou
   `ON DUPLICATE KEY UPDATE` e remover os `PRAGMA`;
6. validar transações, datas UTC, `BOOLEAN/TINYINT`, paginação e concorrência;
7. testar os dois adaptadores com a mesma suíte de contrato.

## 3. Instalação local

Use MySQL 8.4 e instale o conector oficial no ambiente Python:

```powershell
python -m pip install mysql-connector-python
```

Crie a base e uma conta exclusiva para a aplicação. Execute como administrador
do MySQL e troque as senhas de exemplo:

```sql
CREATE DATABASE oslmeter
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER 'oslmeter_app'@'localhost'
  IDENTIFIED BY 'SUBSTITUA_POR_UMA_SENHA_FORTE';

GRANT SELECT, INSERT, UPDATE, DELETE
  ON oslmeter.*
  TO 'oslmeter_app'@'localhost';
```

Não use `root` na aplicação. Para executar migrações, prefira outra conta
temporária com `CREATE`, `ALTER`, `INDEX` e `DROP`, removendo-a ou revogando
essas permissões após a implantação.

## 4. Configuração por ambiente

Defina uma convenção de variáveis para o futuro adaptador. Estes nomes são uma
proposta e **a classe atual ainda não os consome**:

```dotenv
OSL_DB_ENGINE=mysql
OSL_DB_HOST=127.0.0.1
OSL_DB_PORT=3306
OSL_DB_NAME=oslmeter
OSL_DB_USER=oslmeter_app
OSL_DB_PASSWORD=senha-fornecida-pelo-gerenciador-de-segredos
OSL_DB_SSL_CA=C:\certificados\mysql-ca.pem
```

Não grave `.env`, senha, chave privada ou certificado de cliente no Git. Em
desenvolvimento, use variáveis de sessão; em produção, use o gerenciador de
segredos do provedor ou do Windows.

Exemplo de conexão local no backend:

```python
import os
import mysql.connector

connection = mysql.connector.connect(
    host=os.environ["OSL_DB_HOST"],
    port=int(os.getenv("OSL_DB_PORT", "3306")),
    database=os.environ["OSL_DB_NAME"],
    user=os.environ["OSL_DB_USER"],
    password=os.environ["OSL_DB_PASSWORD"],
    connection_timeout=10,
    autocommit=False,
)
```

## 5. MySQL na nuvem

No serviço gerenciado escolhido:

1. crie uma instância MySQL 8.4 e uma base `oslmeter`;
2. permita a porta 3306 somente para o IP ou rede privada do computador/servidor
   que executa o backend;
3. baixe o certificado CA do provedor;
4. exija TLS e valide o certificado e o nome do servidor;
5. habilite backups automáticos, retenção e restauração para um ponto no tempo;
6. configure monitoramento de conexões, armazenamento e consultas lentas.

Exemplo de conexão TLS:

```python
connection = mysql.connector.connect(
    host=os.environ["OSL_DB_HOST"],
    port=int(os.getenv("OSL_DB_PORT", "3306")),
    database=os.environ["OSL_DB_NAME"],
    user=os.environ["OSL_DB_USER"],
    password=os.environ["OSL_DB_PASSWORD"],
    ssl_ca=os.environ["OSL_DB_SSL_CA"],
    ssl_verify_cert=True,
    ssl_verify_identity=True,
    connection_timeout=10,
    autocommit=False,
)
```

Restrinja também a conta ao host da aplicação sempre que possível:

```sql
CREATE USER 'oslmeter_app'@'IP_OU_HOST_DA_APLICACAO'
  IDENTIFIED BY 'SUBSTITUA_POR_UMA_SENHA_FORTE'
  REQUIRE SSL;

GRANT SELECT, INSERT, UPDATE, DELETE
  ON oslmeter.*
  TO 'oslmeter_app'@'IP_OU_HOST_DA_APLICACAO';
```

Evite `'oslmeter_app'@'%'`: isso permite tentativa de conexão a partir de
qualquer origem autorizada pela rede.

## 6. Dois tipos diferentes de usuário

O sistema passa a ter dois conceitos:

- **conta do MySQL**: autentica o backend no servidor, criada com `CREATE USER`
  e autorizada com `GRANT`;
- **usuário do OSLMeter**: autentica uma pessoa na aplicação e é armazenado na
  tabela `users`.

Nunca crie uma conta MySQL para cada operador da interface.

Os usuários da aplicação usam PBKDF2-HMAC-SHA256 com salt aleatório e 310.000
iterações. Nunca insira senha em texto puro. Após criar a tabela `users` na
migração MySQL, um utilitário administrativo pode cadastrar um operador assim:

```python
from datetime import datetime, timezone
from getpass import getpass
import hashlib
import os
import secrets
import mysql.connector

username = input("Novo usuário: ").strip().lower()
password = getpass("Nova senha: ")
salt = secrets.token_bytes(16)
iterations = 310_000
password_hash = hashlib.pbkdf2_hmac(
    "sha256",
    password.encode("utf-8"),
    salt,
    iterations,
).hex()
now = datetime.now(timezone.utc).isoformat()

connection = mysql.connector.connect(
    host=os.environ["OSL_DB_HOST"],
    port=int(os.getenv("OSL_DB_PORT", "3306")),
    database=os.environ["OSL_DB_NAME"],
    user=os.environ["OSL_DB_USER"],
    password=os.environ["OSL_DB_PASSWORD"],
)
cursor = connection.cursor()
cursor.execute(
    """
    INSERT INTO users(
      username, password_hash, salt, iterations, active,
      must_change_password, created_at, updated_at
    ) VALUES(%s, %s, %s, %s, 1, 1, %s, %s)
    """,
    (username, password_hash, salt.hex(), iterations, now, now),
)
connection.commit()
cursor.close()
connection.close()
```

Esse utilitário deve rodar apenas em ambiente administrativo. A evolução ideal
é adicionar métodos protegidos para criar, desativar e redefinir senhas, com
registro no `audit_log`, política de senha e troca obrigatória no primeiro
acesso.

## 7. Migração dos dados existentes

Antes de migrar:

1. pare novas leituras;
2. gere e teste um backup SQLite;
3. aplique o schema MySQL versionado;
4. copie as tabelas em uma transação ou janela de manutenção;
5. preserve IDs, timestamps UTC, hashes e salts;
6. compare a contagem e amostras de cada tabela;
7. execute os testes do backend usando MySQL;
8. mantenha o SQLite original somente para rollback controlado.

Não sincronize SQLite e MySQL por cópia de arquivo. Se o produto precisar
funcionar offline e sincronizar depois, implemente uma fila de operações com
IDs idempotentes, estado de sincronização e tratamento explícito de conflitos.

## 8. Checklist de produção

- conta de execução com menor privilégio;
- TLS com verificação de certificado e identidade;
- segredos fora do repositório e dos logs;
- pool de conexões pequeno e timeouts definidos;
- transações e rollback em toda operação composta;
- backups automáticos com restauração testada;
- migrações versionadas e reversão planejada;
- auditoria de login e operações administrativas;
- alertas de indisponibilidade, espaço e latência;
- nenhuma conexão direta ao banco pelo renderer.

## Referências oficiais

- [MySQL Connector/Python: conexão](https://dev.mysql.com/doc/connector-python/en/connector-python-connecting.html)
- [Argumentos de conexão e TLS](https://dev.mysql.com/doc/connectors/en/connector-python-connectargs.html)
- [CREATE DATABASE](https://dev.mysql.com/doc/refman/8.4/en/create-database.html)
- [CREATE USER](https://dev.mysql.com/doc/refman/8.4/en/create-user.html)
- [GRANT](https://dev.mysql.com/doc/refman/8.4/en/grant.html)
- [Conexões criptografadas](https://dev.mysql.com/doc/refman/8.4/en/using-encrypted-connections.html)
