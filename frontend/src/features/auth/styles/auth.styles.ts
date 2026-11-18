/**
 * Auth Feature Tailwind CSS v4 Semantic Tokens & Class Presets
 * Fully responsive across all global device viewports (280px mobile to 4K ultra-wide)
 * References design-system.md semantic tokens
 */

export const authStyles = {
  pageWrapper:
    'min-h-screen min-h-[100dvh] w-full flex flex-col justify-between bg-gradient-to-b from-slate-50/80 via-white to-slate-50/80 text-slate-900 font-sans antialiased selection:bg-blue-600/10 selection:text-blue-900 overflow-x-hidden',
  mainContent:
    'flex-1 w-full flex flex-col items-center justify-center px-3 xs:px-4 sm:px-6 lg:px-8 py-6 sm:py-10 md:py-12',
  card:
    'w-full max-w-[440px] bg-white rounded-xl sm:rounded-2xl border border-slate-200/90 shadow-[0_4px_24px_-4px_rgba(0,0,0,0.06),0_12px_40px_-6px_rgba(0,0,0,0.08)] p-5 xs:p-6 sm:p-8 md:p-9 transition-all duration-300 mx-auto',
  title:
    'text-xl xs:text-2xl sm:text-[26px] font-bold font-display tracking-tight text-slate-900 text-center leading-snug',
  subtitle:
    'mt-1.5 sm:mt-2 text-xs sm:text-sm text-slate-500 text-center leading-relaxed max-w-xs mx-auto',
  ssoGrid:
    'mt-5 sm:mt-6 grid grid-cols-3 gap-1.5 xs:gap-2 sm:gap-2.5',
  ssoButton:
    'flex items-center justify-center gap-1 xs:gap-1.5 sm:gap-2 py-2 sm:py-2.5 px-1 xs:px-2 sm:px-3 rounded-lg sm:rounded-xl border border-slate-200 bg-white text-[11px] sm:text-xs font-semibold text-slate-700 hover:bg-slate-50 hover:border-slate-300 hover:shadow-2xs active:scale-[0.98] transition-all duration-150 disabled:opacity-50 disabled:pointer-events-none focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-blue-600/20 cursor-pointer min-h-[40px] sm:min-h-[44px]',
  dividerRow:
    'relative my-5 sm:my-6 flex items-center justify-center',
  dividerLine:
    'absolute inset-0 flex items-center',
  dividerText:
    'relative bg-white px-2.5 sm:px-3 text-[10px] sm:text-[11px] font-semibold tracking-wider text-slate-400 uppercase',
  form:
    'space-y-3.5 sm:space-y-4',
  fieldGroup:
    'space-y-1 sm:space-y-1.5',
  label:
    'block text-[11px] sm:text-xs font-semibold text-slate-700',
  inputWrapper:
    'relative rounded-xl shadow-2xs',
  input:
    'w-full px-3.5 py-2.5 text-base sm:text-sm bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs min-h-[42px] sm:min-h-[44px]',
  inputWithIcon:
    'w-full pl-3.5 pr-11 py-2.5 text-base sm:text-sm bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs min-h-[42px] sm:min-h-[44px]',
  inputWithLeftIcon:
    'w-full pl-11 pr-3.5 py-2.5 text-base sm:text-sm bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs min-h-[42px] sm:min-h-[44px]',
  inputWithBothIcons:
    'w-full pl-11 pr-11 py-2.5 text-base sm:text-sm bg-white border border-slate-200 rounded-xl text-slate-900 placeholder:text-slate-400 focus:outline-none focus:border-blue-600 focus:ring-4 focus:ring-blue-600/10 hover:border-slate-300 transition-all shadow-2xs min-h-[42px] sm:min-h-[44px]',
  togglePassBtn:
    'absolute inset-y-0 right-0 flex items-center pr-3 sm:pr-3.5 text-slate-400 hover:text-slate-700 transition-colors cursor-pointer',
  utilityRow:
    'flex flex-wrap items-center justify-between gap-y-1.5 text-xs pt-0.5',
  checkboxLabel:
    'flex items-center gap-2 text-slate-600 cursor-pointer select-none text-[11px] sm:text-xs',
  checkbox:
    'h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500/20 cursor-pointer shrink-0',
  forgotLink:
    'font-medium text-blue-600 hover:text-blue-700 hover:underline transition-colors text-[11px] sm:text-xs',
  submitButton:
    'w-full flex items-center justify-center gap-2 py-2.5 sm:py-3 px-4 rounded-xl text-xs sm:text-sm font-semibold bg-slate-900 hover:bg-slate-800 text-white shadow-xs hover:shadow-sm active:scale-[0.99] transition-all duration-150 disabled:opacity-60 disabled:cursor-not-allowed cursor-pointer group mt-1 min-h-[44px] sm:min-h-[48px]',
  keyHint:
    'mt-2 flex items-center justify-center gap-1.5 text-[10px] sm:text-[11px] text-slate-400',
  kbdPill:
    'inline-block px-1.5 py-0.5 text-[10px] font-mono font-medium text-slate-600 bg-slate-100 border border-slate-200/80 rounded shadow-2xs',
  alertBanner:
    'mb-4 p-2.5 sm:p-3 rounded-xl border text-[11px] sm:text-xs leading-relaxed transition-all duration-200',
  alertBannerError:
    'bg-red-50/90 border-red-200 text-red-700',
  alertBannerSuccess:
    'bg-emerald-50/90 border-emerald-200 text-emerald-800',
};
