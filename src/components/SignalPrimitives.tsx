import React from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  HelpCircle,
  Inbox,
  Info,
  Loader2,
  MicOff,
  ShieldAlert,
  ShieldCheck,
  X,
} from 'lucide-react';
import { RiskTier } from '../theme/tokens';

type ButtonVariant = 'primary' | 'secondary' | 'danger' | 'ghost';

interface SignalButtonProps extends React.ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  isLoading?: boolean;
  children: React.ReactNode;
}

export function SignalButton({
  variant = 'primary',
  isLoading = false,
  disabled = false,
  className = '',
  children,
  ...props
}: SignalButtonProps) {
  const baseStyles =
    'inline-flex items-center justify-center gap-2 min-h-[48px] px-5 py-2.5 rounded-xl text-sm font-semibold whitespace-nowrap shrink-0 transition-colors duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[var(--ds-purple)] focus-visible:ring-offset-2 focus-visible:ring-offset-[var(--ds-canvas)] disabled:opacity-50 disabled:cursor-not-allowed';

  const variantStyles: Record<ButtonVariant, string> = {
    primary:
      'bg-[var(--ds-primary-btn-bg)] text-[var(--ds-primary-btn-text)] hover:bg-[var(--ds-primary-btn-hover)]',
    secondary:
      'bg-[var(--ds-purple)] text-[#F5F0E8] hover:bg-[var(--ds-purple-hover)]',
    danger:
      'bg-[var(--ds-crimson)] text-[#F5F0E8] hover:bg-[var(--ds-crimson-hover)]',
    ghost:
      'bg-transparent text-[var(--ds-text-primary)] border border-[var(--ds-border)] hover:bg-[var(--ds-container)]',
  };

  return (
    <button
      type="button"
      disabled={disabled || isLoading}
      className={`${baseStyles} ${variantStyles[variant]} ${className}`}
      {...props}
    >
      {isLoading && <Loader2 className="w-4 h-4 animate-spin shrink-0" aria-hidden="true" />}
      <span className="inline-flex items-center justify-center gap-2">{children}</span>
    </button>
  );
}

interface SignalCardProps {
  children: React.ReactNode;
  className?: string;
}

export function SignalCard({ children, className = '' }: SignalCardProps) {
  return (
    <div
      className={`bg-[var(--ds-surface)] border border-[var(--ds-border)] rounded-2xl p-6 ${className}`}
    >
      {children}
    </div>
  );
}

interface SignalAccentCardProps {
  children: React.ReactNode;
  tone?: 'purple' | 'crimson';
  className?: string;
}

export function SignalAccentCard({
  children,
  tone = 'purple',
  className = '',
}: SignalAccentCardProps) {
  const borderClass =
    tone === 'crimson'
      ? 'border-[#A30D32]/40 bg-gradient-to-br from-[#A30D32]/10 via-[var(--ds-surface)] to-[var(--ds-surface)]'
      : 'border-[#6425A5]/40 bg-gradient-to-br from-[#6425A5]/10 via-[var(--ds-surface)] to-[var(--ds-surface)]';

  return (
    <div className={`border rounded-2xl p-6 ${borderClass} ${className}`}>
      {children}
    </div>
  );
}

interface SignalSectionHeaderProps {
  title: string;
  supportingText?: string;
  className?: string;
}

export function SignalSectionHeader({
  title,
  supportingText,
  className = '',
}: SignalSectionHeaderProps) {
  return (
    <div className={`space-y-1.5 ${className}`}>
      <h3 className="text-base font-semibold tracking-tight text-[var(--ds-text-primary)]">
        {title}
      </h3>
      {supportingText && (
        <p className="text-sm leading-relaxed text-[var(--ds-text-secondary)]">
          {supportingText}
        </p>
      )}
    </div>
  );
}

interface SignalKeyValueRowProps {
  label: string;
  value: string;
  valueTone?: 'default' | 'crimson' | 'purple' | 'safe' | 'muted';
}

export function SignalKeyValueRow({
  label,
  value,
  valueTone = 'default',
}: SignalKeyValueRowProps) {
  const toneClass: Record<NonNullable<SignalKeyValueRowProps['valueTone']>, string> = {
    default: 'text-[var(--ds-text-primary)]',
    crimson: 'text-[var(--ds-crimson-soft-text)]',
    purple: 'text-[var(--ds-purple-soft-text)]',
    safe: 'text-[var(--ds-safe)]',
    muted: 'text-[var(--ds-text-secondary)]',
  };

  return (
    <div className="flex items-center justify-between gap-4 py-3 border-t border-[var(--ds-border)] first:border-t-0">
      <span className="text-sm text-[var(--ds-text-muted)] truncate">{label}</span>
      <span
        className={`font-mono text-xs tabular-nums text-right truncate ${toneClass[valueTone]}`}
      >
        {value}
      </span>
    </div>
  );
}

