# Sistema de Gerenciamento de Chamados de Suporte (API REST — Trabalho 02)

API REST desenvolvida com **Java 25, Spring Boot 4, Spring Data JPA e PostgreSQL** para o gerenciamento completo de chamados de suporte técnico interno (`SupportTicket`), evoluindo o **Trabalho 01** com persistência permanente em banco de dados PostgreSQL containerizado via Docker, operações completas de CRUD (`GET`, `POST`, `PUT`, `DELETE`), camada de **DTOs** com Java `record`, validação de dados de entrada e tratamento global de exceções.

---

## Sumário

1. [Arquitetura e Fundamentos Teóricos](#1-arquitetura-e-fundamentos-teóricos)
   - [1.1. Alterações realizadas em relação ao Trabalho 01](#11-alterações-realizadas-em-relação-ao-trabalho-01)
   - [1.2. Como o Spring Data JPA e o Repository substituíram o armazenamento em memória](#12-como-o-spring-data-jpa-e-o-repository-substituíram-o-armazenamento-em-memória)
   - [1.3. Como funciona a persistência dos chamados no PostgreSQL](#13-como-funciona-a-persistência-dos-chamados-no-postgresql)
   - [1.4. Qual é a diferença entre Entidade JPA e DTO](#14-qual-é-a-diferença-entre-entidade-jpa-e-dto)
   - [1.5. Como funcionam as operações de atualização e exclusão](#15-como-funcionam-as-operações-de-atualização-e-exclusão)
2. [Modelo de Dados, DTOs e Endpoints](#2-modelo-de-dados-dtos-e-endpoints)
3. [Evidências de Testes no Postman e Persistência](#3-evidências-de-testes-no-postman-e-persistência)
4. [Como Configurar e Executar a Aplicação e o Banco de Dados](#4-como-configurar-e-executar-a-aplicação-e-o-banco-de-dados)

---

## 1. Arquitetura e Fundamentos Teóricos

### 1.1. Alterações realizadas em relação ao Trabalho 01

Em relação à primeira versão do projeto, foram aplicadas as seguintes evoluções arquiteturais e funcionais:

- **Persistência permanente com PostgreSQL + Docker:** substituição do armazenamento volátil em memória (H2) pelo **PostgreSQL 17**, configurado com driver `org.postgresql:postgresql` no `pom.xml`, perfil `dev` em `application-dev.yaml` (usando variáveis de ambiente com valores padrão locais) e container gerenciado via `docker-compose.yaml` com volume persistente.
- **CRUD completo:** manutenção dos **8 endpoints** originais do Trabalho 01 e implementação das novas operações **`PUT /chamados/{id}`** (atualização) e **`DELETE /chamados/{id}`** (exclusão).
- **Camada de DTOs (`dtos`):** introdução de `SupportTicketRequestDTO` e `SupportTicketResponseDTO` implementados com `record` do Java, removendo anotações de JSON (`@JsonAlias`) da entidade JPA `SupportTicket` e desacoplando o `SupportTicketController` da camada de persistência.
- **Validação de entrada (Bean Validation):** inclusão do `spring-boot-starter-validation` e uso de `@Valid`, `@NotBlank` e `@NotNull` com mensagens personalizadas em português no `SupportTicketRequestDTO`.
- **Evolução do tratamento global de exceções (`ResourceExceptionHandler`):** além de `ResourceNotFoundException` (`404`) e `IllegalArgumentException` (`400`), foram adicionados handlers para `HttpMessageNotReadableException` (JSON malformado ou valores inválidos de enum, retornando `400`) e `MethodArgumentNotValidException` (falhas de validação de campos, retornando `400`).
- **Carga inicial idempotente (`DatabaseSeeder`):** a antiga classe `TestConfig` (restrita ao perfil `test`) foi evoluída para `DatabaseSeeder`, que só insere os 10 chamados fictícios caso a tabela esteja vazia (`supportTicketRepository.count() == 0`), evitando duplicações ao reiniciar a aplicação.
- **Refinamentos de boas práticas:** migração da injeção de dependências de atributos (`@Autowired`) para **injeção via construtor** (`@RequiredArgsConstructor` + `private final`), controle transacional com `@Transactional` / `@Transactional(readOnly = true)` e conversão de listas com Java Streams (`SupportTicketResponseDTO::fromEntity`).

---

### 1.2. Como o Spring Data JPA e o Repository substituíram o armazenamento em memória

Em aplicações sem banco de dados, os registros ficam armazenados em estruturas voláteis da JVM (como `List` ou `Map` em RAM ou bancos em memória como o H2), exigindo lógica manual de filtragem e perdendo todos os dados ao encerrar o processo.

Com o **Spring Data JPA**, a interface `SupportTicketRepository` estende `JpaRepository<SupportTicket, Long>`:

- **CRUD automático sem SQL manual:** o Spring gera em tempo de execução toda a implementação padrão de acesso a dados (`findAll`, `findById`, `save`, `getReferenceById`, `existsById`, `deleteById`, `count`), delegando ao **Hibernate** a tradução das operações para comandos SQL executados no banco de dados.
- **Consultas derivadas (*Derived Queries*):** todos os filtros e buscas da API passaram a ser executados diretamente no banco via métodos declarativos no repositório, sem percorrer listas em memória:
  - `findByDepartmentIgnoreCase(String department)`
  - `findByPriority(Priority priority)`
  - `findByTitleContainingIgnoreCase(String title)`
  - `findByPriorityAndStatusNot(Priority priority, Status status)`
  - `countByStatus(Status status)`

---

### 1.3. Como funciona a persistência dos chamados no PostgreSQL

A persistência permanente funciona através da integração de quatro camadas do projeto:

1. **Mapeamento Objeto-Relacional (ORM):** a classe `SupportTicket` é anotada com `@Entity` e `@Table(name = "support_tickets")`. O identificador utiliza `@Id` e `@GeneratedValue(strategy = GenerationType.IDENTITY)` (geração automática de chaves no PostgreSQL), e os enums `Priority` e `Status` são persistidos de forma legível como texto via `@Enumerated(EnumType.STRING)`.
2. **Conexão JDBC e Pool de Conexões:** o driver `org.postgresql.Driver` conecta a aplicação ao banco configurado em `application-prod.yaml` (`jdbc:postgresql://localhost:5433/postgres` por padrão, sobrescrevível pelas variáveis de ambiente `DB_URL`, `DB_USER` e `DB_PASSWORD`), utilizando o pool **HikariCP**.
3. **Preservação de Schema e Dados (`ddl-auto: update`):** o Hibernate cria e sincroniza a tabela `support_tickets` automaticamente sem apagar os dados existentes quando a aplicação é reiniciada. Em conjunto, o `DatabaseSeeder` verifica `count() == 0` antes de popular os 10 chamados iniciais, preservando novos cadastros e alterações entre reinícios.
4. **Volume Persistente no Docker:** no `docker-compose.yaml`, o container `postgres:17-alpine` monta o volume nomeado `postgres_data` em `/var/lib/postgresql/data`. Assim, os arquivos físicos do PostgreSQL ficam gravados em disco fora do container — mesmo que a aplicação Spring Boot seja reiniciada ou o container seja parado/recriado (`docker compose down` + `docker compose up -d`), os chamados cadastrados permanecem intactos.

---

### 1.4. Qual é a diferença entre Entidade JPA e DTO

Embora ambos representem informações de um chamado, **Entidade JPA** e **DTO (Data Transfer Object)** possuem responsabilidades distintas:

| Característica | Entidade JPA (`SupportTicket`) | DTO (`SupportTicketRequestDTO` / `SupportTicketResponseDTO`) |
| :--- | :--- | :--- |
| **Responsabilidade** | Representar a tabela `support_tickets` e o estado persistido no banco de dados | Definir o contrato JSON de entrada e saída da API REST |
| **Camadas onde trafega** | `Repository` e `Service` | `Controller` e `Service` |
| **Estrutura em Java** | Classe mutável com anotações JPA (`@Entity`, `@Table`, `@Id`, `@Enumerated`) | `record` imutável do Java com anotações de validação (`@NotBlank`, `@NotNull`) e JSON (`@JsonAlias`) |
| **Controle do `id`** | Possui `@Id` gerenciado pelo banco | Ausente no `SupportTicketRequestDTO` (impedindo o cliente de forjar o ID) e presente no `SupportTicketResponseDTO` |

Com essa separação, o `SupportTicketController` nunca importa nem expõe a entidade `SupportTicket`. A tradução ocorre na camada de serviço (`SupportTicketService`) por meio de `request.toEntity()` na entrada e `SupportTicketResponseDTO.fromEntity(entity)` na saída.

---

### 1.5. Como funcionam as operações de atualização e exclusão

#### Atualização (`PUT /chamados/{id}`)
1. O `SupportTicketController` recebe o `id` pela URL (`@PathVariable Long id`) e o payload validado pelo Bean Validation (`@Valid @RequestBody SupportTicketRequestDTO request`).
2. No `SupportTicketService.update` (anotado com `@Transactional`), o método obtém a referência do registro existente via `repository.getReferenceById(id)`.
3. O método auxiliar `updateData(entity, request)` altera os campos do objeto gerenciado pelo Hibernate (`title`, `requester`, `department`, `priority` e `status`) e executa `repository.save(entity)`, realizando um `UPDATE` sobre o mesmo registro sem criar duplicatas.
4. O serviço converte o resultado para `SupportTicketResponseDTO` e o controller retorna **`200 OK`**.
5. Caso o `id` não exista no banco, a `EntityNotFoundException` é capturada e traduzida para `ResourceNotFoundException`, resultando em **`404 Not Found`** via `ResourceExceptionHandler`.

#### Exclusão (`DELETE /chamados/{id}`)
1. O `SupportTicketController` recebe o `id` pela URL (`@PathVariable Long id`) e delega ao `SupportTicketService.delete`.
2. No serviço (anotado com `@Transactional`), o código valida previamente se o chamado existe com `repository.existsById(id)` — prática essencial no Spring Data JPA moderno, em que `deleteById` não lança exceção para IDs inexistentes.
3. Se o registro não existir, é lançada `ResourceNotFoundException`, devolvendo **`404 Not Found`**.
4. Se existir, `repository.deleteById(id)` remove definitivamente a linha no PostgreSQL e o controller retorna **`204 No Content`** (sem corpo de resposta).

---

## 2. Modelo de Dados, DTOs e Endpoints

### Contrato JSON (`SupportTicketRequestDTO` e `SupportTicketResponseDTO`)

| Campo JSON | Tipo | Aliases na entrada (`@JsonAlias`) | Validação (`RequestDTO`) | Valores Permitidos |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `Long` | *(somente resposta)* | - | Gerado automaticamente pelo PostgreSQL |
| `title` | `String` | `titulo`, `título` | `@NotBlank` | Texto não vazio |
| `requester` | `String` | `solicitante` | `@NotBlank` | Texto não vazio |
| `department` | `String` | `setor`, `departamento` | `@NotBlank` | Texto não vazio (ex.: `Financeiro`, `RH`, `TI`, `Comercial`, `Logística`) |
| `priority` | `Priority` (Enum) | `prioridade` | `@NotNull` | `BAIXA`, `MEDIA`, `ALTA` |
| `status` | `Status` (Enum) | `estado` | Opcional no `POST` (padrão: `ABERTO`) | `ABERTO`, `EM_ANDAMENTO`, `RESOLVIDO` |

### Resumo dos Endpoints

| Método | Endpoint | Descrição | Códigos HTTP |
| :--- | :--- | :--- | :--- |
| `GET` | `/chamados` | Lista todos os chamados cadastrados | `200 OK` |
| `GET` | `/chamados/{id}` | Consulta um chamado específico pelo ID | `200 OK`, `404 Not Found` |
| `GET` | `/chamados/setor?nome={setor}` | Filtra chamados por setor (*case-insensitive*) | `200 OK` |
| `GET` | `/chamados/prioridade?nivel={nivel}` | Filtra chamados por prioridade (*case-insensitive*) | `200 OK`, `400 Bad Request` |
| `GET` | `/chamados/busca?texto={texto}` | Busca chamados cujo título contenha o texto (*case-insensitive*) | `200 OK` |
| `GET` | `/chamados/criticos` | Lista chamados com prioridade `ALTA` e status diferente de `RESOLVIDO` | `200 OK` |
| `GET` | `/chamados/resumo` | Retorna a contagem de chamados por status e o total geral | `200 OK` |
| `POST` | `/chamados` | Cadastra um novo chamado no PostgreSQL | `201 Created`, `400 Bad Request` |
| `PUT` | `/chamados/{id}` | Atualiza os dados de um chamado existente | `200 OK`, `400 Bad Request`, `404 Not Found` |
| `DELETE` | `/chamados/{id}` | Remove um chamado do banco de dados | `204 No Content`, `404 Not Found` |

---

## 3. Evidências de Testes no Postman e Persistência

Abaixo estão documentadas as evidências executadas contra o banco **PostgreSQL** em Docker, contemplando todas as operações CRUD, filtros, cenários de erro (`400` e `404`) e a comprovação de persistência após reinício da aplicação.

---

### Teste 1: Listar todos os chamados (`GET /chamados`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON (trecho exibido):**
  ```json
  [
    {
      "id": 8,
      "title": "Sistema ERP travando na emissão de nota",
      "requester": "Lucas Martins",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "RESOLVIDO"
    },
    {
      "id": 9,
      "title": "Atualização de antivírus nas máquinas",
      "requester": "Diego Rocha",
      "department": "TI",
      "priority": "MEDIA",
      "status": "RESOLVIDO"
    },
    {
      "id": 10,
      "title": "Configuração de VPN para acesso remoto",
      "requester": "Camila Ferreira",
      "department": "Comercial",
      "priority": "MEDIA",
      "status": "EM_ANDAMENTO"
    }
  ]
  ```
- **Explicação:** Consulta todos os chamados persistidos na tabela `support_tickets` do PostgreSQL via `SupportTicketRepository.findAll()`, convertidos para `SupportTicketResponseDTO`, confirmando os 10 chamados fictícios cadastrados pelo `DatabaseSeeder`.

![Teste 1 - GET /chamados](docs/screenshots/01-get-chamados.png)

---

### Teste 2: Consultar chamado por ID existente (`GET /chamados/3`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/3
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  {
    "id": 3,
    "title": "Troca de mouse com defeito",
    "requester": "Marcos Oliveira",
    "department": "Comercial",
    "priority": "BAIXA",
    "status": "RESOLVIDO"
  }
  ```
- **Explicação:** Localiza o chamado de ID `3` no PostgreSQL via `findById(3L)` e retorna o `SupportTicketResponseDTO` correspondente com status `200 OK`.

![Teste 2 - GET /chamados/3](docs/screenshots/02-get-chamado-id-3.png)

---

### Teste 3: Consultar chamado por ID inexistente (`GET /chamados/14`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/14
  ```
- **Código HTTP:** `404 Not Found`
- **Resposta JSON:**
  ```json
  {
    "timestamp": "2026-12-07T17:10:44Z",
    "status": 404,
    "error": "Recurso não encontrado",
    "message": "Id 14 não encontrado",
    "path": "/chamados/14"
  }
  ```
- **Explicação:** Ao buscar um ID inexistente (`14`), o serviço lança `ResourceNotFoundException`, capturada pelo `ResourceExceptionHandler`, devolvendo `404 Not Found` no formato `StandardError`.

![Teste 3 - GET /chamados/14 (404 Not Found)](docs/screenshots/03-get-chamado-id-14-404.png)

---

### Teste 4: Filtrar por setor (`GET /chamados/setor?nome=financeiro`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/setor?nome=financeiro
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  [
    {
      "id": 1,
      "title": "Impressora não imprime boletos",
      "requester": "Carlos Silva",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "ABERTO"
    },
    {
      "id": 5,
      "title": "Instalação de pacote Office",
      "requester": "Fernanda Costa",
      "department": "Financeiro",
      "priority": "MEDIA",
      "status": "EM_ANDAMENTO"
    },
    {
      "id": 8,
      "title": "Sistema ERP travando na emissão de nota",
      "requester": "Lucas Martins",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "RESOLVIDO"
    }
  ]
  ```
- **Explicação:** Executa a consulta derivada `findByDepartmentIgnoreCase("financeiro")` diretamente no banco, retornando os três chamados do setor `Financeiro` independentemente de maiúsculas/minúsculas.

![Teste 4 - GET /chamados/setor?nome=financeiro](docs/screenshots/04-get-setor-financeiro.png)

---

### Teste 5: Filtrar por prioridade válida (`GET /chamados/prioridade?nivel=alta`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/prioridade?nivel=alta
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  [
    {
      "id": 1,
      "title": "Impressora não imprime boletos",
      "requester": "Carlos Silva",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "ABERTO"
    },
    {
      "id": 2,
      "title": "Erro ao fechar folha de pagamento",
      "requester": "Ana Souza",
      "department": "RH",
      "priority": "ALTA",
      "status": "EM_ANDAMENTO"
    },
    {
      "id": 4,
      "title": "Queda de conexão com o servidor principal",
      "requester": "Roberto Lima",
      "department": "TI",
      "priority": "ALTA",
      "status": "ABERTO"
    },
    {
      "id": 8,
      "title": "Sistema ERP travando na emissão de nota",
      "requester": "Lucas Martins",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "RESOLVIDO"
    }
  ]
  ```
- **Explicação:** Converte o parâmetro `nivel=alta` para o enum `Priority.ALTA` e consulta `findByPriority(Priority.ALTA)`, retornando todos os chamados de prioridade alta.

![Teste 5 - GET /chamados/prioridade?nivel=alta](docs/screenshots/05-get-prioridade-alta.png)

---

### Teste 6: Filtrar por prioridade inválida (`GET /chamados/prioridade?nivel=baixissima`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/prioridade?nivel=baixissima
  ```
- **Código HTTP:** `400 Bad Request`
- **Resposta JSON:**
  ```json
  {
    "timestamp": "2026-12-07T17:15:34Z",
    "status": 400,
    "error": "Argumento inválido",
    "message": "Prioridade inválida: baixissima",
    "path": "/chamados/prioridade"
  }
  ```
- **Explicação:** Quando o valor informado não corresponde a nenhuma constante do enum `Priority`, o serviço lança `IllegalArgumentException` e a API devolve `400 Bad Request` com mensagem clara.

![Teste 6 - GET /chamados/prioridade?nivel=baixissima (400 Bad Request)](docs/screenshots/06-get-prioridade-invalida-400.png)

---

### Teste 7: Buscar pelo título (`GET /chamados/busca?texto=impressora`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/busca?texto=impressora
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  [
    {
      "id": 1,
      "title": "Impressora não imprime boletos",
      "requester": "Carlos Silva",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "ABERTO"
    },
    {
      "id": 6,
      "title": "Impressora sem toner no andar térreo",
      "requester": "Juliana Mendes",
      "department": "Logística",
      "priority": "MEDIA",
      "status": "ABERTO"
    }
  ]
  ```
- **Explicação:** Utiliza `findByTitleContainingIgnoreCase("impressora")` para retornar todos os chamados cujo título contém a palavra pesquisada.

![Teste 7 - GET /chamados/busca?texto=impressora](docs/screenshots/07-get-busca-impressora.png)

---

### Teste 8: Listar chamados críticos (`GET /chamados/criticos`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/criticos
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  [
    {
      "id": 1,
      "title": "Impressora não imprime boletos",
      "requester": "Carlos Silva",
      "department": "Financeiro",
      "priority": "ALTA",
      "status": "ABERTO"
    },
    {
      "id": 2,
      "title": "Erro ao fechar folha de pagamento",
      "requester": "Ana Souza",
      "department": "RH",
      "priority": "ALTA",
      "status": "EM_ANDAMENTO"
    },
    {
      "id": 4,
      "title": "Queda de conexão com o servidor principal",
      "requester": "Roberto Lima",
      "department": "TI",
      "priority": "ALTA",
      "status": "ABERTO"
    }
  ]
  ```
- **Explicação:** Consulta `findByPriorityAndStatusNot(Priority.ALTA, Status.RESOLVIDO)`, retornando apenas chamados críticos ainda pendentes (excluindo o chamado de ID `8`, que já está `RESOLVIDO`).

![Teste 8 - GET /chamados/criticos](docs/screenshots/08-get-criticos.png)

---

### Teste 9: Resumo quantitativo por status (`GET /chamados/resumo`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/resumo
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  {
    "abertos": 4,
    "emAndamento": 3,
    "resolvidos": 3,
    "total": 10
  }
  ```
- **Explicação:** Contabiliza diretamente no PostgreSQL via `countByStatus(...)` e `count()`, preservando a ordem das chaves com `LinkedHashMap`.

![Teste 9 - GET /chamados/resumo](docs/screenshots/09-get-resumo.png)

---

### Teste 10: Cadastrar um novo chamado (`POST /chamados`)

- **Requisição:**
  ```http
  POST http://localhost:8080/chamados
  Content-Type: application/json
  ```
  ```json
  {
    "título": "Ramal do RH não funciona",
    "solicitante": "Samuel da Costa",
    "setor": "RH",
    "prioridade": "MEDIA",
    "estado": "RESOLVIDO"
  }
  ```
- **Código HTTP:** `201 Created`
- **Resposta JSON:**
  ```json
  {
    "id": 11,
    "title": "Ramal do RH não funciona",
    "requester": "Samuel da Costa",
    "department": "RH",
    "priority": "MEDIA",
    "status": "RESOLVIDO"
  }
  ```
- **Explicação:** Recebe o payload em português via `@JsonAlias` no `SupportTicketRequestDTO`, valida os campos com `@Valid`, persiste o novo chamado no PostgreSQL gerando o `id: 11` e retorna `201 Created` com cabeçalho `Location` e o `SupportTicketResponseDTO`.

![Teste 10 - POST /chamados (201 Created)](docs/screenshots/10-post-chamado-201.png)

---

### Teste 11: Validação de cadastro com campo obrigatório nulo (`POST /chamados`)

- **Requisição:**
  ```http
  POST http://localhost:8080/chamados
  Content-Type: application/json
  ```
  ```json
  {
    "título": "Ramal do RH não funciona",
    "solicitante": "Samuel da Costa",
    "setor": "RH",
    "prioridade": null,
    "estado": "RESOLVIDO"
  }
  ```
- **Código HTTP:** `400 Bad Request`
- **Resposta JSON:**
  ```json
  {
    "timestamp": "2026-12-07T17:21:55Z",
    "status": 400,
    "error": "Argumento não válido",
    "message": "A prioridade não pode ser nula!",
    "path": "/chamados"
  }
  ```
- **Explicação:** Comprova o funcionamento do Bean Validation (`@Valid` + `@NotNull`) no `SupportTicketRequestDTO` e o tratamento de `MethodArgumentNotValidException` no `ResourceExceptionHandler`.

![Teste 11 - POST /chamados inválido (400 Bad Request)](docs/screenshots/11-post-chamado-invalido-400.png)

---

### Evidência de Persistência após Reinício da Aplicação (Vídeo)

Para comprovar o requisito de persistência permanente no PostgreSQL, foi gravado um vídeo demonstrando o ciclo completo: após cadastrar o chamado de ID `11`, a aplicação Spring Boot é encerrada e reiniciada; ao consultar novamente a API, o chamado cadastrado continua disponível no banco de dados e os 10 chamados iniciais do `DatabaseSeeder` não são duplicados.

- **Arquivo de vídeo:** [Assistir/baixar gravação de tela (`persistencia-apos-reinicio.mp4`)](docs/screenrecordings/persistencia-apos-reinicio.mp4)

---

### Teste 12: Atualizar um chamado existente (`PUT /chamados/11`)

- **Requisição:**
  ```http
  PUT http://localhost:8080/chamados/11
  Content-Type: application/json
  ```
  ```json
  {
    "title": "Ramal do RH não funciona",
    "requester": "Samuel da Costa",
    "department": "RH",
    "priority": "ALTA",
    "status": "EM_ANDAMENTO"
  }
  ```
- **Código HTTP:** `200 OK`
- **Resposta JSON:**
  ```json
  {
    "id": 11,
    "title": "Ramal do RH não funciona",
    "requester": "Samuel da Costa",
    "department": "RH",
    "priority": "ALTA",
    "status": "EM_ANDAMENTO"
  }
  ```
- **Explicação:** Atualiza o chamado existente de ID `11` (alterando `priority` de `MEDIA` para `ALTA` e `status` de `RESOLVIDO` para `EM_ANDAMENTO`) sem criar um novo registro no banco, retornando `200 OK` com o objeto atualizado.

![Teste 12 - PUT /chamados/11 (200 OK)](docs/screenshots/12-put-chamado-id-11-200.png)

---

### Teste 13: Atualizar chamado com ID inexistente (`PUT /chamados/16`)

- **Requisição:**
  ```http
  PUT http://localhost:8080/chamados/16
  Content-Type: application/json
  ```
  ```json
  {
    "title": "Ramal do RH não funciona",
    "requester": "Samuel da Costa",
    "department": "RH",
    "priority": "ALTA",
    "status": "EM_ANDAMENTO"
  }
  ```
- **Código HTTP:** `404 Not Found`
- **Resposta JSON:**
  ```json
  {
    "timestamp": "2026-12-07T17:33:27Z",
    "status": 404,
    "error": "Recurso não encontrado",
    "message": "Id 16 não encontrado",
    "path": "/chamados/16"
  }
  ```
- **Explicação:** Ao tentar atualizar o ID inexistente `16`, o serviço captura `EntityNotFoundException`, lança `ResourceNotFoundException` e retorna `404 Not Found`.

![Teste 13 - PUT /chamados/16 (404 Not Found)](docs/screenshots/13-put-chamado-id-16-404.png)

---

### Teste 14: Excluir um chamado existente (`DELETE /chamados/11`)

- **Requisição:**
  ```http
  DELETE http://localhost:8080/chamados/11
  ```
- **Código HTTP:** `204 No Content`
- **Resposta JSON:** *(sem corpo na resposta, conforme especificação HTTP para `204 No Content`)*
- **Explicação:** Verifica a existência do chamado de ID `11` via `existsById(11L)`, exclui o registro no PostgreSQL com `deleteById(11L)` e responde `204 No Content`.

![Teste 14 - DELETE /chamados/11 (204 No Content)](docs/screenshots/14-delete-chamado-id-11-204.png)

---

### Teste 15: Confirmar exclusão consultando o ID removido (`GET /chamados/11`)

- **Requisição:**
  ```http
  GET http://localhost:8080/chamados/11
  ```
- **Código HTTP:** `404 Not Found`
- **Resposta JSON:**
  ```json
  {
    "timestamp": "2026-12-07T17:35:33Z",
    "status": 404,
    "error": "Recurso não encontrado",
    "message": "Id 11 não encontrado",
    "path": "/chamados/11"
  }
  ```
- **Explicação:** Confirma que o chamado de ID `11` foi efetivamente removido do PostgreSQL, passando a retornar `404 Not Found` em consultas subsequentes.

![Teste 15 - GET /chamados/11 após DELETE (404 Not Found)](docs/screenshots/15-get-chamado-id-11-pos-delete-404.png)

---

## 4. Como Configurar e Executar a Aplicação e o Banco de Dados

### Pré-requisitos
- **Java 25**
- **Docker** e **Docker Compose** (para subir o banco PostgreSQL sem necessidade de configuração manual no pgAdmin)
- **Maven** (ou o wrapper `./mvnw` / `mvnw.cmd` incluso no projeto)

### Passo a passo

1. **Clone o repositório e acesse a pasta do projeto:**
   ```bash
   git clone <url-do-repositorio>
   cd trabalho01
   ```

2. **Suba o banco de dados PostgreSQL via Docker Compose:**
   ```bash
   docker compose up -d
   ```
   O container `trabalho-02` (`postgres:17-alpine`) será iniciado na porta **`5433`** (mapeada para `5432` interna, evitando conflitos com instalações locais do PostgreSQL) com volume persistente `postgres_data`. Você pode confirmar que o banco está pronto com:
   ```bash
   docker ps
   ```
   *(Aguarde o status aparecer como `healthy`.)*

3. **Configuração de variáveis de ambiente (opcional):**
   O perfil ativo em `src/main/resources/application.yaml` é `prod` (`application-prod.yaml`), já configurado com valores padrão compatíveis com o `docker-compose.yaml`:

   | Variável | Valor padrão |
   | :--- | :--- |
   | `DB_URL` | `jdbc:postgresql://localhost:5433/postgres` |
   | `DB_USER` | `postgres` |
   | `DB_PASSWORD` | `postgres` |

   Caso queira apontar para outro servidor PostgreSQL, basta definir essas variáveis de ambiente antes de iniciar a aplicação.

4. **Execute a aplicação Spring Boot:**
   - Pelo terminal (Linux/macOS):
     ```bash
     ./mvnw spring-boot:run
     ```
   - Pelo terminal (Windows PowerShell):
     ```powershell
     .\mvnw.cmd spring-boot:run
     ```
   - Ou diretamente pelo **IntelliJ IDEA**, executando a classe `Trabalho01Application`.

5. **Acesse a API:**
   ```text
   http://localhost:8080/chamados
   ```
   Na primeira execução com o banco vazio, o `DatabaseSeeder` cadastrará automaticamente os **10 chamados fictícios** de demonstração.

### Comandos úteis do Docker
- **Parar o banco preservando os dados:**
  ```bash
  docker compose stop
  ```
- **Remover o container preservando o volume de dados:**
  ```bash
  docker compose down
  ```
- **Resetar o banco do zero (remove o container e apaga o volume `postgres_data`):**
  ```bash
  docker compose down -v
  ```
