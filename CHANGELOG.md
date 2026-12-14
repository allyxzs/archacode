# Changelog

## 1.1.0 — 2026-12-14

Super update: o backend **nunca tinha compilado** (erro de generics no
`GraphRepository`), os analisadores não eram beans do Spring (a aplicação não
subiria), a senha do Neo4j estava fora da indentação no `application.yml`
(nunca era lida) e os detectores eram decorativos. Agora escava de verdade.

### Corrigido
- Backend compila e o contexto Spring sobe (`@Component` nos analisadores).
- `application.yml`: senha sob `spring.neo4j.authentication`, tudo por
  variáveis de ambiente; erros sem stack trace.
- FQCN de tipo aninhado (`com.acme.Pedido.Item`, antes colidia com
  `com.acme.Item`); anotações viram tipo; sobrecargas têm ids distintos
  (`buscar(String)` × `buscar(int)`); mesma classe em main/test não colide.
- Complexidade ciclomática = 1 + decisões (inclui `&&`/`||`, for-each e casos
  de switch); decisões de classe local/anônima não inflam o método externo.
- `target/`, `build/`, `node_modules/` e afins fora da varredura; arquivo
  quebrado é reportado com mensagem, não ignorado em silêncio.
- Código morto: antes o controller passava lista vazia e marcava tudo como
  vivo; o detector tratava `runAll`/`testamento` como entry points por
  prefixo. Agora é alcançabilidade desde entry points reais, com confiança.
- Duplicação: a impressão digital incluía o FQCN, então **nunca** havia
  grupo duplicado. Agora é clone estrutural tipo-2 por corpo de método.
- Relatório devolvia zeros e lista vazia; grafo compartilhava nós entre
  projetos e acumulava tipos fantasmas; projeto desconhecido devolvia grafo
  vazio em vez de 404; `rootPath` inválido/JSON quebrado/Neo4j fora viraram
  400/400/503 em JSON.
- Frontend: severidade desconhecida quebrava a tela; overflow horizontal no
  mobile; grafo aglomerado; nós agora são focáveis e operáveis por teclado.

### Novo
- Extração real de chamadas entre métodos (desambiguação por escopo;
  ambíguas contadas, nunca inventadas) e dependências entre tipos
  (import/herança/campo/parâmetro/retorno/criação/chamada).
- `BytecodeScanner` com ASM de verdade sobre os `.class` do projeto.
- CLI `--analyze <caminho>` sem Spring/Neo4j, mesmo JSON da API.
- Grafo isolado por projeto, id determinístico por caminho, substituição na
  reanálise e escrita em lotes UNWIND.
- Índice de dívida com fórmula única documentada; sugestões com severidade
  (classe/método quente, acoplamento, duplicação, código morto).
- Interface "sítio de escavação" (areia/terracota/tinta, sem fontes
  externas): filtros por busca/pacote/tipo, detalhe do tipo com métodos,
  painéis de mortos/duplicações/falhas de parse e exportação Markdown/JSON.
- `make verify`, Dockerfile do backend (multi-stage, sem root, healthcheck),
  compose só em localhost com healthcheck, LICENSE MIT.
- Dependências: Spring Boot 3.4.2 → 3.5.16, JavaParser 3.26.3 → 3.28.2,
  ASM 9.7 → 9.11.1, React 18 → 19.3, Vite 5 → 8.4, lockfile do frontend.
- Testes: 24 no backend (antes zero) e 9 no frontend (antes zero).

## 1.0.0

- MVP inicial: análise JavaParser, grafo Neo4j e visualização React com
  dados demonstrativos (não compilava; ver 1.1.0).
