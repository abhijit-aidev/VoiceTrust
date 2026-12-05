import React from 'react';
import { Shield } from 'lucide-react';
import { RiskTier } from '../theme/tokens';
import { SignalRiskLabel } from './SignalPrimitives';

export type VoicePulseMode = 'standby' | 'listening' | 'analyzing' | 'alert';

/**
 * Signal Core: Concentric acoustic-security emblem with 24 calibrated radial ticks.
 */
export function SignalCore({
  isHighRisk = false,
  size = 92,
}: {
  isHighRisk?: boolean;
  size?: number;
}) {
  const accent = isHighRisk ? 'var(--ds-crimson)' : 'var(--ds-purple)';
  const ticks = Array.from({ length: 24 }, (_, idx) => {
    const angle = (idx * 15 - 90) * (Math.PI / 180);
    const isMajor = idx % 3 === 0;
    const rInner = isMajor ? 36 : 39;
    const rOuter = 45;
    return {
      idx,
      isMajor,
      x1: 50 + rInner * Math.cos(angle),
      y1: 50 + rInner * Math.sin(angle),
      x2: 50 + rOuter * Math.cos(angle),
      y2: 50 + rOuter * Math.sin(angle),
    };
  });

  return (
    <div
      style={{ width: size, height: size }}
      className="relative inline-flex items-center justify-center shrink-0"
      role="img"
      aria-label={isHighRisk ? 'Signal Core: High Risk Alert' : 'Signal Core: Armed'}
    >
      <svg viewBox="0 0 100 100" className="w-full h-full">
        {ticks.map((tick) => (
          <line
            key={tick.idx}
            x1={tick.x1}
            y1={tick.y1}
            x2={tick.x2}
            y2={tick.y2}
            stroke={tick.isMajor ? accent : 'var(--ds-border)'}
            strokeWidth={tick.isMajor ? 2.4 : 1.3}
            strokeLinecap="round"
          />
        ))}
        <circle
          cx="50"
          cy="50"
          r="30"
          fill="none"
          stroke={accent}
          strokeOpacity="0.4"
          strokeWidth="2"
        />
        <circle cx="50" cy="50" r="23" fill={accent} fillOpacity="0.14" />
      </svg>
      <Shield
        className="w-6 h-6 absolute"
        style={{ color: accent }}
        aria-hidden="true"
      />
    </div>
  );
}

/**
 * Voice Pulse: Multi-bar acoustic amplitude strip driven by capture/analysis state.
 */
export function VoicePulse({ mode = 'standby' }: { mode?: VoicePulseMode }) {
  const baseAmplitudes = [24, 38, 56, 78, 92, 66, 86, 52, 36, 26, 44, 62];
  const colorByMode: Record<VoicePulseMode, string> = {
    standby: 'var(--ds-border)',
    listening: 'var(--ds-purple)',
    analyzing: 'var(--ds-purple-soft-text)',
    alert: 'var(--ds-crimson)',
  };
  const labelByMode: Record<VoicePulseMode, string> = {
    standby: 'Standby · Ready for Audio Input',
    listening: 'Listening · Capturing Voice',
    analyzing: 'Analyzing · Acoustic Verification',
    alert: 'Alert · Synthetic Anomalies Flagged',
  };

  return (
    <div className="space-y-2.5 w-full" aria-label={`Voice Pulse: ${labelByMode[mode]}`}>
      <div className="h-12 flex items-center justify-between gap-2">
        {baseAmplitudes.map((level, idx) => {
          const heightPct = mode === 'standby' ? Math.max(16, Math.round(level * 0.34)) : level;
          return (
            <span
              key={idx}
              className="flex-1 rounded-full transition-all duration-200"
              style={{
                height: `${heightPct}%`,
                backgroundColor: colorByMode[mode],
              }}
            />
          );
        })}
      </div>
      <p className="font-mono text-xs text-[var(--ds-text-muted)]">{labelByMode[mode]}</p>
    </div>
  );
}

/**
 * Threat Meter: Calibrated 4-segment voice risk gauge paired with accessible label & icon.
 */
export function ThreatMeter({
  tier,
  signalIndex,
}: {
  tier: RiskTier;
  signalIndex?: number | null;
}) {
  const activeCount: Record<RiskTier, number> = {
    UNVERIFIED: 0,
    INCONCLUSIVE: 2,
    LOW: 1,
    ELEVATED: 3,
    HIGH: 4,
  };
  const activeColor: Record<RiskTier, string> = {
    UNVERIFIED: 'var(--ds-border)',
    INCONCLUSIVE: 'var(--ds-purple)',
    LOW: 'var(--ds-safe)',
    ELEVATED: 'var(--ds-warning)',
    HIGH: 'var(--ds-crimson)',
  };

  const filledSegments = activeCount[tier];

  return (
    <div className="space-y-3 w-full">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <SignalRiskLabel tier={tier} />
        <span className="font-mono text-xs tabular-nums text-[var(--ds-text-secondary)]">
          Model Score: {typeof signalIndex === 'number' ? `${signalIndex} / 100` : '—'}
        </span>
      </div>
      <div className="grid grid-cols-4 gap-2" aria-hidden="true">
        {[0, 1, 2, 3].map((segment) => (
          <div
            key={segment}
            className="h-2.5 rounded transition-colors duration-200"
            style={{
              backgroundColor:
                segment < filledSegments ? activeColor[tier] : 'var(--ds-container)',
            }}
          />
        ))}
      </div>
    </div>
  );
}

/**
 * Protection Ring: Circular sweep arc showing active protection readiness.
 */
export function ProtectionRing({
  coverageFraction,
  statusTitle,
  statusSubtitle,
  isWarning = false,
  size = 120,
}: {
  coverageFraction: number;
  statusTitle: string;
  statusSubtitle: string;
  isWarning?: boolean;
  size?: number;
}) {
  const radius = 44;
  const circumference = 2 * Math.PI * radius;
  const clamped = Math.max(0, Math.min(1, coverageFraction));
  const dashOffset = circumference * (1 - clamped);
  const strokeColor = isWarning ? 'var(--ds-crimson)' : 'var(--ds-purple)';

  return (
    <div
      style={{ width: size, height: size }}
      className="relative inline-flex items-center justify-center shrink-0"
      role="img"
      aria-label={`Protection Ring: ${statusTitle}, ${statusSubtitle}`}
    >
      <svg viewBox="0 0 100 100" className="w-full h-full -rotate-90">
        <circle
          cx="50"
          cy="50"
          r={radius}
          fill="none"
          stroke="var(--ds-container)"
          strokeWidth="8"
        />
        <circle
          cx="50"
          cy="50"
          r={radius}
          fill="none"
          stroke={strokeColor}
          strokeWidth="8"
          strokeLinecap="round"
          strokeDasharray={circumference}
          strokeDashoffset={dashOffset}
          className="transition-all duration-300"
        />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center px-2">
        <span className="font-display text-base font-bold text-[var(--ds-text-primary)] leading-tight">
          {statusTitle}
        </span>
        <span className="text-[11px] font-medium text-[var(--ds-text-muted)]">
          {statusSubtitle}
        </span>
      </div>
    </div>
  );
}
