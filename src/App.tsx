import { useEffect, useMemo, useState } from 'react';
import {
  AlertCircle,
  AlertTriangle,
  BarChart3,
  Check,
  CheckCircle2,
  ChevronRight,
  Clock,
  Code2,
  EyeOff,
  History,
  Home,
  LayoutGrid,
  Lock,
  Menu,
  Moon,
  PackageMinus,
  RotateCcw,
  Search,
  Settings as SettingsIcon,
  ShieldCheck,
  Smartphone,
  Sun,
  Terminal,
  Trash2,
  User,
  X,
} from 'lucide-react';
import { AndroidSourceView } from './components/AndroidSourceView';
import { AppDetailModal } from './components/AppDetailModal';
import { BulkSafetyReviewModal } from './components/BulkSafetyReviewModal';
import { AppBrandIcon, PaperglowShieldLogo } from './components/PaperglowBrandMark';
import { buildSeedActivityTimeline, MANUFACTURER_PRESETS } from './data/deviceProfiles';
import {
  ActionLogRecord,
  ActivityEventRecord,
  AppRecord,
  DateFilterOption,
  ManufacturerId,
  NavSection,
  PrivilegeState,
} from './types/android';
import { classifyAppOrigin, evaluateAppSafety, simulateThirteenStepFallback } from './utils/safetyEngine';

const STORAGE_KEY = 'paperglow_app_manager_workspace_v1';

interface PersistedWorkspaceState {
  manufacturer: ManufacturerId;
  apps: AppRecord[];
  activities: ActivityEventRecord[];
  actionLogs: ActionLogRecord[];
  privileges: PrivilegeState;
  darkMode: boolean;
  onboardingCompleted: boolean;
  lastSyncedAt: number;
}

function loadInitialState(): PersistedWorkspaceState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      return JSON.parse(raw) as PersistedWorkspaceState;
    }
  } catch {
    // fallback to seed state
  }
  const preset = MANUFACTURER_PRESETS.samsung;
  return {
    manufacturer: 'samsung',
    apps: preset.apps,
    activities: buildSeedActivityTimeline(preset.apps),
    actionLogs: [],
    privileges: {
      hasUsageAccess: true,
      hasNotifications: true,
      isAdbAuthorized: false,
      isDeviceOwner: false,
      isRootAvailable: false,
      isRootAuthorized: false,
      monitoringEnabled: true,
    },
    darkMode: false,
    onboardingCompleted: true,
    lastSyncedAt: Date.now(),
  };
}

function formatDuration(ms: number): string {
  const totalSec = Math.max(0, Math.floor(ms / 1000));
  const hrs = Math.floor(totalSec / 3600);
  const mins = Math.floor((totalSec % 3600) / 60);
  const secs = totalSec % 60;
  if (hrs > 0) return `${hrs}h ${mins}m`;
  if (mins > 0) return `${mins}m ${secs}s`;
  return `${secs}s`;
}

