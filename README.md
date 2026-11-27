# ArchaCode — Arqueólogo de código-fonte

ArchaCode é uma ferramenta para desenvolvedores que assumem projetos Java legados sem compreender sua arquitetura, dependências e regras de negócio. Ela investiga o repositório, reconstrói a estrutura interna como um grafo consultável e apresenta a estrutura em uma interface visual, com sinais de complexidade, código morto, duplicações e dívida técnica.

## O problema

Quem herda um sistema antigo gasta semanas lendo código para descobrir o que ele faz. As perguntas típicas — quem chama este método? o que acontece se eu remover esta classe? onde estão os pontos mais frágeis? — têm resposta espalhada em dezenas de arquivos. O ArchaCode centraliza essas respostas.

## Funcionalidades

O MVP cobre análise de projetos Java, identificação de dependências, mapeamento de chamadas entre métodos, identificação de código potencialmente morto, detecção de duplicações, visualização de arquitetura, análise de complexidade, relatórios de dívida técnica e sugestões de refatoração.

## Arquitetura

- **Backend (Java 21, Spring Boot):** coordena projetos, análises e consultas de grafo. A análise estática usa **JavaParser** (AST de código-fonte: tipos, métodos, complexidade ciclomática aproximada) e **ASM** (varredura de bytecode para dependências reais). Os detectores de código morto, duplicação e o consultor de refatoração são regras puras sobre os modelos extraídos.
- **Neo4j:** grafo com nós `Project`, `Package`, `Type` e `Method`, e arestas `CONTAINS`, `DECLARES`, `CALLS`, `DEPENDS_ON`. Consultas para visualização e relatórios usam Cypher.
- **Frontend (React + Vite):** visualização de arquitetura com simulação de forças (d3-force), painéis de métricas e de dívida técnica, com um conjunto de dados demonstrativo para navegar sem backend.

```
archacode/
├── backend/            # API Spring Boot + analisadores
├── frontend/           # SPA React
├── docker-compose.yml  # Neo4j para desenvolvimento
└── README.md
```

## Como rodar

Pré-requisitos: JDK 21, Maven 3.9+, Node.js 20+, Docker.

1. Suba o grafo: `docker compose up -d` na raiz.
2. Backend: dentro de `backend/`, `mvn spring-boot:run` (porta 8080).
3. Frontend: dentro de `frontend/`, `npm install && npm run dev` (porta 5173, com proxy `/api` para o backend).
4. Abra `http://localhost:5173`. A tela inicial carrega dados demonstrativos; informe um caminho local de projeto Java e clique em **Iniciar escavação** para analisar um projeto real.

A API expõe `POST /api/analyze`, `GET /api/graph/{projectId}` e `GET /api/report/{projectId}`.

## Estrutura de dados

Cada análise registra o projeto no grafo e popula pacotes, tipos e métodos com métricas (complexidade ciclomática aproximada, contagem de linhas). As detecções — código morto por ausência de chamadas, duplicações por impressão digital de blocos, refatorações por limiares de complexidade e tamanho — são determinísticas e reproduzíveis, adequadas para comparação entre execuções.

## Roadmap

- Mapeamento completo de chamadas via `MethodCallExpr` e resolução de símbolos.
- Varredura ASM de `target/classes` para dependências em bytecode.
- Filtro de camadas por pacote e exportação do grafo.
- Relatório comparativo entre versões do mesmo projeto.
