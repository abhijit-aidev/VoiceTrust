export type BottomNavRouteKey = 'home' | 'voice_lab' | 'history' | 'safety';
export type TopBarRouteKey = 'settings' | 'privacy_center';
export type OnboardingRouteKey = 'onboarding' | 'onboarding_replay';
export type DetailRouteKey = 'analysis_result';
export type AppRouteKey = BottomNavRouteKey | TopBarRouteKey | OnboardingRouteKey | DetailRouteKey;

export type NotificationPermissionState = 'not_requested' | 'granted' | 'denied';

export interface DestinationSpec {
  route: BottomNavRouteKey;
  label: string;
  title: string;
  purpose: string;
  primaryAction: string;
}

export interface UtilityDestinationSpec {
  route: TopBarRouteKey;
  title: string;
  purpose: string;
}

export const BOTTOM_NAV_DESTINATIONS: DestinationSpec[] = [
  {
    route: 'home',
    label: 'Home',
    title: 'Voice Security Overview',
    purpose: 'Check live shield readiness and jump directly into voice verification.',
    primaryAction: 'Open Voice Lab',
  },
  {
    route: 'voice_lab',
    label: 'Voice Lab',
    title: 'Voice Verification Lab',
    purpose: 'Inspect suspicious voice recordings with calibrated acoustic risk readouts.',
    primaryAction: 'Prepare Audio Session',
  },
  {
    route: 'history',
    label: 'History',
    title: 'Verification History',
    purpose: 'Review past voice checks, risk tiers, and local audit entries.',
    primaryAction: 'Go to Voice Lab',
  },
  {
    route: 'safety',
    label: 'Safety',
    title: 'Voice Scam Defense',
    purpose: 'Understand risk tiers and immediate defense steps against cloning scams.',
    primaryAction: 'Review Risk Protocol',
  },
];

export const TOP_BAR_DESTINATIONS: UtilityDestinationSpec[] = [
  {
    route: 'privacy_center',
    title: 'Privacy Center',
    purpose: 'Manage permissions, review local processing facts, and revisit onboarding privacy explanations.',
  },
  {
    route: 'settings',
    title: 'Settings',
    purpose: 'Switch between DARK SIGNAL Dark and Light themes and replay the onboarding guide.',
  },
];
