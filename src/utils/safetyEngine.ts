import {
  AppOriginCategory,
  AppRecord,
  FallbackStepTrace,
  ManufacturerId,
  PrivilegeState,
  RiskLevel,
  SafetyEvaluation,
} from '../types/android';

const CRITICAL_EXACT = new Set([
  'android',
  'com.android.systemui',
  'com.android.settings',
  'com.android.phone',
  'com.android.server.telecom',
  'com.android.providers.telephony',
  'com.android.providers.settings',
  'com.android.packageinstaller',
  'com.google.android.packageinstaller',
  'com.android.permissioncontroller',
  'com.google.android.permissioncontroller',
  'com.android.webview',
  'com.google.android.webview',
  'com.android.keychain',
  'com.android.emergency',
  'com.google.android.gms',
  'com.android.vending',
]);

const CRITICAL_KEYWORDS = [
  'systemui',
  'telephony',
  'emergency',
  'packageinstaller',
  'permissioncontroller',
  'keychain',
  'networkstack',
  'biometric',
  'fingerprint',
  'launcher',
];

const OEM_PREFIXES = [
  'com.samsung.',
  'com.sec.',
  'com.miui.',
  'com.xiaomi.',
  'com.redmi.',
  'com.transsion.',
  'com.tecno.',
  'com.infinix.',
  'com.itel.',
  'com.hios.',
  'com.xos.',
  'com.oppo.',
  'com.coloros.',
  'com.vivo.',
];

const KNOWN_SAFE_BLOAT = [
  'facebook',
  'netflix',
  'spotify',
  'tiktok',
  'palmstore',
  'aha',
  'carlcare',
  'xclub',
  'miui.analytics',
  'msa',
  'joyose',
  'bixby',
  'app.tips',
  'arzone',
  'gamecenter',
  'booking',
];

export function classifyAppOrigin(app: AppRecord): AppOriginCategory {
  if (app.isRestricted) return 'RESTRICTED_OR_UNKNOWN';
  if (app.isDisabled) return 'DISABLED';
  if (app.isHidden) return 'LAUNCHER_HIDDEN';
  if (app.isUpdatedSystemApp) return 'UPDATED_SYSTEM';

  const isOem = OEM_PREFIXES.some((prefix) => app.packageName.startsWith(prefix));
  if (app.isSystemApp) {
    return isOem ? 'MANUFACTURER_INSTALLED' : 'ANDROID_SYSTEM';
  }
  if (isOem) return 'MANUFACTURER_INSTALLED';
  return 'USER_INSTALLED';
}

