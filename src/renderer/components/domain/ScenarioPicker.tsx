import { useEffect, useState } from 'react'
import { FlaskConical } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { t } from '@/content/i18n'
import { scenarioFixtures } from '@/mocks/scenarios'
import type { ScenarioDefinition, ScenarioId } from '@/types/ui'
import type { DemoScenario } from '../../../shared/backend-contract'

/** Seletor de cenários simulados — somente em desenvolvimento. */
export function ScenarioPicker() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const [backendScenarios, setBackendScenarios] = useState<DemoScenario[]>([])
  const groups: Array<{ key: ScenarioDefinition['group']; label: string }> = [
    { key: 'Leitura', label: t.scenario.groupReading },
    { key: 'Resultados', label: t.scenario.groupResults },
    { key: 'Autoteste', label: t.scenario.groupAutotest },
  ]
  const scenarioNames: Record<ScenarioId, string> = {
    'operacao-normal': t.scenario.names.normalOperation,
    desconectado: t.scenario.names.disconnected,
    conectando: t.scenario.names.connecting,
    pronto: t.scenario.names.ready,
    'lendo-codigo': t.scenario.names.readingBarcode,
    'lendo-hp10': t.scenario.names.readingHp10,
    'lendo-hp007': t.scenario.names.readingHp007,
    zerando: t.scenario.names.erasing,
    'concluido-pronto': t.scenario.names.completedReady,
    'concluido-zerar': t.scenario.names.completedErase,
    parada: t.scenario.names.stopping,
    'falha-mecanica': t.scenario.names.mechanicalFailure,
    timeout: t.scenario.names.timeout,
    'resultados-preenchidos': t.scenario.names.resultsFilled,
    'resultados-vazios': t.scenario.names.resultsEmpty,
    'autoteste-aprovado': t.scenario.names.autotestApproved,
    'autoteste-atencao': t.scenario.names.autotestWarning,
    'autoteste-falha': t.scenario.names.autotestFailure,
  }

  useEffect(() => {
    const backend = window.electronAPI?.backend
    if (!backend || state.backendMode !== 'demo') return
    void backend.listScenarios().then((result) => setBackendScenarios(result.items))
  }, [state.backendMode])

  if (window.electronAPI?.backend) {
    if (state.backendMode !== 'demo') return null
    return (
      <label className="flex items-center gap-1.5 text-[11px] text-ink-muted">
        <FlaskConical className="size-3.5" aria-hidden />
        <span className="font-medium">Cenário:</span>
        <select
          value={state.backendScenario}
          disabled={state.connection !== 'disconnected'}
          onChange={(event) =>
            dispatch({ type: 'CHANGE_BACKEND_SCENARIO', scenario: event.target.value })
          }
          className="h-6.5 max-w-48 rounded-md border border-stroke-subtle bg-solid px-1.5 text-[11px] text-ink"
          aria-label="Cenário do simulador"
        >
          {backendScenarios.map((scenario) => (
            <option key={scenario.name} value={scenario.name}>
              {scenario.name.replace(/_/g, ' ')}
            </option>
          ))}
        </select>
      </label>
    )
  }

  if (!import.meta.env.DEV) return null

  return (
    <label className="flex items-center gap-1.5 text-[11px] text-ink-muted">
      <FlaskConical className="size-3.5" aria-hidden />
      <span className="font-medium">{t.scenario.title}:</span>
      <select
        value={state.scenarioId}
        onChange={(event) =>
          dispatch({ type: 'APPLY_SCENARIO', scenario: event.target.value as ScenarioId })
        }
        className="h-6.5 max-w-44 rounded-md border border-stroke-subtle bg-solid px-1.5 text-[11px] text-ink"
        aria-label={t.scenario.title}
      >
        {groups.map((group) => (
          <optgroup key={group.key} label={group.label}>
            {scenarioFixtures
              .filter((scenario) => scenario.group === group.key)
              .map((scenario) => (
                <option key={scenario.id} value={scenario.id}>
                  {scenarioNames[scenario.id]}
                </option>
              ))}
          </optgroup>
        ))}
      </select>
    </label>
  )
}
