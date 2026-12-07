import React, { useEffect, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Loader2, Search, X } from 'lucide-react';
import { companyRoleStyles } from '../../styles/company-roles.styles';
import { companyTopbarApi, GlobalSearchResultItem } from '../../api/company-topbar.api';

export const TopBarGlobalSearch: React.FC = () => {
  const navigate = useNavigate();
  const [query, setQuery] = useState('');
  const [open, setOpen] = useState(false);
  const [loading, setLoading] = useState(false);
  const [results, setResults] = useState<GlobalSearchResultItem[]>([]);
  const [suggestions, setSuggestions] = useState<string[]>([]);
  const wrapRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        inputRef.current?.focus();
        setOpen(true);
      } else if (e.key === 'Escape') {
        setOpen(false);
      }
    };
    const onClickOutside = (e: MouseEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) setOpen(false);
    };
    window.addEventListener('keydown', onKeyDown);
    document.addEventListener('mousedown', onClickOutside);
    return () => {
      window.removeEventListener('keydown', onKeyDown);
      document.removeEventListener('mousedown', onClickOutside);
    };
  }, []);

  useEffect(() => {
    const q = query.trim();
    if (!q) {
      setResults([]);
      setSuggestions([]);
      return;
    }
    const timer = window.setTimeout(async () => {
      setLoading(true);
      try {
        const [items, sug] = await Promise.all([
          companyTopbarApi.searchWorkspace(q),
          companyTopbarApi.getSearchSuggestions(q),
        ]);
        setResults(items);
        setSuggestions(sug);
      } finally {
        setLoading(false);
      }
    }, 280);
    return () => window.clearTimeout(timer);
  }, [query]);

  const handleSelect = (path: string) => {
    setOpen(false);
    navigate(path);
  };

  return (
    <div ref={wrapRef} className="relative flex-1 max-w-md hidden sm:block">
      <div className="relative flex items-center">
        <Search className="w-3.5 h-3.5 text-[#71717A] absolute left-3 pointer-events-none" />
        <input
          ref={inputRef}
          type="search"
          value={query}
          onFocus={() => setOpen(true)}
          onChange={(e) => { setQuery(e.target.value); setOpen(true); }}
          placeholder="Search jobs, team, applications, tickets... (Ctrl+K)"
          aria-label="Global workspace search"
          className="w-full h-9 pl-9 pr-8 rounded-lg text-xs bg-[#FAFAFA] dark:bg-[#18181B] border border-[#E4E4E7] dark:border-[#27272A] text-[#09090B] dark:text-[#FAFAFA] placeholder:text-[#71717A] focus:outline-none focus:ring-2 focus:ring-blue-600"
        />
        {query && (
          <button
            type="button"
            onClick={() => { setQuery(''); setResults([]); }}
            className="absolute right-2.5 text-[#71717A] hover:text-[#09090B] cursor-pointer"
            aria-label="Clear search"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        )}
      </div>

      {open && query.trim().length > 0 && (
        <div className="absolute left-0 right-0 mt-1.5 bg-[#FFFFFF] dark:bg-[#121215] border border-[#E4E4E7] dark:border-[#27272A] rounded-xl shadow-lg max-h-96 overflow-y-auto z-50 p-2 space-y-2">
          {loading ? (
            <div className="flex items-center gap-2 px-3 py-4 text-xs text-[#71717A]">
              <Loader2 className="w-3.5 h-3.5 animate-spin text-[#2563EB]" /> Searching workspace...
            </div>
          ) : results.length === 0 ? (
            <div className="px-3 py-4 text-xs text-[#71717A]">
              No matching records for &ldquo;{query.trim()}&rdquo;.
            </div>
          ) : (
            results.map((item) => (
              <button
                key={item.id}
                type="button"
                onClick={() => handleSelect(item.path)}
                className="w-full text-left px-3 py-2 rounded-lg hover:bg-[#F4F4F5] dark:hover:bg-[#18181B] flex items-center justify-between gap-2 transition-colors cursor-pointer"
              >
                <div className="min-w-0">
                  <div className="text-xs font-medium truncate">{item.title}</div>
                  <div className="text-[11px] text-[#71717A] truncate">
                    {item.group}{item.subtitle ? ` • ${item.subtitle}` : ''}
                  </div>
                </div>
                {item.badge && <span className={companyRoleStyles.badge}>{item.badge}</span>}
              </button>
            ))
          )}
          {suggestions.length > 0 && (
            <div className="pt-2 border-t border-[#E4E4E7] dark:border-[#27272A] px-2 flex flex-wrap gap-1.5">
              {suggestions.map((s) => (
                <button
                  key={s}
                  type="button"
                  onClick={() => setQuery(s)}
                  className="px-2 py-0.5 rounded-md text-[11px] bg-[#F4F4F5] dark:bg-[#18181B] text-[#52525B] dark:text-[#A1A1AA] hover:text-[#2563EB] cursor-pointer"
                >
                  {s}
                </button>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
};
