// Escavação demonstrativa no mesmo formato da resposta da API.
// Serve para navegar a interface sem backend — sempre rotulada como demo.

const nodes = [
  { id: 'com.acme.order.OrderService', fqcn: 'com.acme.order.OrderService', name: 'OrderService', kind: 'class', packageName: 'com.acme.order', complexity: 34, lineCount: 412, sourcePath: 'src/main/java/com/acme/order/OrderService.java', methodCount: 9, deadMethodCount: 1 },
  { id: 'com.acme.order.OrderRepository', fqcn: 'com.acme.order.OrderRepository', name: 'OrderRepository', kind: 'interface', packageName: 'com.acme.order', complexity: 6, lineCount: 58, sourcePath: 'src/main/java/com/acme/order/OrderRepository.java', methodCount: 6, deadMethodCount: 0 },
  { id: 'com.acme.order.Order', fqcn: 'com.acme.order.Order', name: 'Order', kind: 'record', packageName: 'com.acme.order', complexity: 3, lineCount: 44, sourcePath: 'src/main/java/com/acme/order/Order.java', methodCount: 2, deadMethodCount: 0 },
  { id: 'com.acme.order.OrderStatus', fqcn: 'com.acme.order.OrderStatus', name: 'OrderStatus', kind: 'enum', packageName: 'com.acme.order', complexity: 2, lineCount: 12, sourcePath: 'src/main/java/com/acme/order/OrderStatus.java', methodCount: 0, deadMethodCount: 0 },
  { id: 'com.acme.billing.PaymentGateway', fqcn: 'com.acme.billing.PaymentGateway', name: 'PaymentGateway', kind: 'interface', packageName: 'com.acme.billing', complexity: 4, lineCount: 22, sourcePath: 'src/main/java/com/acme/billing/PaymentGateway.java', methodCount: 4, deadMethodCount: 0 },
  { id: 'com.acme.billing.PaymentServiceImpl', fqcn: 'com.acme.billing.PaymentServiceImpl', name: 'PaymentServiceImpl', kind: 'class', packageName: 'com.acme.billing', complexity: 27, lineCount: 305, sourcePath: 'src/main/java/com/acme/billing/PaymentServiceImpl.java', methodCount: 7, deadMethodCount: 1 },
  { id: 'com.acme.util.LegacyMapper', fqcn: 'com.acme.util.LegacyMapper', name: 'LegacyMapper', kind: 'class', packageName: 'com.acme.util', complexity: 41, lineCount: 520, sourcePath: 'src/main/java/com/acme/util/LegacyMapper.java', methodCount: 11, deadMethodCount: 2 },
  { id: 'com.acme.util.OrderConverter', fqcn: 'com.acme.util.OrderConverter', name: 'OrderConverter', kind: 'class', packageName: 'com.acme.util', complexity: 18, lineCount: 230, sourcePath: 'src/main/java/com/acme/util/OrderConverter.java', methodCount: 5, deadMethodCount: 0 }
];

const edges = [
  { source: 'com.acme.order.OrderService', target: 'com.acme.order.OrderRepository', kind: 'chamada', count: 6 },
  { source: 'com.acme.order.OrderService', target: 'com.acme.order.Order', kind: 'criacao', count: 3 },
  { source: 'com.acme.order.OrderService', target: 'com.acme.billing.PaymentGateway', kind: 'chamada', count: 2 },
  { source: 'com.acme.order.OrderService', target: 'com.acme.order.OrderStatus', kind: 'campo', count: 1 },
  { source: 'com.acme.billing.PaymentServiceImpl', target: 'com.acme.billing.PaymentGateway', kind: 'heranca', count: 1 },
  { source: 'com.acme.order.OrderRepository', target: 'com.acme.order.Order', kind: 'retorno', count: 4 },
  { source: 'com.acme.util.LegacyMapper', target: 'com.acme.order.Order', kind: 'parametro', count: 5 },
  { source: 'com.acme.billing.PaymentServiceImpl', target: 'com.acme.util.LegacyMapper', kind: 'chamada', count: 1 },
  { source: 'com.acme.util.OrderConverter', target: 'com.acme.order.Order', kind: 'retorno', count: 2 }
];

const methods = [
  { id: 'com.acme.order.OrderService#processarPedido(Order)', typeId: 'com.acme.order.OrderService', typeFqcn: 'com.acme.order.OrderService', name: 'processarPedido', signature: 'processarPedido(Order)', complexity: 17, lineCount: 96, visibility: 'public', entryPoint: true, entryReason: '@PostMapping' },
  { id: 'com.acme.order.OrderService#validarEstoque(Order)', typeId: 'com.acme.order.OrderService', typeFqcn: 'com.acme.order.OrderService', name: 'validarEstoque', signature: 'validarEstoque(Order)', complexity: 6, lineCount: 40, visibility: 'private', entryPoint: false, entryReason: null },
  { id: 'com.acme.order.OrderService#exportarCsvLegado()', typeId: 'com.acme.order.OrderService', typeFqcn: 'com.acme.order.OrderService', name: 'exportarCsvLegado', signature: 'exportarCsvLegado()', complexity: 4, lineCount: 33, visibility: 'private', entryPoint: false, entryReason: null },
  { id: 'com.acme.util.LegacyMapper#paraDto(Order)', typeId: 'com.acme.util.LegacyMapper', typeFqcn: 'com.acme.util.LegacyMapper', name: 'paraDto', signature: 'paraDto(Order)', complexity: 12, lineCount: 88, visibility: 'public', entryPoint: false, entryReason: null },
  { id: 'com.acme.util.LegacyMapper#paraXmlAntigo(Order)', typeId: 'com.acme.util.LegacyMapper', typeFqcn: 'com.acme.util.LegacyMapper', name: 'paraXmlAntigo', signature: 'paraXmlAntigo(Order)', complexity: 8, lineCount: 61, visibility: 'private', entryPoint: false, entryReason: null },
  { id: 'com.acme.billing.PaymentServiceImpl#cobrar(Order)', typeId: 'com.acme.billing.PaymentServiceImpl', typeFqcn: 'com.acme.billing.PaymentServiceImpl', name: 'cobrar', signature: 'cobrar(Order)', complexity: 11, lineCount: 74, visibility: 'public', entryPoint: false, entryReason: null },
  { id: 'com.acme.billing.PaymentServiceImpl#validarCartao(String)', typeId: 'com.acme.billing.PaymentServiceImpl', typeFqcn: 'com.acme.billing.PaymentServiceImpl', name: 'validarCartao', signature: 'validarCartao(String)', complexity: 5, lineCount: 29, visibility: 'private', entryPoint: false, entryReason: null }
];

