import { forwardRef, type HTMLAttributes } from 'react'
import { cn } from '@/lib/utils'

export const GlassSurface = forwardRef<HTMLDivElement, HTMLAttributes<HTMLDivElement>>(
  function GlassSurface({ className, ...props }, ref) {
    return <div ref={ref} className={cn('surface-glass', className)} {...props} />
  },
)

export const GlassStrongSurface = forwardRef<HTMLDivElement, HTMLAttributes<HTMLDivElement>>(
  function GlassStrongSurface({ className, ...props }, ref) {
    return <div ref={ref} className={cn('surface-glass-strong', className)} {...props} />
  },
)

export const SolidSurface = forwardRef<HTMLDivElement, HTMLAttributes<HTMLDivElement>>(
  function SolidSurface({ className, ...props }, ref) {
    return <div ref={ref} className={cn('surface-solid', className)} {...props} />
  },
)
