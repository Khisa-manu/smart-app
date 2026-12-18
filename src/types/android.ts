export type ManufacturerId = 'samsung' | 'xiaomi' | 'tecno' | 'infinix' | 'pixel';

export type AppOriginCategory =
  | 'USER_INSTALLED'
  | 'MANUFACTURER_INSTALLED'
  | 'ANDROID_SYSTEM'
  | 'UPDATED_SYSTEM'
  | 'DISABLED'
  | 'LAUNCHER_HIDDEN'
  | 'RESTRICTED_OR_UNKNOWN';

export type RiskLevel =
  | 'GREEN_SAFE_CANDIDATE'
  | 'YELLOW_CAUTION'
  | 'RED_PROTECTED';

export type NavSection =
  | 'dashboard'
  | 'monitor'
  | 'applications'
  | 'debloater'
  | 'hidden'
  | 'settings'
  | 'source';

export type DateFilterOption = 'TODAY' | 'YESTERDAY' | 'LAST_7_DAYS' | 'LAST_30_DAYS' | 'CUSTOM';

export interface AppRecord {
  packageName: string;
  appName: string;
  versionName: string;
  versionCode: number;
  isSystemApp: boolean;
  isUpdatedSystemApp: boolean;
  isDisabled: boolean;
  isHidden: boolean;
  isSuspended: boolean;
  isRemovedForUser: boolean;
  isRestricted: boolean;
  installationSource: string | null;
  category: string;
  targetSdk: number;
  firstInstallTime: number;
  lastUpdateTime: number;
  launchActivityName: string | null;
  requestedPermissions: string[];
  lastScanned: number;
  customNote?: string;
}

export interface ActivityEventRecord {
  id: string;
  packageName: string;
  appName: string;
  eventType: 'ACTIVITY_RESUMED' | 'ACTIVITY_PAUSED';
  eventTimestamp: number;
  foregroundDurationMs: number;
  isUnexpected: boolean;
  unexpectedReason: string | null;
}

export interface ActionLogRecord {
  id: string;
  packageName: string;
  appName: string;
  actionType: string;
  previousState: string;
  resultingState: string;
  actionTimestamp: number;
  operationSuccess: boolean;
  errorMessage: string | null;
  restorationMethod: string | null;
}

export interface SafetyEvaluation {
  packageName: string;
  originCategory: AppOriginCategory;
  riskLevel: RiskLevel;
  safetyReason: string;
  dependencyInformation: string;
  manufacturerNotes: string;
  isEssentialProtected: boolean;
  canUninstallNormal: boolean;
  canUninstallAdb: boolean;
  canDisable: boolean;
  canSuspendDeviceOwner: boolean;
  canHideInLauncher: boolean;
}

export interface PrivilegeState {
  hasUsageAccess: boolean;
  hasNotifications: boolean;
  isAdbAuthorized: boolean;
  isDeviceOwner: boolean;
  isRootAvailable: boolean;
  isRootAuthorized: boolean;
  monitoringEnabled: boolean;
}

export interface FallbackStepTrace {
  step: number;
  title: string;
  status: 'passed' | 'skipped' | 'blocked' | 'executed';
  detail: string;
}