function formatTime(ts: number): string {
  return new Date(ts).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function formatDateTime(ts: number): string {
  return new Date(ts).toLocaleString([], {
    month: 'short',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export default function App() {
  const [state, setState] = useState<PersistedWorkspaceState>(loadInitialState);
  const [activeNav, setActiveNav] = useState<NavSection>('dashboard');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [isScanning, setIsScanning] = useState(false);
  const [feedbackNotice, setFeedbackNotice] = useState<string | null>(null);

  const [appSearch, setAppSearch] = useState('');
  const [appFilter, setAppFilter] = useState<
    'ALL' | 'USER' | 'MANUFACTURER' | 'SYSTEM' | 'DISABLED' | 'HIDDEN'
  >('ALL');

  const [activitySearch, setActivitySearch] = useState('');
  const [dateFilter, setDateFilter] = useState<DateFilterOption>('TODAY');
  const [customStart, setCustomStart] = useState('');
  const [customEnd, setCustomEnd] = useState('');

  const [debloatSearch, setDebloatSearch] = useState('');
  const [selectedBulkPackages, setSelectedBulkPackages] = useState<string[]>([]);
  const [bulkReviewOpen, setBulkReviewOpen] = useState(false);

  const [inspectedPkg, setInspectedPkg] = useState<string | null>(null);
  const [rootConfirmOpen, setRootConfirmOpen] = useState(false);
  const [onboardingModalOpen, setOnboardingModalOpen] = useState(false);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', state.darkMode);
  }, [state.darkMode]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // ignore storage quota errors
    }
  }, [state]);

  const safetyByPkg = useMemo(() => {
    const map = new Map<string, ReturnType<typeof evaluateAppSafety>>();
    for (const app of state.apps) {
      map.set(app.packageName, evaluateAppSafety(app, state.privileges, state.manufacturer));
    }
    return map;
  }, [state.apps, state.privileges, state.manufacturer]);

  const inspectedApp = useMemo(
    () => state.apps.find((a) => a.packageName === inspectedPkg) ?? null,
    [state.apps, inspectedPkg]
  );
  const inspectedSafety = inspectedApp ? safetyByPkg.get(inspectedApp.packageName) ?? null : null;
  const activePreset = MANUFACTURER_PRESETS[state.manufacturer];

  const handleSwitchManufacturer = (mfg: ManufacturerId) => {
    const nextPreset = MANUFACTURER_PRESETS[mfg];
    setState((prev) => ({
      ...prev,
      manufacturer: mfg,
      apps: nextPreset.apps,
      activities: buildSeedActivityTimeline(nextPreset.apps),
      actionLogs: [],
      lastSyncedAt: Date.now(),
    }));
    setSelectedBulkPackages([]);
    setFeedbackNotice(`Switched device profile to ${nextPreset.label} ${nextPreset.deviceModel}.`);
  };

  const handleScanPackages = () => {
    setIsScanning(true);
    setTimeout(() => {
      const nowTs = Date.now();
      setState((prev) => ({
        ...prev,
        lastSyncedAt: nowTs,
        apps: prev.apps.map((a) => ({ ...a, lastScanned: nowTs })),
      }));
      setIsScanning(false);
      setFeedbackNotice(
        `Scanned ${state.apps.length} applications and refreshed ${
          state.privileges.hasUsageAccess ? state.activities.length : 0
        } activity records.`
      );
    }, 320);
  };

  const executePackageAction = (
    app: AppRecord,
    action:
      | 'UNINSTALL_NORMAL'
      | 'UNINSTALL_ADB_USER'
      | 'UNINSTALL_ROOT'
      | 'DISABLE'
      | 'LAUNCHER_HIDE'
      | 'SUSPEND_PACKAGE'
      | 'RESTORE'
      | 'RUN_FALLBACK'
  ) => {
    const safety = safetyByPkg.get(app.packageName);
    if (!safety) return;

    if (action !== 'RESTORE' && safety.isEssentialProtected) {
      setFeedbackNotice(`Blocked: ${app.appName} is a protected system app and cannot be modified.`);
      return;
    }

    const previousState = app.isRemovedForUser
      ? 'REMOVED_USER_0'
      : app.isDisabled
      ? 'DISABLED'
      : app.isSuspended
      ? 'SUSPENDED'
      : app.isHidden
      ? 'LAUNCHER_HIDDEN'
      : 'ACTIVE';

    let resolvedAction = action;
    if (action === 'RUN_FALLBACK') {
      const sim = simulateThirteenStepFallback(app, safety, state.privileges);
      if (sim.finalAction === 'BLOCKED_PROTECTED') {
        setFeedbackNotice(sim.summary);
        return;
      }
      if (sim.finalAction === 'MARKED_RESTRICTED') {
        setState((prev) => ({
          ...prev,
          apps: prev.apps.map((item) =>
            item.packageName === app.packageName ? { ...item, isRestricted: true } : item
          ),
          actionLogs: [
            {
              id: `act-${Date.now()}`,
              packageName: app.packageName,
              appName: app.appName,
              actionType: 'MARKED_RESTRICTED',
              previousState,
              resultingState: 'RESTRICTED',
              actionTimestamp: Date.now(),
              operationSuccess: false,
              errorMessage: 'No authorized uninstall, disable, suspension, or launcher-hide mechanism available.',
              restorationMethod: null,
            },
            ...prev.actionLogs,
          ],
        }));
        setFeedbackNotice(sim.summary);
        return;
      }
      resolvedAction = sim.finalAction;
    }

    if (resolvedAction === 'RESTORE') {
      const canRestoreSystemAdb = app.isRemovedForUser && app.isSystemApp && state.privileges.isAdbAuthorized;
      if (app.isRemovedForUser && !app.isSystemApp) {
        setFeedbackNotice(
          `${app.appName} is a user-installed app removed from the device. Reinstall it from Google Play or its original APK.`
        );
        return;
      }
      if (app.isRemovedForUser && app.isSystemApp && !state.privileges.isAdbAuthorized) {
        setFeedbackNotice(
          `Restoring ${app.appName} after ADB removal requires ADB / Shizuku authorization.`
        );
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: prev.apps.map((item) =>
          item.packageName === app.packageName
            ? {
                ...item,
                isDisabled: false,
                isHidden: false,
                isSuspended: false,
                isRemovedForUser: false,
                isRestricted: false,
              }
            : item
        ),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: canRestoreSystemAdb ? 'REINSTALL_ADB_EXISTING' : 'RESTORE_STATE',
            previousState,
            resultingState: 'ACTIVE',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: null,
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(`Verified: ${app.appName} restored to active state.`);
      return;
    }

    if (resolvedAction === 'UNINSTALL_NORMAL') {
      if (app.isSystemApp && !app.isUpdatedSystemApp) {
        setFeedbackNotice(
          `${app.appName} is a pre-installed system package and cannot be removed via normal uninstall.`
        );
        return;
      }
      if (app.isUpdatedSystemApp) {
        setState((prev) => ({
          ...prev,
          apps: prev.apps.map((item) =>
            item.packageName === app.packageName ? { ...item, isUpdatedSystemApp: false } : item
          ),
          actionLogs: [
            {
              id: `act-${Date.now()}`,
              packageName: app.packageName,
              appName: app.appName,
              actionType: 'UNINSTALL_UPDATES',
              previousState,
              resultingState: 'FACTORY_SYSTEM_VERSION',
              actionTimestamp: Date.now(),
              operationSuccess: true,
              errorMessage: null,
              restorationMethod: 'UPDATE_VIA_PLAY_STORE',
            },
            ...prev.actionLogs,
          ],
        }));
        setFeedbackNotice(`Verified: Reverted updates on ${app.appName} to factory system version.`);
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: prev.apps.filter((item) => item.packageName !== app.packageName),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'UNINSTALL_NORMAL',
            previousState,
            resultingState: 'UNINSTALLED',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: 'REINSTALL_FROM_PLAY_STORE',
          },
          ...prev.actionLogs,
        ],
      }));
      setInspectedPkg(null);
      setFeedbackNotice(`Verified: ${app.appName} uninstalled.`);
      return;
    }

    if (resolvedAction === 'UNINSTALL_ADB_USER') {
      if (!state.privileges.isAdbAuthorized) {
        setFeedbackNotice('ADB / Shizuku authorization is required for ADB app removal.');
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: app.isSystemApp
          ? prev.apps.map((item) =>
              item.packageName === app.packageName ? { ...item, isRemovedForUser: true } : item
            )
          : prev.apps.filter((item) => item.packageName !== app.packageName),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'UNINSTALL_ADB_USER',
            previousState,
            resultingState: 'REMOVED_USER_0',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: app.isSystemApp ? 'ADB_INSTALL_EXISTING' : 'REINSTALL_FROM_STORE',
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(
        app.isSystemApp
          ? `Verified: ${app.appName} removed for your profile (factory copy intact).`
          : `Verified: ${app.appName} uninstalled via ADB.`
      );
      return;
    }

    if (resolvedAction === 'UNINSTALL_ROOT') {
      if (!state.privileges.isRootAvailable || !state.privileges.isRootAuthorized) {
        setFeedbackNotice('Root mode must be available and explicitly authorized in Settings.');
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: app.isSystemApp
          ? prev.apps.map((item) =>
              item.packageName === app.packageName ? { ...item, isRemovedForUser: true } : item
            )
          : prev.apps.filter((item) => item.packageName !== app.packageName),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'UNINSTALL_ROOT',
            previousState,
            resultingState: 'REMOVED_USER_0',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: app.isSystemApp ? 'ADB_INSTALL_EXISTING' : 'REINSTALL_FROM_STORE',
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(`Verified root operation completed on ${app.appName}.`);
      return;
    }

    if (resolvedAction === 'DISABLE') {
      if (!state.privileges.isAdbAuthorized && !(state.privileges.isRootAvailable && state.privileges.isRootAuthorized)) {
        setFeedbackNotice(
          'Automatic disabling requires authorized ADB (Shizuku). Without ADB, disable manually in Android Settings.'
        );
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: prev.apps.map((item) =>
          item.packageName === app.packageName ? { ...item, isDisabled: true } : item
        ),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'DISABLE',
            previousState,
            resultingState: 'DISABLED',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: 'ENABLE_VIA_ADB_OR_SETTINGS',
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(`Verified: ${app.appName} disabled.`);
      return;
    }

    if (resolvedAction === 'LAUNCHER_HIDE') {
      if (!app.launchActivityName) {
        setFeedbackNotice(`${app.appName} has no launcher icon and cannot be hidden from the app drawer.`);
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: prev.apps.map((item) =>
          item.packageName === app.packageName ? { ...item, isHidden: true } : item
        ),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'LAUNCHER_HIDE',
            previousState,
            resultingState: 'LAUNCHER_HIDDEN',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: 'UNHIDE_IN_LAUNCHER',
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(
        `Hidden ${app.appName} from Paperglow launcher view. Android Settings visibility remains unchanged.`
      );
      return;
    }

    if (resolvedAction === 'SUSPEND_PACKAGE') {
      if (!state.privileges.isDeviceOwner) {
        setFeedbackNotice('App suspension requires Device Owner privileges.');
        return;
      }
      setState((prev) => ({
        ...prev,
        apps: prev.apps.map((item) =>
          item.packageName === app.packageName ? { ...item, isSuspended: true } : item
        ),
        actionLogs: [
          {
            id: `act-${Date.now()}`,
            packageName: app.packageName,
            appName: app.appName,
            actionType: 'SUSPEND_PACKAGE',
            previousState,
            resultingState: 'SUSPENDED',
            actionTimestamp: Date.now(),
            operationSuccess: true,
            errorMessage: null,
            restorationMethod: 'UNSUSPEND_DEVICE_OWNER',
          },
          ...prev.actionLogs,
        ],
      }));
      setFeedbackNotice(`Verified: ${app.appName} suspended.`);
    }
  };

  const activeInventory = useMemo(
    () => state.apps.filter((a) => !a.isRemovedForUser),
    [state.apps]
  );
  const userAppsCount = activeInventory.filter((a) => !a.isSystemApp).length;
  const systemAppsCount = activeInventory.filter((a) => a.isSystemApp).length;
  const unexpectedEvents = useMemo(
    () => (state.privileges.hasUsageAccess ? state.activities.filter((e) => e.isUnexpected) : []),
    [state.activities, state.privileges.hasUsageAccess]
  );
  const needsReviewCount = useMemo(
    () => new Set(unexpectedEvents.map((e) => e.packageName)).size,
    [unexpectedEvents]
  );

  const filteredActivities = useMemo(() => {
    if (!state.privileges.hasUsageAccess) return [];
    const nowTs = Date.now();
    const dayMs = 24 * 60 * 60 * 1000;
    const startOfToday = new Date();
    startOfToday.setHours(0, 0, 0, 0);
    const todayMs = startOfToday.getTime();

    return state.activities.filter((evt) => {
      const matchQuery =
        !activitySearch.trim() ||
        evt.appName.toLowerCase().includes(activitySearch.toLowerCase()) ||
        evt.packageName.toLowerCase().includes(activitySearch.toLowerCase());
      if (!matchQuery) return false;

      switch (dateFilter) {
        case 'TODAY':
          return evt.eventTimestamp >= todayMs;
        case 'YESTERDAY':
          return evt.eventTimestamp >= todayMs - dayMs && evt.eventTimestamp < todayMs;
        case 'LAST_7_DAYS':
          return evt.eventTimestamp >= nowTs - 7 * dayMs;
        case 'LAST_30_DAYS':
          return evt.eventTimestamp >= nowTs - 30 * dayMs;
        case 'CUSTOM': {
          const s = customStart ? new Date(customStart).getTime() : 0;
          const e = customEnd ? new Date(customEnd).getTime() + dayMs : nowTs;
          return evt.eventTimestamp >= s && evt.eventTimestamp <= e;
        }
      }
    });
  }, [
    state.activities,
    state.privileges.hasUsageAccess,
    activitySearch,
    dateFilter,
    customStart,
    customEnd,
  ]);

  const usageStatsSummary = useMemo(() => {
    const map = new Map<
      string,
      { packageName: string; appName: string; launches: number; durationMs: number; lastSeen: number }
    >();
    const sourceEvents = state.privileges.hasUsageAccess ? filteredActivities : [];
    for (const evt of sourceEvents) {
      const existing = map.get(evt.packageName) ?? {
        packageName: evt.packageName,
        appName: evt.appName,
        launches: 0,
        durationMs: 0,
        lastSeen: 0,
      };
      existing.launches += 1;
      existing.durationMs += evt.foregroundDurationMs;
      existing.lastSeen = Math.max(existing.lastSeen, evt.eventTimestamp);
      map.set(evt.packageName, existing);
    }
    return Array.from(map.values()).sort((a, b) => b.durationMs - a.durationMs);
  }, [filteredActivities, state.privileges.hasUsageAccess]);

  const topUsedApp = useMemo(() => {
    if (!state.privileges.hasUsageAccess || state.activities.length === 0) return null;
    const map = new Map<string, { packageName: string; appName: string; durationMs: number; launches: number }>();
    for (const evt of state.activities) {
      const cur = map.get(evt.packageName) ?? {
        packageName: evt.packageName,
        appName: evt.appName,
        durationMs: 0,
        launches: 0,
      };
      cur.durationMs += evt.foregroundDurationMs;
      cur.launches += 1;
      map.set(evt.packageName, cur);
    }
    return Array.from(map.values()).sort((a, b) => b.durationMs - a.durationMs)[0] ?? null;
  }, [state.activities, state.privileges.hasUsageAccess]);

  const filteredApps = useMemo(() => {
    return activeInventory.filter((app) => {
      const matchSearch =
        !appSearch.trim() ||
        app.appName.toLowerCase().includes(appSearch.toLowerCase()) ||
        app.packageName.toLowerCase().includes(appSearch.toLowerCase());
      if (!matchSearch) return false;

      const origin = classifyAppOrigin(app);
      switch (appFilter) {
        case 'ALL':
          return true;
        case 'USER':
          return !app.isSystemApp;
        case 'MANUFACTURER':
          return origin === 'MANUFACTURER_INSTALLED';
        case 'SYSTEM':
          return app.isSystemApp;
        case 'DISABLED':
          return app.isDisabled;
        case 'HIDDEN':
          return app.isHidden;
      }
    });
  }, [activeInventory, appSearch, appFilter]);

  const debloatApps = useMemo(() => {
    return activeInventory.filter((app) => {
      const match =
        !debloatSearch.trim() ||
        app.appName.toLowerCase().includes(debloatSearch.toLowerCase()) ||
        app.packageName.toLowerCase().includes(debloatSearch.toLowerCase());
      return match;
    });
  }, [activeInventory, debloatSearch]);

  const recoverableApps = useMemo(
    () =>
      state.apps.filter(
        (a) => a.isHidden || a.isDisabled || a.isSuspended || a.isRemovedForUser
      ),
    [state.apps]
  );

  const bulkSelectedReviewItems = useMemo(() => {
    return selectedBulkPackages
      .map((pkg) => {
        const app = state.apps.find((a) => a.packageName === pkg);
        const safety = safetyByPkg.get(pkg);
        return app && safety ? { app, safety } : null;
      })
      .filter((x): x is NonNullable<typeof x> => x !== null);
  }, [selectedBulkPackages, state.apps, safetyByPkg]);

  const handleConfirmBulkFallback = () => {
    let executedCount = 0;
    for (const { app, safety } of bulkSelectedReviewItems) {
      if (!safety.isEssentialProtected) {
        executePackageAction(app, 'RUN_FALLBACK');
        executedCount += 1;
      }
    }
    setBulkReviewOpen(false);
    setSelectedBulkPackages([]);
    setFeedbackNotice(`Completed individual fallback verification across ${executedCount} eligible package(s).`);
  };

  const navItems: Array<{ id: NavSection; label: string; shortLabel: string; icon: typeof Home }> = [
    { id: 'dashboard', label: 'Dashboard', shortLabel: 'Home', icon: Home },
    { id: 'monitor', label: 'Activity Monitor', shortLabel: 'Activity', icon: BarChart3 },
    { id: 'applications', label: 'All Applications', shortLabel: 'Apps', icon: LayoutGrid },
    { id: 'debloater', label: 'Debloater', shortLabel: 'Debloat', icon: PackageMinus },
    { id: 'hidden', label: 'Hidden & Recovery', shortLabel: 'Hidden', icon: EyeOff },
    { id: 'settings', label: 'Settings', shortLabel: 'Settings', icon: SettingsIcon },
    { id: 'source', label: 'Android Project', shortLabel: 'Project', icon: Code2 },
  ];

  const mobileBottomItems = navItems.filter((n) =>
    ['dashboard', 'monitor', 'applications', 'debloater', 'hidden', 'settings'].includes(n.id)
  );

  const miniChartBars = useMemo(() => {
    if (!state.privileges.hasUsageAccess || state.activities.length === 0) return [];
    const totals = new Map<string, number>();
    for (const evt of state.activities) {
      totals.set(evt.packageName, (totals.get(evt.packageName) ?? 0) + evt.foregroundDurationMs);
    }
    const sorted = Array.from(totals.values())
      .sort((a, b) => b - a)
      .slice(0, 7);
    const maxVal = Math.max(1, ...sorted);
    return sorted.map((val) => Math.max(18, Math.round((val / maxVal) * 100)));
  }, [state.activities, state.privileges.hasUsageAccess]);

  return (
    <div className="min-h-screen bg-[#F5F6FA] text-[#1E2538] dark:bg-[#0F131F] dark:text-slate-100 flex pb-16 lg:pb-0">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex lg:w-64 lg:flex-col border-r border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] shrink-0">
        <div className="h-16 px-5 flex items-center gap-2.5 border-b border-[#E8ECF4] dark:border-[#283148]">
          <PaperglowShieldLogo className="w-8 h-8 shrink-0" />
          <div className="font-display font-semibold text-[15px] tracking-tight whitespace-nowrap truncate">
            <span className="text-[#1E2538] dark:text-slate-100">Paperglow </span>
            <span className="text-[#EC1D64] dark:text-[#F43F7A]">App Manager</span>
          </div>
        </div>

        <nav className="flex-1 p-3 space-y-1" aria-label="Primary navigation">
          {navItems.map((item) => {
            const Icon = item.icon;
            const active = activeNav === item.id;
            return (
              <button
                key={item.id}
                onClick={() => setActiveNav(item.id)}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 text-sm font-medium rounded-xl transition-colors whitespace-nowrap ${
                  active
                    ? 'bg-[#FDE8EF] text-[#EC1D64] dark:bg-[#3A1626] dark:text-[#F43F7A]'
                    : 'text-slate-600 hover:text-[#1E2538] hover:bg-slate-50 dark:text-slate-400 dark:hover:text-slate-100 dark:hover:bg-[#1E2538]'
                }`}
              >
                <Icon className="w-4 h-4 shrink-0" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-4 border-t border-[#E8ECF4] dark:border-[#283148] text-xs text-slate-500 dark:text-slate-400 space-y-1">
          <div className="font-semibold text-[#1E2538] dark:text-slate-200">
            {activePreset.label} {activePreset.deviceModel}
          </div>
          <div>{activePreset.osName}</div>
        </div>
      </aside>

      {/* Mobile Navigation Drawer */}
      {mobileMenuOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="fixed inset-0 bg-[#1E2538]/40" onClick={() => setMobileMenuOpen(false)} />
          <aside className="relative w-68 max-w-[82vw] bg-white dark:bg-[#171C2B] border-r border-[#E8ECF4] dark:border-[#283148] flex flex-col z-10">
            <div className="h-16 px-5 flex items-center justify-between border-b border-[#E8ECF4] dark:border-[#283148]">
              <div className="flex items-center gap-2">
                <PaperglowShieldLogo className="w-7 h-7" />
                <span className="font-display font-semibold text-sm">
                  <span className="text-[#1E2538] dark:text-slate-100">Paperglow </span>
                  <span className="text-[#EC1D64]">App Manager</span>
                </span>
              </div>
              <button
                onClick={() => setMobileMenuOpen(false)}
                aria-label="Close navigation"
                className="p-1.5 text-slate-500 hover:text-[#1E2538] dark:hover:text-slate-100"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <nav className="p-3 space-y-1">
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = activeNav === item.id;
                return (
                  <button
                    key={item.id}
                    onClick={() => {
                      setActiveNav(item.id);
                      setMobileMenuOpen(false);
                    }}
                    className={`w-full flex items-center gap-3 px-3.5 py-2.5 text-sm font-medium rounded-xl transition-colors ${
                      active
                        ? 'bg-[#FDE8EF] text-[#EC1D64] dark:bg-[#3A1626] dark:text-[#F43F7A]'
                        : 'text-slate-600 hover:bg-slate-50 dark:text-slate-400 dark:hover:bg-[#1E2538]'
                    }`}
                  >
                    <Icon className="w-4 h-4 shrink-0" />
                    <span>{item.label}</span>
                  </button>
                );
              })}
            </nav>
          </aside>
        </div>
      )}

      {/* Main Content Shell */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Header */}
        <header className="h-16 px-4 sm:px-6 border-b border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] flex items-center justify-between gap-4 shrink-0">
          <div className="flex items-center gap-2.5 min-w-0">
            <button
              onClick={() => setMobileMenuOpen(true)}
              aria-label="Open navigation menu"
              className="lg:hidden p-2 -ml-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-[#1E2538]"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="flex items-center gap-2 lg:hidden">
              <PaperglowShieldLogo className="w-7 h-7 shrink-0" />
              <span className="font-display font-semibold text-base truncate">
                <span className="text-[#1E2538] dark:text-slate-100">Paperglow </span>
                <span className="text-[#EC1D64] dark:text-[#F43F7A]">App Manager</span>
              </span>
            </div>
            <div className="hidden lg:block text-sm text-slate-500 dark:text-slate-400 truncate">
              <span>{activePreset.label} {activePreset.deviceModel}</span>
              <span className="mx-2">/</span>
              <span className="font-medium text-[#1E2538] dark:text-slate-100">
                {navItems.find((n) => n.id === activeNav)?.label ?? 'Dashboard'}
              </span>
            </div>
          </div>

          <div className="flex items-center gap-2.5 shrink-0">
            <button
              onClick={() => setState((prev) => ({ ...prev, darkMode: !prev.darkMode }))}
              aria-label="Toggle light or dark theme"
              className="p-2 rounded-xl border border-[#E8ECF4] dark:border-[#283148] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-[#1E2538] transition-colors"
            >
              {state.darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            </button>
            <button
              onClick={() => setActiveNav('settings')}
              aria-label="Open Settings"
              className="p-2 rounded-xl border border-[#E8ECF4] dark:border-[#283148] text-slate-600 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-[#1E2538] transition-colors"
            >
              <SettingsIcon className="w-4 h-4" />
            </button>
          </div>
        </header>

        {/* Device Profile & Privilege Controls Bar */}
        {activeNav !== 'source' && (
          <div className="px-4 sm:px-6 py-2.5 border-b border-[#E8ECF4] dark:border-[#283148] bg-[#FAFBFD] dark:bg-[#121624] flex flex-wrap items-center justify-between gap-3">
            <div className="flex flex-wrap items-center gap-2">
              <Smartphone className="w-4 h-4 text-[#EC1D64] shrink-0" />
              <label htmlFor="mfg-select" className="text-xs font-medium text-slate-600 dark:text-slate-400">
                Device:
              </label>
              <select
                id="mfg-select"
                value={state.manufacturer}
                onChange={(e) => handleSwitchManufacturer(e.target.value as ManufacturerId)}
                className="text-xs font-medium bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-lg px-2.5 py-1.5 text-[#1E2538] dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-[#EC1D64]"
              >
                {Object.values(MANUFACTURER_PRESETS).map((preset) => (
                  <option key={preset.id} value={preset.id}>
                    {preset.label} {preset.deviceModel} ({preset.osName})
                  </option>
                ))}
              </select>
            </div>

            <div className="flex flex-wrap items-center gap-2 text-xs">
              <button
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    privileges: { ...prev.privileges, hasUsageAccess: !prev.privileges.hasUsageAccess },
                  }))
                }
                className={`px-2.5 py-1 rounded-lg border font-medium transition-colors whitespace-nowrap ${
                  state.privileges.hasUsageAccess
                    ? 'bg-[#FDE8EF] text-[#EC1D64] border-[#EC1D64]/20 dark:bg-[#3A1626] dark:text-[#F43F7A] dark:border-[#F43F7A]/30'
                    : 'bg-white text-slate-600 border-[#E8ECF4] dark:bg-[#171C2B] dark:text-slate-400 dark:border-[#283148]'
                }`}
              >
                Usage Access: {state.privileges.hasUsageAccess ? 'Granted' : 'Denied'}
              </button>

              <button
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    privileges: { ...prev.privileges, isAdbAuthorized: !prev.privileges.isAdbAuthorized },
                  }))
                }
                className={`px-2.5 py-1 rounded-lg border font-medium transition-colors whitespace-nowrap ${
                  state.privileges.isAdbAuthorized
                    ? 'bg-[#FDE8EF] text-[#EC1D64] border-[#EC1D64]/20 dark:bg-[#3A1626] dark:text-[#F43F7A] dark:border-[#F43F7A]/30'
                    : 'bg-white text-slate-600 border-[#E8ECF4] dark:bg-[#171C2B] dark:text-slate-400 dark:border-[#283148]'
                }`}
              >
                ADB / Shizuku: {state.privileges.isAdbAuthorized ? 'Authorized' : 'Off'}
              </button>

              <button
                onClick={() =>
                  setState((prev) => ({
                    ...prev,
                    privileges: { ...prev.privileges, isDeviceOwner: !prev.privileges.isDeviceOwner },
                  }))
                }
                className={`px-2.5 py-1 rounded-lg border font-medium transition-colors whitespace-nowrap ${
                  state.privileges.isDeviceOwner
                    ? 'bg-[#1E2538] text-white border-[#1E2538] dark:bg-slate-100 dark:text-[#1E2538]'
                    : 'bg-white text-slate-600 border-[#E8ECF4] dark:bg-[#171C2B] dark:text-slate-400 dark:border-[#283148]'
                }`}
              >
                Device Owner: {state.privileges.isDeviceOwner ? 'Active' : 'No'}
              </button>

              <button
                onClick={() => setOnboardingModalOpen(true)}
                className="px-2.5 py-1 rounded-lg border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] text-slate-700 dark:text-slate-300 hover:bg-slate-50 dark:hover:bg-[#1E2538] font-medium whitespace-nowrap"
              >
                Permissions Guide
              </button>
            </div>
          </div>
        )}

        {/* Operation Result Notice */}
        {feedbackNotice && (
          <div className="mx-4 sm:mx-6 mt-4 px-4 py-3 rounded-xl border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] shadow-sm flex items-center justify-between gap-4 text-xs">
            <span className="text-[#1E2538] dark:text-slate-200">{feedbackNotice}</span>
            <button
              onClick={() => setFeedbackNotice(null)}
              className="text-[#EC1D64] font-medium hover:underline shrink-0"
            >
              Dismiss
            </button>
          </div>
        )}

        {/* Main Viewport */}
        <main className="flex-1 p-4 sm:p-6 max-w-[1180px] w-full mx-auto space-y-5">
          {/* 1. DASHBOARD — Matching Reference Screenshot */}
          {activeNav === 'dashboard' && (
            <div className="space-y-4">
              {/* Device Overview Card */}
              <section className="relative overflow-hidden bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-5 sm:p-6 shadow-sm">
                <div
                  aria-hidden="true"
                  className="pointer-events-none absolute -top-12 -right-10 w-44 h-44 rounded-full bg-[#FDE8EF]/70 dark:bg-[#3A1626]/40"
                />
                <svg
                  aria-hidden="true"
                  viewBox="0 0 24 24"
                  className="pointer-events-none absolute top-11 right-16 w-4 h-4 text-amber-400/70"
                >
                  <polygon points="12,3 22,20 2,20" fill="currentColor" />
                </svg>

                <div className="relative space-y-4">
                  <div>
                    <h1 className="text-2xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                      Device Overview
                    </h1>
                    <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                      Monitor, manage and debloat your apps
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-4 pt-1">
                    <div className="flex items-center gap-3">
                      <div
                        className={`w-9 h-9 rounded-full flex items-center justify-center shrink-0 ${
                          state.privileges.hasUsageAccess
                            ? 'bg-[#EC1D64] text-white'
                            : 'bg-amber-500 text-white'
                        }`}
                      >
                        {state.privileges.hasUsageAccess ? (
                          <Check className="w-5 h-5" />
                        ) : (
                          <AlertTriangle className="w-4 h-4" />
                        )}
                      </div>
                      <div>
                        <div
                          className={`text-sm font-semibold ${
                            state.privileges.hasUsageAccess
                              ? 'text-[#EC1D64] dark:text-[#F43F7A]'
                              : 'text-amber-600 dark:text-amber-400'
                          }`}
                        >
                          {state.privileges.hasUsageAccess
                            ? 'Monitoring Active'
                            : 'Usage Access Needed'}
                        </div>
                        <div className="text-xs text-slate-500 dark:text-slate-400">
                          Last synced {formatTime(state.lastSyncedAt)}
                        </div>
                      </div>
                    </div>

                    <div className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#0F131F] text-xs font-semibold">
                      <ShieldCheck
                        className={`w-3.5 h-3.5 ${
                          state.privileges.hasUsageAccess
                            ? 'text-emerald-600 dark:text-emerald-400'
                            : 'text-amber-600 dark:text-amber-400'
                        }`}
                      />
                      <span
                        className={
                          state.privileges.hasUsageAccess
                            ? 'text-emerald-700 dark:text-emerald-400'
                            : 'text-amber-700 dark:text-amber-400'
                        }
                      >
                        {state.privileges.hasUsageAccess ? 'Online' : 'Setup'}
                      </span>
                    </div>
                  </div>
                </div>
              </section>

              {/* 2x2 / 4-col Stat Grid */}
              <div className="grid grid-cols-2 lg:grid-cols-4 gap-3.5">
                <button
                  onClick={() => {
                    setAppFilter('ALL');
                    setActiveNav('applications');
                  }}
                  className="text-left bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-4 shadow-sm hover:border-[#EC1D64]/40 transition-colors flex items-center gap-3.5"
                >
                  <div className="w-11 h-11 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] dark:text-[#F43F7A] flex items-center justify-center shrink-0">
                    <LayoutGrid className="w-5 h-5" />
                  </div>
                  <div>
                    <div className="text-xs text-slate-500 dark:text-slate-400">Installed Apps</div>
                    <div className="text-2xl font-display font-bold tabular-nums text-[#1E2538] dark:text-slate-100">
                      {activeInventory.length}
                    </div>
                  </div>
                </button>

                <button
                  onClick={() => {
                    setAppFilter('USER');
                    setActiveNav('applications');
                  }}
                  className="text-left bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-4 shadow-sm hover:border-[#EC1D64]/40 transition-colors flex items-center gap-3.5"
                >
                  <div className="w-11 h-11 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] dark:text-[#F43F7A] flex items-center justify-center shrink-0">
                    <User className="w-5 h-5" />
                  </div>
                  <div>
                    <div className="text-xs text-slate-500 dark:text-slate-400">User Apps</div>
                    <div className="text-2xl font-display font-bold tabular-nums text-[#1E2538] dark:text-slate-100">
                      {userAppsCount}
                    </div>
                  </div>
                </button>

                <button
                  onClick={() => {
                    setAppFilter('SYSTEM');
                    setActiveNav('applications');
                  }}
                  className="text-left bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-4 shadow-sm hover:border-[#EC1D64]/40 transition-colors flex items-center gap-3.5"
                >
                  <div className="w-11 h-11 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] dark:text-[#F43F7A] flex items-center justify-center shrink-0">
                    <SettingsIcon className="w-5 h-5" />
                  </div>
                  <div>
                    <div className="text-xs text-slate-500 dark:text-slate-400">System Apps</div>
                    <div className="text-2xl font-display font-bold tabular-nums text-[#1E2538] dark:text-slate-100">
                      {systemAppsCount}
                    </div>
                  </div>
                </button>

                <button
                  onClick={() => setActiveNav('monitor')}
                  className="text-left bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-4 shadow-sm hover:border-[#EC1D64]/40 transition-colors flex items-center gap-3.5"
                >
                  <div className="w-11 h-11 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] dark:text-[#F43F7A] flex items-center justify-center shrink-0">
                    <AlertCircle className="w-5 h-5" />
                  </div>
                  <div>
                    <div className="text-xs text-slate-500 dark:text-slate-400">Needs Review</div>
                    <div className="text-2xl font-display font-bold tabular-nums text-[#1E2538] dark:text-slate-100">
                      {needsReviewCount}
                    </div>
                  </div>
                </button>
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
                {/* Recent Activity Card */}
                <section className="lg:col-span-7 bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-5 shadow-sm">
                  <div className="flex items-center justify-between gap-4 pb-3 border-b border-[#E8ECF4] dark:border-[#283148]">
                    <div className="flex items-center gap-2">
                      <Clock className="w-4 h-4 text-[#EC1D64] dark:text-[#F43F7A]" />
                      <h2 className="text-base font-display font-bold text-[#1E2538] dark:text-slate-100">
                        Recent Activity
                      </h2>
                    </div>
                    <button
                      onClick={() => setActiveNav('monitor')}
                      className="inline-flex items-center gap-0.5 text-xs font-semibold text-[#EC1D64] dark:text-[#F43F7A] hover:underline whitespace-nowrap"
                    >
                      View All
                      <ChevronRight className="w-4 h-4" />
                    </button>
                  </div>

                  {!state.privileges.hasUsageAccess ? (
                    <div className="py-8 text-center space-y-3">
                      <p className="text-sm text-slate-600 dark:text-slate-400">
                        Grant Usage Access to display recently opened applications.
                      </p>
                      <button
                        onClick={() => setOnboardingModalOpen(true)}
                        className="px-4 py-2 text-xs font-medium bg-[#EC1D64] text-white rounded-full hover:bg-[#D41758]"
                      >
                        Grant Usage Access
                      </button>
                    </div>
                  ) : (
                    <div className="divide-y divide-[#E8ECF4] dark:divide-[#283148]">
                      {state.activities.slice(0, 4).map((evt) => (
                        <button
                          key={evt.id}
                          onClick={() => setInspectedPkg(evt.packageName)}
                          className="w-full py-3 flex items-center justify-between gap-3 text-left hover:bg-slate-50/70 dark:hover:bg-[#1E2538]/40 rounded-lg px-1 transition-colors"
                        >
                          <div className="flex items-center gap-3 min-w-0">
                            <AppBrandIcon packageName={evt.packageName} appName={evt.appName} />
                            <div className="min-w-0">
                              <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100 truncate">
                                {evt.appName}
                              </div>
                              <div className="text-xs text-slate-500 dark:text-slate-400 font-mono tabular-nums">
                                Opened · {formatTime(evt.eventTimestamp)}
                              </div>
                            </div>
                          </div>
                          <ChevronRight className="w-4 h-4 text-slate-400 shrink-0" />
                        </button>
                      ))}
                    </div>
                  )}
                </section>

                {/* App Insights Card */}
                <section className="lg:col-span-5 bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-5 shadow-sm flex flex-col justify-between">
                  <div>
                    <div className="flex items-center gap-2 pb-3 border-b border-[#E8ECF4] dark:border-[#283148]">
                      <BarChart3 className="w-4 h-4 text-[#EC1D64] dark:text-[#F43F7A]" />
                      <h2 className="text-base font-display font-bold text-[#1E2538] dark:text-slate-100">
                        App Insights
                      </h2>
                    </div>

                    {topUsedApp ? (
                      <button
                        onClick={() => setInspectedPkg(topUsedApp.packageName)}
                        className="w-full py-4 flex items-center justify-between gap-4 text-left"
                      >
                        <div className="flex items-center gap-3 min-w-0">
                          <AppBrandIcon
                            packageName={topUsedApp.packageName}
                            appName={topUsedApp.appName}
                          />
                          <div className="min-w-0">
                            <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                              Frequently used
                            </div>
                            <div className="text-xs text-slate-500 dark:text-slate-400 truncate font-mono tabular-nums">
                              {topUsedApp.appName} · {formatDuration(topUsedApp.durationMs)}
                            </div>
                          </div>
                        </div>

                        {miniChartBars.length > 0 ? (
                          <div className="flex items-end gap-1 h-9 shrink-0" aria-hidden="true">
                            {miniChartBars.map((h, i) => (
                              <div
                                key={i}
                                style={{ height: `${h}%` }}
                                className={`w-2 rounded-sm ${
                                  i === 0 || h > 75
                                    ? 'bg-[#EC1D64]'
                                    : 'bg-[#FDE8EF] dark:bg-[#3A1626]'
                                }`}
                              />
                            ))}
                          </div>
                        ) : (
                          <span className="text-xs text-slate-400 shrink-0">No data</span>
                        )}
                      </button>
                    ) : (
                      <div className="py-6 text-xs text-slate-500 dark:text-slate-400">
                        Grant Usage Access to compute frequently used app insights.
                      </div>
                    )}
                  </div>

                  {unexpectedEvents.length > 0 && (
                    <div className="pt-3 border-t border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between gap-3">
                      <div className="flex items-center gap-2 text-xs text-amber-700 dark:text-amber-400">
                        <AlertTriangle className="w-4 h-4 shrink-0" />
                        <span>{needsReviewCount} app(s) flagged for review</span>
                      </div>
                      <button
                        onClick={() => setInspectedPkg(unexpectedEvents[0].packageName)}
                        className="text-xs font-semibold text-[#EC1D64] hover:underline shrink-0"
                      >
                        Inspect
                      </button>
                    </div>
                  )}
                </section>
              </div>

              {/* Prominent Centered Scan Apps CTA */}
              <div className="pt-2 flex justify-center">
                <button
                  onClick={handleScanPackages}
                  disabled={isScanning}
                  className="inline-flex items-center justify-center gap-2.5 px-10 py-3.5 text-sm font-semibold text-white bg-[#EC1D64] hover:bg-[#D41758] disabled:opacity-60 rounded-full shadow-sm transition-colors whitespace-nowrap"
                >
                  <Search className="w-4 h-4" />
                  {isScanning ? 'Scanning Apps...' : 'Scan Apps'}
                </button>
              </div>
            </div>
          )}

          {/* 2. ACTIVITY MONITOR */}
          {activeNav === 'monitor' && (
            <div className="space-y-5">
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
                <div>
                  <h1 className="text-xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                    Activity Monitor
                  </h1>
                  <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                    Recent app launches and foreground usage history.
                  </p>
                </div>
                <div className="relative w-full sm:w-72">
                  <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    value={activitySearch}
                    onChange={(e) => setActivitySearch(e.target.value)}
                    placeholder="Filter timeline..."
                    className="w-full pl-9 pr-3 py-2 text-xs bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-xl focus:outline-none focus:ring-2 focus:ring-[#EC1D64]"
                  />
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {(['TODAY', 'YESTERDAY', 'LAST_7_DAYS', 'LAST_30_DAYS', 'CUSTOM'] as DateFilterOption[]).map(
                  (opt) => (
                    <button
                      key={opt}
                      onClick={() => setDateFilter(opt)}
                      className={`px-3 py-1.5 text-xs font-medium rounded-lg border transition-colors whitespace-nowrap ${
                        dateFilter === opt
                          ? 'bg-[#EC1D64] text-white border-[#EC1D64]'
                          : 'bg-white text-slate-700 border-[#E8ECF4] hover:bg-slate-50 dark:bg-[#171C2B] dark:text-slate-300 dark:border-[#283148]'
                      }`}
                    >
                      {opt.replace(/_/g, ' ')}
                    </button>
                  )
                )}
                {dateFilter === 'CUSTOM' && (
                  <div className="flex items-center gap-2">
                    <input
                      type="date"
                      value={customStart}
                      onChange={(e) => setCustomStart(e.target.value)}
                      className="px-2 py-1 text-xs border border-[#E8ECF4] dark:border-[#283148] rounded-lg bg-white dark:bg-[#171C2B]"
                    />
                    <span className="text-xs text-slate-400">to</span>
                    <input
                      type="date"
                      value={customEnd}
                      onChange={(e) => setCustomEnd(e.target.value)}
                      className="px-2 py-1 text-xs border border-[#E8ECF4] dark:border-[#283148] rounded-lg bg-white dark:bg-[#171C2B]"
                    />
                  </div>
                )}
              </div>

              <div className="p-4 rounded-2xl border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] text-xs text-slate-600 dark:text-slate-400">
                <strong className="text-[#1E2538] dark:text-slate-100">Privacy &amp; Monitoring Scope:</strong>{' '}
                Shows foreground app opens recorded on your device during Android&apos;s activity window (typically 7–10 days). Background-only services are excluded from user launch counts, and unusual launches explain why an app was flagged.
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
                <div className="lg:col-span-7 bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl divide-y divide-[#E8ECF4] dark:divide-[#283148] shadow-sm">
                  <div className="px-5 py-3.5 font-semibold text-sm text-[#1E2538] dark:text-slate-100">
                    Chronological Timeline ({filteredActivities.length})
                  </div>
                  {!state.privileges.hasUsageAccess ? (
                    <div className="p-6 text-sm text-slate-500">
                      Usage Access is denied. Grant Usage Access to inspect foreground events.
                    </div>
                  ) : filteredActivities.length === 0 ? (
                    <div className="p-6 text-sm text-slate-500">
                      No activity events recorded in this range.
                    </div>
                  ) : (
                    filteredActivities.map((evt) => (
                      <button
                        key={evt.id}
                        onClick={() => setInspectedPkg(evt.packageName)}
                        className="w-full text-left px-5 py-3.5 hover:bg-slate-50/70 dark:hover:bg-[#1E2538]/40 transition-colors flex items-start justify-between gap-3"
                      >
                        <div className="flex items-start gap-3 min-w-0">
                          <AppBrandIcon packageName={evt.packageName} appName={evt.appName} size="sm" />
                          <div className="min-w-0 space-y-0.5">
                            <div className="text-sm font-medium text-[#1E2538] dark:text-slate-100">
                              <span className="font-mono tabular-nums text-slate-500 mr-2">
                                {formatTime(evt.eventTimestamp)}
                              </span>
                              – {evt.appName} opened
                            </div>
                            <div className="text-xs font-mono text-slate-500 dark:text-slate-400">
                              {evt.packageName} · {new Date(evt.eventTimestamp).toLocaleDateString()}
                            </div>
                            {evt.isUnexpected && evt.unexpectedReason && (
                              <div className="flex items-start gap-1.5 text-xs text-amber-700 dark:text-amber-400 pt-1">
                                <AlertTriangle className="w-3.5 h-3.5 mt-0.5 shrink-0" />
                                <span>{evt.unexpectedReason}</span>
                              </div>
                            )}
                          </div>
                        </div>
                        <span className="text-xs font-mono tabular-nums text-slate-500 shrink-0">
                          {formatDuration(evt.foregroundDurationMs)}
                        </span>
                      </button>
                    ))
                  )}
                </div>

                <div className="lg:col-span-5 bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl overflow-hidden self-start shadow-sm">
                  <div className="px-5 py-3.5 border-b border-[#E8ECF4] dark:border-[#283148] font-semibold text-sm">
                    Usage Statistics
                  </div>
                  <table className="w-full text-xs">
                    <thead className="bg-[#F5F6FA] dark:bg-[#0F131F] text-slate-500 dark:text-slate-400 border-b border-[#E8ECF4] dark:border-[#283148]">
                      <tr>
                        <th className="text-left font-medium px-4 py-2.5">Application</th>
                        <th className="text-right font-medium px-4 py-2.5">Opens</th>
                        <th className="text-right font-medium px-4 py-2.5">Foreground</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#E8ECF4] dark:divide-[#283148]">
                      {usageStatsSummary.map((row) => (
                        <tr
                          key={row.packageName}
                          onClick={() => setInspectedPkg(row.packageName)}
                          className="hover:bg-slate-50 dark:hover:bg-[#1E2538]/50 cursor-pointer"
                        >
                          <td className="px-4 py-2.5 font-medium text-[#1E2538] dark:text-slate-100">
                            {row.appName}
                          </td>
                          <td className="px-4 py-2.5 text-right font-mono tabular-nums">
                            {row.launches}
                          </td>
                          <td className="px-4 py-2.5 text-right font-mono tabular-nums">
                            {formatDuration(row.durationMs)}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}

          {/* 3. ALL APPLICATIONS */}
          {activeNav === 'applications' && (
            <div className="space-y-5">
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
                <div>
                  <h1 className="text-xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                    All Applications ({filteredApps.length})
                  </h1>
                  <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                    Installed apps with origin classification, permissions, and safety status.
                  </p>
                </div>
                <div className="relative w-full sm:w-72">
                  <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                  <input
                    type="text"
                    value={appSearch}
                    onChange={(e) => setAppSearch(e.target.value)}
                    placeholder="Search app name or package..."
                    className="w-full pl-9 pr-3 py-2 text-xs bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-xl focus:outline-none focus:ring-2 focus:ring-[#EC1D64]"
                  />
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                {(
                  [
                    ['ALL', 'All Apps'],
                    ['USER', 'User Apps'],
                    ['MANUFACTURER', 'Manufacturer'],
                    ['SYSTEM', 'System Apps'],
                    ['DISABLED', 'Disabled'],
                    ['HIDDEN', 'Hidden'],
                  ] as const
                ).map(([key, label]) => (
                  <button
                    key={key}
                    onClick={() => setAppFilter(key)}
                    className={`px-3 py-1.5 text-xs font-medium rounded-lg border transition-colors whitespace-nowrap ${
                      appFilter === key
                        ? 'bg-[#EC1D64] text-white border-[#EC1D64]'
                        : 'bg-white text-slate-700 border-[#E8ECF4] hover:bg-slate-50 dark:bg-[#171C2B] dark:text-slate-300 dark:border-[#283148]'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>

              <div className="bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl overflow-x-auto shadow-sm">
                <table className="w-full text-xs">
                  <thead className="bg-[#F5F6FA] dark:bg-[#0F131F] text-slate-500 dark:text-slate-400 border-b border-[#E8ECF4] dark:border-[#283148]">
                    <tr>
                      <th className="text-left font-medium px-4 py-3">Application</th>
                      <th className="text-left font-medium px-4 py-3">Category</th>
                      <th className="text-left font-medium px-4 py-3">Version</th>
                      <th className="text-left font-medium px-4 py-3">Safety</th>
                      <th className="text-left font-medium px-4 py-3">State</th>
                      <th className="text-right font-medium px-4 py-3">Inspect</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#E8ECF4] dark:divide-[#283148]">
                    {filteredApps.map((app) => {
                      const safety = safetyByPkg.get(app.packageName)!;
                      const stateLabel = app.isDisabled
                        ? 'Disabled'
                        : app.isSuspended
                        ? 'Suspended'
                        : app.isHidden
                        ? 'Launcher Hidden'
                        : app.isRestricted
                        ? 'Restricted'
                        : 'Active';
                      return (
                        <tr key={app.packageName} className="hover:bg-slate-50/70 dark:hover:bg-[#1E2538]/40">
                          <td className="px-4 py-3">
                            <div className="flex items-center gap-3">
                              <AppBrandIcon packageName={app.packageName} appName={app.appName} size="sm" />
                              <div>
                                <div className="font-semibold text-sm text-[#1E2538] dark:text-slate-100">
                                  {app.appName}
                                </div>
                                <div className="font-mono text-[11px] text-slate-500 dark:text-slate-400">
                                  {app.packageName}
                                </div>
                              </div>
                            </div>
                          </td>
                          <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                            {safety.originCategory.replace(/_/g, ' ')}
                          </td>
                          <td className="px-4 py-3 font-mono tabular-nums text-slate-600 dark:text-slate-300">
                            v{app.versionName}
                          </td>
                          <td className="px-4 py-3">
                            {safety.riskLevel === 'RED_PROTECTED' ? (
                              <span className="inline-flex items-center gap-1.5 text-red-700 dark:text-red-400 font-medium">
                                <Lock className="w-3.5 h-3.5" /> Protected
                              </span>
                            ) : safety.riskLevel === 'YELLOW_CAUTION' ? (
                              <span className="inline-flex items-center gap-1.5 text-amber-700 dark:text-amber-400 font-medium">
                                <AlertTriangle className="w-3.5 h-3.5" /> Caution
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1.5 text-emerald-700 dark:text-emerald-400 font-medium">
                                <ShieldCheck className="w-3.5 h-3.5" /> Safe
                              </span>
                            )}
                          </td>
                          <td className="px-4 py-3 text-slate-700 dark:text-slate-300">{stateLabel}</td>
                          <td className="px-4 py-3 text-right">
                            <button
                              onClick={() => setInspectedPkg(app.packageName)}
                              className="px-3 py-1.5 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-lg hover:bg-slate-50 dark:hover:bg-[#1E2538]"
                            >
                              Details
                            </button>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          {/* 4. DEBLOATER */}
          {activeNav === 'debloater' && (
            <div className="space-y-5">
              <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
                <div>
                  <h1 className="text-xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                    Debloater &amp; Safety Engine
                  </h1>
                  <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                    Evaluates uninstall, disabling, suspension, and launcher hiding with mandatory OS protection.
                  </p>
                </div>

                <div className="flex items-center gap-3">
                  <div className="relative w-full sm:w-64">
                    <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
                    <input
                      type="text"
                      value={debloatSearch}
                      onChange={(e) => setDebloatSearch(e.target.value)}
                      placeholder="Filter packages..."
                      className="w-full pl-9 pr-3 py-2 text-xs bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-xl focus:outline-none focus:ring-2 focus:ring-[#EC1D64]"
                    />
                  </div>
                  {selectedBulkPackages.length > 0 && (
                    <button
                      onClick={() => setBulkReviewOpen(true)}
                      className="px-4 py-2 text-xs font-semibold bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full whitespace-nowrap shrink-0"
                    >
                      Review Selected ({selectedBulkPackages.length})
                    </button>
                  )}
                </div>
              </div>

              <div className="bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl divide-y divide-[#E8ECF4] dark:divide-[#283148] shadow-sm">
                {debloatApps.map((app) => {
                  const safety = safetyByPkg.get(app.packageName)!;
                  const checked = selectedBulkPackages.includes(app.packageName);
                  return (
                    <div
                      key={app.packageName}
                      className="p-4 sm:p-5 flex flex-col lg:flex-row lg:items-center justify-between gap-4"
                    >
                      <div className="flex items-start gap-3 min-w-0">
                        <input
                          type="checkbox"
                          checked={checked}
                          disabled={safety.isEssentialProtected}
                          aria-label={`Select ${app.appName} for safety review`}
                          onChange={(e) => {
                            if (e.target.checked) {
                              setSelectedBulkPackages((prev) => [...prev, app.packageName]);
                            } else {
                              setSelectedBulkPackages((prev) =>
                                prev.filter((p) => p !== app.packageName)
                              );
                            }
                          }}
                          className="mt-1.5 rounded border-slate-300 text-[#EC1D64] focus:ring-[#EC1D64] disabled:opacity-40"
                        />
                        <AppBrandIcon packageName={app.packageName} appName={app.appName} size="sm" />
                        <div className="min-w-0 space-y-1">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-sm text-[#1E2538] dark:text-slate-100">
                              {app.appName}
                            </span>
                            <span className="text-xs font-mono text-slate-500 dark:text-slate-400">
                              {app.packageName}
                            </span>
                            <span className="text-xs text-slate-400">·</span>
                            {safety.riskLevel === 'RED_PROTECTED' ? (
                              <span className="inline-flex items-center gap-1 text-xs font-medium text-red-700 dark:text-red-400">
                                <Lock className="w-3.5 h-3.5" /> Protected
                              </span>
                            ) : safety.riskLevel === 'YELLOW_CAUTION' ? (
                              <span className="inline-flex items-center gap-1 text-xs font-medium text-amber-700 dark:text-amber-400">
                                <AlertTriangle className="w-3.5 h-3.5" /> Caution
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 text-xs font-medium text-emerald-700 dark:text-emerald-400">
                                <ShieldCheck className="w-3.5 h-3.5" /> Safe Candidate
                              </span>
                            )}
                          </div>
                          <p className="text-xs text-slate-600 dark:text-slate-300">
                            {safety.safetyReason}
                          </p>
                          <div className="text-[11px] text-slate-500 dark:text-slate-400">
                            Uninstall ({safety.canUninstallNormal || safety.canUninstallAdb ? 'Yes' : 'No'}) ·
                            Disable ({safety.canDisable ? 'Yes' : 'Requires ADB'}) ·
                            Launcher Hide ({safety.canHideInLauncher ? 'Yes' : 'No'})
                          </div>
                        </div>
                      </div>

                      <div className="flex flex-wrap items-center gap-2 shrink-0 pl-7 lg:pl-0">
                        {!safety.isEssentialProtected && (
                          <button
                            onClick={() => executePackageAction(app, 'RUN_FALLBACK')}
                            className="px-4 py-1.5 text-xs font-semibold bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full transition-colors whitespace-nowrap"
                          >
                            Recommended Action
                          </button>
                        )}
                        <button
                          onClick={() => setInspectedPkg(app.packageName)}
                          className="px-3 py-1.5 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl hover:bg-slate-50 dark:hover:bg-[#1E2538] whitespace-nowrap"
                        >
                          Details
                        </button>
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          {/* 5. HIDDEN, DISABLED & RECOVERY MANAGER */}
          {activeNav === 'hidden' && (
            <div className="space-y-6">
              <div>
                <h1 className="text-xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                  Hidden, Disabled &amp; Recovery Manager
                </h1>
                <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                  Restore hidden, disabled, suspended, or ADB-removed apps and review recent actions.
                </p>
              </div>

              <div className="p-4 rounded-2xl border border-[#E8ECF4] dark:border-[#283148] bg-white dark:bg-[#171C2B] text-xs text-slate-600 dark:text-slate-400">
                <strong className="text-[#1E2538] dark:text-slate-100">Restoration Notes:</strong>{' '}
                Pre-installed system apps removed via ADB keep their factory copy on the device and can be restored with ADB / Shizuku. User apps removed completely must be reinstalled from Google Play or their original installer.
              </div>

              <section className="bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl overflow-hidden shadow-sm">
                <div className="px-5 py-3.5 border-b border-[#E8ECF4] dark:border-[#283148] font-semibold text-sm">
                  Managed &amp; Recoverable Applications ({recoverableApps.length})
                </div>
                {recoverableApps.length === 0 ? (
                  <div className="p-8 text-center text-sm text-slate-500 dark:text-slate-400">
                    No applications are currently hidden, disabled, suspended, or removed via ADB.
                  </div>
                ) : (
                  <div className="divide-y divide-[#E8ECF4] dark:divide-[#283148]">
                    {recoverableApps.map((app) => {
                      const stateDesc = [
                        app.isHidden ? 'Launcher Hidden' : null,
                        app.isDisabled ? 'Disabled' : null,
                        app.isSuspended ? 'Suspended' : null,
                        app.isRemovedForUser ? 'Removed via ADB' : null,
                      ]
                        .filter(Boolean)
                        .join(' · ');
                      return (
                        <div
                          key={app.packageName}
                          className="px-5 py-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
                        >
                          <div className="flex items-center gap-3">
                            <AppBrandIcon packageName={app.packageName} appName={app.appName} size="sm" />
                            <div>
                              <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                                {app.appName}
                              </div>
                              <div className="text-xs font-mono text-slate-500 dark:text-slate-400">
                                {app.packageName} · {stateDesc}
                              </div>
                            </div>
                          </div>
                          <button
                            onClick={() => executePackageAction(app, 'RESTORE')}
                            className="inline-flex items-center gap-1.5 px-4 py-1.5 text-xs font-semibold bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full whitespace-nowrap self-start sm:self-auto"
                          >
                            <RotateCcw className="w-3.5 h-3.5" />
                            Restore State
                          </button>
                        </div>
                      );
                    })}
                  </div>
                )}
              </section>

              <section className="bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl overflow-hidden shadow-sm">
                <div className="px-5 py-3.5 border-b border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between">
                  <span className="font-semibold text-sm">
                    Verified Action Audit Log ({state.actionLogs.length})
                  </span>
                  {state.actionLogs.length > 0 && (
                    <button
                      onClick={() => setState((prev) => ({ ...prev, actionLogs: [] }))}
                      className="text-xs font-medium text-[#EC1D64] hover:underline"
                    >
                      Clear Logs
                    </button>
                  )}
                </div>
                {state.actionLogs.length === 0 ? (
                  <div className="p-6 text-sm text-slate-500 dark:text-slate-400">
                    No management actions recorded yet.
                  </div>
                ) : (
                  <div className="divide-y divide-[#E8ECF4] dark:divide-[#283148]">
                    {state.actionLogs.map((log) => (
                      <div key={log.id} className="px-5 py-3 text-xs flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                        <div>
                          <div className="font-semibold text-[#1E2538] dark:text-slate-100">
                            {log.appName} · {log.actionType}
                          </div>
                          <div className="font-mono text-slate-500 dark:text-slate-400">
                            {log.previousState} -&gt; {log.resultingState}
                            {log.restorationMethod ? ` · Recovery: ${log.restorationMethod}` : ''}
                          </div>
                        </div>
                        <div className="flex items-center gap-2 font-mono tabular-nums text-slate-500 shrink-0">
                          {log.operationSuccess ? (
                            <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600" />
                          ) : (
                            <AlertTriangle className="w-3.5 h-3.5 text-amber-600" />
                          )}
                          <span>{formatDateTime(log.actionTimestamp)}</span>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </section>
            </div>
          )}

          {/* 6. SETTINGS, ADB, ROOT & PERMISSIONS */}
          {activeNav === 'settings' && (
            <div className="space-y-6 max-w-3xl">
              <div>
                <h1 className="text-xl font-display font-bold text-[#1E2538] dark:text-slate-100">
                  Settings, ADB &amp; Root Management
                </h1>
                <p className="text-sm text-slate-600 dark:text-slate-400 mt-0.5">
                  Configure monitoring permissions, ADB/Shizuku, optional Root mode, Paperglow theme, and local privacy.
                </p>
              </div>

              <div className="bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl divide-y divide-[#E8ECF4] dark:divide-[#283148] shadow-sm">
                <div className="p-5 flex items-center justify-between gap-4">
                  <div className="flex items-start gap-3">
                    <div className="w-9 h-9 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] flex items-center justify-center shrink-0">
                      <History className="w-4 h-4" />
                    </div>
                    <div>
                      <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                        Background Activity Sync
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                        Collects recent app launches periodically when Usage Access is granted.
                      </div>
                    </div>
                  </div>
                  <button
                    onClick={() =>
                      setState((prev) => ({
                        ...prev,
                        privileges: {
                          ...prev.privileges,
                          monitoringEnabled: !prev.privileges.monitoringEnabled,
                        },
                      }))
                    }
                    className={`px-4 py-1.5 text-xs font-semibold rounded-full transition-colors ${
                      state.privileges.monitoringEnabled
                        ? 'bg-[#EC1D64] text-white'
                        : 'bg-white dark:bg-[#0F131F] text-slate-700 dark:text-slate-300 border border-[#E8ECF4] dark:border-[#283148]'
                    }`}
                  >
                    {state.privileges.monitoringEnabled ? 'Active' : 'Paused'}
                  </button>
                </div>

                <div className="p-5 flex items-center justify-between gap-4">
                  <div className="flex items-start gap-3">
                    <div className="w-9 h-9 rounded-full bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] flex items-center justify-center shrink-0">
                      <Terminal className="w-4 h-4" />
                    </div>
                    <div>
                      <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                        ADB Management (Shizuku)
                      </div>
                      <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                        Enables bloatware removal for your profile and app disabling without root.
                      </div>
                    </div>
                  </div>
                  <button
                    onClick={() =>
                      setState((prev) => ({
                        ...prev,
                        privileges: {
                          ...prev.privileges,
                          isAdbAuthorized: !prev.privileges.isAdbAuthorized,
                        },
                      }))
                    }
                    className={`px-4 py-1.5 text-xs font-semibold rounded-full ${
                      state.privileges.isAdbAuthorized
                        ? 'bg-[#EC1D64] text-white'
                        : 'border border-[#E8ECF4] dark:border-[#283148] text-slate-700 dark:text-slate-300'
                    }`}
                  >
                    {state.privileges.isAdbAuthorized ? 'Authorized' : 'Authorize ADB'}
                  </button>
                </div>

                <div className="p-5 flex flex-wrap items-center justify-between gap-4">
                  <div>
                    <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                      Root Management (Rooted Devices Only)
                    </div>
                    <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                      Disabled by default. Requires explicit risk confirmation. Essential OS apps remain protected.
                    </div>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      onClick={() =>
                        setState((prev) => ({
                          ...prev,
                          privileges: {
                            ...prev.privileges,
                            isRootAvailable: !prev.privileges.isRootAvailable,
                            isRootAuthorized: !prev.privileges.isRootAvailable
                              ? prev.privileges.isRootAuthorized
                              : false,
                          },
                        }))
                      }
                      className="px-3 py-1.5 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl"
                    >
                      Root Access: {state.privileges.isRootAvailable ? 'Available' : 'Unavailable'}
                    </button>
                    {state.privileges.isRootAvailable && (
                      <button
                        onClick={() => {
                          if (state.privileges.isRootAuthorized) {
                            setState((prev) => ({
                              ...prev,
                              privileges: { ...prev.privileges, isRootAuthorized: false },
                            }));
                          } else {
                            setRootConfirmOpen(true);
                          }
                        }}
                        className={`px-3.5 py-1.5 text-xs font-semibold rounded-full ${
                          state.privileges.isRootAuthorized
                            ? 'bg-red-600 text-white'
                            : 'border border-[#E8ECF4] dark:border-[#283148]'
                        }`}
                      >
                        {state.privileges.isRootAuthorized ? 'Authorized' : 'Authorize Root'}
                      </button>
                    )}
                  </div>
                </div>

                <div className="p-5 flex items-center justify-between gap-4">
                  <div>
                    <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                      Paperglow Theme
                    </div>
                    <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                      Retains Paperglow pink &amp; navy identity across Light and Dark modes.
                    </div>
                  </div>
                  <button
                    onClick={() => setState((prev) => ({ ...prev, darkMode: !prev.darkMode }))}
                    className="px-4 py-1.5 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl"
                  >
                    {state.darkMode ? 'Dark Mode' : 'Light Mode'}
                  </button>
                </div>

                <div className="p-5 flex items-center justify-between gap-4">
                  <div>
                    <div className="text-sm font-semibold text-[#1E2538] dark:text-slate-100">
                      Local-Only Data &amp; History Deletion
                    </div>
                    <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                      No application activity is uploaded to external servers.
                    </div>
                  </div>
                  <button
                    onClick={() => {
                      setState((prev) => ({ ...prev, activities: [] }));
                      setFeedbackNotice('Deleted all locally stored activity history.');
                    }}
                    className="inline-flex items-center gap-1.5 px-3.5 py-1.5 text-xs font-medium border border-red-200 dark:border-red-900 text-red-700 dark:text-red-400 rounded-xl hover:bg-red-50 dark:hover:bg-red-950/30"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                    Delete History
                  </button>
                </div>
              </div>
            </div>
          )}

          {/* 7. ANDROID PROJECT */}
          {activeNav === 'source' && <AndroidSourceView />}
        </main>
      </div>

      {/* Responsive 6-Item Mobile Bottom Navigation */}
      <nav
        aria-label="Mobile bottom navigation"
        className="lg:hidden fixed bottom-0 inset-x-0 z-40 h-16 bg-white dark:bg-[#171C2B] border-t border-[#E8ECF4] dark:border-[#283148] grid grid-cols-6 px-1"
      >
        {mobileBottomItems.map((item) => {
          const Icon = item.icon;
          const active = activeNav === item.id;
          return (
            <button
              key={item.id}
              onClick={() => setActiveNav(item.id)}
              className={`min-w-0 flex flex-col items-center justify-center gap-0.5 px-0.5 text-[10px] sm:text-[11px] transition-colors ${
                active
                  ? 'text-[#EC1D64] dark:text-[#F43F7A] font-semibold'
                  : 'text-slate-500 dark:text-slate-400'
              }`}
            >
              <Icon className="w-4 h-4 sm:w-5 sm:h-5 shrink-0" />
              <span className="truncate max-w-full leading-tight">{item.shortLabel}</span>
              <span
                className={`h-0.5 w-5 rounded-full ${
                  active ? 'bg-[#EC1D64] dark:bg-[#F43F7A]' : 'bg-transparent'
                }`}
              />
            </button>
          );
        })}
      </nav>

      <AppDetailModal
        app={inspectedApp}
        safety={inspectedSafety}
        privileges={state.privileges}
        onClose={() => setInspectedPkg(null)}
        onExecuteAction={executePackageAction}
      />

      {bulkReviewOpen && (
        <BulkSafetyReviewModal
          items={bulkSelectedReviewItems}
          privileges={state.privileges}
          onCancel={() => setBulkReviewOpen(false)}
          onConfirmExecute={handleConfirmBulkFallback}
        />
      )}

      {rootConfirmOpen && (
        <div
          className="fixed inset-0 z-50 bg-[#1E2538]/40 dark:bg-black/60 flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-md bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-6 space-y-4 shadow-xl">
            <h3 className="text-base font-semibold text-[#1E2538] dark:text-slate-100">
              Authorize Optional Root Mode?
            </h3>
            <p className="text-xs text-slate-600 dark:text-slate-300 leading-relaxed">
              Root access grants elevated package-management privileges on already-rooted devices. Essential Android OS packages (System UI, telephony, package installer, security) remain permanently protected.
            </p>
            <div className="flex justify-end gap-2 pt-2">
              <button
                onClick={() => setRootConfirmOpen(false)}
                className="px-3.5 py-2 text-xs font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-xl"
              >
                Cancel
              </button>
              <button
                onClick={() => {
                  setState((prev) => ({
                    ...prev,
                    privileges: { ...prev.privileges, isRootAuthorized: true },
                  }));
                  setRootConfirmOpen(false);
                  setFeedbackNotice('Root mode explicitly authorized. Essential OS protections remain enforced.');
                }}
                className="px-4 py-2 text-xs font-semibold bg-red-600 hover:bg-red-700 text-white rounded-full"
              >
                Authorize Root
              </button>
            </div>
          </div>
        </div>
      )}

      {onboardingModalOpen && (
        <div
          className="fixed inset-0 z-50 bg-[#1E2538]/40 dark:bg-black/60 flex items-center justify-center p-4"
          role="dialog"
          aria-modal="true"
        >
          <div className="w-full max-w-lg bg-white dark:bg-[#171C2B] border border-[#E8ECF4] dark:border-[#283148] rounded-2xl p-6 space-y-4 shadow-xl">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-semibold text-[#1E2538] dark:text-slate-100">
                Paperglow Monitoring Permissions
              </h3>
              <button
                onClick={() => setOnboardingModalOpen(false)}
                className="p-1.5 text-slate-500 hover:text-[#1E2538] dark:hover:text-slate-100"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <div className="space-y-3 text-xs text-slate-600 dark:text-slate-300">
              <div className="p-3.5 rounded-xl border border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between gap-3">
                <div>
                  <div className="font-semibold text-[#1E2538] dark:text-slate-100">
                    1. Usage Access
                  </div>
                  <div className="mt-0.5">
                    Required for Activity Monitor launch timeline and App Insights.
                  </div>
                </div>
                <button
                  onClick={() =>
                    setState((prev) => ({
                      ...prev,
                      privileges: { ...prev.privileges, hasUsageAccess: !prev.privileges.hasUsageAccess },
                    }))
                  }
                  className="px-3 py-1.5 font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-lg shrink-0"
                >
                  {state.privileges.hasUsageAccess ? 'Granted' : 'Grant'}
                </button>
              </div>
              <div className="p-3.5 rounded-xl border border-[#E8ECF4] dark:border-[#283148] flex items-center justify-between gap-3">
                <div>
                  <div className="font-semibold text-[#1E2538] dark:text-slate-100">
                    2. Authorized ADB / Shizuku (Optional)
                  </div>
                  <div className="mt-0.5">
                    Enables bloatware removal for your profile and app disabling without root.
                  </div>
                </div>
                <button
                  onClick={() =>
                    setState((prev) => ({
                      ...prev,
                      privileges: { ...prev.privileges, isAdbAuthorized: !prev.privileges.isAdbAuthorized },
                    }))
                  }
                  className="px-3 py-1.5 font-medium border border-[#E8ECF4] dark:border-[#283148] rounded-lg shrink-0"
                >
                  {state.privileges.isAdbAuthorized ? 'Authorized' : 'Authorize'}
                </button>
              </div>
              <div className="p-3.5 rounded-xl border border-[#E8ECF4] dark:border-[#283148]">
                <div className="font-semibold text-[#1E2538] dark:text-slate-100">
                  3. App Visibility &amp; Privacy
                </div>
                <div className="mt-0.5">
                  Paperglow App Manager keeps all monitoring and management history on your device.
                </div>
              </div>
            </div>
            <div className="flex justify-end pt-2">
              <button
                onClick={() => setOnboardingModalOpen(false)}
                className="px-5 py-2 text-xs font-semibold bg-[#EC1D64] hover:bg-[#D41758] text-white rounded-full"
              >
                Done
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
