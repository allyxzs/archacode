# ArchaCode — arqueólogo de código-fonte Java

[![CI](https://github.com/allyxzs/archacode/actions/workflows/ci.yml/badge.svg)](https://github.com/allyxzs/archacode/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-9a4a1f)
![Spring Boot 3.5](https://img.shields.io/badge/Spring%20Boot-3.5-2e6f6a)
![React 19](https://img.shields.io/badge/React-19-6d4c7d)
![versão 1.1.0](https://img.shields.io/badge/vers%C3%A3o-1.1.0-b98a1d)
![licença MIT](https://img.shields.io/badge/licen%C3%A7a-MIT-3f7a3a)

Quem herda um sistema Java antigo gasta semanas lendo código para descobrir o que ele faz: quem chama este método? O que acontece se eu remover esta classe? Onde estão os pontos frágeis? O ArchaCode escava o projeto, reconstrói a arquitetura como um grafo consultável no Neo4j e apresenta o mapa com sinais de complexidade, código morto, duplicações e dívida técnica.

![ArchaCode — mapa do sítio e achados da escavação](docs/assets/cover.png)

![Demonstração: selecionar tipo, filtrar por pacote e buscar](docs/assets/demo.gif)

## O que a escavação encontra

- **Mapa de tipos** — classes, interfaces, enums, records e anotações (incluindo tipos aninhados com FQCN correto, ex.: `com.acme.Pedido.Item`), com complexidade, linhas, pacote e caminho do fonte.
- **Chamadas reais entre métodos** — resolvidas por nome/aridade com desambiguação por escopo (`this`, tipo estático, variável/campo tipado). Chamada ambígua **não** vira aresta inventada: é contada à parte.
- **Dependências entre tipos** — import, herança, campo, parâmetro, retorno, criação e chamada, cada uma com contagem.
- **Provável código morto por alcançabilidade** — sem caminho de chamadas desde um ponto de entrada (`main`, handlers anotados como `@GetMapping`/`@Test`/`@Scheduled`, contratos de interface, construtores). Recursão sozinha não salva; método privado inalcançável tem confiança alta, público tem média (pode ser API/reflexão). Em biblioteca sem entry points, a superfície pública é a raiz.
- **Duplicações estruturais (clone tipo-2)** — corpos idênticos com identificadores e literais abstraídos, acima de um limiar mínimo (getters e construtores ficam fora).
- **Bytecode de verdade (ASM)** — varre os `.class` compilados e extrai dependências reais (superclasse, interfaces, assinaturas, donos de invocações); referências externas são contadas separadas.
- **Índice de dívida 0–100** com fórmula única e documentada (complexidade média, pico, fração de mortos, duplicações), pontos quentes e sugestões ordenadas por severidade.
- **Camadas ilegíveis visíveis** — arquivo com erro de parse aparece na resposta e na tela, nunca some em silêncio. Pastas de build (`target/`, `build/`, `node_modules/`…) ficam fora da varredura.

![Tipo selecionado com métodos e provável código morto](docs/assets/mapa.png)

![Achados, código morto com confiança e duplicações](docs/assets/achados.png)

## Como rodar

Pré-requisitos: JDK 21, Maven 3.9+, Node.js 20+, Docker (para o Neo4j).

```bash
docker compose up -d                 # Neo4j em 127.0.0.1:7474/7687
cd backend && mvn spring-boot:run    # API em http://localhost:8080
cd frontend && npm ci && npm run dev # interface em http://localhost:5173
```

A tela abre com uma **escavação demonstrativa rotulada** para navegar sem backend. Informe o caminho local de um projeto Java e clique em **Iniciar escavação** para analisar um projeto real. Dá para filtrar o mapa por busca/pacote/tipo, clicar num tipo para ver seus métodos (mortos riscados) e exportar o relatório em Markdown ou JSON.

### CLI sem banco

```bash
cd backend && mvn package -DskipTests
java -jar target/archacode-api-1.1.0.jar --analyze /caminho/do/projeto
```

Imprime o mesmo JSON da API, sem Spring e sem Neo4j — útil em CI.

![Testes e a CLI escavando o próprio ArchaCode](docs/assets/terminal.png)

## API

| Rota | O que faz |
| --- | --- |
| `POST /api/analyze` `{ "rootPath": "/caminho" }` | Escava, grava o grafo e devolve métricas, mortos, duplicações, sugestões, bytecode e o grafo |
| `GET /api/graph/{projectId}` | Snapshot de nós e arestas do projeto (404 se nunca escavado) |
| `GET /api/report/{projectId}` | Relatório de dívida a partir do grafo persistido (404 se nunca escavado) |

O `projectId` é determinístico (slug + hash do caminho canônico): reanalisar o mesmo projeto **substitui** o grafo anterior, sem tipos fantasmas. Nós são isolados por projeto — dois projetos nunca compartilham nem sobrescrevem nós. A escrita é em lotes `UNWIND`, não uma query por nó. Erros sempre em JSON: 400 para entrada inválida/JSON quebrado, 404 para projeto desconhecido, 503 se o Neo4j estiver fora.

Configuração por ambiente: `NEO4J_URI`, `NEO4J_USERNAME`, `NEO4J_PASSWORD`, `PORT`. O `docker-compose.yml` publica o Neo4j só em `127.0.0.1` e tem healthcheck; `backend/Dockerfile` gera imagem multi-stage sem root.

## Arquitetura

```
archacode/
├── backend/            # Spring Boot 3.5 + JavaParser + ASM + Neo4j
│   └── src/main/java/dev/archacode/api/
│       ├── analysis/   # analisador, detectores, motor, CLI/JSON
│       ├── graph/      # Cypher isolado por projeto, em lotes
│       ├── web/        # controllers + erros em JSON
│       ├── model/      # nós do grafo
│       └── report/     # relatório de dívida
├── frontend/           # React 19 + Vite, identidade "sítio de escavação"
├── docker-compose.yml  # Neo4j para desenvolvimento
└── Makefile            # make verify = testes backend + frontend + build
```

## Verificação

```bash
make verify
```

- Backend: 24 testes JUnit (analisador, detectores, bytecode com classes compiladas de verdade, controllers, contexto Spring subindo).
- Frontend: 9 testes `node --test` da lógica pura + build Vite.
- A CLI escavando o próprio backend: 40 tipos, 247 métodos, 262 chamadas resolvidas, índice de dívida 69,0 — o mapa aponta o próprio `JavaSourceAnalyzer` como ponto quente, como deve ser.

## Limites honestos

- **Sem resolução de símbolos completa**: chamadas são resolvidas por heurísticas de escopo; polimorfismo, reflexão, proxies e frameworks podem esconder chamadas (por isso "provável" código morto, com confiança).
- **Duplicação é por método inteiro**: clone parcial dentro de métodos diferentes não é detectado.
- Chamadas em blocos inicializadores estáticos/de instância não são atribuídas a um método.
- Varredura limitada a 20 mil arquivos `.java` e 20 mil `.class` (truncamento sinalizado na resposta); arquivo-fonte acima de 2 MiB é ignorado e reportado.
- O grafo persistido guarda o resumo e os mortos; duplicações e sugestões completas vivem na resposta da análise (exporte o JSON/Markdown para guardar).
- Docker/Neo4j não foram exercitados no ambiente de desenvolvimento desta versão; a CI compila, testa e builda a imagem, e o contexto Spring sobe sem conectar no banco (driver preguiçoso).

## Roadmap

- Resolução de símbolos com JavaParser Symbol Solver para chamadas polimórficas.
- Duplicação parcial por janela deslizante de instruções.
- Comparativo entre escavações (o que piorou/melhorou desde a última).
- Filtro de camadas por pacote no grafo persistido e exportação GraphML.

## Licença

MIT — veja [LICENSE](LICENSE).
