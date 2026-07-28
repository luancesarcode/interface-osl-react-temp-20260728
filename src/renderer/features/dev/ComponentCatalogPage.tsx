import { useState } from 'react'
import { Bell, Check, FlaskConical, Layers3, PanelRightOpen } from 'lucide-react'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge } from '@/components/ui/Badge'
import { Button, IconButton } from '@/components/ui/Button'
import { DataTable, type ColumnDef } from '@/components/ui/DataTable'
import { Dialog } from '@/components/ui/Dialog'
import { TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { Select } from '@/components/ui/Select'
import { Sheet } from '@/components/ui/Sheet'
import { Skeleton } from '@/components/ui/Skeleton'
import { SliderField, StepperField } from '@/components/ui/SliderField'
import { GlassSurface, SolidSurface } from '@/components/ui/Surface'
import { Switch } from '@/components/ui/Switch'
import { Tabs } from '@/components/ui/Tabs'
import { useToast } from '@/components/ui/Toast'

type PreviewMode = 'automatic' | 'calibration'
type CatalogTab = 'components' | 'states'

interface ExampleRow {
  id: string
  component: string
  status: string
}

const exampleColumns: ColumnDef<ExampleRow>[] = [
  {
    key: 'component',
    header: 'Componente',
    render: (row) => <span className="font-medium">{row.component}</span>,
    sortValue: (row) => row.component,
  },
  {
    key: 'status',
    header: 'Estado',
    render: (row) => <Badge tone="success">{row.status}</Badge>,
    sortValue: (row) => row.status,
  },
]

const exampleRows: ExampleRow[] = [
  { id: 'buttons', component: 'Botões', status: 'Validado' },
  { id: 'fields', component: 'Campos', status: 'Validado' },
  { id: 'overlays', component: 'Overlays', status: 'Validado' },
]

/** Catálogo interno disponível somente no servidor de desenvolvimento. */
export function ComponentCatalogPage() {
  const toast = useToast()
  const [mode, setMode] = useState<PreviewMode>('automatic')
  const [tab, setTab] = useState<CatalogTab>('components')
  const [sound, setSound] = useState(true)
  const [readTime, setReadTime] = useState(3000)
  const [gain, setGain] = useState(3)
  const [dialogOpen, setDialogOpen] = useState(false)
  const [sheetOpen, setSheetOpen] = useState(false)

  return (
    <div className="mx-auto flex max-w-[1500px] flex-col gap-5 p-5 xl:p-6">
      <PageHeader
        title="Catálogo da interface"
        subtitle="Referência interna dos componentes e estados visuais do OSLMeter"
        actions={<Badge tone="info">Somente desenvolvimento</Badge>}
      />

      <Tabs<CatalogTab>
        label="Seções do catálogo"
        value={tab}
        onChange={setTab}
        items={[
          { value: 'components', label: 'Componentes', icon: <Layers3 className="size-4" aria-hidden /> },
          { value: 'states', label: 'Estados', icon: <FlaskConical className="size-4" aria-hidden /> },
        ]}
      />

      {tab === 'components' ? (
        <>
          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            <GlassSurface className="flex flex-col gap-4 p-5">
              <h2 className="text-base font-semibold text-ink">Ações e status</h2>
              <div className="flex flex-wrap items-center gap-2">
                <Button variant="primary">Primária</Button>
                <Button variant="secondary">Secundária</Button>
                <Button variant="ghost">Discreta</Button>
                <Button variant="danger">Perigo</Button>
                <Button variant="primary" loading>
                  Processando
                </Button>
                <IconButton label="Notificações">
                  <Bell aria-hidden />
                </IconButton>
              </div>
              <div className="flex flex-wrap gap-2">
                <Badge tone="neutral">Neutro</Badge>
                <Badge tone="accent">Destaque</Badge>
                <Badge tone="success">
                  <Check className="size-3.5" aria-hidden />
                  Sucesso
                </Badge>
                <Badge tone="warning">Atenção</Badge>
                <Badge tone="danger">Falha</Badge>
                <Badge tone="info">Informação</Badge>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button variant="secondary" onClick={() => setDialogOpen(true)}>
                  Abrir diálogo
                </Button>
                <Button variant="secondary" onClick={() => setSheetOpen(true)}>
                  <PanelRightOpen className="size-4" aria-hidden />
                  Abrir painel
                </Button>
                <Button
                  variant="secondary"
                  onClick={() => toast.push({ title: 'Notificação de demonstração', tone: 'success' })}
                >
                  Exibir toast
                </Button>
              </div>
            </GlassSurface>

            <SolidSurface className="flex flex-col gap-4 p-5">
              <h2 className="text-base font-semibold text-ink">Campos e seletores</h2>
              <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
                <TextField label="Código do dosímetro" defaultValue="8462015740" />
                <Select
                  label="Porta COM"
                  defaultValue="COM54"
                  options={[
                    { value: 'COM1', label: 'COM1' },
                    { value: 'COM54', label: 'COM54' },
                  ]}
                />
              </div>
              <SegmentedControl
                label="Modo de operação"
                value={mode}
                onChange={setMode}
                options={[
                  { value: 'automatic', label: 'Automático' },
                  { value: 'calibration', label: 'Calibração' },
                ]}
              />
              <div className="flex items-center gap-3">
                <Switch checked={sound} onChange={setSound} label="Som" />
                <span className="text-sm text-ink">Som {sound ? 'ativado' : 'desativado'}</span>
              </div>
            </SolidSurface>
          </div>

          <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
            <SolidSurface className="flex flex-col gap-5 p-5">
              <h2 className="text-base font-semibold text-ink">Parâmetros</h2>
              <SliderField
                label="Tempo de leitura"
                value={readTime}
                min={1000}
                max={10000}
                step={1000}
                unit="ms"
                onChange={setReadTime}
              />
              <StepperField label="Ganho PMT" value={gain} onChange={setGain} />
            </SolidSurface>

            <SolidSurface className="overflow-hidden">
              <DataTable
                columns={exampleColumns}
                rows={exampleRows}
                keyExtractor={(row) => row.id}
                caption="Componentes validados"
              />
            </SolidSurface>
          </div>
        </>
      ) : (
        <GlassSurface className="grid grid-cols-1 gap-4 p-5 sm:grid-cols-2 xl:grid-cols-4">
          <StatePreview title="Carregamento">
            <Skeleton className="h-4 w-4/5" />
            <Skeleton className="h-10 w-full" />
          </StatePreview>
          <StatePreview title="Vazio">
            <p className="text-sm text-ink-muted">Nenhum registro encontrado.</p>
          </StatePreview>
          <StatePreview title="Desabilitado">
            <Button disabled className="w-full">
              Ação indisponível
            </Button>
          </StatePreview>
          <StatePreview title="Erro">
            <TextField label="Campo obrigatório" error="Informe um valor válido" />
          </StatePreview>
        </GlassSurface>
      )}

      <Dialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        title="Diálogo de demonstração"
        footer={
          <Button variant="primary" data-autofocus onClick={() => setDialogOpen(false)}>
            Concluir
          </Button>
        }
      >
        <p className="text-sm text-ink">Validação de foco, Escape e restauração do elemento acionador.</p>
      </Dialog>

      <Sheet open={sheetOpen} onClose={() => setSheetOpen(false)} title="Painel lateral">
        <p className="text-sm text-ink-muted">
          Área interna para validar o comportamento responsivo dos sheets.
        </p>
      </Sheet>
    </div>
  )
}

function StatePreview({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div className="flex min-h-32 flex-col gap-3 rounded-2xl border border-stroke-subtle bg-solid p-4">
      <h2 className="text-sm font-semibold text-ink">{title}</h2>
      {children}
    </div>
  )
}