export const DEMO_RESULT = {
  projectId: 'demo-acme-0000000000',
  projectName: 'acme-legado (demonstração)',
  rootPath: null,
  typeCount: nodes.length,
  methodCount: 44,
  callCount: 31,
  ambiguousCalls: 2,
  unresolvedCalls: 118,
  deadMethodCount: 4,
  duplicateGroups: 1,
  filesScanned: 9,
  filesParsed: 8,
  truncated: false,
  parseFailures: [{ file: 'src/main/java/com/acme/util/RelatorioQuebrado.java', message: 'Parse error. Found "{"…' }],
  parseFailureCount: 1,
  report: {
    typeCount: nodes.length,
    methodCount: 44,
    deadMethodCount: 4,
    duplicateGroups: 1,
    averageComplexity: 16.9,
    maxComplexity: 41,
    debtScore: 58.4,
    hotspots: [...nodes].sort((a, b) => b.complexity - a.complexity).slice(0, 5)
  },
  deadMethods: [
    { id: 'com.acme.order.OrderService#exportarCsvLegado()', typeFqcn: 'com.acme.order.OrderService', signature: 'exportarCsvLegado()', visibility: 'private', confidence: 'alta', reason: 'método privado sem caminho de chamadas desde um ponto de entrada' },
    { id: 'com.acme.util.LegacyMapper#paraXmlAntigo(Order)', typeFqcn: 'com.acme.util.LegacyMapper', signature: 'paraXmlAntigo(Order)', visibility: 'private', confidence: 'alta', reason: 'método privado sem caminho de chamadas desde um ponto de entrada' },
    { id: 'com.acme.billing.PaymentServiceImpl#validarCartao(String)', typeFqcn: 'com.acme.billing.PaymentServiceImpl', signature: 'validarCartao(String)', visibility: 'private', confidence: 'alta', reason: 'método privado sem caminho de chamadas desde um ponto de entrada' },
    { id: 'com.acme.util.LegacyMapper#normalizarEndereco(String)', typeFqcn: 'com.acme.util.LegacyMapper', signature: 'normalizarEndereco(String)', visibility: 'public', confidence: 'media', reason: 'sem caminho de chamadas desde um ponto de entrada; confirme API pública, reflexão ou framework antes de remover' }
  ],
  duplicates: [
    { fingerprint: 'a1b2c3d4e5f60708', locations: ['com.acme.util.LegacyMapper#paraDto(Order)', 'com.acme.util.OrderConverter#converter(Order)'], statementCount: 14 }
  ],
  suggestions: [
    { target: 'com.acme.util.LegacyMapper', kind: 'extrair-classe', severity: 'high', message: 'Complexidade total 41 em 11 métodos. Considere extrair responsabilidades.' },
    { target: 'com.acme.order.OrderService#processarPedido(Order)', kind: 'extrair-metodo', severity: 'high', message: 'Complexidade ciclomática 17 em processarPedido(Order). Fatie por regra de negócio.' },
    { target: 'com.acme.order.OrderService', kind: 'reduzir-classe', severity: 'med', message: 'Tipo extenso (412 linhas). Avalie dividir em unidades menores.' },
    { target: 'com.acme.util.LegacyMapper#paraDto(Order)', kind: 'duplicacao', severity: 'med', message: '2 métodos com o mesmo corpo estrutural (14 instruções): com.acme.util.LegacyMapper#paraDto(Order), com.acme.util.OrderConverter#converter(Order). Extraia o trecho comum.' },
    { target: 'com.acme.order.OrderService#exportarCsvLegado()', kind: 'remover-codigo-morto', severity: 'med', message: 'Provável código morto (confiança alta): método privado sem caminho de chamadas desde um ponto de entrada.' }
  ],
  suggestionCount: 5,
  bytecode: {
    classesScanned: 8,
    classFilesFound: 8,
    truncated: false,
    externalReferences: 96,
    dependencies: [
      { source: 'com.acme.order.OrderService', target: 'com.acme.order.OrderRepository', references: 1 },
      { source: 'com.acme.billing.PaymentServiceImpl', target: 'com.acme.util.LegacyMapper', references: 1 }
    ],
    failures: []
  },
  methods,
  methodsTruncated: false,
  graph: { nodes, edges }
};
