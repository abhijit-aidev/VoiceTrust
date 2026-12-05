export type ThemeMode = 'dark' | 'light';
export type RiskTier = 'UNVERIFIED' | 'INCONCLUSIVE' | 'LOW' | 'ELEVATED' | 'HIGH';

export interface BrandColorSpec {
  name: string;
  kotlinToken: string;
  hex: string;
  role: string;
  usage: string;
  contrastNote: string;
}

export interface TypographyTokenSpec {
  name: string;
  fontFamily: string;
  kotlinStyle: string;
  size: string;
  weight: string;
  lineHeight: string;
  sample: string;
}

export const BRAND_IDENTITY = {
  appName: 'VoiceTrust AI',
  systemName: 'DARK SIGNAL — VOICE SECURITY',
  tagline: "Don't Trust Every Voice. Verify It.",
};

export const CORE_BRAND_COLORS: BrandColorSpec[] = [
  {
    name: 'Deep Black',
    kotlinToken: 'DarkSignalPalette.DeepBlack',
    hex: '#101014',
    role: 'Dark Canvas · Light Primary Ink',
    usage: 'Primary dark-mode background and high-contrast light-mode foreground',
    contrastNote: '16.4:1 vs Off-White',
  },
  {
    name: 'Off-White',
    kotlinToken: 'DarkSignalPalette.OffWhite',
    hex: '#F5F0E8',
    role: 'Dark Ink · Light Warm Canvas',
    usage: 'Readable dark-mode typography and crafted warm light-mode surface',
    contrastNote: '16.4:1 vs Deep Black',
  },
  {
    name: 'Crimson Red',
    kotlinToken: 'DarkSignalPalette.CrimsonRed',
    hex: '#A30D32',
    role: 'High-Risk States & Warnings',
    usage: 'Synthetic-voice alerts, high-risk confirmation buttons, error borders',
    contrastNote: '7.2:1 on Off-White · 6.6:1 w/ Off-White text',
  },
  {
    name: 'Royal Purple',
    kotlinToken: 'DarkSignalPalette.RoyalPurple',
    hex: '#6425A5',
    role: 'Secondary Actions & Selected Accents',
    usage: 'Active bottom nav indicator, Protection Ring, Signal Core, focus rings',
    contrastNote: '7.1:1 on Off-White · 6.3:1 w/ Off-White text',
  },
];

export const SURFACE_PAIRS = [
  {
    role: 'Primary Canvas',
    darkHex: '#101014',
    lightHex: '#F5F0E8',
    token: 'colors.canvas',
  },
  {
    role: 'Elevated Card Surface',
    darkHex: '#17171E',
    lightHex: '#FFFFFF',
    token: 'colors.surfaceElevated',
  },
  {
    role: 'Recessed Container',
    darkHex: '#1F1F28',
    lightHex: '#EBE5DB',
    token: 'colors.surfaceContainer',
  },
  {
    role: 'Hairline Border',
    darkHex: '#2D2D3A',
    lightHex: '#D6CEC2',
    token: 'colors.hairlineBorder',
  },
  {
    role: 'Verified / Safe Accent',
    darkHex: '#2EA37E',
    lightHex: '#166B52',
    token: 'colors.safe',
  },
  {
    role: 'Elevated Caution Accent',
    darkHex: '#D99B38',
    lightHex: '#945E0B',
    token: 'colors.warning',
  },
];

export const DARK_SIGNAL_TYPOGRAPHY: TypographyTokenSpec[] = [
  {
    name: 'Display Small',
    fontFamily: 'Space Grotesk',
    kotlinStyle: 'typography.displaySmall',
    size: '32sp',
    weight: 'Bold (700)',
    lineHeight: '38sp',
    sample: "Don't Trust Every Voice. Verify It.",
  },
  {
    name: 'Headline Medium',
    fontFamily: 'Space Grotesk',
    kotlinStyle: 'typography.headlineMedium',
    size: '24sp',
    weight: 'Bold (700)',
    lineHeight: '30sp',
    sample: 'Voice Security Overview',
  },
  {
    name: 'Title Large',
    fontFamily: 'Space Grotesk',
    kotlinStyle: 'typography.titleLarge',
    size: '20sp',
    weight: 'SemiBold (600)',
    lineHeight: '26sp',
    sample: 'Protection Ring',
  },
  {
    name: 'Body Large',
    fontFamily: 'Inter',
    kotlinStyle: 'typography.bodyLarge',
    size: '16sp',
    weight: 'Regular (400)',
    lineHeight: '24sp',
    sample: 'Confirm whether an incoming caller or voice note is human before acting.',
  },
  {
    name: 'Label Medium',
    fontFamily: 'JetBrains Mono',
    kotlinStyle: 'typography.labelMedium',
    size: '12sp',
    weight: 'Mono Medium (500)',
    lineHeight: '16sp',
    sample: '16,000 Hz · MONO · 16-BIT PCM · SIGNAL INDEX 00%',
  },
];
