import {
  Camera,
  Chrome,
  Cloud,
  Cpu,
  Gamepad2,
  MessageCircle,
  Phone,
  Play,
  Shield,
  ShoppingBag,
  Sparkles,
  Wrench,
} from 'lucide-react';

export function PaperglowShieldLogo({ className = 'w-9 h-9' }: { className?: string }) {
  return (
    <svg viewBox="0 0 40 40" className={className} aria-hidden="true">
      <path
        d="M20 2L36 8.5V22.5C35 30.8 28.2 36.6 20 38.8C11.8 36.6 5 30.8 4 22.5V8.5L20 2Z"
        fill="#EC1D64"
      />
      <rect x="13.5" y="15.5" width="13" height="10.5" rx="2.5" fill="#FFFFFF" />
      <path d="M15.5 14.5C15.5 11.8 17.5 10 20 10C22.5 10 24.5 11.8 24.5 14.5H15.5Z" fill="#FFFFFF" />
      <circle cx="17.8" cy="12.6" r="0.8" fill="#EC1D64" />
      <circle cx="22.2" cy="12.6" r="0.8" fill="#EC1D64" />
      <line x1="16.5" y1="9.2" x2="17.8" y2="10.8" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" />
      <line x1="23.5" y1="9.2" x2="22.2" y2="10.8" stroke="#FFFFFF" strokeWidth="1.4" strokeLinecap="round" />
    </svg>
  );
}

export function AppBrandIcon({
  packageName,
  appName,
  size = 'md',
}: {
  packageName: string;
  appName: string;
  size?: 'sm' | 'md';
}) {
  const dim = size === 'sm' ? 'w-8 h-8 rounded-lg' : 'w-10 h-10 rounded-xl';
  const iconSize = size === 'sm' ? 'w-4 h-4' : 'w-5 h-5';
  const pkg = packageName.toLowerCase();

  if (pkg.includes('whatsapp')) {
    return (
      <div className={`${dim} bg-[#25D366] text-white flex items-center justify-center shrink-0`}>
        <MessageCircle className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('chrome')) {
    return (
      <div className={`${dim} bg-[#F5F6FA] dark:bg-[#1E2538] border border-[#E8ECF4] dark:border-[#283148] text-[#2563EB] flex items-center justify-center shrink-0`}>
        <Chrome className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('youtube')) {
    return (
      <div className={`${dim} bg-[#FF0000] text-white flex items-center justify-center shrink-0`}>
        <Play className={`${iconSize} fill-current`} />
      </div>
    );
  }
  if (pkg.includes('phone')) {
    return (
      <div className={`${dim} bg-emerald-600 text-white flex items-center justify-center shrink-0`}>
        <Phone className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('systemui') || pkg.includes('packageinstaller')) {
    return (
      <div className={`${dim} bg-slate-700 text-white flex items-center justify-center shrink-0`}>
        <Shield className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('palmstore') || pkg.includes('xclub')) {
    return (
      <div className={`${dim} bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] flex items-center justify-center shrink-0`}>
        <ShoppingBag className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('bixby') || pkg.includes('tips')) {
    return (
      <div className={`${dim} bg-indigo-600 text-white flex items-center justify-center shrink-0`}>
        <Sparkles className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('arzone') || pkg.includes('camera')) {
    return (
      <div className={`${dim} bg-rose-600 text-white flex items-center justify-center shrink-0`}>
        <Camera className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('cloud')) {
    return (
      <div className={`${dim} bg-sky-600 text-white flex items-center justify-center shrink-0`}>
        <Cloud className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('game') || pkg.includes('aha') || pkg.includes('joyose')) {
    return (
      <div className={`${dim} bg-amber-500 text-white flex items-center justify-center shrink-0`}>
        <Gamepad2 className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('analytics') || pkg.includes('msa') || pkg.includes('daemon')) {
    return (
      <div className={`${dim} bg-slate-200 dark:bg-[#1E2538] text-slate-700 dark:text-slate-300 flex items-center justify-center shrink-0`}>
        <Cpu className={iconSize} />
      </div>
    );
  }
  if (pkg.includes('flashlight') || pkg.includes('utility')) {
    return (
      <div className={`${dim} bg-amber-100 dark:bg-amber-950/60 text-amber-700 dark:text-amber-300 flex items-center justify-center shrink-0`}>
        <Wrench className={iconSize} />
      </div>
    );
  }

  return (
    <div className={`${dim} bg-[#FDE8EF] dark:bg-[#3A1626] text-[#EC1D64] font-semibold text-sm flex items-center justify-center shrink-0`}>
      {appName.charAt(0).toUpperCase()}
    </div>
  );
}