export function SignalRiskLabel({ tier }: { tier: RiskTier }) {
  const config: Record<
    RiskTier,
    {
      label: string;
      icon: React.ComponentType<{ className?: string }>;
      styles: string;
    }
  > = {
    UNVERIFIED: {
      label: 'Unverified',
      icon: HelpCircle,
      styles:
        'bg-[var(--ds-container)] text-[var(--ds-text-secondary)] border-[var(--ds-border)]',
    },
    INCONCLUSIVE: {
      label: 'Inconclusive · Unclear Signal',
      icon: HelpCircle,
      styles:
        'bg-[var(--ds-purple-soft-bg)] text-[var(--ds-purple-soft-text)] border-[#6425A5]/40',
    },
    LOW: {
      label: 'Low Risk',
      icon: ShieldCheck,
      styles:
        'bg-[var(--ds-safe-bg)] text-[var(--ds-safe)] border-[var(--ds-safe)]/35',
    },
    ELEVATED: {
      label: 'Suspicious · Verify Caller',
      icon: AlertTriangle,
      styles:
        'bg-[var(--ds-warning-bg)] text-[var(--ds-warning)] border-[var(--ds-warning)]/35',
    },
    HIGH: {
      label: 'High Risk · Synthetic Alert',
      icon: ShieldAlert,
      styles:
        'bg-[var(--ds-crimson-soft-bg)] text-[var(--ds-crimson-soft-text)] border-[#A30D32]/40',
    },
  };

  const { label, icon: Icon, styles } = config[tier];

  return (
    <span
      className={`inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg border font-mono text-xs font-medium whitespace-nowrap ${styles}`}
    >
      <Icon className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
      <span>{label}</span>
    </span>
  );
}

export type InAppAlertSeverity = 'info' | 'safe' | 'warning' | 'high_risk';

interface SignalInAppAlertBannerProps {
  title: string;
  message: string;
  severity: InAppAlertSeverity;
  actionLabel?: string;
  onAction?: () => void;
  onDismiss?: () => void;
}

export function SignalInAppAlertBanner({
  title,
  message,
  severity,
  actionLabel,
  onAction,
  onDismiss,
}: SignalInAppAlertBannerProps) {
  const styles: Record<
    InAppAlertSeverity,
    {
      container: string;
      iconColor: string;
      icon: React.ComponentType<{ className?: string }>;
    }
  > = {
    info: {
      container: 'bg-[var(--ds-purple-soft-bg)] border-[#6425A5]/40',
      iconColor: 'text-[var(--ds-purple-soft-text)]',
      icon: Info,
    },
    safe: {
      container: 'bg-[var(--ds-safe-bg)] border-[var(--ds-safe)]/35',
      iconColor: 'text-[var(--ds-safe)]',
      icon: ShieldCheck,
    },
    warning: {
      container: 'bg-[var(--ds-warning-bg)] border-[var(--ds-warning)]/40',
      iconColor: 'text-[var(--ds-warning)]',
      icon: AlertTriangle,
    },
    high_risk: {
      container: 'bg-[var(--ds-crimson-soft-bg)] border-[#A30D32]/45',
      iconColor: 'text-[var(--ds-crimson-soft-text)]',
      icon: ShieldAlert,
    },
  };

  const { container, iconColor, icon: Icon } = styles[severity];

  return (
    <div
      role="status"
      aria-live={severity === 'high_risk' ? 'assertive' : 'polite'}
      className={`rounded-xl border p-4 space-y-2.5 ${container}`}
    >
      <div className="flex items-start justify-between gap-2.5">
        <div className="flex items-start gap-2.5 min-w-0">
          <Icon className={`w-4 h-4 shrink-0 mt-0.5 ${iconColor}`} aria-hidden="true" />
          <div className="space-y-1 min-w-0">
            <p className="text-sm font-semibold text-[var(--ds-text-primary)] leading-snug">
              {title}
            </p>
            <p className="text-xs leading-relaxed text-[var(--ds-text-secondary)]">{message}</p>
          </div>
        </div>
        {onDismiss && (
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Dismiss alert"
            className="min-w-[32px] min-h-[32px] flex items-center justify-center rounded-lg text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)]"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        )}
      </div>
      {actionLabel && onAction && (
        <div className="pt-0.5">
          <button
            type="button"
            onClick={onAction}
            className="text-xs font-semibold text-[var(--ds-text-primary)] underline underline-offset-4 hover:opacity-80 min-h-[32px]"
          >
            {actionLabel}
          </button>
        </div>
      )}
    </div>
  );
}

interface SignalTextFieldProps {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
  supportingText?: string;
  errorMessage?: string;
}

