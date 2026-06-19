# Middleware de Integração: Sistema Portuário ↔ Equipamentos (RTGs)

Este é um middleware transacional desenvolvido em **Java 21 com Quarkus**. Ele atua como a "ponte" de comunicação entre o software de gestão portuária e as máquinas físicas do pátio (RTGs), garantindo que comandos industriais sejam executados e registrados sem perda de dados.

## 📌 O que este projeto faz?
Em operações portuárias, sistemas web não conversam diretamente com o hardware das máquinas. Este projeto resolve esse problema: ele recebe ordens via internet (Webhooks/REST), traduz para a linguagem industrial das máquinas (OPC-UA), monitora a execução física e devolve o resultado com entrega garantida.

## ⚙️ Como funciona na prática?

O fluxo principal se divide em 4 passos simples:

1. **A Ordem (Ida):** O sistema portuário envia um comando (ex: "Pesar o contêiner X").
2. **A Trava Lógica:** O middleware verifica no banco de dados se a máquina está livre. Se sim, bloqueia a máquina para essa tarefa e envia o comando para o painel do operador (IHM).
3. **A Execução Física:** O middleware fica "escutando" a máquina. Quando o operador finaliza a pesagem, o sistema captura o peso automaticamente e libera a máquina para a próxima tarefa.
4. **A Entrega Garantida (Volta):** O peso capturado é colocado em uma fila no banco de dados. Um serviço interno tenta enviar esse dado de volta ao sistema portuário. Se a rede cair ou o destino estiver fora do ar, o dado fica a salvo e o sistema tenta novamente de forma automática até conseguir (Outbox Pattern).

---

## 🛠️ Stacks Utilizadas
- **Backend:** Java 21 (Virtual Threads), Quarkus Framework
- **Comunicação Industrial:** Eclipse Milo (OPC-UA)
- **Banco de Dados:** PostgreSQL, Flyway (Versionamento), Hibernate/Panache
- **Padrões:** Outbox Pattern, Mutex (Locks de concorrência)

## 🗄️ Estrutura de Dados
O banco (PostgreSQL) gerencia todo o estado da operação:
- `rtg_config`: IPs e endereços de memória dos equipamentos físicos.
- `ecn4_audit_log`: Histórico imutável de todos os comandos recebidos (auditoria).
- `rtg_active_job`: Controle de concorrência que impede duas tarefas na mesma máquina.
- `n4_weight_outbox`: Fila de resiliência que retém pesagens até a confirmação de recebimento do sistema destino.

---

## 🚀 Como Rodar o Projeto

### Pré-requisitos
- Docker & Docker Compose
- Maven 3.9+
- JDK 21
- Prosys OPC UA Simulation Server (para ambiente de desenvolvimento)

### Execução em Desenvolvimento
1. Inicie o banco de dados:
   ```bash
   docker-compose up -d
   ```
2. Inicie o Prosys e valide o IP/Endpoint.

3. Rode a aplicação (o Flyway criará as tabelas automaticamente):
   ```bash
   ./mvnw quarkus:dev
   ```

### Testando o Ciclo Completo (MOCK Local)
- Para testar a volta dos dados sem depender da API real do N4, a aplicação já possui um simulador embarcado (/mock/api/n4/weights).
1. Mude a tag weighReady para true no Prosys.
2. Acompanhe os logs no terminal: O Listener salvará o peso, o Scheduler fará o envio em menos de 5 segundos, e o MOCK exibirá o JSON formatado no console com a confirmação 200 OK.


### Monitoramento e Health
- **Swagger UI**: http://localhost:8080/q/swagger-ui
- **Health Check**: http://localhost:8080/q/health
- **Métricas/Pulso**: O sistema envia um Heartbeat automático a cada 2 segundos para todos os RTGs ativos.

### Resiliência Implementada
- **Global Exception Handler**: Erros internos são retornados em JSON padronizado, evitando quebras no cliente ECN4.
- **Connection Caching**: Conexões OPC-UA e dicionários de tags são mantidos em memória para evitar sobrecarga no banco.
- **Validation na Borda**: Payloads sem campos obrigatórios são rejeitados antes de iniciar qualquer transação.

