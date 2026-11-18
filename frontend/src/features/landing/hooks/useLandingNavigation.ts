import { useState, useCallback } from 'react';
import { useLocation } from 'react-router-dom';

export interface UseLandingNavigationResult {
  mobileMenuOpen: boolean;
  toggleMobileMenu: () => void;
  closeMobileMenu: () => void;
  isActiveRoute: (href: string) => boolean;
}

/**
 * Custom hook encapsulating navigation state and active route/hash matching
 * for the landing page header and mobile drawer.
 */
export function useLandingNavigation(): UseLandingNavigationResult {
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const location = useLocation();

  const toggleMobileMenu = useCallback(() => {
    setMobileMenuOpen((prev) => !prev);
  }, []);

  const closeMobileMenu = useCallback(() => {
    setMobileMenuOpen(false);
  }, []);

  const isActiveRoute = useCallback(
    (href: string): boolean => {
      if (href.startsWith('/#')) {
        return location.pathname === '/' && location.hash === href.substring(1);
      }
      return location.pathname === href;
    },
    [location.pathname, location.hash]
  );

  return {
    mobileMenuOpen,
    toggleMobileMenu,
    closeMobileMenu,
    isActiveRoute,
  };
}
