import { CircleCheckBig } from 'lucide-react'
import { useAppDispatch, useAppState } from '@/app/store'
import { Button } from '@/components/ui/Button'
import { Dialog } from '@/components/ui/Dialog'
import { t } from '@/content/i18n'

export function AutomaticCompletionDialog() {
  const state = useAppState()
  const dispatch = useAppDispatch()
  const completion = state.automaticCompletion

  function close() {
    dispatch({ type: 'DISMISS_AUTOMATIC_COMPLETION' })
  }

  return (
    <Dialog
      open={completion !== null}
      onClose={close}
      title={t.reading.automaticCompleteTitle}
      icon={<CircleCheckBig aria-hidden />}
      footer={
        <Button variant="primary" data-autofocus onClick={close}>
          {t.reading.automaticCompleteAction}
        </Button>
      }
    >
      {completion ? (
        <p className="text-sm text-ink">
          {t.reading.automaticCompleteMessage.replace(
            '{count}',
            String(completion.totalReadings),
          )}
        </p>
      ) : null}
    </Dialog>
  )
}