export function evaluateAppSafety(
  app: AppRecord,
  privileges: PrivilegeState,
  manufacturer: ManufacturerId
): SafetyEvaluation {
  const originCategory = classifyAppOrigin(app);
  const pkgLower = app.packageName.toLowerCase();

  const isCritical =
    CRITICAL_EXACT.has(pkgLower) ||
    (app.isSystemApp && CRITICAL_KEYWORDS.some((kw) => pkgLower.includes(kw))) ||
    (app.isSystemApp &&
      app.requestedPermissions.some(
        (p) =>
          p === 'android.permission.MANAGE_USERS' ||
          p === 'android.permission.INSTALL_PACKAGES' ||
          p === 'android.permission.RECOVERY'
      ));

  const mfgNote = getManufacturerNotes(manufacturer);

  if (isCritical) {
    return {
      packageName: app.packageName,
      originCategory,
      riskLevel: 'RED_PROTECTED',
      safetyReason:
        'Essential Android OS, telephony, security, or launcher infrastructure. Removal or disabling risks boot loops or loss of emergency/system UI services.',
      dependencyInformation: buildDepInfo(app),
      manufacturerNotes: mfgNote,
      isEssentialProtected: true,
      canUninstallNormal: false,
      canUninstallAdb: false,
      canDisable: false,
      canSuspendDeviceOwner: false,
      canHideInLauncher: false,
    };
  }

  if (!app.isSystemApp) {
    return {
      packageName: app.packageName,
      originCategory,
      riskLevel: 'GREEN_SAFE_CANDIDATE',
      safetyReason:
        'User-installed application with no core OS dependencies. Safe for standard uninstall.',
      dependencyInformation: `User-installed app · ${app.requestedPermissions.length} requested permissions`,
      manufacturerNotes: mfgNote,
      isEssentialProtected: false,
      canUninstallNormal: true,
      canUninstallAdb: privileges.isAdbAuthorized,
      canDisable: false,
      canSuspendDeviceOwner: privileges.isDeviceOwner,
      canHideInLauncher: app.launchActivityName !== null,
    };
  }

  const isKnownSafeBloat = KNOWN_SAFE_BLOAT.some((pattern) => pkgLower.includes(pattern));
  const riskLevel: RiskLevel = isKnownSafeBloat ? 'GREEN_SAFE_CANDIDATE' : 'YELLOW_CAUTION';

  return {
    packageName: app.packageName,
    originCategory,
    riskLevel,
    safetyReason: isKnownSafeBloat
      ? 'Pre-installed partner or promotion app. Eligible for disabling, hiding, or authorized ADB removal for your profile.'
      : 'Manufacturer or system module with possible companion dependencies. Extra confirmation is required before modifying.',
    dependencyInformation: buildDepInfo(app),
    manufacturerNotes: mfgNote,
    isEssentialProtected: false,
    canUninstallNormal: app.isUpdatedSystemApp,
    canUninstallAdb: privileges.isAdbAuthorized,
    canDisable: privileges.isAdbAuthorized || (privileges.isRootAvailable && privileges.isRootAuthorized),
    canSuspendDeviceOwner: privileges.isDeviceOwner,
    canHideInLauncher: app.launchActivityName !== null,
  };
}

function buildDepInfo(app: AppRecord): string {
  const parts: string[] = [];
  if (app.isSystemApp) parts.push('Pre-installed system app');
  if (app.isUpdatedSystemApp) parts.push('Has app updates (can revert to factory version)');
  if (!app.launchActivityName) parts.push('Background service without a launcher icon');
  return parts.join(' · ') || 'Standard application';
}

function getManufacturerNotes(manufacturer: ManufacturerId): string {
  switch (manufacturer) {
    case 'samsung':
      return 'Samsung One UI restricts normal disable on Knox-linked packages; authorized ADB or Shizuku can manage them.';
    case 'xiaomi':
      return 'Xiaomi HyperOS/MIUI requires enabling USB Debugging (Security Settings) for ADB app changes.';
    case 'tecno':
      return 'Tecno HiOS preloads regional partner apps; disabling or ADB removal leaves the system partition intact.';
    case 'infinix':
      return 'Infinix XOS bundles XClub and partner utilities; review carefully before removing built-in stores.';
    case 'pixel':
      return 'Google Pixel enforces strict system app permissions and package visibility rules.';
  }
}

