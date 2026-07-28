import { useState } from 'react'
import {
  AlertTriangle,
  Bell,
  Check,
  Info,
  Plus,
  Search,
  Trash2,
} from 'lucide-react'
import { Navigate } from 'react-router-dom'
import { ProcessStepper } from '@/components/domain/ProcessStepper'
import { PageHeader } from '@/components/layout/PageHeader'
import { Badge, ReadingStatusBadge } from '@/components/ui/Badge'
import { Button, IconButton } from '@/components/ui/Button'
import { DataTable, type ColumnDef } from '@/components/ui/DataTable'
import { Dialog } from '@/components/ui/Dialog'
import { EmptyState } from '@/components/ui/EmptyState'
import { PasswordField, TextField } from '@/components/ui/Field'
import { SegmentedControl } from '@/components/ui/SegmentedControl'
import { Select } from '@/components/ui/Select'
import { Sheet } from '@/components/ui/Sheet'
import { Skeleton } from '@/components/ui/Skeleton'
import { SliderField, StepperField } from '@/components/ui/SliderField'
import { GlassSurface, SolidSurface } from '@/components/ui/Surface'
import { Switch } from '@/components/ui/Switch'
import { Tabs } from '@/components/ui/Tabs'
import { Tooltip } from '@/components/ui/Tooltip'
import { useToast } from '@/components/ui/Toast'

/**
 * Catálogo interno de componentes — somente em desenvolvimento (#/catalogo).
 * Serve para revisar estados default, hover, focus, disabled, loading e erro.
 */