export function SignalTextField({
  id,
  label,
  value,
  onChange,
  placeholder,
  supportingText,
  errorMessage,
}: SignalTextFieldProps) {
  const hasError = Boolean(errorMessage);

  return (
    <div className="space-y-1.5 w-full">
      <label
        htmlFor={id}
        className="block text-sm font-semibold text-[var(--ds-text-primary)]"
      >
        {label}
      </label>
      <input
        id={id}
        type="text"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        aria-invalid={hasError}
        className={`w-full min-h-[48px] px-4 py-2.5 rounded-xl bg-[var(--ds-surface)] text-[var(--ds-text-primary)] placeholder:text-[var(--ds-text-muted)] text-sm border transition-colors focus:outline-none focus:ring-2 ${
          hasError
            ? 'border-[#A30D32] focus:ring-[#A30D32]/40'
            : 'border-[var(--ds-border)] focus:border-[#6425A5] focus:ring-[#6425A5]/30'
        }`}
      />
      {hasError ? (
        <p className="flex items-center gap-1.5 text-xs text-[var(--ds-crimson-soft-text)]">
          <AlertTriangle className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
          <span>{errorMessage}</span>
        </p>
      ) : (
        supportingText && (
          <p className="text-xs text-[var(--ds-text-muted)]">{supportingText}</p>
        )
      )}
    </div>
  );
}

export type UsabilityStateKind =
  | 'loading'
  | 'empty'
  | 'error'
  | 'success'
  | 'permission_denied';

interface SignalStateViewProps {
  kind: UsabilityStateKind;
  title: string;
  supportingText: string;
  actionLabel?: string;
  onAction?: () => void;
}

export function SignalStateView({
  kind,
  title,
  supportingText,
  actionLabel,
  onAction,
}: SignalStateViewProps) {
  return (
    <SignalCard className="text-center flex flex-col items-center gap-3 py-7">
      {kind === 'loading' && (
        <Loader2
          className="w-8 h-8 animate-spin text-[var(--ds-purple)]"
          aria-hidden="true"
        />
      )}
      {kind === 'empty' && (
        <Inbox
          className="w-8 h-8 text-[var(--ds-text-secondary)]"
          aria-hidden="true"
        />
      )}
      {kind === 'error' && (
        <ShieldAlert
          className="w-8 h-8 text-[var(--ds-crimson-soft-text)]"
          aria-hidden="true"
        />
      )}
      {kind === 'success' && (
        <CheckCircle2
          className="w-8 h-8 text-[var(--ds-safe)]"
          aria-hidden="true"
        />
      )}
      {kind === 'permission_denied' && (
        <MicOff
          className="w-8 h-8 text-[var(--ds-crimson-soft-text)]"
          aria-hidden="true"
        />
      )}

      <div className="space-y-1 max-w-sm">
        <h4 className="text-base font-semibold text-[var(--ds-text-primary)]">{title}</h4>
        <p className="text-sm text-[var(--ds-text-secondary)] leading-relaxed">
          {supportingText}
        </p>
      </div>

      {actionLabel && onAction && (
        <div className="pt-2">
          <SignalButton
            variant={kind === 'error' || kind === 'permission_denied' ? 'danger' : 'secondary'}
            onClick={onAction}
          >
            {actionLabel}
          </SignalButton>
        </div>
      )}
    </SignalCard>
  );
}

interface SignalAlertDialogProps {
  isOpen: boolean;
  title: string;
  message: string;
  confirmLabel: string;
  dismissLabel?: string;
  isHighRisk?: boolean;
  onConfirm: () => void;
  onDismiss: () => void;
}

export function SignalAlertDialog({
  isOpen,
  title,
  message,
  confirmLabel,
  dismissLabel = 'Cancel',
  isHighRisk = false,
  onConfirm,
  onDismiss,
}: SignalAlertDialogProps) {
  if (!isOpen) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="signal-alert-dialog-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/70 backdrop-blur-sm"
      onClick={onDismiss}
    >
      <div
        className={`w-full max-w-md rounded-2xl bg-[var(--ds-surface)] border p-6 space-y-5 ${
          isHighRisk ? 'border-[#A30D32]/50' : 'border-[#6425A5]/50'
        }`}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-start justify-between gap-4">
          <div className="flex items-center gap-2.5">
            {isHighRisk ? (
              <ShieldAlert className="w-5 h-5 text-[#A30D32] shrink-0" aria-hidden="true" />
            ) : (
              <ShieldCheck className="w-5 h-5 text-[#6425A5] shrink-0" aria-hidden="true" />
            )}
            <h3
              id="signal-alert-dialog-title"
              className="text-lg font-bold text-[var(--ds-text-primary)]"
            >
              {title}
            </h3>
          </div>
          <button
            type="button"
            onClick={onDismiss}
            aria-label="Close dialog"
            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg text-[var(--ds-text-muted)] hover:text-[var(--ds-text-primary)] hover:bg-[var(--ds-container)]"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <p className="text-sm leading-relaxed text-[var(--ds-text-secondary)]">{message}</p>

        <div className="flex items-center justify-end gap-3 pt-1">
          <SignalButton variant="ghost" onClick={onDismiss}>
            {dismissLabel}
          </SignalButton>
          <SignalButton variant={isHighRisk ? 'danger' : 'secondary'} onClick={onConfirm}>
            {confirmLabel}
          </SignalButton>
        </div>
      </div>
    </div>
  );
}