export function simulateThirteenStepFallback(
  app: AppRecord,
  safety: SafetyEvaluation,
  privileges: PrivilegeState
): {
  steps: FallbackStepTrace[];
  finalAction:
    | 'UNINSTALL_NORMAL'
    | 'UNINSTALL_ADB_USER'
    | 'DISABLE'
    | 'SUSPEND_PACKAGE'
    | 'LAUNCHER_HIDE'
    | 'BLOCKED_PROTECTED'
    | 'MARKED_RESTRICTED';
  summary: string;
} {
  const steps: FallbackStepTrace[] = [
    {
      step: 1,
      title: 'Inspect application',
      status: 'passed',
      detail: `Selected ${app.appName} (${app.packageName}).`,
    },
    {
      step: 2,
      title: 'Check installation type',
      status: 'passed',
      detail: app.isSystemApp
        ? app.isUpdatedSystemApp
          ? 'Updated system application.'
          : 'Pre-installed system application.'
        : 'User-installed application.',
    },
    {
      step: 3,
      title: 'Evaluate safety & dependencies',
      status: 'passed',
      detail: safety.dependencyInformation,
    },
  ];

  if (safety.isEssentialProtected) {
    steps.push({
      step: 4,
      title: 'Protect essential system app',
      status: 'blocked',
      detail: 'Protected core OS component. All destructive actions are blocked.',
    });
    return {
      steps,
      finalAction: 'BLOCKED_PROTECTED',
      summary: `${app.appName} is protected. Destructive management is blocked.`,
    };
  }

  steps.push({
    step: 4,
    title: 'Verify non-essential status',
    status: 'passed',
    detail: 'Not classified as essential OS infrastructure.',
  });

  if (!app.isSystemApp) {
    steps.push(
      {
        step: 5,
        title: 'Check uninstall support',
        status: 'passed',
        detail: 'User-installed app supports standard Android uninstall.',
      },
      {
        step: 6,
        title: 'Confirm uninstall',
        status: 'executed',
        detail: 'Uses standard Android uninstall confirmation.',
      },
      {
        step: 7,
        title: 'Verify removal',
        status: 'passed',
        detail: `Confirmed ${app.appName} is removed.`,
      }
    );
    return {
      steps,
      finalAction: 'UNINSTALL_NORMAL',
      summary: `Verified: ${app.appName} uninstalled.`,
    };
  }

  steps.push({
    step: 5,
    title: 'Check standard uninstall',
    status: 'skipped',
    detail: 'Pre-installed system apps cannot be uninstalled normally.',
  });

  if (privileges.isAdbAuthorized) {
    steps.push(
      {
        step: 6,
        title: 'Authorized ADB removal',
        status: 'executed',
        detail: `Removed ${app.appName} for your current profile via authorized Shizuku / ADB.`,
      },
      {
        step: 7,
        title: 'Verify removal',
        status: 'passed',
        detail: 'Verified removed from active profile while keeping the factory copy intact.',
      }
    );
    return {
      steps,
      finalAction: 'UNINSTALL_ADB_USER',
      summary: `Verified: ${app.appName} removed for your profile via ADB.`,
    };
  }

  steps.push({
    step: 8,
    title: 'Check app disabling',
    status: 'skipped',
    detail: 'Automatic disabling requires authorized ADB / Shizuku privileges.',
  });

  if (privileges.isDeviceOwner) {
    steps.push(
      {
        step: 10,
        title: 'Check Device Owner suspension',
        status: 'passed',
        detail: 'Device Owner suspension is authorized.',
      },
      {
        step: 11,
        title: 'Suspend & verify',
        status: 'executed',
        detail: `${app.appName} suspended and verified.`,
      }
    );
    return {
      steps,
      finalAction: 'SUSPEND_PACKAGE',
      summary: `Verified: ${app.appName} suspended.`,
    };
  }

  if (app.launchActivityName) {
    steps.push(
      {
        step: 10,
        title: 'Check launcher visibility',
        status: 'passed',
        detail: 'App has a launcher icon and can be hidden in Paperglow.',
      },
      {
        step: 11,
        title: 'Hide from launcher view',
        status: 'executed',
        detail: 'Hidden from the Paperglow launcher list (Android Settings still lists the app).',
      }
    );
    return {
      steps,
      finalAction: 'LAUNCHER_HIDE',
      summary: `Hidden from launcher view: ${app.appName}. System Settings & background services remain unchanged.`,
    };
  }

  steps.push(
    {
      step: 12,
      title: 'Mark Restricted',
      status: 'blocked',
      detail: 'System background app without ADB or Device Owner cannot be removed or hidden.',
    },
    {
      step: 13,
      title: 'Record status',
      status: 'executed',
      detail: 'Saved Restricted status locally.',
    }
  );

  return {
    steps,
    finalAction: 'MARKED_RESTRICTED',
    summary: `Restricted: No supported removal or hiding method available without ADB or Device Owner.`,
  };
}