export function CatalogPage() {
  const toast = useToast()
  const [switchOn, setSwitchOn] = useState(true)
  const [segment, setSegment] = useState('a')
  const [level, setLevel] = useState(3)
  const [slider, setSlider] = useState(3000)
  const [tab, setTab] = useState('um')
  const [dialogOpen, setDialogOpen] = useState(false)
  const [sheetOpen, setSheetOpen] = useState(false)
  const [selectedRow, setSelectedRow] = useState<string | null>(null)

  if (!import.meta.env.DEV) return <Navigate to="/leitura" replace />

  const demoRows = [
    { id: '1', nome: 'Dosímetro A', valor: 1.24 },
    { id: '2', nome: 'Dosímetro B', valor: 0.42 },
  ]
  const demoColumns: ColumnDef<(typeof demoRows)[number]>[] = [
    { key: 'nome', header: 'Nome', sortValue: (r) => r.nome, render: (r) => r.nome },
    {
      key: 'valor',
      header: 'Valor',
      align: 'right',
      sortValue: (r) => r.valor,
      render: (r) => r.valor.toLocaleString('pt-BR', { minimumFractionDigits: 2 }),
    },
  ]

  return (
    <div className="mx-auto flex max-w-[1200px] flex-col gap-6 p-5 xl:p-6">
      <PageHeader
        title="Catálogo de componentes"
        subtitle="Referência interna de desenvolvimento — estados e variantes do design system"
      />

      <Section title="Superfícies">
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <GlassSurface className="p-4 text-sm text-ink">GlassSurface (blur)</GlassSurface>
          <SolidSurface className="p-4 text-sm text-ink">SolidSurface (dados técnicos)</SolidSurface>
        </div>
      </Section>

      <Section title="Botões">
        <div className="flex flex-wrap items-center gap-3">
          <Button variant="primary">
            <Plus className="size-4" aria-hidden /> Primário
          </Button>
          <Button variant="secondary">Secundário</Button>
          <Button variant="ghost">Ghost</Button>
          <Button variant="danger">
            <Trash2 className="size-4" aria-hidden /> Perigo
          </Button>
          <Button variant="danger-ghost">Perigo ghost</Button>
          <Button variant="primary" loading>
            Carregando
          </Button>
          <Button variant="primary" disabled>
            Desabilitado
          </Button>
          <IconButton label="Ação com ícone">
            <Bell aria-hidden />
          </IconButton>
        </div>
      </Section>

      <Section title="Badges">
        <div className="flex flex-wrap items-center gap-2.5">
          <Badge tone="neutral">Neutro</Badge>
          <Badge tone="accent">Destaque</Badge>
          <Badge tone="success">
            <Check className="size-3.5" aria-hidden /> Sucesso
          </Badge>
          <Badge tone="warning">
            <AlertTriangle className="size-3.5" aria-hidden /> Atenção
          </Badge>
          <Badge tone="danger">Perigo</Badge>
          <Badge tone="info">
            <Info className="size-3.5" aria-hidden /> Informação
          </Badge>
          <ReadingStatusBadge status="Ready to Use" />
          <ReadingStatusBadge status="Need to Erase" />
        </div>
      </Section>

      <Section title="Campos">
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          <TextField label="Texto" placeholder="Placeholder" />
          <TextField label="Com erro" defaultValue="valor" error="Mensagem de erro inline" />
          <TextField label="Desabilitado" placeholder="Desabilitado" disabled />
          <PasswordField label="Senha" defaultValue="segredo" />
          <Select
            label="Select"
            defaultValue="COM54"
            options={[
              { value: 'COM3', label: 'COM3' },
              { value: 'COM54', label: 'COM54' },
            ]}
          />
          <div className="flex flex-col gap-1.5">
            <span className="text-[13px] font-medium text-ink">Tooltip</span>
            <Tooltip content="Texto complementar do tooltip">
              <Button variant="secondary" size="sm">
                Passe o mouse / foque
              </Button>
            </Tooltip>
          </div>
        </div>
      </Section>

      <Section title="Controles">
        <div className="flex flex-col gap-5">
          <SegmentedControl
            label="Segmentado"
            value={segment}
            onChange={setSegment}
            options={[
              { value: 'a', label: 'Opção A' },
              { value: 'b', label: 'Opção B' },
              { value: 'c', label: 'Opção C' },
            ]}
          />
          <div className="flex items-center gap-3">
            <Switch checked={switchOn} onChange={setSwitchOn} label="Switch de demonstração" />
            <span className="text-sm text-ink-muted">{switchOn ? 'Ligado' : 'Desligado'}</span>
          </div>
          <div className="grid grid-cols-1 gap-5 sm:grid-cols-2">
            <SliderField
              label="Slider (ms)"
              value={slider}
              min={1000}
              max={10000}
              step={500}
              unit="ms"
              onChange={setSlider}
            />
            <StepperField label="Stepper 1–4" value={level} onChange={setLevel} hint="Nível selecionado" />
          </div>
        </div>
      </Section>

      <Section title="Navegação e processo">
        <Tabs
          label="Abas"
          value={tab}
          onChange={setTab}
          items={[
            { value: 'um', label: 'Aba um' },
            { value: 'dois', label: 'Aba dois' },
            { value: 'tres', label: 'Aba três' },
          ]}
        />
        <ProcessStepper
          steps={['Preparação', 'Alimentação', 'Identificação', 'Medição', 'Zeramento', 'Finalização']}
          activeStep={3}
          status="running"
          label="Stepper de processo"
        />
      </Section>

      <Section title="Tabela, estados e feedback">
        <div className="grid grid-cols-1 gap-4 xl:grid-cols-2">
          <SolidSurface className="overflow-hidden p-1">
            <DataTable
              columns={demoColumns}
              rows={demoRows}
              keyExtractor={(r) => r.id}
              caption="Tabela de demonstração"
              selectedKey={selectedRow}
              onSelectRow={(r) => setSelectedRow(r.id)}
            />
          </SolidSurface>
          <div className="flex flex-col gap-4">
            <SolidSurface className="p-2">
              <EmptyState
                icon={<Search />}
                title="Estado vazio"
                description="Descrição curta orientando a próxima ação do usuário."
                action={
                  <Button size="sm" variant="primary">
                    Ação principal
                  </Button>
                }
              />
            </SolidSurface>
            <div className="flex flex-col gap-2">
              <Skeleton className="h-8 w-2/3" />
              <Skeleton className="h-8 w-full" />
              <Skeleton className="h-8 w-1/2" />
            </div>
            <div className="flex flex-wrap gap-2.5">
              <Button variant="secondary" onClick={() => setDialogOpen(true)}>
                Abrir Dialog
              </Button>
              <Button variant="secondary" onClick={() => setSheetOpen(true)}>
                Abrir Sheet
              </Button>
              <Button
                variant="secondary"
                onClick={() =>
                  toast.push({ title: 'Toast de demonstração', description: 'Mensagem curta.', tone: 'success' })
                }
              >
                Disparar Toast
              </Button>
            </div>
          </div>
        </div>
      </Section>

      <Dialog
        open={dialogOpen}
        onClose={() => setDialogOpen(false)}
        title="Dialog de demonstração"
        subtitle="Focus trap, Escape e restauração de foco"
        footer={
          <Button variant="primary" onClick={() => setDialogOpen(false)}>
            Fechar
          </Button>
        }
      >
        <p className="text-sm text-ink-muted">Conteúdo do diálogo modal.</p>
      </Dialog>

      <Sheet open={sheetOpen} onClose={() => setSheetOpen(false)} title="Sheet de demonstração">
        <p className="text-sm text-ink-muted">Painel lateral ancorado à direita.</p>
      </Sheet>
    </div>
  )
}

function Section({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <section className="flex flex-col gap-3">
      <h2 className="text-sm font-semibold tracking-wide text-ink-muted uppercase">{title}</h2>
      {children}
    </section>
  )
}
