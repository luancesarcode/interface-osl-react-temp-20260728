import type { ScenarioDefinition, ScenarioId } from '@/types/ui'

/*
 * Cenários simulados — permitem validar rapidamente todos os estados da UI
 * sem hardware. Visíveis somente em desenvolvimento.
 */
export const scenarioFixtures: ScenarioDefinition[] = [
  { id: 'operacao-normal', label: 'Operação normal', group: 'Leitura' },
  { id: 'desconectado', label: 'Desconectado', group: 'Leitura' },
  { id: 'conectando', label: 'Conectando…', group: 'Leitura' },
  { id: 'pronto', label: 'Pronto', group: 'Leitura' },
  { id: 'lendo-codigo', label: 'Lendo código de barras', group: 'Leitura' },
  { id: 'lendo-hp10', label: 'Lendo Hp(10)', group: 'Leitura' },
  { id: 'lendo-hp007', label: 'Lendo Hp(0.07)', group: 'Leitura' },
  { id: 'zerando', label: 'Zerando dosímetro', group: 'Leitura' },
  { id: 'concluido-pronto', label: 'Concluído — pronto para uso', group: 'Leitura' },
  { id: 'concluido-zerar', label: 'Concluído — precisa zerar', group: 'Leitura' },
  { id: 'parada', label: 'Parada em andamento', group: 'Leitura' },
  { id: 'falha-mecanica', label: 'Falha mecânica', group: 'Leitura' },
  { id: 'timeout', label: 'Timeout de comunicação', group: 'Leitura' },
  { id: 'resultados-preenchidos', label: 'Resultados preenchidos', group: 'Resultados' },
  { id: 'resultados-vazios', label: 'Resultados vazios', group: 'Resultados' },
  { id: 'autoteste-aprovado', label: 'Autoteste aprovado', group: 'Autoteste' },
  { id: 'autoteste-atencao', label: 'Autoteste com atenção', group: 'Autoteste' },
  { id: 'autoteste-falha', label: 'Autoteste com falha', group: 'Autoteste' },
]

export function scenarioLabel(id: ScenarioId): string {
  return scenarioFixtures.find((s) => s.id === id)?.label ?? id
}
